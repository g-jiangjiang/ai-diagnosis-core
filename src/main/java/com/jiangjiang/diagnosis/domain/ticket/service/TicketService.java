package com.jiangjiang.diagnosis.domain.ticket.service;

import com.jiangjiang.diagnosis.domain.engine.model.DiagnosisContext;
import com.jiangjiang.diagnosis.domain.ticket.entity.Ticket;
import com.jiangjiang.diagnosis.domain.ticket.entity.TicketFlowLog;
import com.jiangjiang.diagnosis.domain.ticket.entity.TicketModule;
import com.jiangjiang.diagnosis.domain.ticket.entity.TicketPriority;
import com.jiangjiang.diagnosis.domain.ticket.repository.TicketFlowLogRepository;
import com.jiangjiang.diagnosis.domain.ticket.repository.TicketHandlerRepository;
import com.jiangjiang.diagnosis.domain.ticket.repository.TicketRepository;
import com.jiangjiang.diagnosis.domain.user.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

/**
 * 工单服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TicketService {

    private final TicketRepository ticketRepository;
    private final TicketFlowLogRepository ticketFlowLogRepository;
    private final TicketHandlerRepository ticketHandlerRepository;
    private final EmployeeRepository employeeRepository;

    /**
     * 创建工单
     */
    public Mono<Ticket> createTicket(Ticket ticket) {
        log.info(">>> 创建工单: {}", ticket.getTitle());

        if (ticket.getTicketNo() == null) {
            ticket.setTicketNo("TK-" + System.currentTimeMillis());
        }
        if (ticket.getStatus() == null) {
            ticket.setStatus("PENDING");
        }
        if (ticket.getCreatedAt() == null) {
            ticket.setCreatedAt(LocalDateTime.now());
        }
        if (ticket.getUpdatedAt() == null) {
            ticket.setUpdatedAt(LocalDateTime.now());
        }
        if (ticket.getIsDeleted() == null) {
            ticket.setIsDeleted(false);
        }
        if (ticket.getVersion() == null) {
            ticket.setVersion(1);
        }

        Mono<Ticket> withAssignee$ = Mono.just(ticket);
        if (ticket.getModule() != null) {
            withAssignee$ = ticketHandlerRepository.findByModule(ticket.getModule())
                    .map(handler -> {
                        ticket.setAssigneeId(handler.getHandlerUserId());
                        ticket.setAssigneeName(handler.getHandlerName());
                        return ticket;
                    })
                    .switchIfEmpty(assignToAdmin(ticket));
        } else {
            withAssignee$ = assignToAdmin(ticket);
        }

        return withAssignee$
                .flatMap(ticketRepository::save)
                .flatMap(saved -> {
                    TicketFlowLog flowLog = TicketFlowLog.builder()
                            .ticketId(saved.getId())
                            .operator("SYSTEM")
                            .action("CREATED")
                            .toState("PENDING")
                            .remarks("工单创建成功")
                            .createdAt(LocalDateTime.now())
                            .build();
                    return ticketFlowLogRepository.save(flowLog).thenReturn(saved);
                })
                .doOnSuccess(saved -> log.info(">>> 工单创建成功: {}", saved.getId()));
    }

    private Mono<Ticket> assignToAdmin(Ticket ticket) {
        return employeeRepository.findByRole("ADMIN")
                .next()
                .map(admin -> {
                    ticket.setAssigneeId(admin.getId());
                    ticket.setAssigneeName(admin.getUsername());
                    return ticket;
                })
                .defaultIfEmpty(ticket);
    }

    /**
     * 从AI诊断上下文创建工单 - 携带完整对话内容
     */
    public Mono<Ticket> createTicketFromDiagnosis(DiagnosisContext ctx) {
        log.info(">>> 从诊断上下文创建工单, 用户ID: {}", ctx.getUserId());

        Ticket ticket = new Ticket();
        ticket.setTenantCode(ctx.getTenantCode() != null ? ctx.getTenantCode() : "DEFAULT");
        ticket.setTenantId(1L);
        ticket.setUserId(ctx.getUserId());

        String userMsg = ctx.getUserMessage();
        String titleSource = userMsg;

        // 优先使用前端传入的结构化问题描述
        if (ctx.getUserProblemInput() != null && !ctx.getUserProblemInput().isEmpty()) {
            titleSource = ctx.getUserProblemInput();
        } else if (userMsg != null && userMsg.contains("===对话记录===")) {
            titleSource = userMsg.split("===对话记录===")[0].replace("我要创建工单", "").trim();
        } else if ("我要创建工单".equals(userMsg)) {
            titleSource = "售后工单请求";
        }

        if (titleSource == null || titleSource.isBlank()) {
            titleSource = "用户工单请求";
        }
        // 设置工单标题
        ticket.setTitle(titleSource.length() > 50 ? titleSource.substring(0, 50) + "..." : titleSource);

        // 1. 设置原始描述 (仅保留用户问题核心)
        String userProblem = ctx.getUserProblemInput();
        if (userProblem == null || userProblem.isEmpty()) {
            // 如果前端没有显式传递提取好的问题，则从原始消息中剥离对话记录标记作为描述
            if (userMsg != null && userMsg.contains("===对话记录===")) {
                userProblem = userMsg.split("===对话记录===")[0].trim();
            } else {
                userProblem = userMsg;
            }
        }
        ticket.setDescription(userProblem);

        // 2. 设置完整对话记录 (优先使用显式传递的历史，否则使用原始消息)
        String history = "";
        if (ctx.getMetadata() != null) {
            history = (String) ctx.getMetadata().get("conversationHistory");
        }
        if (history == null || history.isEmpty()) {
            history = userMsg;
        }
        ticket.setConversationHistory(history);

        // 3. 提取 AI 分析详情
        String aiAnalysis = ctx.getAiAnalysisInput();
        if (aiAnalysis == null)
            aiAnalysis = "";

        if (aiAnalysis.isEmpty() && history != null && history.contains("[AI助手]:")) {
            // 尝试从对话历史中提取最后一条 AI 回复
            String[] parts = history.split("\\[AI助手\\]:");
            if (parts.length > 1) {
                String lastAiReply = parts[parts.length - 1].trim();
                if (lastAiReply.contains("[用户]:")) {
                    lastAiReply = lastAiReply.split("\\[用户\\]:")[0].trim();
                }
                aiAnalysis = lastAiReply;
            }
        }
        if (aiAnalysis == null || aiAnalysis.isEmpty()) {
            aiAnalysis = ctx.getAiAnalysisSummary();
        }

        // 4. 提取建议方案
        String suggestedSolution = ctx.getSuggestedSolutionInput();
        if (suggestedSolution == null || suggestedSolution.isEmpty()) {
            suggestedSolution = ctx.getSuggestedSolution();
        }
        if ((suggestedSolution == null || suggestedSolution.isEmpty()) && aiAnalysis != null) {
            suggestedSolution = aiAnalysis;
        }

        // 5. 其他 AI 字段
        String aiAnalysisSummary = ctx.getAiAnalysisSummaryInput();
        if (aiAnalysisSummary == null && aiAnalysis != null) {
            aiAnalysisSummary = aiAnalysis.length() > 100 ? aiAnalysis.substring(0, 97) + "..." : aiAnalysis;
        }

        String possibleRootCause = ctx.getPossibleRootCauseInput();
        if (possibleRootCause == null || possibleRootCause.isEmpty()) {
            possibleRootCause = "需人工进一步排查";
        }

        java.math.BigDecimal confidenceScore = java.math.BigDecimal.valueOf(0.85); // Default
        if (ctx.getConfidenceScoreInput() != null) {
            confidenceScore = java.math.BigDecimal.valueOf(ctx.getConfidenceScoreInput());
        } else if (ctx.getConfidenceScore() != null) {
            confidenceScore = java.math.BigDecimal.valueOf(ctx.getConfidenceScore());
        }

        ticket.setAiAnalysis(aiAnalysis);
        ticket.setAiAnalysisSummary(aiAnalysisSummary);
        ticket.setSuggestedSolution(suggestedSolution);
        ticket.setPossibleRootCause(possibleRootCause);
        ticket.setConfidenceScore(confidenceScore);

        ticket.setStatus("PENDING");

        // VIP 用户自动设置 HIGH 优先级
        if (ctx.getIsVip() != null && ctx.getIsVip()) {
            ticket.setPriority(TicketPriority.HIGH);
        } else {
            ticket.setPriority(TicketPriority.MEDIUM);
        }

        // 6. 计算 SLA 截止时间 (VIP/High=4h, Normal=24h)
        int slaHours = (ticket.getPriority() == TicketPriority.HIGH) ? 4 : 24;
        ticket.setSlaDueAt(LocalDateTime.now().plusHours(slaHours));

        // 7. 处理多模态图片附件
        if (ctx.getImageUrls() != null && !ctx.getImageUrls().isEmpty()) {
            try {
                String json = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(ctx.getImageUrls());
                ticket.setAttachments(io.r2dbc.postgresql.codec.Json.of(json));
            } catch (Exception e) {
                log.error("图片附件序列化失败", e);
            }
        }

        ticket.setModule(TicketModule.OTHER);
        ticket.setIsDeleted(false);
        ticket.setVersion(1);
        ticket.setCreatedAt(LocalDateTime.now());
        ticket.setUpdatedAt(LocalDateTime.now());
        ticket.setTicketNo("AI-" + System.currentTimeMillis());
        ticket.setSource("AI_AGENT");

        return createTicket(ticket);
    }

    /**
     * 获取用户工单列表
     */
    public Flux<Ticket> getUserTickets(Long userId) {
        return ticketRepository.findByUserIdOrderByIdDesc(userId);
    }

    /**
     * 获取分配给处理人的工单
     */
    public Flux<Ticket> getAssignedTickets(Long assigneeId) {
        return ticketRepository.findByAssigneeIdOrderByIdDesc(assigneeId);
    }

    /**
     * 获取所有工单 (管理员)
     */
    public Flux<Ticket> getAllTickets() {
        return ticketRepository.findByIsDeletedFalseOrderByIdDesc();
    }

    /**
     * 搜索工单
     */
    public Flux<Ticket> searchTickets(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return getAllTickets();
        }
        return ticketRepository.searchByKeyword(keyword);
    }

    /**
     * 获取工单详情
     */
    public Mono<Ticket> getTicketById(Long id) {
        return ticketRepository.findById(id);
    }

    /**
     * 更新工单
     */
    public Mono<Ticket> updateTicket(Long id, Ticket updates) {
        return ticketRepository.findById(id)
                .flatMap(ticket -> {
                    if (updates.getTitle() != null) {
                        ticket.setTitle(updates.getTitle());
                    }
                    if (updates.getDescription() != null) {
                        ticket.setDescription(updates.getDescription());
                    }
                    if (updates.getPriority() != null) {
                        ticket.setPriority(updates.getPriority());
                    }
                    if (updates.getModule() != null) {
                        ticket.setModule(updates.getModule());
                    }
                    if (updates.getStatus() != null) {
                        ticket.setStatus(updates.getStatus());
                    }
                    if (updates.getIsBug() != null) {
                        ticket.setIsBug(updates.getIsBug());
                    }
                    ticket.setUpdatedAt(LocalDateTime.now());
                    return ticketRepository.save(ticket);
                });
    }

    /**
     * 回复工单
     */
    public Mono<TicketFlowLog> replyTicket(Long ticketId, String content, Long operatorId) {
        TicketFlowLog flowLog = TicketFlowLog.builder()
                .ticketId(ticketId)
                .operator(operatorId != null ? operatorId.toString() : "USER")
                .action("REPLY")
                .remarks(content)
                .createdAt(LocalDateTime.now())
                .build();
        return ticketFlowLogRepository.save(flowLog);
    }

    /**
     * 获取工单流程日志
     */
    public Flux<TicketFlowLog> getTicketFlows(Long ticketId) {
        return ticketFlowLogRepository.findByTicketIdOrderByCreatedAtDesc(ticketId);
    }
}

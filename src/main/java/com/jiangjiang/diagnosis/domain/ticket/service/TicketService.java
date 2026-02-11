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

import java.math.BigDecimal;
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
     * 从AI诊断上下文创建初始工单 (不包含 AI 分析结果)
     */
    public Mono<Ticket> createInitialTicketFromDiagnosis(DiagnosisContext ctx) {
        log.info(">>> 从诊断上下文创建初始工单, 用户ID: {}", ctx.getUserId());

        Ticket ticket = new Ticket();
        ticket.setTenantCode(ctx.getTenantCode() != null ? ctx.getTenantCode() : "DEFAULT");
        ticket.setTenantId(1L);
        ticket.setUserId(ctx.getUserId());

        String userMsg = ctx.getUserMessage();
        String titleSource = null;

        // 1. 优先从对话历史中提取用户第一句话作为标题
        String history = "";
        if (ctx.getMetadata() != null) {
            history = (String) ctx.getMetadata().get("conversationHistory");
        }
        if (history == null || history.isEmpty()) {
            history = userMsg;
        }
        
        // 提取用户第一句话作为标题
        if (history != null && !history.isEmpty()) {
            String[] lines = history.split("\n");
            for (String line : lines) {
                line = line.trim();
                if (line.startsWith("[用户]:")) {
                    String userContent = line.substring("[用户]:".length()).trim();
                    // 过滤掉建工单关键词，找到第一个有效用户发言
                    if (!userContent.equals("建工单") && !userContent.contains("我要建工单") && 
                        !userContent.contains("帮我建工单") && !userContent.contains("创建工单")) {
                        titleSource = userContent;
                        break;
                    }
                }
            }
        }

        // 2. 如果没有找到用户第一句话，使用其他备选方案
        if (titleSource == null || titleSource.isBlank()) {
            // 优先使用前端传入的结构化问题描述
            if (ctx.getUserProblemInput() != null && !ctx.getUserProblemInput().isEmpty()) {
                titleSource = ctx.getUserProblemInput();
            } else if (userMsg != null && userMsg.contains("===对话记录===")) {
                titleSource = userMsg.split("===对话记录===")[0].replace("我要创建工单", "").trim();
            } else if ("我要创建工单".equals(userMsg)) {
                titleSource = "售后工单请求";
            }
        }

        // 3. 最终兜底
        if (titleSource == null || titleSource.isBlank()) {
            titleSource = "用户工单请求";
        }
        // 设置工单标题（限制长度）
        ticket.setTitle(titleSource.length() > 50 ? titleSource.substring(0, 50) + "..." : titleSource);

        // 1. 设置原始描述 (仅保留用户问题核心)
        // 提取用户所有说过的话，不包含AI回复，不包含建工单
        StringBuilder allUserMessages = new StringBuilder();
        
        if (history != null && !history.isEmpty()) {
            String[] lines = history.split("\n");
            for (String line : lines) {
                line = line.trim();
                if (line.startsWith("[用户]:")) {
                    String userContent = line.substring("[用户]:".length()).trim();
                    // 过滤掉建工单关键词
                    if (!userContent.equals("建工单") && !userContent.contains("我要建工单") && 
                        !userContent.contains("帮我建工单") && !userContent.contains("创建工单")) {
                        allUserMessages.append(userContent).append("\n");
                    }
                }
            }
        }
        
        String description = allUserMessages.toString().trim();
        if (description.isEmpty()) {
             // Fallback to titleSource or userMsg if extraction fails
             description = titleSource;
        }
        ticket.setDescription(description);

        // 2. 设置完整对话记录
        ticket.setConversationHistory(history);

        // 3. AI 字段留空，等待异步填充
        ticket.setAiAnalysis(null);
        ticket.setAiAnalysisSummary(null);
        ticket.setSuggestedSolution(null);
        ticket.setPossibleRootCause(null);
        ticket.setConfidenceScore(null);

        ticket.setStatus("PENDING");

        // VIP 用户自动设置 HIGH 优先级
        if (ctx.getIsVip() != null && ctx.getIsVip()) {
            ticket.setPriority(TicketPriority.HIGH);
        } else {
            ticket.setPriority(TicketPriority.MEDIUM);
        }

        // 4. 计算 SLA 截止时间 (VIP/High=4h, Normal=24h)
        int slaHours = (ticket.getPriority() == TicketPriority.HIGH) ? 4 : 24;
        ticket.setSlaDueAt(LocalDateTime.now().plusHours(slaHours));

        // 5. 处理多模态图片附件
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
     * 更新工单的 AI 分析结果
     */
    public Mono<Ticket> updateTicketAnalysis(Long ticketId, String aiAnalysis, String suggestedSolution, String possibleRootCause, BigDecimal confidenceScore) {
        return ticketRepository.findById(ticketId)
                .flatMap(ticket -> {
                    ticket.setAiAnalysis(aiAnalysis);
                    // 自动截取 summary
                    if (aiAnalysis != null) {
                        ticket.setAiAnalysisSummary(aiAnalysis.length() > 100 ? aiAnalysis.substring(0, 97) + "..." : aiAnalysis);
                    }
                    ticket.setSuggestedSolution(suggestedSolution);
                    ticket.setPossibleRootCause(possibleRootCause);
                    if (confidenceScore != null) {
                        ticket.setConfidenceScore(confidenceScore);
                    }
                    ticket.setUpdatedAt(LocalDateTime.now());
                    return ticketRepository.save(ticket);
                });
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

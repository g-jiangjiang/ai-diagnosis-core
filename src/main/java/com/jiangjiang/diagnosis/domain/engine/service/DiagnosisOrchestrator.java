package com.jiangjiang.diagnosis.domain.engine.service;

import com.jiangjiang.diagnosis.domain.engine.model.DiagnosisContext;
import com.jiangjiang.diagnosis.domain.engine.model.DiagnosisEvent;
import com.jiangjiang.diagnosis.domain.knowledge.service.VectorService;
import com.jiangjiang.diagnosis.domain.ticket.service.TicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.stream.Collectors;

/**
 * 诊断编排器 - 负责处理用户对话流程
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DiagnosisOrchestrator {

        private final ChatClient chatClient;
        private final ChatMemory chatMemory;
        private final VectorService vectorService;
        private final IntentRouter intentRouter;
        private final TicketService ticketService;

        /**
         * 流式诊断入口
         */
        public Flux<DiagnosisEvent> diagnoseStream(DiagnosisContext ctx) {
                log.info(">>> [Stream] 开始诊断会话: {}", ctx.getSessionId());

                return Flux.concat(
                                Flux.just(DiagnosisEvent.state("正在分析意图..."),
                                                DiagnosisEvent.state("意图分析: " + ctx.getUserMessage())),
                                dispatchIntent(ctx)).doOnError(e -> log.error("流处理错误", e));
        }

        /**
         * 根据意图分发处理
         */
        private Flux<DiagnosisEvent> dispatchIntent(DiagnosisContext ctx) {
                IntentRouter.Intent intent = intentRouter.classify(ctx.getUserMessage());
                log.info(">>> 识别到意图: {}", intent);

                if (intent == IntentRouter.Intent.CHIT_CHAT) {
                        return handleChitChat(ctx);
                }
                if (intent == IntentRouter.Intent.HANDOVER) {
                        return handleHandover(ctx);
                }
                if (intent == IntentRouter.Intent.CREATE_TICKET) {
                        return handleCreateTicket(ctx);
                }
                if (intent == IntentRouter.Intent.SENSITIVE) {
                        return handleSensitive(ctx);
                }

                // 默认业务诊断
                return executeBusinessAnalysis(ctx);
        }

        /**
         * 执行业务诊断分析
         */
        private Flux<DiagnosisEvent> executeBusinessAnalysis(DiagnosisContext ctx) {
                return Flux.just(DiagnosisEvent.state("正在检索知识库..."))
                                .concatWith(
                                                vectorService.searchSimilar(ctx.getUserMessage())
                                                                .map(docs -> docs.stream()
                                                                                .map(d -> "- " + d.getText())
                                                                                .collect(Collectors.joining("\n")))
                                                                .defaultIfEmpty("")
                                                                .flatMapMany(knowledge -> {
                                                                        String status = knowledge.isEmpty()
                                                                                        ? "未找到相关文档，依靠通用知识回答。"
                                                                                        : "已关联相关业务文档。";
                                                                        return Flux.concat(
                                                                                        Flux.just(DiagnosisEvent
                                                                                                        .state(status)),
                                                                                        Flux.just(DiagnosisEvent.state(
                                                                                                        "AI 正在思考...")),
                                                                                        streamAiResponse(ctx,
                                                                                                        knowledge));
                                                                }));
        }

        /**
         * 流式 AI 响应
         */
        private Flux<DiagnosisEvent> streamAiResponse(DiagnosisContext ctx, String knowledge) {
                String systemPrompt = """
                                你是一名 SaaS CRM 系统的智能售后顾问。
                                你的目标是协助用户解决问题，或通过工具查询数据。

                                【核心原则】
                                1. **诊断优先**：仔细分析用户问题，结合业务知识提供解决方案。
                                2. **友好对话**：语气自然、专业、乐于助人。
                                3. **使用工具**：如果需要查询数据（如客户信息），请直接调用工具，不要犹豫。

                                【知识库】:
                                %s

                                请直接用自然语言回复用户。不要输出 JSON。
                                """.formatted(knowledge);

                log.info("正在诊断会话: {}", ctx.getSessionId());

                String conversationId = ctx.getSessionId();
                chatMemory.add(conversationId, new UserMessage(ctx.getUserMessage()));
                StringBuilder fullResponseBuilder = new StringBuilder();

                return chatClient.prompt()
                                .system(systemPrompt)
                                .user(ctx.getUserMessage())
                                .functions("customerQueryFunction")
                                .advisors(a -> a
                                                .param(MessageChatMemoryAdvisor.CHAT_MEMORY_CONVERSATION_ID_KEY,
                                                                ctx.getSessionId())
                                                .param(MessageChatMemoryAdvisor.CHAT_MEMORY_RETRIEVE_SIZE_KEY, 100))
                                .stream()
                                .content()
                                .doOnNext(token -> {
                                        if (token != null)
                                                fullResponseBuilder.append(token);
                                })
                                .doOnComplete(() -> {
                                        String fullResponse = fullResponseBuilder.toString();
                                        log.info("流处理完成，保存到记忆: {}", fullResponse);
                                        chatMemory.add(conversationId, new AssistantMessage(fullResponse));
                                })
                                .map(DiagnosisEvent::text);
        }

        /**
         * 处理闲聊
         */
        private Flux<DiagnosisEvent> handleChitChat(DiagnosisContext ctx) {
                return Flux.just(
                                DiagnosisEvent.state("快速路径: 闲聊"),
                                DiagnosisEvent.text("您好！我是 CRM 智能助理。请告诉我您遇到的具体业务问题，我会尽力帮您解决。"));
        }

        /**
         * 处理转人工请求 - 建议创建工单但不自动创建
         */
        private Flux<DiagnosisEvent> handleHandover(DiagnosisContext ctx) {
                return Flux.just(
                                DiagnosisEvent.state("人工服务请求"),
                                DiagnosisEvent.builder()
                                                .type(DiagnosisEvent.Type.TEXT)
                                                .content("好的，您需要人工支持。您可以点击下方按钮创建工单，我们的客服团队会尽快跟进处理。")
                                                .metadata(java.util.Map.of("showHandover", true))
                                                .build());
        }

        /**
         * 处理创建工单请求 - 创建包含完整上下文的工单
         */
        private Flux<DiagnosisEvent> handleCreateTicket(DiagnosisContext ctx) {
                log.info(">>> 用户请求创建工单，开始处理...");
                return Flux.just(DiagnosisEvent.state("正在创建工单..."))
                                .concatWith(
                                                ticketService.createTicketFromDiagnosis(ctx)
                                                                .doOnNext(ticket -> log.info(">>> 工单创建成功: {} - {}",
                                                                                ticket.getId(), ticket.getTicketNo()))
                                                                .flatMapMany(ticket -> Flux.just(
                                                                                DiagnosisEvent.text(
                                                                                                "工单创建成功！工单编号：" + ticket
                                                                                                                .getTicketNo()
                                                                                                                + "，我们的客服团队会尽快与您联系。"),
                                                                                DiagnosisEvent.builder()
                                                                                                .type(DiagnosisEvent.Type.TICKET)
                                                                                                .content("工单已创建")
                                                                                                .metadata(java.util.Map
                                                                                                                .of(
                                                                                                                                "ticketId",
                                                                                                                                (Object) ticket.getId(),
                                                                                                                                "ticketNo",
                                                                                                                                (Object) ticket.getTicketNo()))
                                                                                                .build())));
        }

        /**
         * 处理敏感话题
         */
        private Flux<DiagnosisEvent> handleSensitive(DiagnosisContext ctx) {
                return Flux.just(
                                DiagnosisEvent.state("快速路径: 敏感话题拦截"),
                                DiagnosisEvent.text("抱歉，我无法回答与系统安全或敏感数据相关的问题。如需帮助，请联系管理员。"));
        }
}
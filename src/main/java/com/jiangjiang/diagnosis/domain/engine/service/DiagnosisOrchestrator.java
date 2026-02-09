package com.jiangjiang.diagnosis.domain.engine.service;

import com.jiangjiang.diagnosis.domain.engine.model.DiagnosisContext;
import com.jiangjiang.diagnosis.domain.engine.model.DiagnosisEvent;
import com.jiangjiang.diagnosis.domain.knowledge.service.VectorService;
import com.jiangjiang.diagnosis.domain.knowledge.service.KnowledgeService;
import com.jiangjiang.diagnosis.domain.ticket.service.TicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.document.Document;
import org.springframework.ai.model.function.FunctionCallback;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.concurrent.atomic.AtomicBoolean;

import java.util.stream.Collectors;
import java.util.List;

/**
 * 诊断编排器 - 负责处理用户对话流程
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DiagnosisOrchestrator {

        private final ChatClient chatClient;
        private final VectorService vectorService;
        private final IntentRouter intentRouter;
        private final TicketService ticketService;
        private final KnowledgeService knowledgeService;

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
                // 使用处理后的纯净消息进行意图分类，避免历史记录干扰
                IntentRouter.Intent intent = intentRouter.classify(ctx.getUserMessage());
                log.info(">>> 识别到意图: {}, 消息内容: {}", intent, ctx.getUserMessage());

                if (intent == IntentRouter.Intent.CHIT_CHAT) {
                        return handleChitChat(ctx);
                }
                if (intent == IntentRouter.Intent.KNOWLEDGE_QUERY) {
                        return handleKnowledgeQuery(ctx);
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
                // 诊断顾问执行手册 - 以原则驱动行为，而非碎片禁令
                String systemPrompt = """
                                # 角色定义
                                你是 SaaS CRM 系统的资深售后诊断专家。你通过分析用户反馈和检索系统数据来定位问题根因。

                                # 执行核心准则
                                1. 【全中文原则】：你必须全程使用简体中文。禁止在回复中夹杂英文单词（专有名词除外）。
                                2. 【行动导向原则】：一旦识别到具体的业务实体（人、手机号、企业），必须立即调用 `customerQueryFunction` 工具查询实时状态。严禁在回复中预告或播报你要查询的行为。
                                3. 【指代消歧原则】：充分利用历史背景（最近30条记录）解析“他/我/那个”具体指代谁。回复中禁止使用任何虚拟示例名（如“桑木”）。
                                4. 【按需止损原则】：只有当以下情况发生时，才允许调用 `suggestTicketFunction` 工具：
                                   - 工具返回数据明确指示无法自动处理（如 NotFound, Error）。
                                   - 诊断逻辑确认需要人工介入或后台专家修改配置。
                                   - 注意：调用该工具后，请搭配回复：“建议您创建一个售后工单，由后台专家协助处理。”

                                # 沟通风格
                                专业、精练、直接。直接给出诊断结论或下一步数据需求，不要重复用户已描述的情况。
                                """
                                .formatted();

                log.info("正在执行 AI 诊断: session={}", ctx.getSessionId());

                java.util.concurrent.atomic.AtomicBoolean suggestTicketCalled = new java.util.concurrent.atomic.AtomicBoolean(
                                false);
                String conversationId = ctx.getSessionId();
                StringBuilder fullResponseBuilder = new StringBuilder();

                return chatClient.prompt()
                                .system(systemPrompt)
                                .user(ctx.getUserMessage())
                                .functions("customerQueryFunction")
                                .functions(createTicketSignalCallback(suggestTicketCalled))
                                .advisors(a -> a
                                                .param(MessageChatMemoryAdvisor.CHAT_MEMORY_CONVERSATION_ID_KEY,
                                                                conversationId)
                                                .param(MessageChatMemoryAdvisor.CHAT_MEMORY_RETRIEVE_SIZE_KEY, 30))
                                .stream()
                                .content()
                                .doOnNext(token -> {
                                        if (token != null)
                                                fullResponseBuilder.append(token);
                                })
                                .map(DiagnosisEvent::text)
                                .concatWith(Flux.defer(() -> {
                                        // 响应结束后，识别函数调用信号（元数据信号）
                                        if (suggestTicketCalled.get()) {
                                                return Flux.just(DiagnosisEvent.builder()
                                                                .type(DiagnosisEvent.Type.TEXT)
                                                                .content("") // 仅传递信号，不追回文本
                                                                .metadata(java.util.Map.of("suggestTicket", true))
                                                                .build());
                                        }
                                        return Flux.empty();
                                }));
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
         * 处理知识咨询 - RAG 检索知识库
         */
        private Flux<DiagnosisEvent> handleKnowledgeQuery(DiagnosisContext ctx) {
                log.info(">>> 知识库检索模式");

                // 1. 搜索知识库
                List<Document> docs = knowledgeService.search(ctx.getUserMessage(), 3);

                if (docs.isEmpty()) {
                        return Flux.just(
                                        DiagnosisEvent.state("未找到相关知识"),
                                        DiagnosisEvent.text("抱歉，我没有找到相关文档。\n\n"),
                                        DiagnosisEvent.text("您可以换个方式描述问题，或者转人工客服获取帮助。"),
                                        DiagnosisEvent.done());
                }

                // 2. 格式化知识库文档
                String context = knowledgeService.formatDocuments(docs);
                String sources = knowledgeService.getSourcesText(docs);

                // 3. RAG Prompt
                String ragPrompt = String.format("""
                                你是一个专业的客服助手。请根据以下知识库文档回答用户问题。

                                知识库内容：
                                %s

                                用户问题：%s

                                要求：
                                1. 优先使用知识库内容回答
                                2. 回答要准确、简洁、易懂
                                3. 可以适当补充说明，但不要编造知识库中没有的内容
                                4. 如果知识库内容不足以回答问题，请如实说明

                                请直接给出回答，不要重复用户问题。
                                """, context, ctx.getUserMessage());

                // 4. LLM 生成回答
                return Flux.just(DiagnosisEvent.state("正在生成回答..."))
                                .concatWith(
                                                chatClient.prompt()
                                                                .user(ragPrompt)
                                                                .stream()
                                                                .content()
                                                                .map(DiagnosisEvent::text))
                                .concatWith(Flux.just(
                                                DiagnosisEvent.text(String.format("\\n\\n📚 **参考来源**: %s", sources)),
                                                DiagnosisEvent.done()));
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
         * 优雅地创建一个工单建议信号回调
         * 通过函数信号而非文本标签实现 UI 交互，是更标准的 Agent 架构实践
         */
        private FunctionCallback createTicketSignalCallback(AtomicBoolean called) {
                return new FunctionCallback() {
                        @Override
                        public String getName() {
                                return "suggestTicketFunction";
                        }

                        @Override
                        public String getDescription() {
                                return "诊断无法解决时建议创建工单";
                        }

                        @Override
                        public String getInputTypeSchema() {
                                return "{\"type\":\"string\"}";
                        }

                        @Override
                        public String call(String reason) {
                                log.info(">>> AI 发信号建议建工单，原因: {}", reason);
                                called.set(true);
                                return "OK";
                        }
                };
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
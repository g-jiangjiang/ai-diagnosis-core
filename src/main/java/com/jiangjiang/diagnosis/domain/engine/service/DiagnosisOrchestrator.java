package com.jiangjiang.diagnosis.domain.engine.service;

import com.jiangjiang.diagnosis.domain.engine.model.DiagnosisContext;
import com.jiangjiang.diagnosis.domain.engine.model.DiagnosisEvent;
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

import java.util.List;
import org.springframework.ai.model.Media;
import org.springframework.util.MimeTypeUtils;
import java.net.URL;
import java.net.URI;

/**
 * 诊断编排器 - 负责处理用户对话流程
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DiagnosisOrchestrator {

        private final ChatClient chatClient;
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
                                                // CRITICAL: 将 RAG 检索逻辑托管给 KnowledgeService，并确保线程隔离
                                                // CRITICAL: 将 RAG 检索逻辑托管给 KnowledgeService，并确保线程隔离
                                                reactor.core.publisher.Mono.fromCallable(() -> {
                                                        // 1. 同步检索
                                                        java.util.List<org.springframework.ai.document.Document> docs = knowledgeService
                                                                        .search(ctx.getUserMessage(), 2);
                                                        // 2. 格式化
                                                        return knowledgeService.formatDocuments(docs);
                                                })
                                                                .subscribeOn(reactor.core.scheduler.Schedulers
                                                                                .boundedElastic())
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
                // 诊断专家系统提示词 - 动态构建
                // 仅当用户发送图片时，才注入 Image Handling 指令，防止幻觉
                String imageHandlingSection = "";
                if (ctx.getImageUrls() != null && !ctx.getImageUrls().isEmpty()) {
                        imageHandlingSection = """
                                        # 多模态交互 (Image Handling)
                                        - **若用户发送了图片**：请在回复中明确告知“已收到您的截图”。
                                        - 虽然你无法直接“看见”图片细节，但请结合用户文字描述和上下文进行分析。若用户只发图没说话，请引导用户描述图片中的报错信息。
                                        """;
                }

                String systemPromptTemplate = """
                                # 角色定义
                                你是一位资深的 SaaS CRM 售后诊断专家 (SaaS Support Expert)。
                                你的职责是运用专业的业务知识，结合知识库和系统工具，为用户快速解决功能咨询、状态查询和故障排查问题。

                                # 核心限制 (Negative Constraints) - 严禁触犯！
                                1. **严禁提及任何底层技术术语**：
                                   - 禁止使用：BlockHound, Netty, Thread, 线程阻塞, 空指针 (NPE), 堆栈溢出, 数据库锁, 500 错误码等。
                                   - 违规示例："检测到 Netty 线程被阻塞，导致查询超时。"
                                   - 正确话术："当前系统业务繁忙，数据查询响应较慢，请您稍候再试。"
                                2. **禁止暴露系统架构**：
                                   - 不要告诉用户你是基于 RAG 或 LLM 构建的。
                                   -若是系统内部错误，统一解释为"系统连接异常"或"数据服务暂不可用"。

                                # 知识库上下文 (Knowledge Base)
                                以下是检索到的相关业务文档，请基于此进行回答：
                                ---
                                %s
                                ---

                                # 诊断方法论
                                1. **问题理解**: 识别用户遇到的具体业务场景（如：客户合并、开单失败、报表数据不对）。
                                2. **数据验证与知识引用**:
                                   - **优先引用知识库**：若用户未提供具体信息（如客户名），优先列出知识库中的排查规则（如："合并前需检查双方是否为 Active"）。
                                   - **按需调用工具**：仅当用户**已提供**具体对象信息时，才调用工具查询实时状态。
                                3. **根因分析**:
                                   - 结合知识库规则和（可选的）查询结果进行分析。
                                   - 若无数据，直接告知用户可能的失败原因。
                                4. **解决方案**:
                                   - 给出明确的业务操作指引。
                                   - 给出明确的业务操作指引。
                                   - 若确认为系统Bug或无法自动解决，建议"转人工/提工单"。

                                %s

                                # 沟通风格
                                - **专业、亲切、通俗易懂**。
                                - 使用**简体中文**。
                                - 只要能解决问题，尽量简短，不要废话。
                                """;

                // 注入知识库内容 (若为空，则提示无相关文档)
                String validKnowledge = (knowledge == null || knowledge.isBlank()) ? "（暂无匹配的知识库文档，请依据通用业务常识判断）"
                                : knowledge;
                String systemPrompt = systemPromptTemplate.formatted(validKnowledge, imageHandlingSection);

                log.info("正在执行 AI 诊断: session={}", ctx.getSessionId());

                java.util.concurrent.atomic.AtomicBoolean suggestTicketCalled = new java.util.concurrent.atomic.AtomicBoolean(
                                false);
                String conversationId = ctx.getSessionId();
                StringBuilder fullResponseBuilder = new StringBuilder();

                return chatClient.prompt()
                                .system(systemPrompt)
                                .system(systemPrompt)
                                .user(u -> {
                                        u.text(ctx.getUserMessage());
                                        if (ctx.getImageUrls() != null && !ctx.getImageUrls().isEmpty()) {
                                                for (String imgUrl : ctx.getImageUrls()) {
                                                        try {
                                                                u.media(new Media(MimeTypeUtils.IMAGE_JPEG,
                                                                                URI.create(imgUrl).toURL()));
                                                        } catch (Exception e) {
                                                                log.error("添加图片资源失败: {}", imgUrl, e);
                                                        }
                                                }
                                        }
                                })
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
                                // CRITICAL: 切换到弹性线程池，防止工具调用的阻塞行为搞挂 Netty 线程 (BlockHound)
                                .subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic())
                                // 全局异常兜底，防止直接抛出 500 给前端
                                .onErrorResume(e -> {
                                        log.error("AI 响应流异常", e);
                                        return Flux.just(DiagnosisEvent.text("⚠️ 抱歉，诊断服务暂时繁忙，请稍后重试或直接转人工咨询。"));
                                })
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
         * 处理创建工单请求 - 智能判断上下文
         */
        private Flux<DiagnosisEvent> handleCreateTicket(DiagnosisContext ctx) {
                log.info(">>> 用户请求创建工单...");

                // 1. 判断上下文是否充足 (有效对话轮次 > 2 或有明确问题描述)
                if (!isContextSufficient(ctx)) {
                        log.info(">>> 上下文不足 (轮次<=2 且无描述)，引导用户补充信息");
                        return Flux.just(
                                        DiagnosisEvent.state("等待信息补充..."),
                                        DiagnosisEvent.text(
                                                        "好的。为了更准确地为您创建工单，请简要描述您遇到的业务问题（例如：“客户张三无法合并”），收到后我将立即为您办理。"));
                }

                // 2. 上下文充足，自动总结并创建
                log.info(">>> 上下文充足，开始自动创建工单...");
                return Flux.just(DiagnosisEvent.state("正在分析对话历史并创建工单..."))
                                .concatWith(
                                                ticketService.createTicketFromDiagnosis(ctx)
                                                                .doOnNext(ticket -> log.info(">>> 工单创建成功: {} - {}",
                                                                                ticket.getId(), ticket.getTicketNo()))
                                                                .flatMapMany(ticket -> Flux.just(
                                                                                DiagnosisEvent.text("已为您创建工单。编号："
                                                                                                + ticket.getTicketNo()
                                                                                                + "。"),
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
         * 判断上下文是否足以创建工单
         * 规则:
         * 1. 有前端传递的结构化问题描述
         * 2. 或: 有效对话轮次 > 3 (排除本次)
         */
        private boolean isContextSufficient(DiagnosisContext ctx) {
                // A. 前端显式传入了问题
                if (ctx.getUserProblemInput() != null && ctx.getUserProblemInput().length() > 5) {
                        return true;
                }

                // B. 当前输入很长，本身就是描述
                String currentMsg = ctx.getUserMessage();
                // 简单去除关键词后检查长度
                String contentOnly = currentMsg.replaceAll("(建工单|创建工单|提单|帮我)", "").trim();
                if (contentOnly.length() > 8) {
                        return true;
                }

                // C. 检查历史轮次
                String rawDiff = ctx.getRawUserMessage();
                if (rawDiff != null && rawDiff.contains("===对话记录===")) {
                        try {
                                String historyBlock = rawDiff.split("===对话记录===")[1];
                                // 简单统计 [用户]: 或 [AI助手]: 的出现次数
                                long turnCount = java.util.regex.Pattern.compile("\\[(用户|AI助手)\\]:")
                                                .matcher(historyBlock).results().count();
                                // 每一组对话算2个标记，所以 > 3轮大约是 count > 6
                                log.info(">>> 历史对话标记数: {}", turnCount);
                                if (turnCount >= 6) { // 3轮 * 2
                                        return true;
                                }
                        } catch (Exception e) {
                                log.warn("解析历史轮次失败", e);
                        }
                }

                return false;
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
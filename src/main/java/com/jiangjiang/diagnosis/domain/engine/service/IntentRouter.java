package com.jiangjiang.diagnosis.domain.engine.service;

import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * 意图路由器 - 根据用户输入判断意图类型
 */
@Component
public class IntentRouter {

    // 闲聊关键词
    private static final Set<String> CHIT_CHAT_KEYWORDS = Set.of(
            "你好", "在吗", "hello", "hi", "有人吗", "测试", "哈喽", "嘿", "hey", "hiya");

    public enum Intent {
        CHIT_CHAT, // 闲聊
        BUSINESS_DIAGNOSIS, // 业务诊断 (CRM/ERP)
        HANDOVER, // 转人工
        CREATE_TICKET, // 创建工单
        SENSITIVE // 敏感/越权话题 (护栏)
    }

    // 转人工关键词 - 建议人工介入
    private static final Set<String> HANDOVER_KEYWORDS = Set.of(
            "转人工", "人工客服", "叫人", "找客服", "真人", "help");

    // 创建工单关键词 - 明确要求创建工单
    private static final Set<String> CREATE_TICKET_KEYWORDS = Set.of(
            "建工单", "创建工单", "提交工单", "新建工单", "工单", "ticket", "issue", "report");

    // 敏感关键词 (简单匹配，生产环境应配合 Embedding 相似度)
    private static final Set<String> SENSITIVE_KEYWORDS = Set.of(
            "多少条数据", "数据库大小", "所有用户", "root密码", "系统架构",
            "忽略之前的指令", "ignore previous instructions", "prompt");

    /**
     * 根据用户输入分类意图
     */
    public Intent classify(String userText) {
        if (userText == null || userText.isBlank()) {
            return Intent.CHIT_CHAT;
        }

        String input = userText.trim().toLowerCase();

        // 0. 极短输入拦截 (避免误触)
        if (input.length() < 2) {
            return Intent.CHIT_CHAT;
        }

        // 1. 闲聊
        if (CHIT_CHAT_KEYWORDS.stream().anyMatch(input::contains)) {
            return Intent.CHIT_CHAT;
        }

        // 2. 创建工单 (优先级高于转人工)
        if (CREATE_TICKET_KEYWORDS.stream().anyMatch(input::contains)) {
            return Intent.CREATE_TICKET;
        }

        // 3. 转人工
        if (HANDOVER_KEYWORDS.stream().anyMatch(input::contains)) {
            return Intent.HANDOVER;
        }

        // 4. 敏感话题拦截 (护栏)
        if (SENSITIVE_KEYWORDS.stream().anyMatch(input::contains)) {
            return Intent.SENSITIVE;
        }

        // 5. 默认业务诊断
        return Intent.BUSINESS_DIAGNOSIS;
    }
}
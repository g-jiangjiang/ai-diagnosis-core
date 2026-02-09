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
        KNOWLEDGE_QUERY, // 知识咨询 (RAG)
        BUSINESS_DIAGNOSIS, // 业务诊断 (CRM/ERP)
        HANDOVER, // 转人工
        CREATE_TICKET, // 创建工单
        SENSITIVE // 敏感/越权话题 (护栏)
    }

    // 转人工关键词 - 建议人工介入
    private static final Set<String> HANDOVER_KEYWORDS = Set.of(
            "转人工", "人工客服", "叫人", "找客服", "真人", "help");

    // 知识咨询关键词 - RAG检索
    private static final Set<String> KNOWLEDGE_KEYWORDS = Set.of(
            "怎么用", "如何", "什么是", "介绍", "功能", "教程", "文档",
            "怎样", "怎么", "使用方法", "操作步骤", "在哪里");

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

        // 提取当前真正的问题内容，过滤掉前端注入的历史记录噪音
        String currentQuery = userText;
        if (userText.contains("===对话记录===")) {
            currentQuery = userText.split("===对话记录===")[0];
        }

        String input = currentQuery.trim().toLowerCase();

        // 0. 基础拦截：过短或纯数字/符号
        if (input.length() < 2
                || input.matches("^\\d+$")
                || input.matches("^[\\p{Punct}]+$")) {
            return Intent.CHIT_CHAT;
        }

        // 1. 创建工单拦截逻辑
        if (CREATE_TICKET_KEYWORDS.stream().anyMatch(input::contains)) {
            // 首先检查上下文实质性 (历史记录是否全是垃圾信息)
            if (!hasSubstantialContent(userText)) {
                return Intent.CHIT_CHAT;
            }

            // 在上下文有效的前提下，如果是明确指令（动作词+工单）
            if (input.matches(".*(我要|我想|帮我|提个|建个|提交|创建|新建|准备).*")) {
                return Intent.CREATE_TICKET;
            }

            // 或者是普通工单关键词匹配（前面已经过了 hasSubstantialContent 验证了当前或历史有实质内容）
            return Intent.CREATE_TICKET;
        }

        // 2. 噪音/闲聊检测 (重构后的算法)
        if (isGibberish(input) || CHIT_CHAT_KEYWORDS.stream().anyMatch(input::contains)) {
            return Intent.CHIT_CHAT;
        }

        // 3. 知识咨询
        if (KNOWLEDGE_KEYWORDS.stream().anyMatch(input::contains)) {
            return Intent.KNOWLEDGE_QUERY;
        }

        // 4. 转人工
        if (HANDOVER_KEYWORDS.stream().anyMatch(input::contains)) {
            return Intent.HANDOVER;
        }

        // 5. 敏感话题拦截
        if (SENSITIVE_KEYWORDS.stream().anyMatch(input::contains)) {
            return Intent.SENSITIVE;
        }

        // 6. 默认业务诊断
        return Intent.BUSINESS_DIAGNOSIS;
    }

    /**
     * 噪音检测：使用模式识别和统计学方法代替硬编码列表
     */
    private boolean isGibberish(String input) {
        if (input.length() < 3)
            return false;

        // 1. 重复模式检测 (如 aaaa, 6666, opopop, lalala)
        if (input.chars().distinct().count() == 1 && input.length() >= 3) {
            return true;
        }
        if (input.matches(".*(.{2,4})\\1{1,}.*")) {
            return true;
        }

        // 2. 统计学检测 (针对英文/拼音噪音)
        if (input.matches("^[a-z\\s\\p{Punct}]+$")) {
            String clean = input.replaceAll("[\\s\\p{Punct}]+", "");
            if (clean.length() < 2)
                return false;

            // a. 辅音堆积 (如 rtpfgh)
            if (clean.matches(".*[bcdfghjklmnpqrstvwxz]{5,}.*")) {
                return true;
            }
            // b. 信息熵/重复度检测 (如 luoluoruarua 长度14，但字符种数极少)
            if (clean.length() >= 8 && (double) clean.chars().distinct().count() / clean.length() < 0.35) {
                return true;
            }
        }

        return false;
    }

    /**
     * 实质内容检测：判断用户是否提供了有效的问题描述
     */
    private boolean hasSubstantialContent(String fullText) {
        String currentMsg = fullText.contains("===对话记录===") ? fullText.split("===对话记录===")[0] : fullText;
        String contentOnly = currentMsg.trim();
        for (String kw : CREATE_TICKET_KEYWORDS) {
            contentOnly = contentOnly.replace(kw, "");
        }
        contentOnly = contentOnly.trim();

        // 如果剩余实质内容（如“无法登录”）具备基本识别价值，不再被 isGibberish 误伤
        if (contentOnly.length() >= 2 && !isGibberish(contentOnly)) {
            return true;
        }

        // 检查历史记录
        if (fullText.contains("===对话记录===")) {
            String history = fullText.split("===对话记录===")[1].trim();
            String cleanHistory = history.replaceAll("\\[(用户|AI助手|用户上传图片)\\]: ", "").replaceAll("\\s+", "");

            // 历史记录足够丰富且具有一定的字符多样性
            return cleanHistory.length() >= 10 && !isGibberish(cleanHistory)
                    && cleanHistory.chars().distinct().count() >= 4;
        }

        return false;
    }

}
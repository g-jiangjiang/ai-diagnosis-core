package com.jiangjiang.diagnosis.domain.engine.model;

import lombok.Builder;
import lombok.Data;
import java.io.Serializable;
import java.util.Map;

/**
 * 诊断上下文 (非持久化会话对象)
 * 用于在 DiagnosisOrchestrator 中传递，替代原有的 Ticket 实体
 */
@Data
@Builder
public class DiagnosisContext implements Serializable {

    private String sessionId; // 会话ID (前端生成或暂时用 UUID)
    private Long userId; // 提问用户
    private String tenantCode; // 租户标识
    private Boolean isVip; // VIP 用户标识

    // 原始用户输入 (可能包含前端合并的历史记录，用于管理端展示)
    private String rawUserMessage;

    // 处理后的纯净消息 (仅包含当前 turn 的用户提问，用于 AI 逻辑)
    private String userMessage;

    // 意图 (由 Router 填充)
    private String intent;

    // AI 分析缓存
    private String aiAnalysisSummary;
    private String suggestedSolution;
    private Double confidenceScore;

    // 是否需要转人工/工单 (True 表示 AI 投降)
    private boolean upgradeRequired;

    // 扩展字段 (存放比如图片 URL list)
    // 扩展字段 (存放比如图片 URL list)
    private Map<String, Object> metadata;

    // 前端传入的图片 URL 列表
    @Builder.Default
    private java.util.List<String> imageUrls = new java.util.ArrayList<>();

    // 前端直接传入的 AI 分析结果（用于创建工单）
    private String aiAnalysisSummaryInput;
    private String aiAnalysisInput; // 详细分析
    // 前端直接传入的用户问题描述
    private String userProblemInput;
    // 前端传入的建议方案
    private String suggestedSolutionInput;
    // 前端传入的可能根因
    private String possibleRootCauseInput;
    // 前端传入的可信度
    private Double confidenceScoreInput;

    // 执行日志/Trace (用于前端 Debug)
    @Builder.Default
    private java.util.List<String> executionLog = new java.util.ArrayList<>();

    public void addLog(String message) {
        if (executionLog == null) {
            executionLog = new java.util.ArrayList<>();
        }
        executionLog.add(String.format("[%s] %s", java.time.LocalTime.now(), message));
    }
}

package com.jiangjiang.diagnosis.domain.engine.model;

import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DiagnosisEvent {

    public enum Type {
        STATE, // 状态更新 (如: "正在查询", "意图识别")
        TEXT, // 文本流 (AI 回复的 Token)
        TICKET, // 工单事件 (创建了工单)
        ERROR, // 错误信息
        DONE // 结束信号
    }

    private Type type;
    private String content; // 文本内容 或 状态描述
    private Map<String, Object> metadata; // 额外数据 (如 ticketNo, confidence)

    public static DiagnosisEvent state(String status) {
        return DiagnosisEvent.builder().type(Type.STATE).content(status).build();
    }

    public static DiagnosisEvent text(String text) {
        return DiagnosisEvent.builder().type(Type.TEXT).content(text).build();
    }

    public static DiagnosisEvent done() {
        return DiagnosisEvent.builder().type(Type.DONE).build();
    }
}

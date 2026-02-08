package com.jiangjiang.diagnosis.domain.ticket.model;

import com.jiangjiang.diagnosis.domain.ticket.entity.Ticket;
import lombok.Data;
import java.util.List;
import java.util.Collections;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Data
public class TicketVO {
    private Long id;
    private String title;
    private String description;
    private String status;
    private String priority;
    private String module;
    private String category;
    private Long assigneeId;
    private String assigneeName;
    private String source;

    // Return actual object list to frontend, not escaped string
    private List<Attachment> attachments;

    private String aiAnalysisSummary;
    private String possibleRootCause;
    private String suggestedSolution;
    private Double confidenceScore;
    private String createdAt;

    @Data
    public static class Attachment {
        private String type;
        private String url;
        private String name;
    }

    public static TicketVO fromEntity(Ticket entity, ObjectMapper objectMapper) {
        TicketVO vo = new TicketVO();
        vo.setId(entity.getId());
        vo.setTitle(entity.getTitle());
        vo.setDescription(entity.getDescription());
        vo.setStatus(entity.getStatus());
        vo.setPriority(entity.getPriority() != null ? entity.getPriority().name() : null);
        vo.setModule(entity.getModule() != null ? entity.getModule().name() : null);
        vo.setAssigneeId(entity.getAssigneeId());
        vo.setAssigneeName(entity.getAssigneeName());
        vo.setSource(entity.getSource());
        vo.setAiAnalysisSummary(entity.getAiAnalysisSummary());
        vo.setPossibleRootCause(entity.getPossibleRootCause());
        vo.setSuggestedSolution(entity.getSuggestedSolution());
        vo.setConfidenceScore(entity.getConfidenceScore() != null ? entity.getConfidenceScore().doubleValue() : null);
        vo.setCreatedAt(entity.getCreatedAt() != null ? entity.getCreatedAt().toString() : null);

        // Parse attachments
        try {
            String rawJson = entity.getAttachmentsStr();
            if (rawJson != null && !rawJson.isEmpty()) {
                // If rawJson is double-escaped, unescape it first
                if (rawJson.startsWith("\"")) {
                    rawJson = objectMapper.readValue(rawJson, String.class);
                }

                List<Attachment> list = objectMapper.readValue(rawJson, new TypeReference<List<Attachment>>() {
                });
                vo.setAttachments(list);
            }
        } catch (Exception e) {
            log.error("Failed to parse attachments, raw data: {}, error: {}", entity.getAttachmentsStr(),
                    e.getMessage());
            vo.setAttachments(Collections.emptyList());
        }
        return vo;
    }
}
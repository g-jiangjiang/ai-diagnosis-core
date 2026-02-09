package com.jiangjiang.diagnosis.domain.ticket.entity;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import io.r2dbc.postgresql.codec.Json;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("tickets")
public class Ticket {

    @Id
    private Long id;

    @Column("ticket_no")
    private String ticketNo;

    @Column("tenant_code")
    private String tenantCode;

    @Column("tenant_id")
    private Long tenantId;

    @Column("user_id")
    private Long userId;

    private String title;
    private String description;
    private TicketModule module;

    @Builder.Default
    private TicketPriority priority = TicketPriority.MEDIUM;

    @Builder.Default
    private String status = "PENDING";

    @JsonDeserialize(using = R2dbcJsonDeserializer.class)
    @JsonSerialize(using = R2dbcJsonSerializer.class)
    private Json attachments;

    @Column("ai_analysis_summary")
    private String aiAnalysisSummary;

    @Column("ai_analysis")
    private String aiAnalysis;

    @Column("possible_root_cause")
    private String possibleRootCause;

    @Column("suggested_solution")
    private String suggestedSolution;

    @Column("confidence_score")
    private BigDecimal confidenceScore;

    @Column("assignee_id")
    private Long assigneeId;

    @Column("assignee_name")
    private String assigneeName;

    @Column("assigned_agent_id")
    private Long assignedAgentId;

    @Column("human_feedback")
    private String humanFeedback;

    @Column("is_deleted")
    @Builder.Default
    private Boolean isDeleted = false;

    @Column("is_bug")
    @Builder.Default
    private Boolean isBug = false;

    @Builder.Default
    private String source = "WEB";

    @Builder.Default
    private Integer version = 1;

    @Column("sla_due_at")
    private LocalDateTime slaDueAt;

    @Column("created_at")
    private LocalDateTime createdAt;

    @Column("updated_at")
    private LocalDateTime updatedAt;

    @Column("resolved_at")
    private LocalDateTime resolvedAt;

    @Column("conversation_history")
    private String conversationHistory;

    public void setAttachmentsStr(String jsonString) {
        if (jsonString != null && !jsonString.isEmpty()) {
            this.attachments = Json.of(jsonString);
        }
    }

    public String getAttachmentsStr() {
        return attachments != null ? attachments.asString() : null;
    }

    public static class R2dbcJsonDeserializer extends JsonDeserializer<Json> {
        @Override
        public Json deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
            JsonNode node = p.getCodec().readTree(p);
            return Json.of(node.toString());
        }
    }

    public static class R2dbcJsonSerializer extends JsonSerializer<Json> {
        @Override
        public void serialize(Json value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
            if (value != null) {
                gen.writeRawValue(value.asString());
            } else {
                gen.writeNull();
            }
        }
    }
}

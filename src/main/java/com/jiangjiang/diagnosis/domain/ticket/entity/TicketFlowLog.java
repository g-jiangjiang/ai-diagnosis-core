package com.jiangjiang.diagnosis.domain.ticket.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("ticket_flow_logs")
public class TicketFlowLog {
    @Id
    private Long id;
    private Long ticketId;
    private String operator;
    private String action; // e.g., "CREATED", "ASSIGNED", "STATUS_CHANGE"
    private String fromState;
    private String toState;
    private String remarks;
    private LocalDateTime createdAt;
}

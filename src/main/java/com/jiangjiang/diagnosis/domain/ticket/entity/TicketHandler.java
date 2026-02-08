package com.jiangjiang.diagnosis.domain.ticket.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("ticket_handlers")
public class TicketHandler {
    @Id
    private Long id;
    private TicketModule module;
    private Long handlerUserId;
    private String handlerName;
}

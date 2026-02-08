package com.jiangjiang.diagnosis.domain.ticket.repository;

import com.jiangjiang.diagnosis.domain.ticket.entity.TicketFlowLog;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import reactor.core.publisher.Flux;

public interface TicketFlowLogRepository extends R2dbcRepository<TicketFlowLog, Long> {
    Flux<TicketFlowLog> findByTicketIdOrderByCreatedAtDesc(Long ticketId);
}

package com.jiangjiang.diagnosis.domain.ticket.repository;

import com.jiangjiang.diagnosis.domain.ticket.entity.TicketHandler;
import com.jiangjiang.diagnosis.domain.ticket.entity.TicketModule;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import reactor.core.publisher.Mono;

public interface TicketHandlerRepository extends R2dbcRepository<TicketHandler, Long> {
    Mono<TicketHandler> findByModule(TicketModule module);
}

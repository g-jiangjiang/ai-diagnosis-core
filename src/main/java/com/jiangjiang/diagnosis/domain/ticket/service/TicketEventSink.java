package com.jiangjiang.diagnosis.domain.ticket.service;

import com.jiangjiang.diagnosis.domain.ticket.entity.Ticket;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

@Slf4j
@Service
public class TicketEventSink {

    // Sinks.many().multicast() allows broadcasting messages to multiple subscribers
    // onBackpressureBuffer() prevents message loss when frontend can't keep up
    private final Sinks.Many<Ticket> ticketSink = Sinks.many().multicast().onBackpressureBuffer();

    /**
     * Emit event (called when AI diagnosis completes)
     */
    public void tryEmitNext(Ticket ticket) {
        log.debug(">>> [SSE] Emitting event for ticket: {}", ticket.getId());
        ticketSink.tryEmitNext(ticket);
    }

    /**
     * Subscribe to ticket stream (frontend connects to this stream)
     * Filters to only return events for the specified ticketId
     */
    public Flux<Ticket> getTicketStream(Long ticketId) {
        return ticketSink.asFlux()
                .filter(t -> t.getId().equals(ticketId))
                .doOnSubscribe(s -> log.info(">>> [SSE] Client subscribed to ticket: {}", ticketId));
    }
}
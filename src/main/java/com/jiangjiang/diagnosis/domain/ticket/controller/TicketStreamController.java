package com.jiangjiang.diagnosis.domain.ticket.controller;

import com.jiangjiang.diagnosis.domain.ticket.entity.Ticket;
import com.jiangjiang.diagnosis.domain.ticket.service.TicketEventSink;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/api/v1/stream/tickets")
@RequiredArgsConstructor
public class TicketStreamController {

    private final TicketEventSink ticketEventSink;

    /**
     * SSE endpoint for real-time ticket updates
     * Frontend connects via EventSource to: GET /api/v1/stream/tickets/{id}
     * When AI analysis completes, this endpoint pushes data in real-time
     */
    @GetMapping(value = "/{id}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<Ticket>> streamTicketUpdates(@PathVariable Long id) {
        return ticketEventSink.getTicketStream(id)
                .map(ticket -> ServerSentEvent.<Ticket>builder()
                        .event("diagnosis-completed")
                        .id(String.valueOf(ticket.getId()))
                        .data(ticket)
                        .build());
    }
}
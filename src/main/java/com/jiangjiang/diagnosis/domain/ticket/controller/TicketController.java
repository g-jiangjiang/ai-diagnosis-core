package com.jiangjiang.diagnosis.domain.ticket.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jiangjiang.diagnosis.common.model.Result;
import com.jiangjiang.diagnosis.domain.ticket.entity.Ticket;
import com.jiangjiang.diagnosis.domain.ticket.model.TicketVO;
import com.jiangjiang.diagnosis.domain.ticket.service.TicketEventSink;
import com.jiangjiang.diagnosis.domain.ticket.service.TicketService;
import com.jiangjiang.diagnosis.domain.ticket.entity.TicketFlowLog;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/tickets")
@RequiredArgsConstructor
public class TicketController {

    private final TicketService ticketService;
    private final TicketEventSink ticketEventSink;
    private final ObjectMapper objectMapper;

    // POST /api/v1/tickets
    @PostMapping
    public Mono<Result<Ticket>> create(@RequestBody Ticket ticket) {
        return ticketService.createTicket(ticket)
                .map(Result::<Ticket>success);
    }

    // PUT /api/v1/tickets/{id}
    @PutMapping("/{id}")
    public Mono<Result<Ticket>> update(@PathVariable Long id, @RequestBody Ticket ticket) {
        return ticketService.updateTicket(id, ticket)
                .map(Result::<Ticket>success);
    }

    // GET /api/v1/tickets/{id}
    @GetMapping("/{id}")
    public Mono<ResponseEntity<Result<TicketVO>>> getById(@PathVariable Long id) {
        return ticketService.getTicketById(id)
                .map(ticket -> TicketVO.fromEntity(ticket, objectMapper))
                .map(vo -> ResponseEntity.ok(Result.<TicketVO>success(vo)))
                .defaultIfEmpty(ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Result.<TicketVO>error(404, "Ticket not found")));
    }

    // GET /api/v1/tickets?userId=1
    @GetMapping
    public Mono<Result<List<TicketVO>>> getByUserId(@RequestParam Long userId) {
        return ticketService.getUserTickets(userId)
                .map(ticket -> TicketVO.fromEntity(ticket, objectMapper))
                .collectList()
                .map(Result::<List<TicketVO>>success);
    }

    // GET /api/v1/tickets/assigned?assigneeId=1
    @GetMapping("/assigned")
    public Mono<Result<List<TicketVO>>> getByAssigneeId(@RequestParam Long assigneeId) {
        return ticketService.getAssignedTickets(assigneeId)
                .map(ticket -> TicketVO.fromEntity(ticket, objectMapper))
                .collectList()
                .map(Result::<List<TicketVO>>success);
    }

    // GET /api/v1/tickets/all - Admin get all 
    @GetMapping("/all")
    public Mono<Result<List<TicketVO>>> getAllTickets() {
        return ticketService.getAllTickets()
                .map(ticket -> TicketVO.fromEntity(ticket, objectMapper))
                .collectList()
                .map(Result::<List<TicketVO>>success);
    }

    // GET /api/v1/tickets/search?keyword=xxx - Search tickets
    @GetMapping("/search")
    public Mono<Result<List<TicketVO>>> searchTickets(@RequestParam(required = false) String keyword) {
        return ticketService.searchTickets(keyword)
                .map(ticket -> TicketVO.fromEntity(ticket, objectMapper))
                .collectList()
                .map(Result::<List<TicketVO>>success);
    }

    // GET /api/v1/tickets/{id}/flows
    @GetMapping("/{id}/flows")
    public Mono<Result<List<TicketFlowLog>>> getTicketFlows(@PathVariable Long id) {
        return ticketService.getTicketFlows(id)
                .collectList()
                .map(Result::<List<TicketFlowLog>>success);
    }

    // POST /api/v1/tickets/{id}/reply
    @PostMapping("/{id}/reply")
    public Mono<Result<TicketFlowLog>> reply(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String content = body.get("content");
        Long operatorId = 1L;
        if (body.containsKey("operatorId")) {
            operatorId = Long.parseLong(body.get("operatorId"));
        }

        return ticketService.replyTicket(id, content, operatorId)
                .map(Result::<TicketFlowLog>success);
    }
}

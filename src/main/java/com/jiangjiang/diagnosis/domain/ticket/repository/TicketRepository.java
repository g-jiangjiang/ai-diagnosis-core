package com.jiangjiang.diagnosis.domain.ticket.repository;

import com.jiangjiang.diagnosis.domain.ticket.entity.Ticket;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;

@Repository
public interface TicketRepository extends R2dbcRepository<Ticket, Long> {

    /**
     * Find tickets by user ID, ordered by ID descending
     */
    Flux<Ticket> findByUserIdOrderByIdDesc(Long userId);

    Flux<Ticket> findByAssigneeIdOrderByIdDesc(Long assigneeId);

    /**
     * Search tickets by keyword (title or description)
     */
    @Query("SELECT * FROM tickets WHERE (title ILIKE '%' || :keyword || '%' OR description ILIKE '%' || :keyword || '%') AND is_deleted = false ORDER BY id DESC")
    Flux<Ticket> searchByKeyword(String keyword);

    /**
     * Get all tickets (for admin)
     */
    Flux<Ticket> findByIsDeletedFalseOrderByIdDesc();
}
package com.otoviser.backend.support.repository;

import com.otoviser.backend.support.model.SupportStatus;
import com.otoviser.backend.support.model.SupportTicket;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupportTicketRepository extends JpaRepository<SupportTicket, Long> {

    List<SupportTicket> findTop50ByUserIdOrderByCreatedAtDesc(Long userId);

    @EntityGraph(attributePaths = "user")
    List<SupportTicket> findTop200ByStatusOrderByCreatedAtDesc(SupportStatus status);

    @EntityGraph(attributePaths = "user")
    List<SupportTicket> findTop200ByOrderByCreatedAtDesc();

    long countByStatus(SupportStatus status);

    /** Rate limit: tickets a user sent since a moment. */
    long countByUserIdAndCreatedAtAfter(Long userId, java.time.Instant since);
}

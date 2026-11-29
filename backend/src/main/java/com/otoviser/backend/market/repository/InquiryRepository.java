package com.otoviser.backend.market.repository;

import com.otoviser.backend.market.model.Inquiry;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface InquiryRepository extends JpaRepository<Inquiry, Long> {

    Optional<Inquiry> findByCustomerIdAndBusinessId(Long customerId, Long businessId);

    /** Threads with at least one message the user takes part in, as the customer or as the business owner. */
    @EntityGraph(attributePaths = {"customer", "business", "business.owner"})
    @Query("select i from Inquiry i where i.lastMessageAt is not null"
            + " and (i.customer.id = :userId or i.business.owner.id = :userId)")
    List<Inquiry> findActiveForUser(@Param("userId") Long userId);
}

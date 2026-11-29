package com.otoviser.backend.market.repository;

import com.otoviser.backend.market.model.QuoteRequest;
import com.otoviser.backend.market.model.QuoteStatus;
import com.otoviser.backend.market.model.ServiceCategory;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface QuoteRequestRepository extends JpaRepository<QuoteRequest, Long> {

    List<QuoteRequest> findAllByCustomerIdOrderByCreatedAtDesc(Long customerId);

    List<QuoteRequest> findAllByCustomerIdAndStatus(Long customerId, QuoteStatus status);

    @EntityGraph(attributePaths = "customer")
    List<QuoteRequest> findAllByStatusAndCategoryInOrderByCreatedAtDesc(QuoteStatus status, Collection<ServiceCategory> categories);
}

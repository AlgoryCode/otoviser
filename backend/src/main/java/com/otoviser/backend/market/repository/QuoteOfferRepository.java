package com.otoviser.backend.market.repository;

import com.otoviser.backend.market.model.QuoteOffer;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface QuoteOfferRepository extends JpaRepository<QuoteOffer, Long> {

    @EntityGraph(attributePaths = "business")
    List<QuoteOffer> findAllByRequestIdOrderByPriceMinAsc(Long requestId);

    List<QuoteOffer> findAllByRequestIdIn(Collection<Long> requestIds);

    Optional<QuoteOffer> findByRequestIdAndBusinessId(Long requestId, Long businessId);
}

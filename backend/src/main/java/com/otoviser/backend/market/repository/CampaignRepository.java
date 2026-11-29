package com.otoviser.backend.market.repository;

import com.otoviser.backend.market.model.Campaign;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

public interface CampaignRepository extends JpaRepository<Campaign, Long> {

    List<Campaign> findAllByBusinessIdOrderByStartsOnDesc(Long businessId);

    long countByBusinessId(Long businessId);

    /** Running today at active businesses, ending soonest first. */
    @EntityGraph(attributePaths = "business")
    @Query("""
            select c from Campaign c
            where c.startsOn <= :today and c.endsOn >= :today and c.business.active = true
            order by c.endsOn asc
            """)
    List<Campaign> activeOn(LocalDate today);

    /** Running today and not announced yet. */
    @EntityGraph(attributePaths = "business")
    @Query("""
            select c from Campaign c
            where c.startsOn <= :today and c.endsOn >= :today and c.notifiedAt is null and c.business.active = true
            order by c.createdAt asc
            """)
    List<Campaign> dueForNotification(LocalDate today);
}

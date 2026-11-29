package com.otoviser.backend.market.repository;

import com.otoviser.backend.market.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    /** Campaign notifications a customer got since [since]. */
    @Query("""
            select count(n) from Notification n
            where n.userId = :userId and n.type = com.otoviser.backend.market.model.NotificationType.CAMPAIGN
              and n.createdAt > :since
            """)
    long countCampaignsSince(Long userId, java.time.Instant since);

    /** Campaign notifications a customer got from one business since [since]. */
    @Query("""
            select count(n) from Notification n
            where n.userId = :userId and n.type = com.otoviser.backend.market.model.NotificationType.CAMPAIGN
              and n.createdAt > :since
              and n.campaignId in (select c.id from Campaign c where c.business.id = :businessId)
            """)
    long countCampaignsOfBusinessSince(Long userId, Long businessId, java.time.Instant since);

    List<Notification> findTop100ByUserIdOrderByCreatedAtDesc(Long userId);

    long countByUserIdAndReadFalse(Long userId);

    @Modifying
    @Query("update Notification n set n.read = true where n.userId = :userId and n.read = false")
    int markAllRead(Long userId);

    @Modifying
    @Query("delete from Notification n where n.userId = :userId")
    int deleteAllOfUser(Long userId);
}

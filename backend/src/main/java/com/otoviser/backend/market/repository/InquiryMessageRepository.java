package com.otoviser.backend.market.repository;

import com.otoviser.backend.market.model.InquiryMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface InquiryMessageRepository extends JpaRepository<InquiryMessage, Long> {

    List<InquiryMessage> findAllByInquiryIdOrderByCreatedAtAsc(Long inquiryId);

    List<InquiryMessage> findAllByInquiryIdInOrderByCreatedAtDesc(Collection<Long> inquiryIds);

    @Query("select count(m) from InquiryMessage m where m.inquiryId = :inquiryId and m.senderId <> :userId"
            + " and (:readAt is null or m.createdAt > :readAt)")
    long countUnread(@Param("inquiryId") Long inquiryId, @Param("userId") Long userId, @Param("readAt") Instant readAt);
}

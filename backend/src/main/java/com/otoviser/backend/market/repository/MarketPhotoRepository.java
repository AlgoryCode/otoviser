package com.otoviser.backend.market.repository;

import com.otoviser.backend.market.model.MarketPhoto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface MarketPhotoRepository extends JpaRepository<MarketPhoto, Long> {

    List<MarketPhoto> findAllByBookingIdOrderByIdAsc(Long bookingId);

    List<MarketPhoto> findAllByBookingIdIn(Collection<Long> bookingIds);

    List<MarketPhoto> findAllByRequestIdOrderByIdAsc(Long requestId);

    long countByBookingId(Long bookingId);

    long countByRequestId(Long requestId);

    long countByReviewId(Long reviewId);

    List<MarketPhoto> findAllByReviewIdInOrderByIdAsc(Collection<Long> reviewIds);
}

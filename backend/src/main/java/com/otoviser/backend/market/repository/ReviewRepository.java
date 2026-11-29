package com.otoviser.backend.market.repository;

import com.otoviser.backend.market.model.Review;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    boolean existsByBookingId(Long bookingId);

    @EntityGraph(attributePaths = "customer")
    List<Review> findTop50ByBusinessIdAndHiddenFalseOrderByCreatedAtDesc(Long businessId);

    List<Review> findTop50ByBusinessIdAndHiddenFalseOrderByRatingDescCreatedAtDesc(Long businessId);

    List<Review> findTop50ByBusinessIdAndHiddenFalseOrderByRatingAscCreatedAtDesc(Long businessId);

    java.util.Optional<Review> findByBookingId(Long bookingId);

    @EntityGraph(attributePaths = "customer")
    List<Review> findAllByBusinessIdOrderByCreatedAtDesc(Long businessId);

    List<Review> findAllByBusinessIdAndHiddenFalse(Long businessId);

    /** One row per business: [businessId, average, count]. */
    @Query("select r.business.id, avg(r.rating), count(r) from Review r where r.business.id in :ids and r.hidden = false group by r.business.id")
    List<Object[]> summarize(Collection<Long> ids);

    @Query("select r.booking.id, r.rating from Review r where r.booking.id in :bookingIds")
    List<Object[]> ratingsForBookings(Collection<Long> bookingIds);
}

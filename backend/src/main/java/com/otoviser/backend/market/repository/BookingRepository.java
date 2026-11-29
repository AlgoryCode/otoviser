package com.otoviser.backend.market.repository;

import com.otoviser.backend.market.model.Booking;
import com.otoviser.backend.market.model.BookingStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    List<Booking> findAllByBusinessIdAndDateAndStatusIn(Long businessId, LocalDate date, Collection<BookingStatus> statuses);

    /** Active bookings of many businesses over a few days, for the "ilk müsait saat" of a search. */
    List<Booking> findAllByBusinessIdInAndDateBetweenAndStatusIn(Collection<Long> businessIds, LocalDate from, LocalDate to,
                                                                 Collection<BookingStatus> statuses);

    @EntityGraph(attributePaths = {"business", "customer"})
    List<Booking> findAllByCustomerIdOrderByDateDescStartTimeDesc(Long customerId);

    @EntityGraph(attributePaths = "business")
    List<Booking> findAllByCustomerIdAndPlateAndStatusOrderByDateDesc(Long customerId, String plate, BookingStatus status);

    @EntityGraph(attributePaths = {"business", "customer"})
    List<Booking> findAllByDateAndStatusAndReminderSentFalse(LocalDate date, BookingStatus status);

    List<Booking> findAllByDateAndStatusAndSameDayReminderSentFalse(LocalDate date, BookingStatus status);

    @EntityGraph(attributePaths = {"business", "customer"})
    List<Booking> findAllByStatusAndReviewReminderSentFalseAndCompletedAtBefore(BookingStatus status, java.time.Instant before);

    @EntityGraph(attributePaths = {"business", "customer"})
    List<Booking> findAllByCustomerIdAndStatusIn(Long customerId, Collection<BookingStatus> statuses);

    long countByCreatedAtAfter(java.time.Instant after);

    List<Booking> findAllByStaffIdAndStatusIn(Long staffId, Collection<BookingStatus> statuses);

    @EntityGraph(attributePaths = {"business", "customer", "staff"})
    List<Booking> findAllByBusinessIdAndDateAndStatusInOrderByStartTimeAsc(Long businessId, LocalDate date, Collection<BookingStatus> statuses);

    @EntityGraph(attributePaths = "staff")
    List<Booking> findAllByBusinessIdAndDateBetween(Long businessId, LocalDate from, LocalDate to);

    /** Which of [customerIds] already had a (not rejected or cancelled) booking at the business before [date]. */
    @org.springframework.data.jpa.repository.Query("""
            select distinct b.customer.id from Booking b
            where b.business.id = :businessId and b.date < :date and b.customer.id in :customerIds and b.status not in :dropped
            """)
    java.util.Set<Long> customersWithBookingBefore(Long businessId, LocalDate date, Collection<Long> customerIds,
                                                   Collection<BookingStatus> dropped);

    /** Customers who had a job done at the business. */
    @org.springframework.data.jpa.repository.Query("select distinct b.customer.id from Booking b where b.business.id = :businessId and b.status = :status")
    java.util.Set<Long> customerIdsWithStatus(Long businessId, BookingStatus status);

    @EntityGraph(attributePaths = {"business", "customer"})
    List<Booking> findAllByBusinessIdAndStatusInOrderByDateAscStartTimeAsc(Long businessId, Collection<BookingStatus> statuses);
}

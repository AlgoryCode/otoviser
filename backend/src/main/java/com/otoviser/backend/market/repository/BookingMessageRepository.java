package com.otoviser.backend.market.repository;

import com.otoviser.backend.market.model.BookingMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface BookingMessageRepository extends JpaRepository<BookingMessage, Long> {

    List<BookingMessage> findAllByBookingIdOrderByCreatedAtAsc(Long bookingId);

    /** Every message of these bookings, newest first: the conversation search runs over them. */
    List<BookingMessage> findAllByBookingIdInOrderByCreatedAtDesc(Collection<Long> bookingIds);

    /** Bookings the user takes part in, as customer or as the business owner, that have at least one message. */
    @Query("""
            select distinct m.bookingId from BookingMessage m, Booking b
            where b.id = m.bookingId and (b.customer.id = :userId or b.business.owner.id = :userId)
            """)
    List<Long> conversationBookingIds(Long userId);

    /** The newest message of each booking. */
    @Query("""
            select m from BookingMessage m where m.id in
              (select max(m2.id) from BookingMessage m2 where m2.bookingId in :bookingIds group by m2.bookingId)
            """)
    List<BookingMessage> lastMessages(Collection<Long> bookingIds);

    /** Per booking: messages from the other side the user has not read yet, as [bookingId, count]. */
    @Query("""
            select m.bookingId, count(m) from BookingMessage m
            where m.bookingId in :bookingIds and m.senderId <> :userId
              and not exists (select r from ConversationRead r
                              where r.id.bookingId = m.bookingId and r.id.userId = :userId and r.lastReadAt >= m.createdAt)
            group by m.bookingId
            """)
    List<Object[]> unreadCounts(Collection<Long> bookingIds, Long userId);
}

-- Up to when each side of a booking has read its messages; drives the unread counts in the Messages tab.
CREATE TABLE conversation_reads
(
    booking_id   BIGINT                   NOT NULL REFERENCES bookings (id) ON DELETE CASCADE,
    user_id      BIGINT                   NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    last_read_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (booking_id, user_id)
);

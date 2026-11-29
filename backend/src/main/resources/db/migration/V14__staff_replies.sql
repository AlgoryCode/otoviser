-- OtoViser business tools: technicians (ustalar) and their calendar, replies to reviews.

-- A technician of a listed business. With at least one active technician the slot capacity is the number of
-- active technicians, and a booking can be assigned to one of them.
CREATE TABLE business_staff
(
    id          BIGSERIAL PRIMARY KEY,
    business_id BIGINT                   NOT NULL REFERENCES businesses (id) ON DELETE CASCADE,
    name        VARCHAR(80)              NOT NULL,
    title       VARCHAR(60),
    active      BOOLEAN                  NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_business_staff_business ON business_staff (business_id);

ALTER TABLE bookings ADD COLUMN staff_id BIGINT REFERENCES business_staff (id) ON DELETE SET NULL;
CREATE INDEX idx_bookings_staff_date ON bookings (staff_id, booking_date);

-- The business's public answer to a review.
ALTER TABLE reviews ADD COLUMN reply VARCHAR(500);
ALTER TABLE reviews ADD COLUMN replied_at TIMESTAMP WITH TIME ZONE;

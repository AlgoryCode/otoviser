-- Photos on reviews (same table as booking and quote photos) and a reminder on the morning of a booking.
ALTER TABLE market_photos ADD COLUMN review_id BIGINT;
CREATE INDEX idx_market_photos_review ON market_photos (review_id);

ALTER TABLE bookings ADD COLUMN same_day_reminder_sent BOOLEAN NOT NULL DEFAULT FALSE;

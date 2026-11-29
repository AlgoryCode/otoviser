-- OtoViser: the business's map position (set by the owner, used for distance and "yakınımdakiler"), and when a
-- booking was completed, for the "Nasıldı?" review reminder that follows a few hours later.
ALTER TABLE businesses ADD COLUMN latitude DOUBLE PRECISION;
ALTER TABLE businesses ADD COLUMN longitude DOUBLE PRECISION;
ALTER TABLE bookings ADD COLUMN completed_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE bookings ADD COLUMN review_reminder_sent BOOLEAN NOT NULL DEFAULT FALSE;
-- Bookings completed before this change never get the reminder.
UPDATE bookings SET review_reminder_sent = TRUE WHERE status = 'COMPLETED';

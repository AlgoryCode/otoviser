-- OtoViser: the campaign a booking was made with ("Kampanyadan yararlan"). The title and discount are copied so the
-- booking still shows them after the business edits or deletes the campaign.
ALTER TABLE bookings ADD COLUMN campaign_id BIGINT REFERENCES campaigns (id) ON DELETE SET NULL;
ALTER TABLE bookings ADD COLUMN campaign_title VARCHAR(80);
ALTER TABLE bookings ADD COLUMN campaign_discount INTEGER;
CREATE INDEX idx_bookings_campaign ON bookings (campaign_id);

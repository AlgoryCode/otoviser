-- OtoViser: an optional image on a campaign, stored like the business cover photo.
ALTER TABLE campaigns ADD COLUMN photo_key VARCHAR(255);
ALTER TABLE campaigns ADD COLUMN photo_content_type VARCHAR(50);

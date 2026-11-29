-- Cover photo of a listed business, stored in the photo bucket like vehicle mark photos.
ALTER TABLE businesses ADD COLUMN photo_key VARCHAR(200);
ALTER TABLE businesses ADD COLUMN photo_content_type VARCHAR(30);

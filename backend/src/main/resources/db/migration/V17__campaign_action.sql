-- OtoViser: the button a campaign shows, chosen by the business: BOOK ("Randevu al"), CALL ("Hemen ara") or NONE.
ALTER TABLE campaigns ADD COLUMN action VARCHAR(10) NOT NULL DEFAULT 'BOOK';

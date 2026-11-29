-- OtoViser: quote requests and offers, photos on bookings and quotes, service history fields, campaigns.

CREATE TABLE quote_requests
(
    id                BIGSERIAL PRIMARY KEY,
    customer_id       BIGINT                   NOT NULL REFERENCES users (id),
    category          VARCHAR(30)              NOT NULL,
    city              VARCHAR(60)              NOT NULL,
    plate             VARCHAR(16)              NOT NULL,
    vehicle           VARCHAR(100),
    description       VARCHAR(1000)            NOT NULL,
    status            VARCHAR(20)              NOT NULL,
    accepted_offer_id BIGINT,
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_quote_requests_open ON quote_requests (status, category, city);

CREATE TABLE quote_offers
(
    id          BIGSERIAL PRIMARY KEY,
    request_id  BIGINT                   NOT NULL REFERENCES quote_requests (id) ON DELETE CASCADE,
    business_id BIGINT                   NOT NULL REFERENCES businesses (id),
    price_min   INT                      NOT NULL,
    price_max   INT,
    note        VARCHAR(500),
    status      VARCHAR(20)              NOT NULL,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    UNIQUE (request_id, business_id)
);

-- Photos of a booking or of a quote request; exactly one of the two owners is set.
CREATE TABLE market_photos
(
    id           BIGSERIAL PRIMARY KEY,
    booking_id   BIGINT REFERENCES bookings (id) ON DELETE CASCADE,
    request_id   BIGINT REFERENCES quote_requests (id) ON DELETE CASCADE,
    object_key   VARCHAR(200)             NOT NULL,
    content_type VARCHAR(30)              NOT NULL,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_market_photos_booking ON market_photos (booking_id);
CREATE INDEX idx_market_photos_request ON market_photos (request_id);

-- Periodic maintenance: the last one done and how often it is due.
ALTER TABLE customer_vehicles ADD COLUMN last_maintenance_date DATE;
ALTER TABLE customer_vehicles ADD COLUMN last_maintenance_km INT;
ALTER TABLE customer_vehicles ADD COLUMN maintenance_interval_km INT NOT NULL DEFAULT 15000;
ALTER TABLE customer_vehicles ADD COLUMN maintenance_interval_months INT NOT NULL DEFAULT 12;
-- Which due point (e.g. '2027-05-01|45000') the maintenance reminder went out for.
ALTER TABLE customer_vehicles ADD COLUMN maintenance_notified VARCHAR(40);

CREATE TABLE campaigns
(
    id               BIGSERIAL PRIMARY KEY,
    business_id      BIGINT                   NOT NULL REFERENCES businesses (id) ON DELETE CASCADE,
    title            VARCHAR(80)              NOT NULL,
    description      VARCHAR(500),
    category         VARCHAR(30),
    discount_percent INT,
    starts_on        DATE                     NOT NULL,
    ends_on          DATE                     NOT NULL,
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_campaigns_dates ON campaigns (ends_on, starts_on);

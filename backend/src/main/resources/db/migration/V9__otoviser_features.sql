-- OtoViser: business hours and prices, reviews, favourites, customer vehicles, booking messages, notifications.

ALTER TABLE businesses ADD COLUMN opening_time TIME NOT NULL DEFAULT '09:00:00';
ALTER TABLE businesses ADD COLUMN closing_time TIME NOT NULL DEFAULT '18:00:00';
-- Comma-separated java.time.DayOfWeek names, e.g. 'SUNDAY' or 'SATURDAY,SUNDAY'.
ALTER TABLE businesses ADD COLUMN closed_days VARCHAR(80) NOT NULL DEFAULT 'SUNDAY';

CREATE TABLE business_prices
(
    business_id BIGINT      NOT NULL REFERENCES businesses (id) ON DELETE CASCADE,
    category    VARCHAR(30) NOT NULL,
    price_min   INT         NOT NULL,
    price_max   INT,
    PRIMARY KEY (business_id, category)
);

CREATE TABLE reviews
(
    id          BIGSERIAL PRIMARY KEY,
    booking_id  BIGINT                   NOT NULL UNIQUE REFERENCES bookings (id) ON DELETE CASCADE,
    business_id BIGINT                   NOT NULL REFERENCES businesses (id),
    customer_id BIGINT                   NOT NULL REFERENCES users (id),
    rating      INT                      NOT NULL,
    comment     VARCHAR(1000),
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_reviews_business ON reviews (business_id);

CREATE TABLE favorites
(
    customer_id BIGINT                   NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    business_id BIGINT                   NOT NULL REFERENCES businesses (id) ON DELETE CASCADE,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (customer_id, business_id)
);

CREATE TABLE customer_vehicles
(
    id                  BIGSERIAL PRIMARY KEY,
    customer_id         BIGINT                   NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    plate               VARCHAR(16)              NOT NULL,
    description         VARCHAR(100),
    mileage             INT,
    inspection_due      DATE,
    inspection_notified DATE,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    UNIQUE (customer_id, plate)
);

CREATE TABLE booking_messages
(
    id         BIGSERIAL PRIMARY KEY,
    booking_id BIGINT                   NOT NULL REFERENCES bookings (id) ON DELETE CASCADE,
    sender_id  BIGINT                   NOT NULL REFERENCES users (id),
    body       VARCHAR(1000)            NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_booking_messages_booking ON booking_messages (booking_id, created_at);

ALTER TABLE bookings ADD COLUMN reminder_sent BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE notifications
(
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT                   NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type       VARCHAR(30)              NOT NULL,
    title      VARCHAR(120)             NOT NULL,
    body       VARCHAR(300)             NOT NULL,
    booking_id BIGINT REFERENCES bookings (id) ON DELETE SET NULL,
    is_read    BOOLEAN                  NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_notifications_user ON notifications (user_id, created_at);

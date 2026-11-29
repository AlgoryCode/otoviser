-- OtoViser: a business's own customer list ("Müşterilerim"). A record is either saved from a booking (linked to the
-- customer's account) or typed in by the business for a walk-in customer (no account).
CREATE TABLE business_customers
(
    id          BIGSERIAL PRIMARY KEY,
    business_id BIGINT                   NOT NULL REFERENCES businesses (id) ON DELETE CASCADE,
    user_id     BIGINT REFERENCES users (id) ON DELETE SET NULL,
    full_name   VARCHAR(100)             NOT NULL,
    phone       VARCHAR(20),
    -- Normalised plates (no spaces, upper case), comma separated.
    plates      VARCHAR(200),
    vehicle     VARCHAR(100),
    note        VARCHAR(500),
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_business_customers_business ON business_customers (business_id);
CREATE INDEX idx_business_customers_user ON business_customers (business_id, user_id);

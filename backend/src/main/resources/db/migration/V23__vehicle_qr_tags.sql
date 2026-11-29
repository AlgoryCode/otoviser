-- Araç QR'ı: the windshield code that lets anyone reach a car's owner without seeing their number.
-- Filled with a random code the first time the owner opens the car's QR (new cars get one at once), so existing
-- rows need no database-specific UUID function here.
ALTER TABLE customer_vehicles ADD COLUMN qr_token VARCHAR(36);
CREATE UNIQUE INDEX uk_customer_vehicles_qr_token ON customer_vehicles (qr_token);
ALTER TABLE customer_vehicles ADD COLUMN accepts_calls BOOLEAN DEFAULT TRUE NOT NULL;
ALTER TABLE customer_vehicles ADD COLUMN show_plate BOOLEAN DEFAULT TRUE NOT NULL;
ALTER TABLE customer_vehicles ADD COLUMN show_vehicle_info BOOLEAN DEFAULT TRUE NOT NULL;
ALTER TABLE customer_vehicles ADD COLUMN show_owner_phone BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE customer_vehicles ADD COLUMN owner_note VARCHAR(160);
ALTER TABLE customer_vehicles ADD COLUMN scan_count BIGINT DEFAULT 0 NOT NULL;
ALTER TABLE customer_vehicles ADD COLUMN last_scanned_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE customer_vehicles ADD COLUMN paused BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE customer_vehicles ADD COLUMN paused_until TIMESTAMP WITH TIME ZONE;

CREATE TABLE tag_qr_scans
(
    id         BIGSERIAL PRIMARY KEY,
    vehicle_id BIGINT                   NOT NULL REFERENCES customer_vehicles (id) ON DELETE CASCADE,
    scanned_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_tag_qr_scans_vehicle_time ON tag_qr_scans (vehicle_id, scanned_at DESC);

-- What scanners send: a message, a call-me request or a damage report with a photo; the visitor keeps a secret
-- conversation token so both sides can keep chatting.
CREATE TABLE tag_messages
(
    id                    BIGSERIAL PRIMARY KEY,
    vehicle_id            BIGINT                   NOT NULL REFERENCES customer_vehicles (id) ON DELETE CASCADE,
    type                  VARCHAR(20)              NOT NULL,
    sender_name           VARCHAR(60),
    sender_phone          VARCHAR(20),
    content               VARCHAR(500),
    is_read               BOOLEAN                  NOT NULL,
    archived              BOOLEAN DEFAULT FALSE    NOT NULL,
    conversation_token    VARCHAR(36),
    photo_path            VARCHAR(255),
    call_status           VARCHAR(10),
    call_duration_seconds INTEGER,
    visitor_seen_at       TIMESTAMP WITH TIME ZONE,
    last_activity_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at            TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_tag_messages_vehicle_created ON tag_messages (vehicle_id, created_at DESC);
CREATE INDEX idx_tag_messages_last_activity ON tag_messages (last_activity_at);
CREATE UNIQUE INDEX uk_tag_messages_conversation_token ON tag_messages (conversation_token);

CREATE TABLE tag_message_replies
(
    id         BIGSERIAL PRIMARY KEY,
    message_id BIGINT                   NOT NULL REFERENCES tag_messages (id) ON DELETE CASCADE,
    author     VARCHAR(10) DEFAULT 'OWNER' NOT NULL,
    content    VARCHAR(500)             NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_tag_message_replies_message ON tag_message_replies (message_id);

CREATE TABLE tag_blocked_phones
(
    id         BIGSERIAL PRIMARY KEY,
    owner_id   BIGINT                   NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    phone      VARCHAR(20)              NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_tag_blocked_phones_owner_phone UNIQUE (owner_id, phone)
);

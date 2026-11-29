-- Firebase Cloud Messaging tokens of the phones an OtoViser account is signed in on.
CREATE TABLE device_tokens
(
    token      VARCHAR(255) PRIMARY KEY,
    user_id    BIGINT                   NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    platform   VARCHAR(10)              NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_device_tokens_user ON device_tokens (user_id);

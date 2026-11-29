-- OtoViser: "Sorun bildir" — what users send to the OtoViser team from Hesabım, and the team's answer.
CREATE TABLE support_tickets
(
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT REFERENCES users (id) ON DELETE SET NULL,
    topic       VARCHAR(30)              NOT NULL,
    message     VARCHAR(2000)            NOT NULL,
    platform    VARCHAR(20),
    app_version VARCHAR(30),
    status      VARCHAR(20)              NOT NULL,
    admin_note  VARCHAR(1000),
    resolved_at TIMESTAMP WITH TIME ZONE,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_support_tickets_user ON support_tickets (user_id, created_at);
CREATE INDEX idx_support_tickets_status ON support_tickets (status, created_at);

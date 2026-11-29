-- OtoViser: campaign notifications. A customer's consent (NULL = not asked yet), the businesses they muted, and on
-- each campaign when it was announced and to how many people. Notifications can point at a campaign.
ALTER TABLE users ADD COLUMN campaign_consent BOOLEAN;
ALTER TABLE notifications ADD COLUMN campaign_id BIGINT;
ALTER TABLE campaigns ADD COLUMN notified_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE campaigns ADD COLUMN notified_count INTEGER NOT NULL DEFAULT 0;
CREATE TABLE campaign_mutes
(
    customer_id BIGINT                   NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    business_id BIGINT                   NOT NULL REFERENCES businesses (id) ON DELETE CASCADE,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (customer_id, business_id)
);
CREATE INDEX idx_notifications_campaign ON notifications (user_id, type, created_at);

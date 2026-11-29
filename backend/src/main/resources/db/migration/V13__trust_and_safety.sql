-- OtoViser trust and safety: platform admin role, verified business badge, reports, hidden reviews, account deletion.

-- 'PLATFORM_ADMIN' does not fit the old width.
ALTER TABLE users ALTER COLUMN role SET DATA TYPE VARCHAR(20);
-- Set when the owner deleted the account; personal data is cleared at that moment, history stays anonymous.
ALTER TABLE users ADD COLUMN deleted_at TIMESTAMP WITH TIME ZONE;

-- Verification: the owner uploads a tax certificate (vergi levhası), a platform admin approves or rejects it.
ALTER TABLE businesses ADD COLUMN verification_status VARCHAR(20) NOT NULL DEFAULT 'NONE';
ALTER TABLE businesses ADD COLUMN verification_note VARCHAR(300);
ALTER TABLE businesses ADD COLUMN verified_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE businesses ADD COLUMN document_key VARCHAR(200);
ALTER TABLE businesses ADD COLUMN document_content_type VARCHAR(40);
ALTER TABLE businesses ADD COLUMN document_uploaded_at TIMESTAMP WITH TIME ZONE;
-- Why a platform admin took the listing down; null when the business is visible or the owner closed it.
ALTER TABLE businesses ADD COLUMN suspended_reason VARCHAR(300);

-- A review a platform admin removed after a report; it no longer counts or shows.
ALTER TABLE reviews ADD COLUMN hidden BOOLEAN NOT NULL DEFAULT FALSE;

-- A user's complaint about a business or a review; exactly one of the two targets is set.
CREATE TABLE reports
(
    id          BIGSERIAL PRIMARY KEY,
    reporter_id BIGINT                   NOT NULL REFERENCES users (id),
    business_id BIGINT REFERENCES businesses (id) ON DELETE CASCADE,
    review_id   BIGINT REFERENCES reviews (id) ON DELETE CASCADE,
    reason      VARCHAR(30)              NOT NULL,
    description VARCHAR(500),
    status      VARCHAR(20)              NOT NULL,
    admin_note  VARCHAR(300),
    resolved_at TIMESTAMP WITH TIME ZONE,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_reports_status ON reports (status, created_at);
CREATE INDEX idx_reports_business ON reports (business_id);
CREATE INDEX idx_reports_review ON reports (review_id);

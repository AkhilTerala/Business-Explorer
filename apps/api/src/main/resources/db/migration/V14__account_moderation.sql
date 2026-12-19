ALTER TABLE account ADD COLUMN access_changed_at timestamptz;
ALTER TABLE audit_event ADD COLUMN reason_code text
    CHECK (reason_code IN ('FRAUD','HARASSMENT','SPAM','REVIEW_CLEARED'));
CREATE INDEX account_directory ON account(status,created_at DESC,id DESC);
CREATE INDEX moderation_timeline ON audit_event(occurred_at DESC,id DESC)
    WHERE action IN ('REQUEST_DECIDED','LISTING_REVIEWED','MODERATOR_CLOSED','BUSINESS_SUSPENDED',
        'REPORT_DISMISSED','REPORT_SUBSTANTIATED','ACCOUNT_SUSPENDED','ACCOUNT_RESTORED');
CREATE INDEX audit_by_request ON audit_event(request_id);

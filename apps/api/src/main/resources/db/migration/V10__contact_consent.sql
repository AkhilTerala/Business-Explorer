CREATE TABLE contact_consent_event (
    application_id uuid NOT NULL,
    seeker_id uuid NOT NULL,
    sequence bigint NOT NULL CHECK (sequence>0),
    action text NOT NULL CHECK (action IN ('GRANTED','REVOKED')),
    notice_version text NOT NULL,
    recorded_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (application_id,sequence),
    FOREIGN KEY (application_id,seeker_id) REFERENCES application(id,seeker_id)
);
CREATE TRIGGER immutable_consent BEFORE UPDATE OR DELETE OR TRUNCATE ON contact_consent_event
    FOR EACH STATEMENT EXECUTE FUNCTION protect_audit_history();

CREATE TABLE outcome_attestation (
    application_id uuid NOT NULL REFERENCES application,
    party text NOT NULL CHECK (party IN ('SEEKER','OWNER')),
    actor_id uuid NOT NULL REFERENCES account,
    recorded_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (application_id,party),
    UNIQUE (application_id,actor_id)
);
CREATE TRIGGER immutable_attestation BEFORE UPDATE OR DELETE OR TRUNCATE ON outcome_attestation
    FOR EACH STATEMENT EXECUTE FUNCTION protect_audit_history();

-- Each fully confirmed introduction contributes exactly one row, dated to the later affirmation.
CREATE VIEW confirmed_outcome AS
    SELECT application_id,max(recorded_at) AS confirmed_at
    FROM outcome_attestation GROUP BY application_id HAVING count(*)=2;

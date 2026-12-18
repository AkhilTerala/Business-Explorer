CREATE TABLE business_owner (
    business_id uuid REFERENCES business,
    account_id uuid REFERENCES account,
    granted_at timestamptz NOT NULL DEFAULT now(),
    ended_at timestamptz,
    PRIMARY KEY (business_id, account_id),
    CHECK (ended_at IS NULL OR ended_at >= granted_at)
);
CREATE INDEX active_businesses_by_owner ON business_owner (account_id, business_id) WHERE ended_at IS NULL;

CREATE TABLE private_file (
    id uuid PRIMARY KEY,
    business_id uuid NOT NULL REFERENCES business,
    business_version bigint NOT NULL,
    uploaded_by uuid NOT NULL REFERENCES account,
    object_key uuid NOT NULL UNIQUE,
    kind text NOT NULL CHECK (kind = 'SAMPLE_REGISTRATION'),
    declared_type text NOT NULL,
    detected_type text NOT NULL,
    size_bytes integer NOT NULL CHECK (size_bytes BETWEEN 1 AND 512),
    sha256 bytea NOT NULL CHECK (octet_length(sha256) = 32),
    status text NOT NULL CHECK (status IN ('CLEARED', 'PURGED')),
    created_at timestamptz NOT NULL DEFAULT now(),
    purged_at timestamptz,
    UNIQUE (business_id, id),
    CHECK ((status = 'PURGED') = (purged_at IS NOT NULL))
);

-- Preserve exactly what the owner submitted, even after a subsequent correction.
CREATE TABLE verification_case (
    id uuid PRIMARY KEY,
    business_id uuid NOT NULL REFERENCES business,
    submitted_by uuid NOT NULL REFERENCES account,
    submitted_at timestamptz NOT NULL DEFAULT now(),
    name text NOT NULL,
    sector text NOT NULL,
    locality_id uuid NOT NULL REFERENCES locality,
    description text NOT NULL,
    status text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','APPROVED','REJECTED')),
    decided_by uuid REFERENCES account,
    decided_at timestamptz,
    decision_reason text CHECK (length(btrim(decision_reason)) BETWEEN 1 AND 500),
    version bigint NOT NULL DEFAULT 0,
    UNIQUE (business_id, id),
    CHECK (submitted_by <> decided_by),
    CHECK ((status = 'PENDING' AND decided_by IS NULL AND decided_at IS NULL AND decision_reason IS NULL)
        OR (status <> 'PENDING' AND decided_by IS NOT NULL AND decided_at IS NOT NULL AND decision_reason IS NOT NULL))
);
CREATE UNIQUE INDEX one_pending_verification ON verification_case (business_id) WHERE status = 'PENDING';
CREATE INDEX verification_history ON verification_case (business_id, submitted_at DESC, id DESC);
CREATE INDEX verification_queue ON verification_case (status, submitted_at DESC, id DESC);

CREATE TABLE case_evidence (
    business_id uuid NOT NULL,
    case_id uuid NOT NULL,
    file_id uuid NOT NULL UNIQUE,
    PRIMARY KEY (case_id, file_id),
    FOREIGN KEY (business_id, case_id) REFERENCES verification_case (business_id, id),
    FOREIGN KEY (business_id, file_id) REFERENCES private_file (business_id, id)
);

CREATE TABLE audit_event (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_id uuid REFERENCES account,
    action text NOT NULL,
    subject_type text NOT NULL,
    subject_id uuid NOT NULL,
    from_status text,
    to_status text,
    request_id uuid NOT NULL DEFAULT gen_random_uuid(),
    occurred_at timestamptz NOT NULL DEFAULT clock_timestamp()
);
CREATE INDEX audit_subject ON audit_event(subject_type, subject_id, occurred_at);
CREATE FUNCTION protect_audit_history() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Audit events are append-only';
END $$;
CREATE TRIGGER immutable_audit BEFORE UPDATE OR DELETE OR TRUNCATE ON audit_event
    FOR EACH STATEMENT EXECUTE FUNCTION protect_audit_history();

-- A review can move from pending to a decision only once. Applications can
-- reference the PUBLISH decision for their specific listing only.
ALTER TABLE listing_review ADD CONSTRAINT reviewed_decision UNIQUE (opportunity_id,id,decision);
CREATE UNIQUE INDEX one_published_review ON listing_review(opportunity_id) WHERE decision='PUBLISH';
CREATE FUNCTION freeze_decided_review() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Decided review is immutable' USING ERRCODE='23514';
END $$;
CREATE TRIGGER immutable_decision BEFORE UPDATE OR DELETE ON listing_review
    FOR EACH ROW WHEN (OLD.decision IS NOT NULL) EXECUTE FUNCTION freeze_decided_review();

CREATE TABLE application (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    opportunity_id uuid NOT NULL REFERENCES opportunity,
    seeker_id uuid NOT NULL REFERENCES account,
    approved_review_id uuid NOT NULL,
    approval text NOT NULL DEFAULT 'PUBLISH' CHECK (approval='PUBLISH'),
    FOREIGN KEY (opportunity_id,approved_review_id,approval)
        REFERENCES listing_review(opportunity_id,id,decision),
    UNIQUE (opportunity_id,seeker_id),
    UNIQUE (id,seeker_id),
    display_name text,
    skills text[] NOT NULL,
    status text NOT NULL DEFAULT 'SUBMITTED'
        CHECK (status IN ('SUBMITTED','SHORTLISTED','ACCEPTED','REJECTED','WITHDRAWN')),
    submitted_at timestamptz NOT NULL DEFAULT statement_timestamp(),
    first_owner_response_at timestamptz,
    version bigint NOT NULL DEFAULT 0
);
CREATE INDEX seeker_tracking ON application(seeker_id,submitted_at DESC,id DESC);
CREATE INDEX applicant_queue ON application(opportunity_id,submitted_at DESC,id DESC);
CREATE INDEX applicant_status ON application(opportunity_id,status,submitted_at DESC,id DESC);

CREATE TABLE application_status_event (
    application_id uuid REFERENCES application,
    sequence bigint NOT NULL,
    old_status text,
    new_status text NOT NULL,
    actor_id uuid NOT NULL REFERENCES account,
    recorded_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (application_id,sequence),
    CHECK (CASE WHEN old_status IS NULL THEN sequence=0 AND new_status='SUBMITTED'
                WHEN old_status='SUBMITTED' THEN new_status IN ('SHORTLISTED','REJECTED','WITHDRAWN')
                WHEN old_status='SHORTLISTED' THEN new_status IN ('ACCEPTED','REJECTED','WITHDRAWN')
                ELSE false END)
);
CREATE TRIGGER immutable_application_events BEFORE UPDATE OR DELETE OR TRUNCATE ON application_status_event
    FOR EACH STATEMENT EXECUTE FUNCTION protect_audit_history();

-- In-app only. The event itself supplies the message, never a copied profile or phone.
CREATE TABLE notification (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    recipient_id uuid NOT NULL REFERENCES account,
    application_id uuid NOT NULL,
    sequence bigint NOT NULL,
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    read_at timestamptz,
    UNIQUE (recipient_id,application_id,sequence),
    FOREIGN KEY (application_id,sequence) REFERENCES application_status_event
);
CREATE INDEX notification_feed ON notification(recipient_id,created_at DESC,id DESC);

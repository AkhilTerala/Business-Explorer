ALTER TABLE business ADD COLUMN suspension_reason text
    CHECK (suspension_reason IS NULL OR (status='SUSPENDED' AND length(btrim(suspension_reason)) BETWEEN 1 AND 500));

CREATE TABLE report (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    reporter_id uuid NOT NULL REFERENCES account,
    business_id uuid REFERENCES business,
    opportunity_id uuid REFERENCES opportunity,
    CHECK (num_nonnulls(business_id,opportunity_id)=1),
    target_name text NOT NULL,
    category text NOT NULL CHECK (category IN ('DEPOSIT','MISLEADING','ABUSE','OTHER')),
    private_description text NOT NULL CHECK (length(private_description)<=1000),
    created_at timestamptz NOT NULL DEFAULT statement_timestamp(),
    status text NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN','RESOLVED')),
    version bigint NOT NULL DEFAULT 0,
    disposition text CHECK (disposition IN ('SUBSTANTIATED','DISMISSED')),
    resolution text CHECK (length(btrim(resolution)) BETWEEN 1 AND 500),
    action text CHECK (action IN ('NONE','CLOSE_LISTING','SUSPEND_BUSINESS')),
    decided_by uuid REFERENCES account CHECK (decided_by<>reporter_id),
    resolved_at timestamptz,
    request_id uuid UNIQUE,
    CHECK ((status='OPEN' AND version=0 AND num_nonnulls(disposition,resolution,action,decided_by,resolved_at,request_id)=0)
        OR (status='RESOLVED' AND version=1 AND num_nulls(disposition,resolution,action,decided_by,resolved_at,request_id)=0)),
    CHECK (action='NONE' OR (disposition='SUBSTANTIATED' AND (action<>'CLOSE_LISTING' OR opportunity_id IS NOT NULL)))
);
CREATE UNIQUE INDEX open_report ON report(reporter_id,coalesce(business_id,opportunity_id),(business_id IS NULL))
    WHERE status='OPEN';
CREATE INDEX personal_reports ON report(reporter_id,created_at DESC,id DESC);
CREATE INDEX report_queue ON report(status,created_at DESC,id DESC);
CREATE INDEX report_target ON report(coalesce(opportunity_id,business_id),created_at DESC);
CREATE TRIGGER final_report BEFORE UPDATE OR DELETE ON report FOR EACH ROW
    WHEN (OLD.status='RESOLVED') EXECUTE FUNCTION freeze_decided_review();

CREATE INDEX opportunity_due ON opportunity(expires_at,id) WHERE status='PUBLISHED';
ALTER TABLE opportunity ADD CONSTRAINT closure_receipt CHECK (
    status <> 'CLOSED' OR created_by IS NULL OR
    (closed_at IS NOT NULL AND closure_reason IS NOT NULL AND length(btrim(closure_reason)) BETWEEN 1 AND 500)
);

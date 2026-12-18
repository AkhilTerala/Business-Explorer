-- New franchise authorizations are private, business-scoped samples. The original
-- public fixtures have synthetic references only and no account author.
ALTER TABLE private_file DROP CONSTRAINT private_file_kind_check;
ALTER TABLE private_file ADD CONSTRAINT private_file_kind_check CHECK (kind IN ('SAMPLE_REGISTRATION','SAMPLE_FRANCHISE'));
ALTER TABLE opportunity ADD CONSTRAINT listing_business UNIQUE (business_id,id);
ALTER TABLE franchise_detail ADD COLUMN business_id uuid;
ALTER TABLE franchise_detail ADD FOREIGN KEY (business_id,opportunity_id) REFERENCES opportunity(business_id,id);
ALTER TABLE franchise_detail ADD FOREIGN KEY (business_id,authorization_file_id) REFERENCES private_file(business_id,id);
CREATE FUNCTION bind_franchise_business() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    SELECT business_id INTO NEW.business_id FROM opportunity WHERE id=NEW.opportunity_id AND created_by IS NOT NULL;
    RETURN NEW;
END $$;
CREATE TRIGGER franchise_business BEFORE INSERT OR UPDATE ON franchise_detail
    FOR EACH ROW EXECUTE FUNCTION bind_franchise_business();

CREATE TABLE listing_review (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id uuid NOT NULL,
    opportunity_id uuid NOT NULL,
    submitted_by uuid NOT NULL REFERENCES account,
    submitted_version bigint NOT NULL,
    submitted_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    authorization_file_id uuid UNIQUE,
    reviewer_id uuid REFERENCES account,
    decision text CHECK (decision IN ('PUBLISH','RETURN')),
    reason text CHECK (length(btrim(reason)) BETWEEN 1 AND 500),
    decided_at timestamptz,
    public_terms jsonb,
    UNIQUE (opportunity_id,submitted_version),
    UNIQUE (opportunity_id,id),
    FOREIGN KEY (business_id,opportunity_id) REFERENCES opportunity(business_id,id),
    FOREIGN KEY (business_id,authorization_file_id) REFERENCES private_file(business_id,id),
    CHECK (submitted_by <> reviewer_id),
    CHECK ((decision IS NULL AND reviewer_id IS NULL AND decided_at IS NULL AND reason IS NULL)
        OR (decision IS NOT NULL AND reviewer_id IS NOT NULL AND decided_at IS NOT NULL AND reason IS NOT NULL)),
    CHECK ((decision IS NOT DISTINCT FROM 'PUBLISH') = (public_terms IS NOT NULL))
);
CREATE UNIQUE INDEX listing_open_review ON listing_review(opportunity_id) WHERE decision IS NULL;
CREATE INDEX listing_review_queue ON listing_review(submitted_at DESC,opportunity_id DESC) WHERE decision IS NULL;

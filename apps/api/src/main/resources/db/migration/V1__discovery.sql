CREATE TABLE locality (
  id uuid PRIMARY KEY,
  city text NOT NULL,
  code text NOT NULL,
  name_en text NOT NULL,
  name_te text NOT NULL,
  enabled boolean NOT NULL DEFAULT true,
  UNIQUE (city, code)
);

CREATE TABLE business (
  id uuid PRIMARY KEY,
  name text NOT NULL CHECK (btrim(name) <> ''),
  sector text NOT NULL,
  locality_id uuid NOT NULL REFERENCES locality,
  description text NOT NULL,
  status text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','VERIFIED','REJECTED','SUSPENDED')),
  sample boolean NOT NULL DEFAULT false,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  version bigint NOT NULL DEFAULT 0
);

CREATE TABLE opportunity (
  id uuid PRIMARY KEY,
  business_id uuid NOT NULL REFERENCES business,
  type text NOT NULL CHECK (type IN ('JOB','PARTNERSHIP','FRANCHISE')),
  content_language text NOT NULL CHECK (content_language IN ('en','te')),
  title text NOT NULL CHECK (btrim(title) <> ''),
  description text NOT NULL CHECK (btrim(description) <> ''),
  locality_id uuid NOT NULL REFERENCES locality,
  status text NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT','PENDING','PUBLISHED','CLOSED','EXPIRED')),
  expires_at timestamptz NOT NULL,
  published_at timestamptz,
  closed_at timestamptz,
  closure_reason text,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  version bigint NOT NULL DEFAULT 0,
  search_document tsvector GENERATED ALWAYS AS
    (to_tsvector('simple', title || ' ' || description)) STORED,
  UNIQUE (id, type),
  CHECK (status <> 'PUBLISHED' OR (published_at IS NOT NULL AND expires_at > published_at))
);
CREATE INDEX opportunity_feed ON opportunity (published_at DESC, id DESC) WHERE status = 'PUBLISHED';
CREATE INDEX opportunity_local ON opportunity (locality_id, type, published_at DESC, id DESC) WHERE status = 'PUBLISHED';
CREATE INDEX opportunity_business ON opportunity (business_id);
CREATE INDEX opportunity_search ON opportunity USING gin (search_document) WHERE status = 'PUBLISHED';

-- The upper limit keeps public paise amounts lossless in JavaScript.
CREATE TABLE job_detail (
  opportunity_id uuid PRIMARY KEY,
  type text NOT NULL DEFAULT 'JOB' CHECK (type = 'JOB'),
  FOREIGN KEY (opportunity_id, type) REFERENCES opportunity (id, type),
  employment_kind text CHECK (employment_kind IN ('FULL_TIME','PART_TIME','DAILY_WAGE')),
  pay_min_paise bigint CHECK (pay_min_paise > 0),
  pay_max_paise bigint CHECK (pay_max_paise BETWEEN pay_min_paise AND 9007199254740991),
  pay_period text CHECK (pay_period IN ('HOUR','DAY','WEEK','MONTH')),
  work_hours text,
  skills text[]
);
CREATE TABLE partnership_detail (
  opportunity_id uuid PRIMARY KEY,
  type text NOT NULL DEFAULT 'PARTNERSHIP' CHECK (type = 'PARTNERSHIP'),
  FOREIGN KEY (opportunity_id, type) REFERENCES opportunity (id, type),
  role text,
  capital_min_paise bigint CHECK (capital_min_paise >= 0),
  capital_max_paise bigint CHECK (capital_max_paise BETWEEN capital_min_paise AND 9007199254740991),
  ownership_terms text,
  profit_terms text
);
CREATE TABLE franchise_detail (
  opportunity_id uuid PRIMARY KEY,
  type text NOT NULL DEFAULT 'FRANCHISE' CHECK (type = 'FRANCHISE'),
  FOREIGN KEY (opportunity_id, type) REFERENCES opportunity (id, type),
  investment_min_paise bigint CHECK (investment_min_paise >= 0),
  investment_max_paise bigint CHECK (investment_max_paise BETWEEN investment_min_paise AND 9007199254740991),
  authorization_summary text,
  authorization_file_id uuid
);

-- The composite keys enforce type and uniqueness. Check presence after both inserts.
CREATE FUNCTION require_detail() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
  listing_id uuid;
BEGIN
  IF TG_TABLE_NAME = 'opportunity' THEN
    listing_id := NEW.id;
  ELSE
    listing_id := OLD.opportunity_id;
  END IF;
  IF EXISTS (
    SELECT 1 FROM opportunity o
    LEFT JOIN job_detail j ON j.opportunity_id = o.id
    LEFT JOIN partnership_detail p ON p.opportunity_id = o.id
    LEFT JOIN franchise_detail f ON f.opportunity_id = o.id
    WHERE o.id = listing_id AND (
      coalesce(j.opportunity_id, p.opportunity_id, f.opportunity_id) IS NULL
      OR (o.status IN ('PENDING','PUBLISHED') AND NOT (
        CASE o.type
          WHEN 'JOB' THEN num_nulls(j.employment_kind,j.pay_min_paise,j.pay_max_paise,j.pay_period,
            nullif(btrim(j.work_hours),''),j.skills) = 0 AND cardinality(j.skills) > 0
          WHEN 'PARTNERSHIP' THEN num_nulls(nullif(btrim(p.role),''),p.capital_min_paise,p.capital_max_paise,
            nullif(btrim(p.ownership_terms),''),nullif(btrim(p.profit_terms),'')) = 0
          WHEN 'FRANCHISE' THEN num_nulls(f.investment_min_paise,f.investment_max_paise,
            nullif(btrim(f.authorization_summary),''),f.authorization_file_id) = 0
          ELSE false END
      ))
    )
  ) THEN
    RAISE EXCEPTION 'Missing or incomplete opportunity detail' USING ERRCODE = '23514';
  END IF;
  RETURN NULL;
END $$;
CREATE CONSTRAINT TRIGGER opportunity_terms AFTER INSERT OR UPDATE ON opportunity
  DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION require_detail();
CREATE CONSTRAINT TRIGGER job_terms AFTER UPDATE OR DELETE ON job_detail
  DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION require_detail();
CREATE CONSTRAINT TRIGGER partner_terms AFTER UPDATE OR DELETE ON partnership_detail
  DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION require_detail();
CREATE CONSTRAINT TRIGGER franchise_terms AFTER UPDATE OR DELETE ON franchise_detail
  DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION require_detail();

CREATE VIEW public_listing AS
SELECT o.id, o.business_id, b.name AS business_name, b.sector, b.sample,
       o.type, o.title, o.description, o.content_language, o.locality_id, l.name_en, l.name_te,
       o.published_at, o.expires_at, o.search_document,
       j.employment_kind, j.pay_period, j.work_hours, j.skills,
       p.role, p.ownership_terms, p.profit_terms, f.authorization_summary,
       coalesce(j.pay_min_paise,p.capital_min_paise,f.investment_min_paise) AS min_paise,
       coalesce(j.pay_max_paise,p.capital_max_paise,f.investment_max_paise) AS max_paise
FROM opportunity o
JOIN business b ON b.id = o.business_id
JOIN locality l ON l.id = o.locality_id
LEFT JOIN job_detail j ON j.opportunity_id = o.id
LEFT JOIN partnership_detail p ON p.opportunity_id = o.id
LEFT JOIN franchise_detail f ON f.opportunity_id = o.id
WHERE b.status = 'VERIFIED' AND o.status = 'PUBLISHED'
  AND o.published_at <= statement_timestamp() AND o.expires_at > statement_timestamp();

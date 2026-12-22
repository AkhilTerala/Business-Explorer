-- Run only in the throwaway database created by benchmark.sh, after local startup.
BEGIN;
DO $$
BEGIN
    IF current_database() <> 'eb_benchmark' OR (SELECT count(*) FROM business) <> 8
        OR (SELECT count(*) FROM opportunity) <> 12 OR (SELECT count(*) FROM account) <> 2 THEN
        RAISE EXCEPTION 'Expected a fresh EB benchmark database';
    END IF;
END $$;

-- Alongside two local accounts and the twenty clients created via the demo sign-in flow.
INSERT INTO account(id, display_name)
SELECT ('81000000-0000-4000-8000-' || lpad(i::text,12,'0'))::uuid, 'Sample seeker ' || i
FROM generate_series(1,1978) i;
INSERT INTO account_role SELECT id,'SEEKER' FROM account WHERE display_name LIKE 'Sample seeker %';
INSERT INTO seeker_profile(account_id, skills)
SELECT id, ARRAY['Customer service'] FROM account WHERE display_name LIKE 'Sample seeker %';

-- Reuse all twelve typed examples, with new businesses and listing IDs.
INSERT INTO business(id, name, sector, locality_id, description, status, sample)
SELECT ('82000000-0000-4000-8000-' || lpad(i::text,12,'0'))::uuid,
       b.name || ' · Sample ' || i, b.sector, b.locality_id, b.description, 'VERIFIED', true
FROM generate_series(1,192) i JOIN business b
    ON b.id=('20000000-0000-4000-8000-' || lpad(((i-1)%8+1)::text,12,'0'))::uuid;

CREATE TEMP TABLE copies ON COMMIT DROP AS
SELECT ('83000000-0000-4000-8000-' || lpad(i::text,12,'0'))::uuid id,
       ('30000000-0000-4000-8000-' || lpad(((i-1)%12+1)::text,12,'0'))::uuid source_id,
       ('82000000-0000-4000-8000-' || lpad(((i-1)%192+1)::text,12,'0'))::uuid business_id, i
FROM generate_series(1,1188) i;
INSERT INTO opportunity(id,business_id,type,content_language,title,description,locality_id,status,
                        published_at,expires_at,created_at)
SELECT c.id,b.id,o.type,o.content_language,o.title,o.description,b.locality_id,
       CASE WHEN i <= 288 THEN 'PUBLISHED' ELSE 'EXPIRED' END,
       now() - i * interval '10 minutes',
       CASE WHEN i <= 288 THEN now() + interval '7 days' ELSE now() - i * interval '5 minutes' END,
       now() - interval '14 days'
FROM copies c JOIN opportunity o ON o.id=c.source_id JOIN business b ON b.id=c.business_id;
INSERT INTO job_detail(opportunity_id,employment_kind,pay_min_paise,pay_max_paise,pay_period,work_hours,skills)
SELECT c.id,j.employment_kind,j.pay_min_paise,j.pay_max_paise,j.pay_period,j.work_hours,j.skills
FROM copies c JOIN job_detail j ON j.opportunity_id=c.source_id;
INSERT INTO partnership_detail(opportunity_id,role,capital_min_paise,capital_max_paise,ownership_terms,profit_terms)
SELECT c.id,p.role,p.capital_min_paise,p.capital_max_paise,p.ownership_terms,p.profit_terms
FROM copies c JOIN partnership_detail p ON p.opportunity_id=c.source_id;
INSERT INTO franchise_detail(opportunity_id,investment_min_paise,investment_max_paise,authorization_summary,authorization_file_id)
SELECT c.id,f.investment_min_paise,f.investment_max_paise,f.authorization_summary,gen_random_uuid()
FROM copies c JOIN franchise_detail f ON f.opportunity_id=c.source_id;
COMMIT;
ANALYZE;

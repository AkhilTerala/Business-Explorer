-- Synthetic development data only. Stable UUIDs support shareable links and browser tests.
CREATE FUNCTION pg_temp.sample_id(group_id integer, n integer) RETURNS uuid
LANGUAGE sql IMMUTABLE AS $$
  SELECT (group_id::text || '0000000-0000-4000-8000-' || lpad(n::text,12,'0'))::uuid
$$;

INSERT INTO locality (id, city, code, name_en, name_te) VALUES
 (pg_temp.sample_id(1,1),'Hyderabad','KPHB','KPHB','కేపీహెచ్‌బీ'),
 (pg_temp.sample_id(1,2),'Hyderabad','KUK','Kukatpally','కూకట్‌పల్లి'),
 (pg_temp.sample_id(1,3),'Hyderabad','MIY','Miyapur','మియాపూర్')
ON CONFLICT (id) DO NOTHING;

INSERT INTO business (id, name, sector, locality_id, description, status, sample)
SELECT pg_temp.sample_id(2,n), name, sector, pg_temp.sample_id(1,area), about, 'VERIFIED', true
FROM (VALUES
 (1,'Copper Cup Café','Café',1,'A neighbourhood coffee shop serving single-origin coffee and fresh bakes near the metro.'),
 (2,'Bloom & Root','Florist',2,'A flower studio supplying local events, homes and independent stores.'),
 (3,'Crust & Co.','Bakery',3,'A small bakery network specialising in sourdough, tea cakes and takeaway snacks.'),
 (4,'Spark Auto Works','Workshop',2,'An independent two-wheeler service and repair workshop.'),
 (5,'Fold Laundry','Laundry',1,'A neighbourhood laundry with doorstep collection and garment care.'),
 (6,'Greenbasket','Retail',3,'A fresh produce market sourcing vegetables directly from growers.'),
 (7,'Indigo Stitches','Tailoring',1,'A custom tailoring and alterations studio for local families.'),
 (8,'Paper Kite Books','Bookshop',3,'An independent bookstore running weekend reading events.')
) AS b(n,name,sector,area,about) ON CONFLICT (id) DO NOTHING;

CREATE TEMP TABLE samples ON COMMIT DROP AS
SELECT pg_temp.sample_id(3,n) AS id, pg_temp.sample_id(2,owner) AS business_id,
       kind, title, body, low * 100::bigint AS lo, high * 100::bigint AS hi, n
FROM (VALUES
 (1,1,'JOB','Café Shift Supervisor','Coordinate the counter team, plan breaks and help train two new baristas. One year of café experience preferred.',18000,22000),
 (2,2,'PARTNERSHIP','Florist & Studio Partner','Lead floral design and daily operations. Build event packages with the founder and manage suppliers.',100000,200000),
 (3,3,'FRANCHISE','Crust & Co. Bakery Outlet','Run a compact takeaway bakery. Manage counter staff, daily ordering and local delivery. Budget includes initial equipment and fit-out.',500000,800000),
 (4,4,'JOB','Two-Wheeler Mechanic','Service scooters, diagnose faults and record repairs. Bring experience with routine maintenance.',800,1100),
 (5,5,'FRANCHISE','Fold Laundry Collection Point','Operate a garment drop-off counter. Coordinate daily pickup, tagging and customer service.',250000,350000),
 (6,6,'JOB','Retail Store Assistant','Help customers, weigh produce and restock shelves during the evening shift.',7000,9000),
 (7,7,'PARTNERSHIP','Tailoring Studio Partner','Bring tailoring expertise and organise a small sewing team. The founder supplies equipment and premises.',0,0),
 (8,8,'JOB','Bookseller','Recommend books and organise weekend reading events for families.',14000,16000),
 (9,1,'JOB','Part-time Barista','Prepare espresso drinks, clean the coffee station and serve morning customers.',8000,10000),
 (10,6,'JOB','స్టోర్ సహాయకుడు','కూరగాయలు అమర్చడం, వినియోగదారులకు సహాయం చేయడం, సరుకుల లెక్కలు చూడటం.',650,800),
 (11,3,'JOB','Bakery Assistant','Prepare ingredients and pack fresh bread for local delivery.',15000,17500),
 (12,4,'PARTNERSHIP','Workshop Operations Partner','Manage service appointments and source spare parts for a new repair bay.',200000,300000)
) AS s(n,owner,kind,title,body,low,high);

INSERT INTO opportunity (id,business_id,type,content_language,title,description,locality_id,status,published_at,expires_at,created_at)
SELECT s.id,b.id,s.kind,CASE WHEN n=10 THEN 'te' ELSE 'en' END,s.title,s.body,b.locality_id,'PUBLISHED',
       now() - n * interval '2 hours',now() + (32-n) * interval '1 day',now() - interval '2 days'
FROM samples s JOIN business b ON b.id = s.business_id AND b.sample
ON CONFLICT (id) DO NOTHING;

INSERT INTO job_detail (opportunity_id,employment_kind,pay_min_paise,pay_max_paise,pay_period,work_hours,skills)
SELECT s.id,kind_name,lo,hi,period,hours,skills
FROM samples s JOIN (VALUES
 (1,'FULL_TIME','MONTH','9 am – 5 pm, Monday to Saturday',ARRAY['Customer service','Shift planning','Barista training']),
 (4,'DAILY_WAGE','DAY','9 am – 6 pm, weekdays',ARRAY['Diagnostics','Engine repair']),
 (6,'PART_TIME','MONTH','4 pm – 8 pm, Monday to Saturday',ARRAY['Stock handling','Customer service']),
 (8,'FULL_TIME','MONTH','10 am – 6 pm, Tuesday to Sunday',ARRAY['Retail','Event planning']),
 (9,'PART_TIME','MONTH','7 am – 11 am, Monday to Friday',ARRAY['Coffee preparation','Counter service']),
 (10,'DAILY_WAGE','DAY','ఉదయం 9 నుంచి సాయంత్రం 5 వరకు',ARRAY['సరుకుల నిర్వహణ']),
 (11,'FULL_TIME','MONTH','6 am – 2 pm, Tuesday to Sunday',ARRAY['Food hygiene','Baking'])
) AS j(n,kind_name,period,hours,skills) USING(n) ON CONFLICT DO NOTHING;

INSERT INTO partnership_detail (opportunity_id,role,capital_min_paise,capital_max_paise,ownership_terms,profit_terms)
SELECT s.id,work,lo,hi,ownership,profit FROM samples s JOIN (VALUES
 (2,'Studio lead, five days a week','Proposed 25% stake, subject to agreement.','Proposed quarterly share of 25% of net profits.'),
 (7,'Lead tailor, six days a week','No equity proposed. Equipment stays with the founder.','Discuss a 30% share of monthly net profits.'),
 (12,'Operations lead, weekday shifts','Proposed 20% ownership of the new unit.','Proposed 20% share after operating costs.')
) AS p(n,work,ownership,profit) USING(n) ON CONFLICT DO NOTHING;

INSERT INTO franchise_detail (opportunity_id,investment_min_paise,investment_max_paise,authorization_summary,authorization_file_id)
SELECT id,lo,hi,'Illustrative brand-owner authorization for one outlet in this locality. No real documents reviewed.',
       pg_temp.sample_id(4,n) FROM samples WHERE kind = 'FRANCHISE' ON CONFLICT DO NOTHING;

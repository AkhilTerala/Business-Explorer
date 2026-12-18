-- Global reporting windows are independent of the per-seeker and per-listing feeds.
CREATE INDEX application_cohort ON application(submitted_at, opportunity_id);

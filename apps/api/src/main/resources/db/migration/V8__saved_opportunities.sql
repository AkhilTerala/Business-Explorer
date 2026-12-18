CREATE TABLE saved_opportunity (
    account_id uuid NOT NULL REFERENCES account,
    opportunity_id uuid NOT NULL REFERENCES opportunity,
    saved_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (account_id, opportunity_id)
);
CREATE INDEX saved_recent ON saved_opportunity (account_id, saved_at DESC, opportunity_id DESC);

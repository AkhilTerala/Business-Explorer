-- Rows imported by the local fixture have no author.
ALTER TABLE opportunity ADD COLUMN created_by uuid REFERENCES account;
CREATE INDEX opportunity_owner_feed ON opportunity (business_id, created_at DESC, id DESC);

CREATE FUNCTION keep_listing_identity() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF (NEW.business_id, NEW.type, NEW.created_by) IS DISTINCT FROM (OLD.business_id, OLD.type, OLD.created_by) THEN
        RAISE EXCEPTION 'Listing identity is immutable' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER immutable_listing_identity BEFORE UPDATE OF business_id, type, created_by ON opportunity
    FOR EACH ROW EXECUTE FUNCTION keep_listing_identity();

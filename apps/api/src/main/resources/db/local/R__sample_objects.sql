-- Synthetic fixtures only. A transaction rollback also removes an unreferenced object.
CREATE TABLE IF NOT EXISTS local_sample_object (
    object_key uuid PRIMARY KEY REFERENCES private_file(object_key),
    content bytea NOT NULL CHECK (octet_length(content) BETWEEN 1 AND 512)
);

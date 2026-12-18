CREATE TABLE account (
    id uuid PRIMARY KEY,
    status text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'SUSPENDED')),
    display_name text CHECK (length(btrim(display_name)) BETWEEN 1 AND 80),
    preferred_language text NOT NULL DEFAULT 'en' CHECK (preferred_language IN ('en', 'te')),
    version bigint NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE account_contact (
    account_id uuid PRIMARY KEY REFERENCES account,
    phone_digest bytea NOT NULL UNIQUE,
    encrypted_phone bytea NOT NULL,
    key_version integer NOT NULL DEFAULT 1,
    verified_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE account_role (
    account_id uuid REFERENCES account,
    role text CHECK (role IN ('SEEKER', 'OWNER', 'ADMIN')),
    PRIMARY KEY (account_id, role)
);

CREATE TABLE seeker_profile (
    account_id uuid PRIMARY KEY REFERENCES account,
    locality_id uuid REFERENCES locality,
    skills text[] NOT NULL DEFAULT '{}',
    interests text[] NOT NULL DEFAULT '{}',
    experience text CHECK (length(experience) <= 500),
    investment_budget_paise bigint CHECK (investment_budget_paise BETWEEN 0 AND 9007199254740991),
    CHECK (cardinality(skills) <= 20 AND cardinality(interests) <= 20)
);

CREATE TABLE web_session (
    id_digest bytea PRIMARY KEY,
    csrf_token text NOT NULL,
    account_id uuid REFERENCES account,
    created_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL,
    revoked_at timestamptz
);
CREATE INDEX session_expiry ON web_session (expires_at);
CREATE INDEX sessions_by_account ON web_session (account_id) WHERE revoked_at IS NULL;

CREATE TABLE otp_challenge (
    id uuid PRIMARY KEY,
    session_digest bytea NOT NULL REFERENCES web_session,
    phone_digest bytea NOT NULL,
    encrypted_phone bytea,
    verifier bytea,
    attempts smallint NOT NULL DEFAULT 0 CHECK (attempts BETWEEN 0 AND 5),
    created_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL,
    consumed_at timestamptz,
    CHECK ((consumed_at IS NULL AND verifier IS NOT NULL AND encrypted_phone IS NOT NULL)
        OR (consumed_at IS NOT NULL AND verifier IS NULL AND encrypted_phone IS NULL))
);
CREATE INDEX challenge_by_phone ON otp_challenge (phone_digest, created_at);
CREATE INDEX challenge_by_session ON otp_challenge (session_digest, created_at);
CREATE INDEX challenge_expiry ON otp_challenge (expires_at);

-- core-auth schema (PostgreSQL 16)
--
-- Lives in classpath:db/auth-migration and starts at V100 so it never collides with the host
-- application's own migrations in classpath:db/migration (V1, V2, ...). Both locations share the
-- same flyway_schema_history table.

CREATE TABLE users (
    id              UUID         PRIMARY KEY,
    email           VARCHAR(320) NOT NULL,
    username        VARCHAR(30),
    password_hash   VARCHAR(100),
    full_name       VARCHAR(200),
    date_of_birth   DATE,
    nationality     VARCHAR(2),
    kyc_status      VARCHAR(20)  NOT NULL DEFAULT 'UNVERIFIED',
    kyc_verified_at TIMESTAMPTZ,
    provider        VARCHAR(20)  NOT NULL DEFAULT 'LOCAL',
    provider_id     VARCHAR(255),
    role            VARCHAR(20)  NOT NULL DEFAULT 'USER',
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT ck_users_kyc_status CHECK (kyc_status IN ('UNVERIFIED', 'VERIFIED', 'REJECTED')),
    CONSTRAINT ck_users_provider   CHECK (provider IN ('LOCAL', 'GOOGLE', 'GITHUB')),
    CONSTRAINT ck_users_role       CHECK (role IN ('USER', 'ADMIN')),
    CONSTRAINT ck_users_kyc_verified_at CHECK (kyc_status <> 'VERIFIED' OR kyc_verified_at IS NOT NULL),
    CONSTRAINT ck_users_credentials CHECK (password_hash IS NOT NULL OR provider_id IS NOT NULL)
);

-- Case-insensitive uniqueness
CREATE UNIQUE INDEX ux_users_email_lower    ON users (lower(email));
CREATE UNIQUE INDEX ux_users_username_lower ON users (lower(username)) WHERE username IS NOT NULL;

-- One account per external identity
CREATE UNIQUE INDEX ux_users_provider_identity ON users (provider, provider_id) WHERE provider_id IS NOT NULL;

COMMENT ON TABLE users IS 'core-auth user accounts';

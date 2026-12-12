-- =====================================================================
-- 02  Identity: accounts, credentials, roles, devices, sessions, OTP
-- An ACCOUNT is "who logs in". What they may do comes from ROLES.
-- Whose data they may touch comes from SCOPE (user_role.pharmacy_id,
-- patient.account_link). See 05_patient.sql for the patient side.
-- =====================================================================

CREATE TABLE identity.user_account (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    realm         ref.realm NOT NULL,
    mobile_e164   text CHECK (mobile_e164 ~ '^\+[1-9][0-9]{7,14}$'),
    email         citext,
    display_name  text NOT NULL,
    language_code text NOT NULL DEFAULT 'en' REFERENCES ref.language(code),
    status        ref.account_status NOT NULL DEFAULT 'pending',
    last_login_at timestamptz,
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    deleted_at    timestamptz,
    -- Consumers sign in by mobile; staff need an email.
    CONSTRAINT ck_consumer_has_mobile  CHECK (realm <> 'consumer'  OR mobile_e164 IS NOT NULL),
    CONSTRAINT ck_workforce_has_email  CHECK (realm <> 'workforce' OR email IS NOT NULL)
);
-- Decision 1: the same mobile or email may have one account per realm,
-- so a pharmacist can also be a patient with a separate consumer account.
CREATE UNIQUE INDEX ux_account_realm_mobile ON identity.user_account(realm, mobile_e164)
    WHERE deleted_at IS NULL AND mobile_e164 IS NOT NULL;
CREATE UNIQUE INDEX ux_account_realm_email ON identity.user_account(realm, email)
    WHERE deleted_at IS NULL AND email IS NOT NULL;
CREATE TRIGGER trg_account_updated BEFORE UPDATE ON identity.user_account
    FOR EACH ROW EXECUTE FUNCTION common.set_updated_at();

-- Review finding C5: somewhere to keep passwords, TOTP secrets, PINs.
CREATE TABLE identity.credential (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          uuid NOT NULL REFERENCES identity.user_account(id),
    kind             ref.credential_kind NOT NULL,
    secret_hash      text,    -- password, PIN, recovery code: argon2id hash
    secret_encrypted bytea,   -- TOTP seed: encrypted, because it must be read back
    created_at       timestamptz NOT NULL DEFAULT now(),
    last_used_at     timestamptz,
    revoked_at       timestamptz,
    CONSTRAINT ck_credential_one_secret CHECK (num_nonnulls(secret_hash, secret_encrypted) = 1),
    CONSTRAINT ck_totp_is_encrypted     CHECK (kind <> 'totp' OR secret_encrypted IS NOT NULL)
);
CREATE INDEX ix_credential_user ON identity.credential(user_id);
-- One live password, PIN and TOTP per account (recovery codes may be many).
CREATE UNIQUE INDEX ux_credential_live ON identity.credential(user_id, kind)
    WHERE revoked_at IS NULL AND kind <> 'recovery_code';

CREATE TABLE identity.role (
    code                  text PRIMARY KEY,
    realm                 ref.realm NOT NULL,
    description           text NOT NULL,
    -- Decision 3: some roles only mean something together with a pharmacy.
    is_scoped_to_pharmacy boolean NOT NULL DEFAULT false
);

CREATE TABLE identity.permission (
    code        text PRIMARY KEY,
    description text NOT NULL
);

CREATE TABLE identity.role_permission (
    role_code       text NOT NULL REFERENCES identity.role(code),
    permission_code text NOT NULL REFERENCES identity.permission(code),
    PRIMARY KEY (role_code, permission_code)
);
CREATE INDEX ix_role_permission_perm ON identity.role_permission(permission_code);

CREATE TABLE identity.user_role (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     uuid NOT NULL REFERENCES identity.user_account(id),
    role_code   text NOT NULL REFERENCES identity.role(code),
    pharmacy_id uuid,  -- Decision 3: scope. FK added in 04_pharmacy.sql
    granted_by  uuid REFERENCES identity.user_account(id),
    granted_at  timestamptz NOT NULL DEFAULT now(),
    revoked_at  timestamptz
);
CREATE INDEX ix_user_role_user ON identity.user_role(user_id);
CREATE INDEX ix_user_role_role ON identity.user_role(role_code);
CREATE INDEX ix_user_role_pharmacy ON identity.user_role(pharmacy_id);
CREATE UNIQUE INDEX ux_user_role_live ON identity.user_role(user_id, role_code, pharmacy_id)
    NULLS NOT DISTINCT WHERE revoked_at IS NULL;

-- A role must match the account's realm, and pharmacy roles need a pharmacy.
CREATE OR REPLACE FUNCTION identity.check_user_role()
RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    r_realm  ref.realm;
    r_scoped boolean;
    a_realm  ref.realm;
BEGIN
    SELECT realm, is_scoped_to_pharmacy INTO r_realm, r_scoped
      FROM identity.role WHERE code = NEW.role_code;
    SELECT realm INTO a_realm FROM identity.user_account WHERE id = NEW.user_id;
    IF r_realm <> a_realm THEN
        RAISE EXCEPTION 'Role % belongs to the % realm, account is %', NEW.role_code, r_realm, a_realm
            USING ERRCODE = 'P0001';
    END IF;
    IF r_scoped AND NEW.pharmacy_id IS NULL THEN
        RAISE EXCEPTION 'Role % needs a pharmacy_id', NEW.role_code USING ERRCODE = 'P0001';
    END IF;
    IF NOT r_scoped AND NEW.pharmacy_id IS NOT NULL THEN
        RAISE EXCEPTION 'Role % is not scoped to a pharmacy', NEW.role_code USING ERRCODE = 'P0001';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_check_user_role BEFORE INSERT OR UPDATE ON identity.user_role
    FOR EACH ROW EXECUTE FUNCTION identity.check_user_role();

-- Screen 9.12: an active staff account must have a live TOTP credential.
-- Deferred to commit, so the account and its TOTP can be created together.
CREATE OR REPLACE FUNCTION identity.check_workforce_mfa()
RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    acc      identity.user_account;
    acc_id   uuid;
BEGIN
    IF TG_TABLE_NAME = 'user_account' THEN
        acc_id := NEW.id;
    ELSIF TG_OP = 'DELETE' THEN
        acc_id := OLD.user_id;
    ELSE
        acc_id := NEW.user_id;
    END IF;
    SELECT * INTO acc FROM identity.user_account WHERE id = acc_id;
    IF acc.realm = 'workforce' AND acc.status = 'active' AND acc.deleted_at IS NULL
       AND NOT EXISTS (SELECT 1 FROM identity.credential c
                        WHERE c.user_id = acc.id AND c.kind = 'totp' AND c.revoked_at IS NULL) THEN
        RAISE EXCEPTION 'Active staff account % (%) has no TOTP: MFA is required', acc.email, acc.id
            USING ERRCODE = 'P0001';
    END IF;
    RETURN NULL;
END $$;
CREATE CONSTRAINT TRIGGER trg_workforce_mfa_account
    AFTER INSERT OR UPDATE ON identity.user_account
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION identity.check_workforce_mfa();
CREATE CONSTRAINT TRIGGER trg_workforce_mfa_credential
    AFTER UPDATE OR DELETE ON identity.credential
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION identity.check_workforce_mfa();

CREATE TABLE identity.device (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          uuid NOT NULL REFERENCES identity.user_account(id),
    device_label     text,
    platform         text NOT NULL CHECK (platform IN ('android', 'ios', 'web')),
    push_token       text,
    fingerprint_hash text NOT NULL,
    first_seen_at    timestamptz NOT NULL DEFAULT now(),
    last_active_at   timestamptz NOT NULL DEFAULT now(),
    trusted          boolean NOT NULL DEFAULT false
);
CREATE INDEX ix_device_user ON identity.device(user_id);

CREATE TABLE identity.session (
    id                   uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id              uuid NOT NULL REFERENCES identity.user_account(id),
    device_id            uuid REFERENCES identity.device(id),
    refresh_token_hash   text NOT NULL UNIQUE,
    issued_at            timestamptz NOT NULL DEFAULT now(),
    expires_at           timestamptz NOT NULL,
    last_seen_at         timestamptz,
    idle_timeout_minutes int NOT NULL CHECK (idle_timeout_minutes > 0),
    revoked_at           timestamptz,
    revoked_reason       text,
    CONSTRAINT ck_session_expiry CHECK (expires_at > issued_at)
);
CREATE INDEX ix_session_user ON identity.session(user_id) WHERE revoked_at IS NULL;
CREATE INDEX ix_session_device ON identity.session(device_id);

-- One row per OTP sent. otp_hmac = HMAC-SHA256(code, server key): a plain
-- hash of 6 digits can be reversed in milliseconds.
CREATE TABLE identity.otp_challenge (
    id                 uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    purpose            ref.otp_purpose NOT NULL,
    mobile_e164        text NOT NULL CHECK (mobile_e164 ~ '^\+[1-9][0-9]{7,14}$'),
    user_id            uuid REFERENCES identity.user_account(id),
    otp_hmac           text NOT NULL,
    attempts           int NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    max_attempts       int NOT NULL DEFAULT 3 CHECK (max_attempts > 0),
    created_at         timestamptz NOT NULL DEFAULT now(),
    resend_allowed_at  timestamptz NOT NULL,
    expires_at         timestamptz NOT NULL,
    verified_at        timestamptz,
    client_ip          inet,
    device_fingerprint text,
    CONSTRAINT ck_otp_attempts CHECK (attempts <= max_attempts),
    CONSTRAINT ck_otp_expiry   CHECK (expires_at > created_at)
);
CREATE INDEX ix_otp_mobile_time ON identity.otp_challenge(mobile_e164, created_at DESC);
CREATE INDEX ix_otp_user ON identity.otp_challenge(user_id);

-- Review finding C6: the lock lives on the MOBILE, not on one challenge,
-- so asking for a new OTP does not reset the count.
CREATE TABLE identity.otp_throttle (
    mobile_e164       text PRIMARY KEY CHECK (mobile_e164 ~ '^\+[1-9][0-9]{7,14}$'),
    failed_attempts   int NOT NULL DEFAULT 0 CHECK (failed_attempts >= 0),
    window_started_at timestamptz NOT NULL DEFAULT now(),
    locked_until      timestamptz
);

CREATE TABLE identity.login_event (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    occurred_at timestamptz NOT NULL DEFAULT now(),
    user_id     uuid,          -- no FK: events outlive anonymised accounts
    mobile_e164 text,
    event       text NOT NULL CHECK (event IN
                ('otp_sent', 'otp_failed', 'otp_locked', 'sign_in', 'sign_out',
                 'password_failed', 'mfa_failed', 'session_revoked')),
    client_ip   inet,
    device_id   uuid,
    detail      jsonb
);
CREATE INDEX ix_login_event_user ON identity.login_event(user_id, occurred_at DESC);
CREATE TRIGGER trg_login_event_append_only BEFORE UPDATE OR DELETE ON identity.login_event
    FOR EACH ROW EXECUTE FUNCTION audit.block_mutation();

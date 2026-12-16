-- =============================================================================
-- 26_device_sign_in.sql
-- Sign in again with a PIN, fingerprint or face on a phone that first signed in
-- with an SMS OTP (screen 1.3 "Keep me signed in on this phone").
--
-- The phone creates a key pair in its secure hardware (Android Keystore /
-- iOS Secure Enclave); the private key never leaves the phone. Each sign-in
-- signs a one-time challenge from the server, so a PIN works only on the phone
-- where it was set, and a copied app cannot sign in elsewhere.
--
--   device_key     signs PIN sign-ins; usable without a fingerprint
--   biometric_key  optional; usable only after a fingerprint or face check,
--                  so its signature alone proves the person
--
-- Run after 02_identity.sql. Safe to run again.
-- =============================================================================

CREATE TABLE IF NOT EXISTS identity.device_sign_in (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          uuid NOT NULL REFERENCES identity.user_account(id),
    device_id        uuid NOT NULL REFERENCES identity.device(id),
    device_key       bytea NOT NULL,   -- X.509 SubjectPublicKeyInfo, EC P-256
    pin_hash         text NOT NULL,    -- Argon2id of HMAC-SHA256(PIN, server key)
    biometric_key    bytea,            -- X.509 SubjectPublicKeyInfo, EC P-256
    failed_attempts  int NOT NULL DEFAULT 0,
    created_at       timestamptz NOT NULL DEFAULT now(),
    expires_at       timestamptz NOT NULL,
    last_used_at     timestamptz,
    revoked_at       timestamptz,
    revoked_reason   text,
    CONSTRAINT ck_device_sign_in_attempts CHECK (failed_attempts >= 0),
    CONSTRAINT ck_device_sign_in_expiry   CHECK (expires_at > created_at),
    CONSTRAINT ck_device_sign_in_revoked  CHECK ((revoked_at IS NULL) = (revoked_reason IS NULL)),
    CONSTRAINT ck_device_sign_in_keys     CHECK (octet_length(device_key) BETWEEN 64 AND 200
                                                 AND (biometric_key IS NULL
                                                      OR octet_length(biometric_key) BETWEEN 64 AND 200))
);

-- One live PIN sign-in per phone; setting it up again replaces the old one.
CREATE UNIQUE INDEX IF NOT EXISTS ux_device_sign_in_live
    ON identity.device_sign_in(device_id) WHERE revoked_at IS NULL;
CREATE INDEX IF NOT EXISTS ix_device_sign_in_user
    ON identity.device_sign_in(user_id) WHERE revoked_at IS NULL;

COMMENT ON TABLE identity.device_sign_in IS
    'PIN / fingerprint / face sign-in on one phone, bound to a key in the phone''s secure hardware';
COMMENT ON COLUMN identity.device_sign_in.device_key IS
    'Public key (X.509 SubjectPublicKeyInfo, EC P-256) that signs PIN sign-ins';
COMMENT ON COLUMN identity.device_sign_in.pin_hash IS
    'Argon2id of HMAC-SHA256(PIN, server key); the PIN itself is never stored';
COMMENT ON COLUMN identity.device_sign_in.biometric_key IS
    'Optional public key usable only after a fingerprint or face check on the phone';
COMMENT ON COLUMN identity.device_sign_in.failed_attempts IS
    'Wrong PINs or bad signatures since the last success; at the limit the row is revoked and an OTP is needed';

-- How each session was signed in; carried in access tokens as the amr claim.
-- NULL on sessions from before this script: their realm decides (otp or pwd+totp).
ALTER TABLE identity.session ADD COLUMN IF NOT EXISTS auth_method text;
ALTER TABLE identity.session DROP CONSTRAINT IF EXISTS ck_session_auth_method;
ALTER TABLE identity.session ADD CONSTRAINT ck_session_auth_method
    CHECK (auth_method IN ('otp', 'pwd+totp', 'pin', 'biometric'));

-- New sign-in events.
ALTER TABLE identity.login_event DROP CONSTRAINT IF EXISTS login_event_event_check;
ALTER TABLE identity.login_event ADD CONSTRAINT login_event_event_check CHECK (event IN
    ('otp_sent', 'otp_failed', 'otp_locked', 'sign_in', 'sign_out',
     'password_failed', 'mfa_failed', 'session_revoked',
     'device_sign_in_failed', 'device_sign_in_locked'));

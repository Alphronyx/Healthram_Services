-- =====================================================================
-- 29  Apple App Attest keys (screen 1.2, anti SMS-pumping)
-- An iPhone app proves it is the genuine HealthRam app with a key that
-- the Secure Enclave made and Apple certified. The app registers the key
-- once per installation (POST /v1/auth/attestation/apple-keys); every
-- later "send OTP" is signed with it. The key is not tied to a person: it
-- exists before sign-in.
--
-- sign_count only goes up: an assertion with a count that is not higher
-- than the stored one is a replay or a cloned key, and is refused.
-- Re-runnable.
-- =====================================================================

CREATE TABLE IF NOT EXISTS identity.app_attest_key (
    key_id       text PRIMARY KEY CHECK (key_id ~ '^[A-Za-z0-9+/]{43}=$'),
    public_key   bytea NOT NULL CHECK (octet_length(public_key) BETWEEN 64 AND 200),
    sign_count   bigint NOT NULL DEFAULT 0 CHECK (sign_count >= 0),
    environment  text NOT NULL CHECK (environment IN ('production', 'development')),
    receipt      bytea,
    created_at   timestamptz NOT NULL DEFAULT now(),
    last_used_at timestamptz,
    revoked_at   timestamptz
);

COMMENT ON TABLE identity.app_attest_key IS
    'Apple App Attest keys of iPhone app installations: proof that "send OTP" comes from the genuine app.';
COMMENT ON COLUMN identity.app_attest_key.key_id IS
    'SHA-256 of the public key, Base64, as DCAppAttestService gives it.';
COMMENT ON COLUMN identity.app_attest_key.public_key IS
    'The P-256 public key from the Apple-certified credential certificate, X.509 SubjectPublicKeyInfo.';
COMMENT ON COLUMN identity.app_attest_key.sign_count IS
    'The counter of the last accepted assertion; each new one must be higher.';
COMMENT ON COLUMN identity.app_attest_key.environment IS
    'production for App Store and TestFlight builds; development for Xcode builds (refused in production).';
COMMENT ON COLUMN identity.app_attest_key.receipt IS
    'Apple''s receipt from the attestation, for Apple''s fraud-risk metric later.';
COMMENT ON COLUMN identity.app_attest_key.revoked_at IS
    'Set to stop accepting the key, for example when it is seen sending OTPs to many numbers.';

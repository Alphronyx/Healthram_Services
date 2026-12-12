-- =====================================================================
-- 03  Consent: legal documents and consent types
-- (The consent ledger itself is in 05_patient.sql, because it refers to
--  patients and guardians.)
-- =====================================================================

CREATE TABLE consent.legal_document (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    doc_type      text NOT NULL CHECK (doc_type IN ('terms', 'privacy', 'family_access', 'guardian_consent')),
    version       text NOT NULL,
    language_code text NOT NULL REFERENCES ref.language(code),
    body_key      text NOT NULL,   -- where the text is stored (file store key)
    published_at  timestamptz NOT NULL DEFAULT now(),
    published_by  uuid REFERENCES identity.user_account(id),
    UNIQUE (doc_type, version, language_code)
);

CREATE TABLE consent.consent_type (
    code          text PRIMARY KEY,
    description   text NOT NULL,
    is_required   boolean NOT NULL,
    channel_scope text CHECK (channel_scope IN ('sms', 'whatsapp', 'push', 'email', 'any'))
);

-- =====================================================================
-- 25  Consent texts (screens 1.12, 6.7 and Account > Privacy and my data)
-- Each purpose line has a title and a short explanation, in the
-- patient's language. DPDP Act 2023 s.6 and the DPDP Rules 2025 ask for
-- consent to an itemised, clear notice, so the exact wording shown is
-- versioned like the Terms of Use, and every ledger row records the
-- version that was on screen when the patient decided.
--
-- Runs after 16_signup_consents.sql and 23_legal_document_content.sql.
-- Re-runnable: published texts are never changed, only added.
-- =====================================================================

SET client_encoding = 'UTF8';   -- the file is UTF-8, whatever the console uses

-- The purposes come from 10_seed_reference.sql and 16_signup_consents.sql.
DO $$
DECLARE
    missing text;
BEGIN
    SELECT string_agg(want.code, ', ') INTO missing
      FROM unnest(ARRAY['health_data_processing', 'pharmacy_sharing', 'payment_partner_sharing',
                        'whatsapp_reminders', 'whatsapp_order_updates', 'marketing']) AS want(code)
     WHERE NOT EXISTS (SELECT 1 FROM consent.consent_type t WHERE t.code = want.code);
    IF missing IS NOT NULL THEN
        RAISE EXCEPTION 'consent purposes missing: %. Run 16_signup_consents.sql first, then this script again.', missing;
    END IF;
END $$;

-- ---------------------------------------------------------------------
-- 1. The texts
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS consent.consent_type_text (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    consent_type  text NOT NULL REFERENCES consent.consent_type(code),
    version       text NOT NULL CHECK (version ~ '^[0-9]+(\.[0-9]+)*$'),
    language_code text NOT NULL REFERENCES ref.language(code),
    title         text NOT NULL CHECK (length(btrim(title)) BETWEEN 1 AND 200),
    explanation   text CHECK (explanation IS NULL OR length(btrim(explanation)) BETWEEN 1 AND 300),
    published_at  timestamptz NOT NULL DEFAULT now(),
    published_by  uuid REFERENCES identity.user_account(id),
    content_hash  text NOT NULL,
    CONSTRAINT ux_consent_type_text_version UNIQUE (consent_type, version, language_code),
    -- Lets the ledger check that a text belongs to the purpose it is recorded for.
    CONSTRAINT ux_consent_type_text_type UNIQUE (id, consent_type)
);

-- The latest text per purpose and language, read on every 1.12 open.
CREATE INDEX IF NOT EXISTS ix_consent_type_text_latest
    ON consent.consent_type_text (consent_type, language_code, published_at DESC, version DESC);

CREATE OR REPLACE FUNCTION consent.consent_type_text_hash(p_title text, p_explanation text)
RETURNS text LANGUAGE sql IMMUTABLE AS $$
    SELECT encode(sha256(convert_to(p_title || E'\n' || coalesce(p_explanation, ''), 'UTF8')), 'hex')
$$;

-- The hash is always computed here, never trusted from the caller; a
-- published text cannot change, only be replaced by a new version.
CREATE OR REPLACE FUNCTION consent.consent_type_text_guard() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'UPDATE' AND (
           NEW.consent_type  IS DISTINCT FROM OLD.consent_type
        OR NEW.version       IS DISTINCT FROM OLD.version
        OR NEW.language_code IS DISTINCT FROM OLD.language_code
        OR NEW.title         IS DISTINCT FROM OLD.title
        OR NEW.explanation   IS DISTINCT FROM OLD.explanation) THEN
        RAISE EXCEPTION 'consent text % is published and cannot change; publish a new version', OLD.id
            USING ERRCODE = 'integrity_constraint_violation';
    END IF;
    NEW.content_hash := consent.consent_type_text_hash(NEW.title, NEW.explanation);
    RETURN NEW;
END $$;

DROP TRIGGER IF EXISTS trg_consent_type_text_guard ON consent.consent_type_text;
CREATE TRIGGER trg_consent_type_text_guard
    BEFORE INSERT OR UPDATE ON consent.consent_type_text
    FOR EACH ROW EXECUTE FUNCTION consent.consent_type_text_guard();

-- Texts are evidence: a ledger row points at them, so they are never deleted.
DROP TRIGGER IF EXISTS trg_consent_type_text_no_delete ON consent.consent_type_text;
CREATE TRIGGER trg_consent_type_text_no_delete
    BEFORE DELETE ON consent.consent_type_text
    FOR EACH ROW EXECUTE FUNCTION audit.block_mutation();

-- ---------------------------------------------------------------------
-- 2. Version 1.0 in English: the lines of the 1.12 mock. Hindi and Odia
--    are added as new rows when translated; until then the app is
--    given the English text (as with the legal documents).
-- ---------------------------------------------------------------------
INSERT INTO consent.consent_type_text (id, consent_type, version, language_code, title, explanation, published_at, content_hash) VALUES
    ('d1000000-0000-4000-8000-000000000001', 'health_data_processing',  '1.0', 'en',
     'Store my prescriptions securely for orders and refills',
     'Required to order prescription medicines', '2026-01-01T00:00:00+05:30', ''),
    ('d1000000-0000-4000-8000-000000000002', 'pharmacy_sharing',        '1.0', 'en',
     'Share my prescription with the pharmacy that prepares and delivers my order',
     'Required to deliver your order', '2026-01-01T00:00:00+05:30', ''),
    ('d1000000-0000-4000-8000-000000000003', 'payment_partner_sharing', '1.0', 'en',
     'Share my payment details with the payment partner to process payments',
     'Required to pay online. We never store your card details', '2026-01-01T00:00:00+05:30', ''),
    ('d1000000-0000-4000-8000-000000000004', 'whatsapp_reminders',      '1.0', 'en',
     'Medication dose and refill reminders on WhatsApp',
     'Optional', '2026-01-01T00:00:00+05:30', ''),
    ('d1000000-0000-4000-8000-000000000005', 'whatsapp_order_updates',  '1.0', 'en',
     'Order updates on WhatsApp',
     'Optional. Otherwise we use app notifications, and SMS only if a message is not delivered',
     '2026-01-01T00:00:00+05:30', ''),
    ('d1000000-0000-4000-8000-000000000006', 'marketing',               '1.0', 'en',
     'Health tips and offers',
     'Optional', '2026-01-01T00:00:00+05:30', '')
ON CONFLICT (consent_type, version, language_code) DO NOTHING;

-- ---------------------------------------------------------------------
-- 3. The ledger records the text that was on screen. Rows written
--    before this script have none; the Terms of Use, Privacy Policy and
--    relationship rows never do (they point at a legal_document instead).
-- ---------------------------------------------------------------------
ALTER TABLE consent.consent_ledger
    ADD COLUMN IF NOT EXISTS consent_text_id uuid;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_consent_ledger_text') THEN
        ALTER TABLE consent.consent_ledger
            ADD CONSTRAINT fk_consent_ledger_text FOREIGN KEY (consent_text_id, consent_type)
                REFERENCES consent.consent_type_text (id, consent_type);
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS ix_consent_ledger_text
    ON consent.consent_ledger (consent_text_id) WHERE consent_text_id IS NOT NULL;

COMMENT ON TABLE consent.consent_type_text IS
    'The wording of each consent purpose as shown to the patient, versioned per language. Published rows cannot change or be deleted; a new wording is a new version.';
COMMENT ON COLUMN consent.consent_type_text.explanation IS
    'The small line under the purpose on 1.12, for example "Required to deliver your order".';
COMMENT ON COLUMN consent.consent_type_text.content_hash IS
    'SHA-256 of title and explanation, set by trigger. Lets the evidence show the wording was not altered.';
COMMENT ON COLUMN consent.consent_ledger.consent_text_id IS
    'The consent_type_text version on screen when the decision was made. Must belong to the same consent_type.';

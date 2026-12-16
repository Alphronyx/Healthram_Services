-- =====================================================================
-- 23  Legal document content (screens 1.5, 1.6, 1.16, 6.3; published from 9.6)
-- The Terms of Use, Privacy Policy and consent texts are stored here as
-- structured JSON, one row per version and language. The apps draw them
-- natively from GET /v1/legal-documents/{type}/latest, and the PDF is
-- generated from the same rows on demand: no HTML or PDF files to keep
-- in step.
--
-- sections: [{ "id", "heading", "blocks": [ block, ... ] }, ...]
--   block:  { "type": "paragraph", "text": "..." }
--           { "type": "list", "style": "bullet" | "numbered", "items": ["...", ...] }
--           { "type": "link", "text": "...", "href": "https:..." | "mailto:..." | "tel:..." }
--
-- A published version never changes (trigger below): a correction is a
-- new version. content_hash (SHA-256 of title, subtitle and sections)
-- therefore identifies exactly the words a patient agreed to.
--
-- The texts seeded here are the ones in the UI/UX mocks. HealthRam's legal
-- team must publish the final wording as new versions before go-live.
--
-- Runs after 10_seed_reference.sql and 15_comments.sql. Re-runnable.
-- =====================================================================

SET client_encoding = 'UTF8';   -- the file is UTF-8 (Hindi and Odia), whatever the console uses

ALTER TABLE consent.legal_document
    ADD COLUMN IF NOT EXISTS title        text,
    ADD COLUMN IF NOT EXISTS subtitle     text,
    ADD COLUMN IF NOT EXISTS sections     jsonb,
    ADD COLUMN IF NOT EXISTS content_hash text;

CREATE OR REPLACE FUNCTION consent.legal_document_hash(p_title text, p_subtitle text, p_sections jsonb)
RETURNS text LANGUAGE sql IMMUTABLE AS $$
    SELECT encode(sha256(convert_to(
        p_title || E'\n' || coalesce(p_subtitle, '') || E'\n' || p_sections::text, 'UTF8')), 'hex')
$$;

-- ---------------------------------------------------------------------
-- Content of the seeded versions (only rows not filled yet)
-- ---------------------------------------------------------------------
UPDATE consent.legal_document SET
    title = 'Terms of Use',
    sections = $j$[
      {"id": "our-service", "heading": "1. Our service", "blocks": [
        {"type": "paragraph", "text": "HealthRam connects you with licensed partner pharmacies for chronic medicines. A licensed HealthRam pharmacist verifies every prescription before any medicine is dispensed."}]},
      {"id": "prescriptions", "heading": "2. Prescriptions", "blocks": [
        {"type": "paragraph", "text": "Prescription medicines are dispensed only against a valid prescription. Quantities are limited to what is prescribed and to safe days-supply rules."}]},
      {"id": "orders-and-payment", "heading": "3. Orders and payment", "blocks": [
        {"type": "paragraph", "text": "Prices shown include GST. You can pay by cash on delivery, UPI, card or net banking. Refunds go back to the original payment method within 5 to 7 working days."}]},
      {"id": "delivery", "heading": "4. Delivery", "blocks": [
        {"type": "paragraph", "text": "Orders are delivered by our delivery partners. You share a delivery code by SMS to confirm you received your order. The pharmacy that sold the medicine is named on your invoice."}]},
      {"id": "emergencies", "heading": "5. Emergencies", "blocks": [
        {"type": "paragraph", "text": "HealthRam is not an emergency service. For a medical emergency call 108."},
        {"type": "link", "text": "Call 108", "href": "tel:108"}]},
      {"id": "complaints", "heading": "6. Complaints", "blocks": [
        {"type": "paragraph", "text": "Contact our Grievance Officer. We respond within 48 hours."},
        {"type": "link", "text": "grievance@healthram.example", "href": "mailto:grievance@healthram.example"}]}
    ]$j$::jsonb
 WHERE id = 'd0000000-0000-4000-8000-000000000001' AND sections IS NULL;

UPDATE consent.legal_document SET
    title = 'Privacy Policy',
    subtitle = 'In line with the Digital Personal Data Protection Act, 2023',
    sections = $j$[
      {"id": "what-we-collect", "heading": "What we collect", "blocks": [
        {"type": "paragraph", "text": "Your name, mobile number, address, date of birth, allergies, conditions, current medicines, prescriptions, orders and payment details (handled by our payment partner)."}]},
      {"id": "why-we-use-it", "heading": "Why we use it", "blocks": [
        {"type": "list", "style": "bullet", "items": [
          "To verify prescriptions and check for allergies",
          "To prepare and deliver orders",
          "To send the refill and dose reminders you agree to"]}]},
      {"id": "where-it-is-stored", "heading": "Where it is stored", "blocks": [
        {"type": "paragraph", "text": "Encrypted and stored in India. Only the pharmacist and pharmacy handling your order can see your prescription. Every access is logged."}]},
      {"id": "how-long-we-keep-it", "heading": "How long we keep it", "blocks": [
        {"type": "paragraph", "text": "Prescriptions and invoices are kept for the period pharmacy law requires, then deleted. Encrypted backups are kept in India and deleted on the same schedule."}]},
      {"id": "your-rights", "heading": "Your rights", "blocks": [
        {"type": "paragraph", "text": "You can see, correct, download or delete your data, and withdraw any consent, from Account > Privacy and my data."}]},
      {"id": "contact", "heading": "Contact", "blocks": [
        {"type": "paragraph", "text": "Grievance Officer:"},
        {"type": "link", "text": "grievance@healthram.example", "href": "mailto:grievance@healthram.example"}]}
    ]$j$::jsonb
 WHERE id = 'd0000000-0000-4000-8000-000000000004' AND sections IS NULL;

UPDATE consent.legal_document SET
    title = 'Family member consent',
    sections = $j$[
      {"id": "what-you-agree-to", "heading": "What you agree to", "blocks": [
        {"type": "paragraph", "text": "You allow the person who added you to see your medicines and prescriptions, order medicines for you and receive your reminders."}]},
      {"id": "what-they-cannot-do", "heading": "What they cannot do", "blocks": [
        {"type": "paragraph", "text": "They cannot change your consents or your personal details."}]},
      {"id": "withdrawing", "heading": "Withdrawing", "blocks": [
        {"type": "paragraph", "text": "You can withdraw this at any time in Privacy and my data, or by calling support."}]}
    ]$j$::jsonb
 WHERE id = 'd0000000-0000-4000-8000-000000000007' AND sections IS NULL;

UPDATE consent.legal_document SET
    title = 'Guardian consent',
    sections = $j$[
      {"id": "what-you-agree-to", "heading": "What you agree to", "blocks": [
        {"type": "paragraph", "text": "As the parent or legal guardian of a patient under 18, you consent on their behalf to HealthRam storing their prescriptions, verifying them and delivering their medicines."}]},
      {"id": "your-role", "heading": "Your role", "blocks": [
        {"type": "paragraph", "text": "You are shown as the guardian on the account, and manage the patient's consents until they turn 18."}]}
    ]$j$::jsonb
 WHERE id = 'd0000000-0000-4000-8000-000000000008' AND sections IS NULL;

-- Hindi and Odia: translated titles and a notice; the English text follows
-- until the translations are approved.
UPDATE consent.legal_document d SET
    title = CASE d.id WHEN 'd0000000-0000-4000-8000-000000000002' THEN 'उपयोग की शर्तें' ELSE 'गोपनीयता नीति' END,
    subtitle = en.subtitle,
    sections = jsonb_build_array(jsonb_build_object(
                   'id', 'translation-pending',
                   'heading', 'हिन्दी अनुवाद',
                   'blocks', jsonb_build_array(jsonb_build_object(
                       'type', 'paragraph',
                       'text', 'हिन्दी अनुवाद जल्द आएगा। तब तक नीचे अंग्रेज़ी पाठ दिया गया है।'))))
               || en.sections
  FROM consent.legal_document en
 WHERE d.id IN ('d0000000-0000-4000-8000-000000000002', 'd0000000-0000-4000-8000-000000000005')
   AND en.id = CASE d.id WHEN 'd0000000-0000-4000-8000-000000000002'
                         THEN 'd0000000-0000-4000-8000-000000000001'::uuid
                         ELSE 'd0000000-0000-4000-8000-000000000004'::uuid END
   AND d.sections IS NULL;

UPDATE consent.legal_document d SET
    title = CASE d.id WHEN 'd0000000-0000-4000-8000-000000000003' THEN 'ବ୍ୟବହାର ସର୍ତ୍ତାବଳୀ' ELSE 'ଗୋପନୀୟତା ନୀତି' END,
    subtitle = en.subtitle,
    sections = jsonb_build_array(jsonb_build_object(
                   'id', 'translation-pending',
                   'heading', 'ଓଡ଼ିଆ ଅନୁବାଦ',
                   'blocks', jsonb_build_array(jsonb_build_object(
                       'type', 'paragraph',
                       'text', 'ଓଡ଼ିଆ ଅନୁବାଦ ଶୀଘ୍ର ଆସିବ। ସେପର୍ଯ୍ୟନ୍ତ ତଳେ ଇଂରାଜୀ ପାଠ ଦିଆଯାଇଛି।'))))
               || en.sections
  FROM consent.legal_document en
 WHERE d.id IN ('d0000000-0000-4000-8000-000000000003', 'd0000000-0000-4000-8000-000000000006')
   AND en.id = CASE d.id WHEN 'd0000000-0000-4000-8000-000000000003'
                         THEN 'd0000000-0000-4000-8000-000000000001'::uuid
                         ELSE 'd0000000-0000-4000-8000-000000000004'::uuid END
   AND d.sections IS NULL;

UPDATE consent.legal_document
   SET content_hash = consent.legal_document_hash(title, subtitle, sections)
 WHERE content_hash IS NULL AND sections IS NOT NULL;

-- ---------------------------------------------------------------------
-- Rules: content required, well formed, and fixed once published
-- ---------------------------------------------------------------------
ALTER TABLE consent.legal_document
    ALTER COLUMN title        SET NOT NULL,
    ALTER COLUMN sections     SET NOT NULL,
    ALTER COLUMN content_hash SET NOT NULL,
    DROP COLUMN IF EXISTS body_key;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_legal_document_sections') THEN
        ALTER TABLE consent.legal_document
            ADD CONSTRAINT ck_legal_document_sections
            CHECK (jsonb_typeof(sections) = 'array' AND jsonb_array_length(sections) > 0);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_legal_document_title') THEN
        ALTER TABLE consent.legal_document
            ADD CONSTRAINT ck_legal_document_title CHECK (length(btrim(title)) BETWEEN 1 AND 120);
    END IF;
END $$;

-- The hash is always computed here, never trusted from the caller; the
-- text of a published version cannot be changed, only replaced by a new version.
CREATE OR REPLACE FUNCTION consent.legal_document_guard() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'UPDATE' AND (
           NEW.doc_type      IS DISTINCT FROM OLD.doc_type
        OR NEW.version       IS DISTINCT FROM OLD.version
        OR NEW.language_code IS DISTINCT FROM OLD.language_code
        OR NEW.title         IS DISTINCT FROM OLD.title
        OR NEW.subtitle      IS DISTINCT FROM OLD.subtitle
        OR NEW.sections      IS DISTINCT FROM OLD.sections) THEN
        RAISE EXCEPTION 'legal document % is published and cannot change; publish a new version', OLD.id
            USING ERRCODE = 'integrity_constraint_violation';
    END IF;
    NEW.content_hash := consent.legal_document_hash(NEW.title, NEW.subtitle, NEW.sections);
    RETURN NEW;
END $$;

DROP TRIGGER IF EXISTS trg_legal_document_guard ON consent.legal_document;
CREATE TRIGGER trg_legal_document_guard
    BEFORE INSERT OR UPDATE ON consent.legal_document
    FOR EACH ROW EXECUTE FUNCTION consent.legal_document_guard();

-- A new version: family access now covers answering the health questions
-- (1.10 design, decision 1). Placeholder wording until legal approves.
INSERT INTO consent.legal_document (id, doc_type, version, language_code, title, sections)
VALUES ('d0000000-0000-4000-8000-000000000009', 'family_access', '1.1', 'en', 'Family member consent', $j$[
  {"id": "what-you-agree-to", "heading": "What you agree to", "blocks": [
    {"type": "paragraph", "text": "You allow the person who added you to:"},
    {"type": "list", "style": "bullet", "items": [
      "see your medicines and prescriptions",
      "order medicines for you",
      "receive your reminders",
      "tell us about your allergies and health conditions when they order for you"]},
    {"type": "paragraph", "text": "Whatever they tell us is marked as added by them, and a HealthRam pharmacist checks it before it is relied on."}]},
  {"id": "what-they-cannot-do", "heading": "What they cannot do", "blocks": [
    {"type": "paragraph", "text": "They cannot change your consents or your personal details, and they cannot remove an allergy a pharmacist has confirmed."}]},
  {"id": "withdrawing", "heading": "Withdrawing", "blocks": [
    {"type": "paragraph", "text": "You can withdraw this at any time in Privacy and my data, or by calling support."}]}
]$j$::jsonb)
ON CONFLICT (id) DO NOTHING;

COMMENT ON TABLE consent.legal_document IS
    'Versions of the legal texts (terms, privacy, family access, guardian consent) per language, as structured JSON. A published version never changes; consents point at the exact version shown.';
COMMENT ON COLUMN consent.legal_document.title IS 'Title shown at the top, in the document''s language.';
COMMENT ON COLUMN consent.legal_document.subtitle IS 'Optional line under the title, for example "In line with the DPDP Act, 2023".';
COMMENT ON COLUMN consent.legal_document.sections IS
    'The text: [{id, heading, blocks: [{type: paragraph|list|link, ...}]}]. Drawn natively by the apps; the PDF is generated from it.';
COMMENT ON COLUMN consent.legal_document.content_hash IS
    'SHA-256 of title, subtitle and sections, set by trigger. Identifies the exact words agreed to; also the HTTP ETag.';

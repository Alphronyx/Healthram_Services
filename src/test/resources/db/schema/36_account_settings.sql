-- =====================================================================
-- 36  Account and settings (screens 5.1–5.6 and 5.11)
--     BRD: BR-PAT-001, BR-ENR-003/004/005/006, BR-GAP-004/025/031/036,
--          BR-NFR-003/004
--
--  1. An OTP before sensitive changes ("We ask for an OTP ... before you
--     change your mobile number, consents or delete your data", 1.15/5.6).
--  2. Language and display (5.2): text size, high contrast, screen-reader
--     labels. Replaces the yes/no large_text.
--  3. Saved addresses (5.3): a custom label ("Ravi (son)"), and rules that
--     keep exactly one live default.
--  4. Notifications (5.4): one channel per message type, backup rules and
--     quiet hours.
--  5. Privacy and my data (5.5): download, correction and deletion
--     requests, tracked to completion; who withdrew a caregiver's access.
--  6. Account status (5.11): who may suspend, and who handles data requests.
-- Re-runnable. Run after 35_support_callback.sql, before the sample data.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. OTP before sensitive changes
-- ---------------------------------------------------------------------
ALTER TYPE ref.otp_purpose ADD VALUE IF NOT EXISTS 'sensitive_action';

-- ---------------------------------------------------------------------
-- 2. Language and display (5.2)
-- ---------------------------------------------------------------------
ALTER TABLE patient.patient ADD COLUMN IF NOT EXISTS text_size text NOT NULL DEFAULT 'normal';
ALTER TABLE patient.patient ADD COLUMN IF NOT EXISTS high_contrast boolean NOT NULL DEFAULT false;
ALTER TABLE patient.patient ADD COLUMN IF NOT EXISTS screen_reader_labels boolean NOT NULL DEFAULT false;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns
                WHERE table_schema = 'patient' AND table_name = 'patient'
                  AND column_name = 'large_text') THEN
        UPDATE patient.patient SET text_size = 'large' WHERE large_text AND text_size = 'normal';
        ALTER TABLE patient.patient DROP COLUMN large_text;
    END IF;
END $$;

ALTER TABLE patient.patient DROP CONSTRAINT IF EXISTS ck_patient_text_size;
ALTER TABLE patient.patient ADD CONSTRAINT ck_patient_text_size
    CHECK (text_size IN ('normal', 'large', 'extra_large'));

-- ---------------------------------------------------------------------
-- 3. Saved addresses (5.3)
-- ---------------------------------------------------------------------
ALTER TABLE patient.address ADD COLUMN IF NOT EXISTS label_name text;

-- Older rows kept a free-text label: keep the kind in label, the words in label_name.
UPDATE patient.address SET label = lower(label) WHERE lower(label) IN ('home', 'work', 'other') AND label <> lower(label);
UPDATE patient.address SET label_name = label, label = 'other' WHERE label NOT IN ('home', 'work', 'other');

ALTER TABLE patient.address DROP CONSTRAINT IF EXISTS ck_address_label;
ALTER TABLE patient.address ADD CONSTRAINT ck_address_label CHECK (label IN ('home', 'work', 'other'));
ALTER TABLE patient.address DROP CONSTRAINT IF EXISTS ck_address_label_name;
ALTER TABLE patient.address ADD CONSTRAINT ck_address_label_name
    CHECK (label_name IS NULL OR char_length(btrim(label_name)) BETWEEN 1 AND 40);
ALTER TABLE patient.address DROP CONSTRAINT IF EXISTS ck_address_default_live;
ALTER TABLE patient.address ADD CONSTRAINT ck_address_default_live
    CHECK (NOT (is_default AND deleted_at IS NOT NULL));

CREATE INDEX IF NOT EXISTS ix_address_patient_live
    ON patient.address (patient_id, created_at) WHERE deleted_at IS NULL;

-- ---------------------------------------------------------------------
-- 4. Notifications (5.4)
-- No row means the defaults below. Order and prescription updates can
-- never be turned off: the service depends on them.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS patient.notification_preference (
    patient_id          uuid PRIMARY KEY REFERENCES patient.patient(id),
    order_updates       text NOT NULL DEFAULT 'whatsapp' CHECK (order_updates IN ('whatsapp', 'app', 'sms')),
    dose_reminders      text NOT NULL DEFAULT 'app'      CHECK (dose_reminders IN ('whatsapp', 'app', 'sms', 'off')),
    refill_reminders    text NOT NULL DEFAULT 'whatsapp' CHECK (refill_reminders IN ('whatsapp', 'app', 'sms', 'off')),
    prescription_status text NOT NULL DEFAULT 'app'      CHECK (prescription_status IN ('whatsapp', 'app', 'sms')),
    health_tips         text NOT NULL DEFAULT 'off'      CHECK (health_tips IN ('whatsapp', 'app', 'sms', 'off')),
    sms_backup          boolean NOT NULL DEFAULT true,
    dnd_fallback        boolean NOT NULL DEFAULT true,
    missed_dose_call    boolean NOT NULL DEFAULT false,
    quiet_from          time NOT NULL DEFAULT '22:00',
    quiet_to            time NOT NULL DEFAULT '07:00',
    updated_by          uuid NOT NULL REFERENCES identity.user_account(id),
    updated_at          timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_notification_quiet_hours CHECK (quiet_from <> quiet_to)
);

DROP TRIGGER IF EXISTS trg_notification_preference_updated ON patient.notification_preference;
CREATE TRIGGER trg_notification_preference_updated BEFORE UPDATE ON patient.notification_preference
    FOR EACH ROW EXECUTE FUNCTION common.set_updated_at();

-- ---------------------------------------------------------------------
-- 5. Privacy and my data (5.5)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS patient.data_request (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    patient_id       uuid NOT NULL REFERENCES patient.patient(id),
    kind             text NOT NULL CHECK (kind IN ('download', 'correction', 'deletion')),
    status           text NOT NULL DEFAULT 'open'
                     CHECK (status IN ('open', 'completed', 'rejected', 'cancelled')),
    details          text CHECK (details IS NULL OR char_length(details) BETWEEN 1 AND 1000),
    requested_by     uuid NOT NULL REFERENCES identity.user_account(id),
    otp_challenge_id uuid REFERENCES identity.otp_challenge(id),
    requested_at     timestamptz NOT NULL DEFAULT now(),
    due_at           timestamptz NOT NULL,
    closed_at        timestamptz,
    closed_by        uuid REFERENCES identity.user_account(id),
    resolution       text CHECK (resolution IS NULL OR char_length(resolution) BETWEEN 1 AND 1000),
    CONSTRAINT ck_data_request_closed CHECK ((status = 'open') = (closed_at IS NULL AND closed_by IS NULL)),
    CONSTRAINT ck_data_request_details CHECK (kind <> 'correction' OR details IS NOT NULL),
    CONSTRAINT ck_data_request_otp CHECK (kind = 'correction' OR otp_challenge_id IS NOT NULL),
    CONSTRAINT ck_data_request_due CHECK (due_at > requested_at)
);

CREATE UNIQUE INDEX IF NOT EXISTS ux_data_request_open
    ON patient.data_request (patient_id, kind) WHERE status = 'open';
CREATE INDEX IF NOT EXISTS ix_data_request_open_due
    ON patient.data_request (due_at) WHERE status = 'open';
CREATE INDEX IF NOT EXISTS ix_data_request_patient
    ON patient.data_request (patient_id, requested_at DESC);

ALTER TABLE patient.account_link ADD COLUMN IF NOT EXISTS revoked_by uuid REFERENCES identity.user_account(id);

-- ---------------------------------------------------------------------
-- 6. Permissions for the admin console
-- ---------------------------------------------------------------------
INSERT INTO identity.permission (code, description) VALUES
    ('compliance.data_request.manage', 'See and complete patients'' download, correction and deletion requests'),
    ('patient.status.manage',          'Suspend a patient''s ordering and lift the suspension')
ON CONFLICT (code) DO NOTHING;

INSERT INTO identity.role_permission (role_code, permission_code) VALUES
    ('compliance', 'compliance.data_request.manage'),
    ('admin',      'compliance.data_request.manage'),
    ('ops',        'patient.status.manage'),
    ('admin',      'patient.status.manage')
ON CONFLICT DO NOTHING;

-- ---------------------------------------------------------------------
-- Descriptions
-- ---------------------------------------------------------------------
COMMENT ON COLUMN patient.patient.text_size IS
    'Text size in the apps and on labels (5.2): normal, large or extra_large.';
COMMENT ON COLUMN patient.patient.high_contrast IS 'Stronger colours and borders in the apps (5.2).';
COMMENT ON COLUMN patient.patient.screen_reader_labels IS
    'Extra labels for TalkBack and VoiceOver (5.2).';
COMMENT ON COLUMN patient.address.label IS 'home, work or other.';
COMMENT ON COLUMN patient.address.label_name IS
    'The patient''s own name for the address, for example "Ravi (son)". Optional.';
COMMENT ON TABLE patient.notification_preference IS
    'Where each kind of message goes (5.4). No row means the defaults. A WhatsApp channel needs the matching WhatsApp consent, and health tips need the marketing consent; without it the message falls back to SMS or app, or is not sent.';
COMMENT ON COLUMN patient.notification_preference.sms_backup IS
    'Send an SMS when a message on the chosen channel is not delivered.';
COMMENT ON COLUMN patient.notification_preference.dnd_fallback IS
    'When Do Not Disturb blocks an SMS, send critical messages (delivery codes, safety alerts) by WhatsApp or app notification.';
COMMENT ON COLUMN patient.notification_preference.missed_dose_call IS
    'A voice call when a dose is missed, for patients without a smartphone.';
COMMENT ON COLUMN patient.notification_preference.quiet_from IS
    'Start of quiet hours, India time. No reminders until quiet_to, except urgent safety messages.';
COMMENT ON TABLE patient.data_request IS
    'A patient''s request to download, correct or delete their data (5.5, DPDP Act 2023). Download and deletion need an OTP. Compliance closes each one; at most one open request of each kind per patient.';
COMMENT ON COLUMN patient.data_request.due_at IS
    'When it should be done: 72 hours for a download (as promised on 5.5), configurable per kind.';
COMMENT ON COLUMN patient.account_link.revoked_by IS
    'Who ended the link: the patient withdrawing a caregiver''s access (5.5), or the caregiver.';

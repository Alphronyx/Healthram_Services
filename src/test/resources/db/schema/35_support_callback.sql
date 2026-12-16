-- =====================================================================
-- 35  Support call-backs (screen 1.9, BR-GAP-039)
-- "We do not deliver to 751003 yet. Our support team has been told and
-- will call you about other ways to get your medicines."
--
-- Each sign-up in an area we do not serve opens a call-back, in the same
-- transaction as the patient, so none is lost. Support works through the
-- open ones, oldest first (admin console, 9.10), and records every call.
-- A call that is not answered keeps it open; after 3 unanswered calls it
-- closes as unreachable. Calls are evidence: never changed or deleted.
-- Re-runnable.
-- =====================================================================

CREATE TABLE IF NOT EXISTS patient.support_callback (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    reason           text NOT NULL CHECK (reason IN ('unserved_pincode')),
    patient_id       uuid NOT NULL REFERENCES patient.patient(id),
    account_id       uuid NOT NULL REFERENCES identity.user_account(id),
    call_mobile_e164 text NOT NULL CHECK (call_mobile_e164 ~ '^\+[1-9][0-9]{7,14}$'),
    language_code    text NOT NULL REFERENCES ref.language(code),
    pincode          char(6) NOT NULL CHECK (pincode ~ '^[1-9][0-9]{5}$'),
    city             text NOT NULL,
    sms_requested    boolean NOT NULL,
    status           text NOT NULL DEFAULT 'open' CHECK (status IN ('open', 'closed')),
    outcome          text CHECK (outcome IN ('reached', 'wrong_number', 'declined', 'unreachable')),
    attempt_count    integer NOT NULL DEFAULT 0 CHECK (attempt_count >= 0),
    last_attempt_at  timestamptz,
    created_at       timestamptz NOT NULL DEFAULT now(),
    closed_at        timestamptz,
    closed_by        uuid REFERENCES identity.user_account(id),
    CONSTRAINT ck_support_callback_closed CHECK (
        (status = 'open' AND outcome IS NULL AND closed_at IS NULL)
        OR (status = 'closed' AND outcome IS NOT NULL AND closed_at IS NOT NULL))
);

-- The work queue: open call-backs, oldest first.
CREATE INDEX IF NOT EXISTS ix_support_callback_open
    ON patient.support_callback (created_at) WHERE status = 'open';
-- One open call-back per patient and reason.
CREATE UNIQUE INDEX IF NOT EXISTS ux_support_callback_open
    ON patient.support_callback (patient_id, reason) WHERE status = 'open';

CREATE TABLE IF NOT EXISTS patient.support_callback_attempt (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    callback_id  uuid NOT NULL REFERENCES patient.support_callback(id),
    outcome      text NOT NULL CHECK (outcome IN ('reached', 'no_answer', 'wrong_number', 'declined')),
    note         text CHECK (note IS NULL OR length(note) BETWEEN 1 AND 1000),
    attempted_by uuid NOT NULL REFERENCES identity.user_account(id),
    attempted_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS ix_support_callback_attempt_callback
    ON patient.support_callback_attempt (callback_id, attempted_at);

DROP TRIGGER IF EXISTS trg_support_callback_attempt_immutable ON patient.support_callback_attempt;
CREATE TRIGGER trg_support_callback_attempt_immutable
    BEFORE UPDATE OR DELETE ON patient.support_callback_attempt
    FOR EACH ROW EXECUTE FUNCTION audit.block_mutation();

INSERT INTO identity.permission (code, description) VALUES
    ('support.callback.manage', 'See the patients to call back and record the calls')
ON CONFLICT (code) DO NOTHING;

INSERT INTO identity.role_permission (role_code, permission_code) VALUES
    ('support', 'support.callback.manage'),
    ('ops', 'support.callback.manage'),
    ('admin', 'support.callback.manage')
ON CONFLICT DO NOTHING;

COMMENT ON TABLE patient.support_callback IS
    'Patients support must call: today, sign-ups in an area not served yet (screen 1.9). Worked oldest first in the admin console.';
COMMENT ON COLUMN patient.support_callback.account_id IS
    'The account that signed up: for a family member, the person who added them.';
COMMENT ON COLUMN patient.support_callback.call_mobile_e164 IS
    'The number to call: the signed-in account''s mobile at sign-up.';
COMMENT ON COLUMN patient.support_callback.language_code IS 'The language to speak, the account''s.';
COMMENT ON COLUMN patient.support_callback.sms_requested IS
    'Whether the patient also asked for an SMS when delivery starts (patient.delivery_waitlist).';
COMMENT ON COLUMN patient.support_callback.outcome IS
    'Set when closed: reached, wrong_number, declined, or unreachable after 3 unanswered calls.';
COMMENT ON TABLE patient.support_callback_attempt IS
    'Every call made for a call-back, with its outcome and who called. Never changed or deleted.';

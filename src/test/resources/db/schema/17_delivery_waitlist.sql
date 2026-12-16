-- =====================================================================
-- 17  Delivery waitlist (screen 1.9, BR-DEL-001, BR-GAP-039)
-- A patient who signs up where we do not deliver yet may tick
-- "Notify me by SMS when delivery starts here". Each tick is a row here.
-- When the PIN code is opened (ref.pincode_service_area.is_serviceable),
-- a scheduled job sends one SMS per row and stamps notified_at.
--
-- The row is also the job's queue: claimed_until is a short lease, so
-- several application instances can run the job without sending twice
-- (FOR UPDATE SKIP LOCKED), and a crash mid-send only delays the message.
--
-- The recipient's mobile and language are copied from the account that
-- ticked the box: for a family member, that is the person who added them.
-- Re-runnable.
-- =====================================================================

CREATE TABLE IF NOT EXISTS patient.delivery_waitlist (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    patient_id      uuid NOT NULL REFERENCES patient.patient(id),
    account_id      uuid NOT NULL REFERENCES identity.user_account(id),
    pincode         char(6) NOT NULL CHECK (pincode ~ '^[1-9][0-9]{5}$'),  -- no FK: may be unknown
    mobile_e164     text NOT NULL CHECK (mobile_e164 ~ '^\+[1-9][0-9]{7,14}$'),
    language_code   text NOT NULL REFERENCES ref.language(code),
    requested_at    timestamptz NOT NULL DEFAULT now(),
    notified_at     timestamptz,
    cancelled_at    timestamptz,
    attempts        smallint NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    next_attempt_at timestamptz NOT NULL DEFAULT now(),
    claimed_until   timestamptz,
    last_error      text,
    CHECK (notified_at IS NULL OR cancelled_at IS NULL)
);

-- One open request per patient and PIN code.
CREATE UNIQUE INDEX IF NOT EXISTS ux_delivery_waitlist_open
    ON patient.delivery_waitlist (patient_id, pincode)
    WHERE notified_at IS NULL AND cancelled_at IS NULL;

-- The job's scan: open requests by PIN code, oldest first.
CREATE INDEX IF NOT EXISTS ix_delivery_waitlist_due
    ON patient.delivery_waitlist (pincode, next_attempt_at)
    WHERE notified_at IS NULL AND cancelled_at IS NULL;

COMMENT ON TABLE patient.delivery_waitlist IS
    'Patients who asked for an SMS when delivery starts in their PIN code (screen 1.9). Also the send queue: claimed_until is the lease of the job instance sending it.';
COMMENT ON COLUMN patient.delivery_waitlist.account_id IS
    'The account that ticked the box; the SMS goes to its mobile, in its language.';
COMMENT ON COLUMN patient.delivery_waitlist.mobile_e164 IS
    'Recipient, copied from the account when the box was ticked.';
COMMENT ON COLUMN patient.delivery_waitlist.attempts IS
    'Send attempts so far; the job gives up after healthram.notification.delivery-waitlist.max-attempts.';

-- Opening and closing PIN codes (admin console).
INSERT INTO identity.permission (code, description) VALUES
    ('ops.service_area.manage', 'Open or close PIN codes for delivery')
ON CONFLICT (code) DO NOTHING;

INSERT INTO identity.role_permission (role_code, permission_code) VALUES
    ('ops', 'ops.service_area.manage'),
    ('admin', 'ops.service_area.manage')
ON CONFLICT DO NOTHING;

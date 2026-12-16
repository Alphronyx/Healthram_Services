-- =====================================================================
-- 28  Support phone number (screens 1.2 and 1.4, BR-ENR-001, BR-GAP-036)
-- "Prefer to sign up by phone? Call 1800-XXX-XXXX and our team will set
-- up your account." The number, and when it is answered, are kept here
-- and changed by ops in the admin console, so that a new number reaches
-- every app at once, without an app release. The apps read it from
-- GET /v1/app-config; with no active row they hide the card.
--
-- No row is seeded: the real number is set by ops before launch, so a
-- made-up number can never reach patients.
-- Re-runnable.
-- =====================================================================

CREATE TABLE IF NOT EXISTS ref.support_contact (
    purpose        text PRIMARY KEY CHECK (purpose IN ('patient_helpline')),
    phone_e164     text NOT NULL CHECK (phone_e164 ~ '^\+[1-9][0-9]{7,14}$'),
    display_number text NOT NULL CHECK (display_number ~ '^[0-9+][0-9 +-]{2,19}$'),
    opens_at       time,
    closes_at      time,
    is_active      boolean NOT NULL DEFAULT true,
    updated_at     timestamptz NOT NULL DEFAULT now(),
    updated_by     uuid REFERENCES identity.user_account(id),
    -- Either both times (answered between them, India time) or neither (24 hours).
    CONSTRAINT ck_support_contact_hours CHECK (
        (opens_at IS NULL AND closes_at IS NULL)
        OR (opens_at IS NOT NULL AND closes_at IS NOT NULL AND opens_at <> closes_at))
);

DROP TRIGGER IF EXISTS trg_support_contact_updated ON ref.support_contact;
CREATE TRIGGER trg_support_contact_updated BEFORE UPDATE ON ref.support_contact
    FOR EACH ROW EXECUTE FUNCTION common.set_updated_at();

COMMENT ON TABLE ref.support_contact IS
    'Phone numbers patients can call (screens 1.2 and 1.4). Changed by ops; read by the apps through GET /v1/app-config.';
COMMENT ON COLUMN ref.support_contact.purpose IS
    'Which line: patient_helpline = sign-up and sign-in help for patients.';
COMMENT ON COLUMN ref.support_contact.phone_e164 IS
    'The number to dial, in E.164 form, for example +9118001234567.';
COMMENT ON COLUMN ref.support_contact.display_number IS
    'The number as shown to patients, for example 1800-123-4567.';
COMMENT ON COLUMN ref.support_contact.opens_at IS
    'When calls are answered from, India time; NULL with closes_at NULL means 24 hours. closes_at before opens_at means the line is open overnight.';
COMMENT ON COLUMN ref.support_contact.is_active IS
    'false hides the number from the apps, for example while it is being changed.';
COMMENT ON COLUMN ref.support_contact.updated_by IS
    'The staff member who last changed it.';

-- Changing it (admin console).
INSERT INTO identity.permission (code, description) VALUES
    ('ops.support_contact.manage', 'Change the support phone number shown to patients')
ON CONFLICT (code) DO NOTHING;

INSERT INTO identity.role_permission (role_code, permission_code) VALUES
    ('ops', 'ops.support_contact.manage'),
    ('admin', 'ops.support_contact.manage')
ON CONFLICT DO NOTHING;

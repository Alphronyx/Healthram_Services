-- =====================================================================
-- 01  Reference data tables and enums
-- =====================================================================

-- Decision 1: consumer (patients, caregivers) and workforce (staff) logins
-- are separate realms with different sign-in rules.
CREATE TYPE ref.realm AS ENUM ('consumer', 'workforce');

CREATE TYPE ref.account_status AS ENUM ('pending', 'active', 'locked', 'disabled');

CREATE TYPE ref.credential_kind AS ENUM ('pin', 'password', 'totp', 'recovery_code');

CREATE TYPE ref.otp_purpose AS ENUM ('sign_in', 'family_consent', 'guardian_consent', 'device_change');

CREATE TYPE ref.gender AS ENUM ('female', 'male', 'other', 'not_stated');

CREATE TYPE ref.enrollment_status AS ENUM
    ('started', 'pending_consent', 'pending_pharmacist', 'active', 'paused', 'closed');

CREATE TYPE ref.pharmacy_status AS ENUM
    ('applied', 'under_review', 'approved', 'active', 'suspended', 'closed');

-- Decision 4: what a caregiver may do for a linked patient. A fixed list.
CREATE TYPE ref.link_scope AS ENUM ('view', 'order', 'manage_consent', 'receive_reminders');

CREATE TABLE ref.language (
    code        text PRIMARY KEY CHECK (code ~ '^[a-z]{2}$'),
    name_en     text NOT NULL,
    name_native text NOT NULL,
    is_active   boolean NOT NULL DEFAULT true
);

CREATE TABLE ref.pincode_service_area (
    pincode              char(6) PRIMARY KEY CHECK (pincode ~ '^[1-9][0-9]{5}$'),
    city                 text NOT NULL,
    state                text NOT NULL,
    is_serviceable       boolean NOT NULL DEFAULT false,
    express_available    boolean NOT NULL DEFAULT false,
    cold_chain_available boolean NOT NULL DEFAULT false,
    updated_at           timestamptz NOT NULL DEFAULT now()
);
CREATE TRIGGER trg_pincode_updated BEFORE UPDATE ON ref.pincode_service_area
    FOR EACH ROW EXECUTE FUNCTION common.set_updated_at();

CREATE TABLE ref.reason_code (
    code                     text PRIMARY KEY,
    category                 text NOT NULL,
    description              text NOT NULL,
    requires_second_approver boolean NOT NULL DEFAULT false,
    is_active                boolean NOT NULL DEFAULT true
);

CREATE TABLE ref.allergen (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name         text NOT NULL UNIQUE,
    kind         text NOT NULL CHECK (kind IN ('drug_class', 'drug', 'food', 'other')),
    parent_id    uuid REFERENCES ref.allergen(id),
    is_confirmed boolean NOT NULL DEFAULT false
);
CREATE INDEX ix_allergen_parent ON ref.allergen(parent_id);

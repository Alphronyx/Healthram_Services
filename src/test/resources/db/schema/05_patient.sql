-- =====================================================================
-- 05  Patient core: patients, guardians, consent ledger, account links,
--     status history, profile (address, allergies, conditions)
-- A PATIENT is "who receives care". A patient may have no account at all
-- (an elderly parent, a child); accounts reach patients through
-- patient.account_link, which always rests on a consent ledger entry.
-- =====================================================================

CREATE SEQUENCE patient.uhid_seq START 24871;

CREATE TABLE patient.patient (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    uhid                text NOT NULL UNIQUE DEFAULT 'HR-' || nextval('patient.uhid_seq'),
    full_name           text NOT NULL,
    date_of_birth       date NOT NULL CHECK (date_of_birth > DATE '1900-01-01'),
    gender              ref.gender NOT NULL DEFAULT 'not_stated',
    mobile_e164         text CHECK (mobile_e164 ~ '^\+[1-9][0-9]{7,14}$'),  -- may be shared or absent
    email               citext,
    language_code       text NOT NULL DEFAULT 'en' REFERENCES ref.language(code),
    enrollment_status   ref.enrollment_status NOT NULL DEFAULT 'started',
    primary_pharmacy_id uuid REFERENCES pharmacy.pharmacy(id),
    assisted_packaging  boolean NOT NULL DEFAULT false,
    large_text          boolean NOT NULL DEFAULT false,
    merged_into_id      uuid REFERENCES patient.patient(id),
    anonymised_at       timestamptz,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now(),
    deleted_at          timestamptz,
    CONSTRAINT ck_not_merged_into_self CHECK (merged_into_id IS NULL OR merged_into_id <> id)
);
CREATE INDEX ix_patient_mobile ON patient.patient(mobile_e164);
CREATE INDEX ix_patient_pharmacy ON patient.patient(primary_pharmacy_id);
CREATE INDEX ix_patient_merged ON patient.patient(merged_into_id);
CREATE TRIGGER trg_patient_updated BEFORE UPDATE ON patient.patient
    FOR EACH ROW EXECUTE FUNCTION common.set_updated_at();

-- Append-only history of enrollment status, written by trigger so the
-- application cannot forget it.
CREATE TABLE patient.status_history (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    patient_id  uuid NOT NULL REFERENCES patient.patient(id),
    from_status ref.enrollment_status,
    to_status   ref.enrollment_status NOT NULL,
    reason      text,
    actor_id    uuid,
    changed_at  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_status_history_patient ON patient.status_history(patient_id, changed_at);
CREATE TRIGGER trg_status_history_append_only BEFORE UPDATE OR DELETE ON patient.status_history
    FOR EACH ROW EXECUTE FUNCTION audit.block_mutation();

CREATE OR REPLACE FUNCTION patient.log_status_change()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'INSERT' OR NEW.enrollment_status IS DISTINCT FROM OLD.enrollment_status THEN
        INSERT INTO patient.status_history(patient_id, from_status, to_status, reason, actor_id)
        VALUES (NEW.id,
                CASE WHEN TG_OP = 'UPDATE' THEN OLD.enrollment_status END,
                NEW.enrollment_status,
                nullif(current_setting('app.reason', true), ''),
                common.current_actor_id());
    END IF;
    RETURN NULL;
END $$;
CREATE TRIGGER trg_patient_status_history AFTER INSERT OR UPDATE OF enrollment_status ON patient.patient
    FOR EACH ROW EXECUTE FUNCTION patient.log_status_change();

-- Guardian of a minor. May have no account: consent is proven by OTP.
CREATE TABLE patient.guardian (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    patient_id       uuid NOT NULL REFERENCES patient.patient(id),
    guardian_name    text NOT NULL,
    relationship     text NOT NULL CHECK (relationship IN ('mother', 'father', 'legal_guardian', 'other')),
    mobile_e164      text NOT NULL CHECK (mobile_e164 ~ '^\+[1-9][0-9]{7,14}$'),
    otp_challenge_id uuid REFERENCES identity.otp_challenge(id),
    verified_at      timestamptz,
    ends_on          date NOT NULL,     -- the patient's 18th birthday; set by trigger
    is_active        boolean NOT NULL DEFAULT true
);
CREATE INDEX ix_guardian_patient ON patient.guardian(patient_id);

CREATE OR REPLACE FUNCTION patient.check_guardian()
RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    dob date;
BEGIN
    SELECT date_of_birth INTO dob FROM patient.patient WHERE id = NEW.patient_id;
    NEW.ends_on := (dob + interval '18 years')::date;
    IF TG_OP = 'INSERT' AND NEW.ends_on <= common.today_ist() THEN
        RAISE EXCEPTION 'Patient % is 18 or older: no guardian may be added', NEW.patient_id
            USING ERRCODE = 'P0001';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_check_guardian BEFORE INSERT OR UPDATE ON patient.guardian
    FOR EACH ROW EXECUTE FUNCTION patient.check_guardian();

-- Append-only consent ledger. Withdrawal is a new row with granted = false.
CREATE TABLE consent.consent_ledger (
    id                   bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    patient_id           uuid NOT NULL REFERENCES patient.patient(id),
    consent_type         text NOT NULL REFERENCES consent.consent_type(code),
    granted              boolean NOT NULL,
    terms_doc_id         uuid REFERENCES consent.legal_document(id),
    privacy_doc_id       uuid REFERENCES consent.legal_document(id),
    given_by_account     uuid REFERENCES identity.user_account(id),
    given_by_guardian_id uuid REFERENCES patient.guardian(id),
    capture_method       text NOT NULL CHECK (capture_method IN ('app_otp', 'web_otp', 'assisted_call', 'paper')),
    evidence_ref         text,
    otp_challenge_id     uuid REFERENCES identity.otp_challenge(id),
    client_ip            inet,
    captured_at          timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_consent_given_by_one CHECK (num_nonnulls(given_by_account, given_by_guardian_id) = 1)
);
CREATE INDEX ix_consent_patient_type ON consent.consent_ledger(patient_id, consent_type, captured_at DESC);
CREATE INDEX ix_consent_account ON consent.consent_ledger(given_by_account);
CREATE INDEX ix_consent_guardian ON consent.consent_ledger(given_by_guardian_id);
CREATE TRIGGER trg_consent_append_only BEFORE UPDATE OR DELETE ON consent.consent_ledger
    FOR EACH ROW EXECUTE FUNCTION audit.block_mutation();

-- The latest decision per patient and consent type.
CREATE VIEW consent.current_consent AS
SELECT DISTINCT ON (patient_id, consent_type)
       patient_id, consent_type, granted, captured_at, id AS ledger_id
  FROM consent.consent_ledger
 ORDER BY patient_id, consent_type, captured_at DESC, id DESC;

-- Who may act for whom. Decision 4: scope is a fixed list, and every link
-- rests on a granted consent for that same patient.
CREATE TABLE patient.account_link (
    id                     uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id             uuid NOT NULL REFERENCES identity.user_account(id),
    patient_id             uuid NOT NULL REFERENCES patient.patient(id),
    relationship           text NOT NULL CHECK (relationship IN
                           ('self', 'son', 'daughter', 'spouse', 'parent', 'sibling', 'other_family', 'carer')),
    is_self                boolean NOT NULL DEFAULT false,
    scope                  ref.link_scope[] NOT NULL CHECK (cardinality(scope) > 0),
    granted_via_consent_id bigint NOT NULL REFERENCES consent.consent_ledger(id),
    granted_at             timestamptz NOT NULL DEFAULT now(),
    revoked_at             timestamptz,
    revoked_reason         text,
    CONSTRAINT ck_self_relationship CHECK (is_self = (relationship = 'self'))
);
CREATE INDEX ix_link_patient ON patient.account_link(patient_id);
CREATE INDEX ix_link_consent ON patient.account_link(granted_via_consent_id);
CREATE UNIQUE INDEX ux_link_live ON patient.account_link(account_id, patient_id) WHERE revoked_at IS NULL;
-- One "self" per patient, and one "self" patient per account.
CREATE UNIQUE INDEX ux_link_self_patient ON patient.account_link(patient_id) WHERE is_self AND revoked_at IS NULL;
CREATE UNIQUE INDEX ux_link_self_account ON patient.account_link(account_id) WHERE is_self AND revoked_at IS NULL;

CREATE OR REPLACE FUNCTION patient.check_account_link()
RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    a_realm   ref.realm;
    c_patient uuid;
    c_granted boolean;
BEGIN
    SELECT realm INTO a_realm FROM identity.user_account WHERE id = NEW.account_id;
    IF a_realm <> 'consumer' THEN
        RAISE EXCEPTION 'Only consumer accounts can be linked to patients (account %)', NEW.account_id
            USING ERRCODE = 'P0001';
    END IF;
    SELECT patient_id, granted INTO c_patient, c_granted
      FROM consent.consent_ledger WHERE id = NEW.granted_via_consent_id;
    IF c_patient <> NEW.patient_id OR NOT c_granted THEN
        RAISE EXCEPTION 'Link needs a granted consent for patient % (ledger row %)',
            NEW.patient_id, NEW.granted_via_consent_id USING ERRCODE = 'P0001';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_check_account_link BEFORE INSERT OR UPDATE ON patient.account_link
    FOR EACH ROW EXECUTE FUNCTION patient.check_account_link();

-- Profile -------------------------------------------------------------

CREATE TABLE patient.address (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    patient_id       uuid NOT NULL REFERENCES patient.patient(id),
    label            text NOT NULL,
    recipient_name   text NOT NULL,
    recipient_mobile text NOT NULL CHECK (recipient_mobile ~ '^\+[1-9][0-9]{7,14}$'),
    line1            text NOT NULL,
    area             text,
    landmark         text,
    city             text NOT NULL,
    state            text NOT NULL,
    pincode          char(6) NOT NULL CHECK (pincode ~ '^[1-9][0-9]{5}$'),  -- no FK: may be unserved
    is_default       boolean NOT NULL DEFAULT false,
    created_at       timestamptz NOT NULL DEFAULT now(),
    updated_at       timestamptz NOT NULL DEFAULT now(),
    deleted_at       timestamptz
);
CREATE INDEX ix_address_patient ON patient.address(patient_id);
CREATE UNIQUE INDEX ux_address_default ON patient.address(patient_id) WHERE is_default AND deleted_at IS NULL;
CREATE TRIGGER trg_address_updated BEFORE UPDATE ON patient.address
    FOR EACH ROW EXECUTE FUNCTION common.set_updated_at();

CREATE TABLE patient.allergy_declaration (
    patient_id    uuid PRIMARY KEY REFERENCES patient.patient(id),
    has_allergies text NOT NULL CHECK (has_allergies IN ('yes', 'no', 'unsure')),
    declared_at   timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE patient.allergy (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    patient_id   uuid NOT NULL REFERENCES patient.patient(id),
    allergen_id  uuid REFERENCES ref.allergen(id),
    free_text    text,
    reaction     text,
    verification text NOT NULL DEFAULT 'patient_reported'
                 CHECK (verification IN ('patient_reported', 'pharmacist_verified', 'refuted')),
    verified_by  uuid REFERENCES identity.user_account(id),
    verified_at  timestamptz,
    created_at   timestamptz NOT NULL DEFAULT now(),
    removed_at   timestamptz,
    CONSTRAINT ck_allergy_what CHECK (num_nonnulls(allergen_id, free_text) >= 1)
);
CREATE INDEX ix_allergy_patient ON patient.allergy(patient_id);
CREATE INDEX ix_allergy_allergen ON patient.allergy(allergen_id);

CREATE TABLE patient.condition (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    patient_id   uuid NOT NULL REFERENCES patient.patient(id),
    description  text NOT NULL,
    icd10_code   text CHECK (icd10_code ~ '^[A-Z][0-9]{2}(\.[0-9A-Z]{1,4})?$'),
    verification text NOT NULL DEFAULT 'patient_reported'
                 CHECK (verification IN ('patient_reported', 'pharmacist_verified', 'refuted')),
    verified_by  uuid REFERENCES identity.user_account(id),
    verified_at  timestamptz,
    created_at   timestamptz NOT NULL DEFAULT now(),
    removed_at   timestamptz
);
CREATE INDEX ix_condition_patient ON patient.condition(patient_id);

-- =====================================================================
-- 04  Pharmacy shell: partner pharmacies, their staff, and pharmacists
-- Created before patients because patient.primary_pharmacy_id points here.
-- =====================================================================

CREATE SEQUENCE pharmacy.pharmacy_code_seq START 101;

CREATE TABLE pharmacy.pharmacy (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    pharmacy_code       text NOT NULL UNIQUE DEFAULT 'PH-' || nextval('pharmacy.pharmacy_code_seq'),
    name                text NOT NULL,
    owner_name          text NOT NULL,
    mobile_e164         text NOT NULL CHECK (mobile_e164 ~ '^\+[1-9][0-9]{7,14}$'),
    email               citext,
    address_line        text NOT NULL,
    city                text NOT NULL,
    state               text NOT NULL,
    pincode             char(6) NOT NULL REFERENCES ref.pincode_service_area(pincode),
    status              ref.pharmacy_status NOT NULL DEFAULT 'applied',
    drug_licence_no     text,
    drug_licence_expiry date,
    gstin               text CHECK (gstin ~ '^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$'),
    approved_by         uuid REFERENCES identity.user_account(id),
    approved_at         timestamptz,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now(),
    -- BR-NET-002: no go-live without approval, licence and GSTIN.
    CONSTRAINT ck_pharmacy_active_ready CHECK (
        status <> 'active'
        OR (approved_at IS NOT NULL AND approved_by IS NOT NULL
            AND drug_licence_no IS NOT NULL AND drug_licence_expiry IS NOT NULL
            AND gstin IS NOT NULL))
);
CREATE INDEX ix_pharmacy_pincode ON pharmacy.pharmacy(pincode);
CREATE INDEX ix_pharmacy_status ON pharmacy.pharmacy(status);
CREATE TRIGGER trg_pharmacy_updated BEFORE UPDATE ON pharmacy.pharmacy
    FOR EACH ROW EXECUTE FUNCTION common.set_updated_at();

-- Who works at which pharmacy (owner, counter staff, delivery staff).
CREATE TABLE pharmacy.staff (
    pharmacy_id uuid NOT NULL REFERENCES pharmacy.pharmacy(id),
    user_id     uuid NOT NULL REFERENCES identity.user_account(id),
    staff_role  text NOT NULL CHECK (staff_role IN ('owner', 'pharmacist', 'counter', 'delivery')),
    is_active   boolean NOT NULL DEFAULT true,
    joined_at   timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (pharmacy_id, user_id)
);
CREATE INDEX ix_staff_user ON pharmacy.staff(user_id);

-- Decision 2: a pharmacist's registration belongs to the person.
-- pharmacy_id is NULL for HealthRam's own reviewing pharmacists.
CREATE TABLE pharmacy.pharmacist (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             uuid NOT NULL UNIQUE REFERENCES identity.user_account(id),
    pharmacy_id         uuid REFERENCES pharmacy.pharmacy(id),
    full_name           text NOT NULL,
    council             text NOT NULL,          -- e.g. Odisha State Pharmacy Council
    registration_no     text NOT NULL,
    registration_expiry date NOT NULL,
    is_supervising      boolean NOT NULL DEFAULT false,
    UNIQUE (council, registration_no),
    CONSTRAINT ck_supervising_needs_pharmacy CHECK (NOT is_supervising OR pharmacy_id IS NOT NULL)
);
CREATE INDEX ix_pharmacist_pharmacy ON pharmacy.pharmacist(pharmacy_id);

-- Now the pharmacy exists, user_role.pharmacy_id can point at it.
ALTER TABLE identity.user_role
    ADD CONSTRAINT fk_user_role_pharmacy FOREIGN KEY (pharmacy_id) REFERENCES pharmacy.pharmacy(id);

-- =============================================================================
-- HealthRam – Initial Schema Migration  V1
-- Applied to: all non-local profiles (Flyway-managed)
-- Schema: healthram
-- =============================================================================

CREATE SCHEMA IF NOT EXISTS healthram;

-- ── Patients ──────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS healthram.patients (
    id                          UUID        DEFAULT gen_random_uuid() PRIMARY KEY,
    mobile_number               VARCHAR(15) NOT NULL UNIQUE,
    full_name                   VARCHAR(200),
    date_of_birth               DATE,
    gender                      VARCHAR(20),
    email                       VARCHAR(200),
    status                      VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    language_preference         VARCHAR(10)          DEFAULT 'en',
    is_pregnant_or_breastfeeding BOOLEAN,
    is_whatsapp_opted           BOOLEAN              DEFAULT TRUE,
    is_marketing_opted          BOOLEAN              DEFAULT FALSE,
    is_profile_complete         BOOLEAN              DEFAULT FALSE,
    created_at                  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at                  TIMESTAMPTZ,
    created_by                  VARCHAR(100),
    updated_by                  VARCHAR(100)
);

CREATE INDEX IF NOT EXISTS idx_patients_mobile_number ON healthram.patients (mobile_number);
CREATE INDEX IF NOT EXISTS idx_patients_status        ON healthram.patients (status);

-- ── Patient Addresses ──────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS healthram.patient_addresses (
    id                  UUID        DEFAULT gen_random_uuid() PRIMARY KEY,
    patient_id          UUID        NOT NULL,
    address_type        VARCHAR(20) NOT NULL DEFAULT 'HOME',
    house_flat_building VARCHAR(300) NOT NULL,
    area_street         VARCHAR(300) NOT NULL,
    landmark            VARCHAR(200),
    pin_code            VARCHAR(10) NOT NULL,
    city                VARCHAR(100) NOT NULL,
    state               VARCHAR(100) NOT NULL,
    is_default          BOOLEAN     DEFAULT FALSE,
    is_serviceable      BOOLEAN     DEFAULT TRUE,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ,
    created_by          VARCHAR(100),
    updated_by          VARCHAR(100),
    CONSTRAINT fk_patient_addresses_patients FOREIGN KEY (patient_id) REFERENCES healthram.patients (id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_patient_addresses_patient_id ON healthram.patient_addresses (patient_id);

-- ── Medicines ─────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS healthram.medicines (
    id                       UUID          DEFAULT gen_random_uuid() PRIMARY KEY,
    name                     VARCHAR(300)  NOT NULL,
    generic_name             VARCHAR(300),
    strength                 VARCHAR(50),
    form                     VARCHAR(50),
    mrp                      NUMERIC(10,2),
    is_active                BOOLEAN       DEFAULT TRUE,
    is_prescription_required BOOLEAN       DEFAULT TRUE,
    created_at               TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at               TIMESTAMPTZ,
    created_by               VARCHAR(100),
    updated_by               VARCHAR(100)
);

CREATE INDEX IF NOT EXISTS idx_medicines_name ON healthram.medicines USING gin(to_tsvector('english', name));

-- ── Pharmacies ────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS healthram.pharmacies (
    id                  UUID         DEFAULT gen_random_uuid() PRIMARY KEY,
    name                VARCHAR(300) NOT NULL,
    owner_name          VARCHAR(200),
    mobile_number       VARCHAR(15),
    address             VARCHAR(500),
    pin_code            VARCHAR(10),
    status              VARCHAR(30)  NOT NULL DEFAULT 'PENDING_REVIEW',
    drug_licence_number VARCHAR(100),
    gstin               VARCHAR(20),
    accept_rate         DOUBLE PRECISION,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ,
    created_by          VARCHAR(100),
    updated_by          VARCHAR(100)
);

CREATE INDEX IF NOT EXISTS idx_pharmacies_pin_code_status ON healthram.pharmacies (pin_code, status);

-- ── Prescriptions ─────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS healthram.prescriptions (
    id               UUID        DEFAULT gen_random_uuid() PRIMARY KEY,
    patient_id       UUID        NOT NULL,
    status           VARCHAR(30) NOT NULL DEFAULT 'UPLOADED',
    s3_object_key    VARCHAR(500),
    doctor_name      VARCHAR(200),
    valid_until      DATE,
    refills_allowed  INTEGER,
    refills_used     INTEGER     DEFAULT 0,
    reference_number VARCHAR(50),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ,
    created_by       VARCHAR(100),
    updated_by       VARCHAR(100),
    CONSTRAINT fk_prescriptions_patients FOREIGN KEY (patient_id) REFERENCES healthram.patients (id)
);

CREATE INDEX IF NOT EXISTS idx_prescriptions_patient_id ON healthram.prescriptions (patient_id);
CREATE INDEX IF NOT EXISTS idx_prescriptions_status     ON healthram.prescriptions (status);

-- ── Orders ───────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS healthram.orders (
    id              UUID          DEFAULT gen_random_uuid() PRIMARY KEY,
    order_number    VARCHAR(20)   NOT NULL UNIQUE,
    patient_id      UUID          NOT NULL,
    pharmacy_id     UUID,
    prescription_id UUID,
    status          VARCHAR(30)   NOT NULL DEFAULT 'PLACED',
    payment_method  VARCHAR(30)   NOT NULL,
    payment_status  VARCHAR(30)   NOT NULL DEFAULT 'PENDING',
    total_amount    NUMERIC(10,2),
    discount_amount NUMERIC(10,2) DEFAULT 0,
    delivery_charge NUMERIC(10,2) DEFAULT 0,
    gst_amount      NUMERIC(10,2),
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ,
    created_by      VARCHAR(100),
    updated_by      VARCHAR(100),
    CONSTRAINT fk_orders_patients FOREIGN KEY (patient_id) REFERENCES healthram.patients (id)
);

CREATE INDEX IF NOT EXISTS idx_orders_patient_id ON healthram.orders (patient_id);
CREATE INDEX IF NOT EXISTS idx_orders_status     ON healthram.orders (status);

-- ── Order Items ───────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS healthram.order_items (
    id            UUID          DEFAULT gen_random_uuid() PRIMARY KEY,
    order_id      UUID          NOT NULL,
    medicine_id   UUID          NOT NULL,
    medicine_name VARCHAR(200)  NOT NULL,
    quantity      INTEGER       NOT NULL,
    unit_price    NUMERIC(10,2) NOT NULL,
    total_price   NUMERIC(10,2) NOT NULL,
    is_delivered  BOOLEAN       DEFAULT FALSE,
    created_at    TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ,
    created_by    VARCHAR(100),
    updated_by    VARCHAR(100),
    CONSTRAINT fk_order_items_orders FOREIGN KEY (order_id) REFERENCES healthram.orders (id) ON DELETE CASCADE
);

-- ── Deliveries ────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS healthram.deliveries (
    id                   UUID        DEFAULT gen_random_uuid() PRIMARY KEY,
    order_id             UUID        NOT NULL UNIQUE,
    otp                  VARCHAR(4),
    is_otp_verified      BOOLEAN     DEFAULT FALSE,
    verified_at          TIMESTAMPTZ,
    delivery_person_name VARCHAR(200),
    tracking_number      VARCHAR(100),
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ,
    created_by           VARCHAR(100),
    updated_by           VARCHAR(100),
    CONSTRAINT fk_deliveries_orders FOREIGN KEY (order_id) REFERENCES healthram.orders (id)
);

-- ── Invoices ──────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS healthram.invoices (
    id             UUID          DEFAULT gen_random_uuid() PRIMARY KEY,
    invoice_number VARCHAR(50)   NOT NULL UNIQUE,
    order_id       UUID          NOT NULL,
    patient_id     UUID          NOT NULL,
    pharmacy_id    UUID,
    taxable_value  NUMERIC(10,2),
    cgst_amount    NUMERIC(10,2),
    sgst_amount    NUMERIC(10,2),
    total_amount   NUMERIC(10,2),
    s3_pdf_key     VARCHAR(500),
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMPTZ,
    created_by     VARCHAR(100),
    updated_by     VARCHAR(100),
    CONSTRAINT fk_invoices_orders   FOREIGN KEY (order_id)   REFERENCES healthram.orders (id),
    CONSTRAINT fk_invoices_patients FOREIGN KEY (patient_id) REFERENCES healthram.patients (id)
);

-- ── Dose Schedules ────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS healthram.dose_schedules (
    id            UUID        DEFAULT gen_random_uuid() PRIMARY KEY,
    patient_id    UUID        NOT NULL,
    medicine_id   UUID        NOT NULL,
    medicine_name VARCHAR(300) NOT NULL,
    reminder_time TIME,
    is_active     BOOLEAN     DEFAULT TRUE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ,
    created_by    VARCHAR(100),
    updated_by    VARCHAR(100),
    CONSTRAINT fk_dose_schedules_patients FOREIGN KEY (patient_id) REFERENCES healthram.patients (id)
);

CREATE INDEX IF NOT EXISTS idx_dose_schedules_patient_id ON healthram.dose_schedules (patient_id);

-- ── Support Tickets ───────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS healthram.support_tickets (
    id             UUID        DEFAULT gen_random_uuid() PRIMARY KEY,
    ticket_number  VARCHAR(20) NOT NULL UNIQUE,
    patient_id     UUID        NOT NULL,
    order_id       UUID,
    category       VARCHAR(30) NOT NULL,
    status         VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    description    TEXT,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMPTZ,
    created_by     VARCHAR(100),
    updated_by     VARCHAR(100),
    CONSTRAINT fk_support_tickets_patients FOREIGN KEY (patient_id) REFERENCES healthram.patients (id)
);

CREATE INDEX IF NOT EXISTS idx_support_tickets_patient_id ON healthram.support_tickets (patient_id);

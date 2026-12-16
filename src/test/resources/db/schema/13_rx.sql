-- =====================================================================
-- 13  Prescriptions: intake, OCR pipeline, pharmacist review, decisions,
--     vault and access log.
-- Runs after 12_catalog.sql. Names used by 95_after_full_schema_standards.sql
-- are kept: rx.prescriber(full_name, registration_no, clinic_name),
-- rx.prescription(reference_no, prescriber_id), rx.prescription_line(prescription_id).
--
-- Principles
--  * OCR output is evidence, never truth: rx.extracted_field is immutable;
--    only pharmacist-confirmed rx.prescription_line rows drive orders.
--  * Status changes are checked against ref.rx_status_transition and logged
--    by trigger, so no code path can skip them.
--  * Decisions, status history, OCR results and access are append-only.
--  * Files live in S3; the database keeps keys, hashes and metadata only.
--    The full OCR text is not stored here (data minimisation).
-- BRD: BR-RX-001..007, BR-GAP-001, BR-GAP-044, BR-CMP-002/006/008, BR-CAT-007.
-- =====================================================================

CREATE SCHEMA IF NOT EXISTS rx;

CREATE TYPE ref.rx_status AS ENUM (
    'draft',                     -- created, files not yet submitted
    'received',                  -- files stored and checked
    'ocr_processing',            -- OCR running
    'in_queue',                  -- waiting for a pharmacist
    'in_review',                 -- claimed by a pharmacist
    'awaiting_second_approval',  -- override waiting for the clinical lead (MVP1B)
    'clarification_needed',      -- waiting for the patient or the doctor
    'verified',                  -- approved; in the vault
    'needs_attention',           -- rejected, with a reason the patient sees
    'under_compliance_review',   -- reported as suspicious
    'duplicate',                 -- same as another prescription; kept for the record
    'cancelled');                -- withdrawn by the patient before review

-- Expired and used-up are NOT statuses: they follow from valid_until and
-- refills_used, so no nightly job has to flip rows. See rx.v_vault.

CREATE TYPE ref.rx_line_status AS ENUM (
    'suggested',   -- from OCR, not confirmed
    'confirmed',   -- confirmed as prescribed
    'limited',     -- confirmed, quantity or days reduced to the limit
    'overridden',  -- confirmed above the limit by override (MVP1B)
    'removed',     -- removed by the pharmacist
    'replaced',    -- superseded by a later prescription
    'stopped');    -- stopped by the patient or doctor

CREATE TYPE ref.rx_decision_type AS ENUM (
    'approve', 'approve_with_limit', 'override', 'second_approval', 'second_approval_declined',
    'clarify', 'reject', 'report_suspicious', 'merge_duplicate');

-- Allowed status moves. The trigger below refuses anything else.
CREATE TABLE ref.rx_status_transition (
    from_status ref.rx_status NOT NULL,
    to_status   ref.rx_status NOT NULL,
    PRIMARY KEY (from_status, to_status)
);

-- ---------------------------------------------------------------------
-- Prescribers (doctors). Created or matched by the pharmacist on review.
-- ---------------------------------------------------------------------
CREATE TABLE rx.prescriber (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    full_name       text NOT NULL,
    registration_no text NOT NULL,
    council         text,                      -- e.g. Odisha Council of Medical Registration
    clinic_name     text,
    clinic_address  text,                      -- needed by the Schedule H1 register
    mobile_e164     text CHECK (mobile_e164 ~ '^\+[1-9][0-9]{7,14}$'),   -- for "ask the doctor" (7.4)
    speciality      text,
    hpr_id          text CHECK (hpr_id ~ '^[A-Za-z0-9.@_-]{6,64}$'),
    hpr_verified_at timestamptz,
    nmr_verified_at timestamptz,               -- National Medical Register check (MVP2)
    created_by      uuid REFERENCES identity.user_account(id),
    created_at      timestamptz NOT NULL DEFAULT now(),
    updated_at      timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_prescriber_council_reg ON rx.prescriber (council, registration_no) WHERE council IS NOT NULL;
CREATE UNIQUE INDEX ux_prescriber_hpr ON rx.prescriber (hpr_id) WHERE hpr_id IS NOT NULL;
CREATE INDEX ix_prescriber_reg_key ON rx.prescriber (common.match_key(registration_no));
CREATE INDEX ix_prescriber_name_trgm ON rx.prescriber USING gin (common.match_key(full_name) gin_trgm_ops);
CREATE TRIGGER trg_prescriber_updated BEFORE UPDATE ON rx.prescriber
    FOR EACH ROW EXECUTE FUNCTION common.set_updated_at();

-- ---------------------------------------------------------------------
-- Prescription (the aggregate root)
-- ---------------------------------------------------------------------
CREATE SEQUENCE rx.reference_seq START 55001;

CREATE TABLE rx.prescription (
    id                       uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    reference_no             text NOT NULL UNIQUE DEFAULT 'RX-' || nextval('rx.reference_seq'),
    patient_id               uuid NOT NULL REFERENCES patient.patient(id),
    channel                  text NOT NULL CHECK (channel IN ('app', 'web', 'whatsapp', 'support')),
    external_ref             text CHECK (external_ref ~ '^[A-Z]{2}-[0-9]{4,12}$'),   -- WA-30418
    uploaded_by              uuid REFERENCES identity.user_account(id),               -- NULL only for WhatsApp
    status                   ref.rx_status NOT NULL DEFAULT 'draft',
    patient_note             text CHECK (length(patient_note) <= 1000),
    sent_despite_old_warning boolean NOT NULL DEFAULT false,                          -- 2.11 "Send it anyway"
    submitted_at             timestamptz,
    -- What OCR read (suggestions) ...
    ocr_status               text NOT NULL DEFAULT 'not_started'
                             CHECK (ocr_status IN ('not_started', 'running', 'done', 'partial', 'failed', 'disabled')),
    date_read                date,
    date_read_confidence     numeric(5,2) CHECK (date_read_confidence BETWEEN 0 AND 100),
    lines_detected           smallint CHECK (lines_detected >= 0),
    -- ... and what the pharmacist confirmed.
    prescriber_id            uuid REFERENCES rx.prescriber(id),
    prescription_date        date,
    signature_present        boolean,
    -- Review
    claimed_by               uuid REFERENCES identity.user_account(id),
    claimed_until            timestamptz,
    -- Outcome
    rule_set_id              uuid REFERENCES catalog.rule_set(id),
    verified_by              uuid REFERENCES identity.user_account(id),
    verified_at              timestamptz,
    valid_until              date,              -- earliest valid_until of its active lines
    duplicate_of_id          uuid REFERENCES rx.prescription(id),
    version                  bigint NOT NULL DEFAULT 0,   -- optimistic locking (JPA @Version)
    created_at               timestamptz NOT NULL DEFAULT now(),
    updated_at               timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_rx_uploader CHECK (channel = 'whatsapp' OR uploaded_by IS NOT NULL),
    CONSTRAINT ck_rx_whatsapp_ref CHECK (channel <> 'whatsapp' OR external_ref IS NOT NULL),
    CONSTRAINT ck_rx_submitted CHECK (status IN ('draft', 'cancelled') OR submitted_at IS NOT NULL),
    CONSTRAINT ck_rx_claim_pair CHECK ((claimed_by IS NULL) = (claimed_until IS NULL)),
    CONSTRAINT ck_rx_claim_only_in_review CHECK (claimed_by IS NULL OR status IN ('in_review', 'awaiting_second_approval')),
    CONSTRAINT ck_rx_verified CHECK (status <> 'verified' OR (
        verified_by IS NOT NULL AND verified_at IS NOT NULL AND rule_set_id IS NOT NULL
        AND prescriber_id IS NOT NULL AND prescription_date IS NOT NULL AND valid_until IS NOT NULL)),
    CONSTRAINT ck_rx_duplicate CHECK ((status = 'duplicate') = (duplicate_of_id IS NOT NULL)),
    CONSTRAINT ck_rx_not_duplicate_of_self CHECK (duplicate_of_id <> id),
    CONSTRAINT ck_rx_valid_after_date CHECK (valid_until IS NULL OR prescription_date IS NULL OR valid_until >= prescription_date)
);
CREATE INDEX ix_rx_patient ON rx.prescription (patient_id, created_at DESC);
-- The pharmacist queue: oldest first among the open ones.
CREATE INDEX ix_rx_queue ON rx.prescription (submitted_at) WHERE status IN ('in_queue', 'in_review');
CREATE INDEX ix_rx_claimed_by ON rx.prescription (claimed_by) WHERE claimed_by IS NOT NULL;
CREATE INDEX ix_rx_prescriber ON rx.prescription (prescriber_id);
CREATE INDEX ix_rx_duplicate_of ON rx.prescription (duplicate_of_id) WHERE duplicate_of_id IS NOT NULL;
CREATE INDEX ix_rx_rule_set ON rx.prescription (rule_set_id);
CREATE UNIQUE INDEX ux_rx_external_ref ON rx.prescription (channel, external_ref) WHERE external_ref IS NOT NULL;
CREATE TRIGGER trg_rx_updated BEFORE UPDATE ON rx.prescription
    FOR EACH ROW EXECUTE FUNCTION common.set_updated_at();

-- Status transitions are enforced here, not only in the application.
CREATE OR REPLACE FUNCTION rx.check_status_transition()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.status IS DISTINCT FROM OLD.status AND NOT EXISTS (
           SELECT 1 FROM ref.rx_status_transition
            WHERE from_status = OLD.status AND to_status = NEW.status) THEN
        RAISE EXCEPTION 'Prescription %: status % -> % is not allowed', OLD.reference_no, OLD.status, NEW.status
            USING ERRCODE = 'P0001';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_rx_status_transition BEFORE UPDATE OF status ON rx.prescription
    FOR EACH ROW EXECUTE FUNCTION rx.check_status_transition();

-- Append-only status history, written by trigger (same pattern as patient.status_history).
CREATE TABLE rx.status_history (
    id              bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    prescription_id uuid NOT NULL REFERENCES rx.prescription(id),
    from_status     ref.rx_status,
    to_status       ref.rx_status NOT NULL,
    reason          text,
    actor_id        uuid,
    changed_at      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_rx_status_history ON rx.status_history (prescription_id, changed_at);
CREATE TRIGGER trg_rx_status_history_append_only BEFORE UPDATE OR DELETE ON rx.status_history
    FOR EACH ROW EXECUTE FUNCTION audit.block_mutation();

CREATE OR REPLACE FUNCTION rx.log_status_change()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'INSERT' OR NEW.status IS DISTINCT FROM OLD.status THEN
        INSERT INTO rx.status_history (prescription_id, from_status, to_status, reason, actor_id)
        VALUES (NEW.id,
                CASE WHEN TG_OP = 'UPDATE' THEN OLD.status END,
                NEW.status,
                nullif(current_setting('app.reason', true), ''),
                common.current_actor_id());
    END IF;
    RETURN NULL;
END $$;
CREATE TRIGGER trg_rx_status_history AFTER INSERT OR UPDATE OF status ON rx.prescription
    FOR EACH ROW EXECUTE FUNCTION rx.log_status_change();

-- ---------------------------------------------------------------------
-- Documents: each uploaded file (image or PDF). Uploads land in a
-- quarantine key; after type, size, malware and metadata checks the
-- clean copy gets its storage_key. A clearer photo sent for a
-- clarification is a new row that supersedes the old one.
-- ---------------------------------------------------------------------
CREATE TABLE rx.document (
    id                 uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    prescription_id    uuid NOT NULL REFERENCES rx.prescription(id),
    seq                smallint NOT NULL CHECK (seq > 0),          -- order within the prescription
    purpose            text NOT NULL DEFAULT 'prescription' CHECK (purpose IN ('prescription', 'clarification')),
    supersedes_id      uuid REFERENCES rx.document(id),
    quarantine_key     text NOT NULL UNIQUE,
    storage_key        text UNIQUE,
    mime_type          text NOT NULL CHECK (mime_type IN ('image/jpeg', 'image/png', 'application/pdf')),
    size_bytes         int CHECK (size_bytes BETWEEN 1 AND 10485760),   -- 10 MB (2.2, 6.9)
    sha256             bytea CHECK (octet_length(sha256) = 32),
    page_count         smallint CHECK (page_count BETWEEN 1 AND 20),
    upload_status      text NOT NULL DEFAULT 'awaiting_upload'
                       CHECK (upload_status IN ('awaiting_upload', 'validating', 'stored', 'rejected')),
    rejection_reason   text CHECK (rejection_reason IN ('wrong_type', 'too_large', 'malware', 'unreadable', 'expired_upload')),
    malware_scan       text NOT NULL DEFAULT 'pending' CHECK (malware_scan IN ('pending', 'clean', 'infected', 'skipped')),
    metadata_stripped  boolean NOT NULL DEFAULT false,              -- EXIF/GPS removed
    quality            jsonb,                                       -- device-side checks (sharpness, corners)
    uploaded_by        uuid REFERENCES identity.user_account(id),
    created_at         timestamptz NOT NULL DEFAULT now(),
    stored_at          timestamptz,
    CONSTRAINT ux_document_seq UNIQUE (prescription_id, seq),
    CONSTRAINT ck_document_not_self CHECK (supersedes_id <> id),
    CONSTRAINT ck_document_stored CHECK (upload_status <> 'stored' OR (
        storage_key IS NOT NULL AND sha256 IS NOT NULL AND size_bytes IS NOT NULL AND page_count IS NOT NULL
        AND stored_at IS NOT NULL AND metadata_stripped AND malware_scan IN ('clean', 'skipped'))),
    CONSTRAINT ck_document_rejected CHECK ((upload_status = 'rejected') = (rejection_reason IS NOT NULL))
);
CREATE INDEX ix_document_prescription ON rx.document (prescription_id);
CREATE INDEX ix_document_sha256 ON rx.document (sha256) WHERE sha256 IS NOT NULL;   -- exact duplicate and reuse detection
CREATE INDEX ix_document_pending ON rx.document (created_at) WHERE upload_status IN ('awaiting_upload', 'validating');

-- ---------------------------------------------------------------------
-- OCR work queue. Workers take jobs with FOR UPDATE SKIP LOCKED; the job
-- is in the same database transaction as the upload, so no event is lost
-- and no broker is needed at pilot volume.
-- ---------------------------------------------------------------------
CREATE TABLE rx.ocr_job (
    id              bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    document_id     uuid NOT NULL REFERENCES rx.document(id),
    status          text NOT NULL DEFAULT 'queued'
                    CHECK (status IN ('queued', 'running', 'succeeded', 'failed', 'dead', 'cancelled')),
    attempts        smallint NOT NULL DEFAULT 0,
    max_attempts    smallint NOT NULL DEFAULT 5 CHECK (max_attempts > 0),
    run_after       timestamptz NOT NULL DEFAULT now(),
    locked_by       text,
    locked_until    timestamptz,
    last_error_code text,                 -- engine/category code only; never OCR text
    last_error_at   timestamptz,
    created_at      timestamptz NOT NULL DEFAULT now(),
    finished_at     timestamptz,
    CONSTRAINT ck_job_attempts CHECK (attempts BETWEEN 0 AND max_attempts),
    CONSTRAINT ck_job_lock CHECK ((locked_by IS NULL) = (locked_until IS NULL)),
    CONSTRAINT ck_job_finished CHECK ((status IN ('succeeded', 'dead', 'cancelled')) = (finished_at IS NOT NULL))
);
CREATE INDEX ix_ocr_job_ready ON rx.ocr_job (run_after) WHERE status IN ('queued', 'failed');
CREATE INDEX ix_ocr_job_stuck ON rx.ocr_job (locked_until) WHERE status = 'running';
CREATE UNIQUE INDEX ux_ocr_job_live ON rx.ocr_job (document_id) WHERE status IN ('queued', 'running', 'failed');

-- One OCR read of one page. The raw engine response is stored in S3.
-- A page is billed once: only one successful result per page.
CREATE TABLE rx.ocr_result (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    document_id     uuid NOT NULL REFERENCES rx.document(id),
    page_no         smallint NOT NULL CHECK (page_no > 0),
    job_id          bigint REFERENCES rx.ocr_job(id),     -- NULL for the synchronous first-page read (2.3)
    engine          text NOT NULL,                         -- google_vision, textract, fake ...
    engine_version  text,
    feature         text NOT NULL,                         -- DOCUMENT_TEXT_DETECTION
    status          text NOT NULL CHECK (status IN ('succeeded', 'failed')),
    error_code      text,
    raw_storage_key text,
    page_width      int CHECK (page_width > 0),
    page_height     int CHECK (page_height > 0),
    mean_confidence numeric(5,2) CHECK (mean_confidence BETWEEN 0 AND 100),
    word_count      int CHECK (word_count >= 0),
    cost_units      smallint NOT NULL DEFAULT 1 CHECK (cost_units >= 0),
    duration_ms     int CHECK (duration_ms >= 0),
    created_at      timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_ocr_succeeded CHECK (status <> 'succeeded' OR raw_storage_key IS NOT NULL),
    CONSTRAINT ck_ocr_failed CHECK ((status = 'failed') = (error_code IS NOT NULL))
);
CREATE INDEX ix_ocr_result_document ON rx.ocr_result (document_id, page_no);
CREATE UNIQUE INDEX ux_ocr_result_page_once ON rx.ocr_result (document_id, page_no) WHERE status = 'succeeded';
CREATE TRIGGER trg_ocr_result_append_only BEFORE UPDATE OR DELETE ON rx.ocr_result
    FOR EACH ROW EXECUTE FUNCTION audit.block_mutation();

-- Structured suggestions parsed from OCR text. Immutable evidence: the
-- pharmacist's final values live on rx.prescription_line, so OCR accuracy
-- can be measured field by field (OCR value vs confirmed value).
CREATE TABLE rx.extracted_field (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    prescription_id  uuid NOT NULL REFERENCES rx.prescription(id),
    ocr_result_id    uuid NOT NULL REFERENCES rx.ocr_result(id),
    parser_version   text NOT NULL,
    field_type       text NOT NULL CHECK (field_type IN (
                         'prescription_date', 'prescriber_name', 'prescriber_registration', 'clinic_name',
                         'patient_name', 'patient_age', 'patient_sex', 'signature_present',
                         'line_drug', 'line_strength', 'line_form', 'line_dose_pattern', 'line_frequency',
                         'line_food_timing', 'line_duration', 'line_quantity', 'line_refills')),
    line_index       smallint CHECK (line_index >= 0),
    raw_text         text NOT NULL,
    normalized_value jsonb,             -- e.g. {"morning":1,"afternoon":0,"night":1} or {"date":"2026-10-18"}
    confidence       numeric(5,2) NOT NULL CHECK (confidence BETWEEN 0 AND 100),
    bbox             jsonb CHECK (bbox IS NULL OR bbox ?& ARRAY['x', 'y', 'w', 'h']),   -- 0..1 of page size
    created_at       timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_field_line_index CHECK ((field_type LIKE 'line\_%') = (line_index IS NOT NULL))
);
CREATE INDEX ix_field_prescription ON rx.extracted_field (prescription_id, line_index);
CREATE INDEX ix_field_ocr_result ON rx.extracted_field (ocr_result_id);
CREATE TRIGGER trg_field_append_only BEFORE UPDATE OR DELETE ON rx.extracted_field
    FOR EACH ROW EXECUTE FUNCTION audit.block_mutation();

-- Catalogue candidates for a line_drug field (best first).
CREATE TABLE rx.match_candidate (
    extracted_field_id uuid NOT NULL REFERENCES rx.extracted_field(id),
    medicine_id        uuid NOT NULL REFERENCES catalog.medicine(id),
    rank               smallint NOT NULL CHECK (rank > 0),
    score              numeric(5,4) NOT NULL CHECK (score BETWEEN 0 AND 1),
    method             text NOT NULL CHECK (method IN ('exact', 'alias', 'trigram', 'composition')),
    PRIMARY KEY (extracted_field_id, medicine_id),
    CONSTRAINT ux_candidate_rank UNIQUE (extracted_field_id, rank)
);
CREATE INDEX ix_candidate_medicine ON rx.match_candidate (medicine_id);
CREATE TRIGGER trg_candidate_append_only BEFORE UPDATE OR DELETE ON rx.match_candidate
    FOR EACH ROW EXECUTE FUNCTION audit.block_mutation();

-- ---------------------------------------------------------------------
-- Prescription lines: the verified truth. Only lines in confirmed,
-- limited or overridden status may feed carts, the pharmacy and reminders.
-- ---------------------------------------------------------------------
CREATE TABLE rx.prescription_line (
    id                     uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    prescription_id        uuid NOT NULL REFERENCES rx.prescription(id),
    line_no                smallint NOT NULL CHECK (line_no > 0),
    status                 ref.rx_line_status NOT NULL DEFAULT 'suggested',
    source                 text NOT NULL CHECK (source IN ('ocr', 'manual')),
    ocr_line_index         smallint,                     -- links to rx.extracted_field.line_index
    medicine_id            uuid REFERENCES catalog.medicine(id),
    drug_name_written      text,
    dose_morning           numeric(5,2) NOT NULL DEFAULT 0 CHECK (dose_morning >= 0),
    dose_afternoon         numeric(5,2) NOT NULL DEFAULT 0 CHECK (dose_afternoon >= 0),
    dose_night             numeric(5,2) NOT NULL DEFAULT 0 CHECK (dose_night >= 0),
    frequency_code         text CHECK (frequency_code IN ('OD', 'BD', 'TDS', 'QID', 'HS', 'SOS', 'STAT', 'WEEKLY', 'ALT_DAY', 'CUSTOM')),
    dose_unit              text REFERENCES ref.dose_unit(ucum_code),   -- 95 script column
    food_timing            text CHECK (food_timing IN ('before_food', 'after_food', 'with_food', 'empty_stomach', 'any')),
    duration_days          int CHECK (duration_days > 0),
    prescribed_quantity    numeric(10,2) CHECK (prescribed_quantity > 0),
    requested_days_supply  int CHECK (requested_days_supply > 0),        -- BR-RX-007
    approved_quantity      numeric(10,2) CHECK (approved_quantity > 0),
    approved_days_supply   int CHECK (approved_days_supply > 0),
    refills_allowed        smallint NOT NULL DEFAULT 0 CHECK (refills_allowed >= 0),
    fills_used             smallint NOT NULL DEFAULT 0 CHECK (fills_used >= 0),   -- every dispense, first fill included
    valid_until            date,
    instructions           text CHECK (length(instructions) <= 500),
    replaces_line_id       uuid REFERENCES rx.prescription_line(id),
    confirmed_by           uuid REFERENCES identity.user_account(id),
    confirmed_at           timestamptz,
    ended_at               timestamptz,                  -- replaced / stopped / removed
    version                bigint NOT NULL DEFAULT 0,
    created_at             timestamptz NOT NULL DEFAULT now(),
    updated_at             timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ux_line_no UNIQUE (prescription_id, line_no),
    CONSTRAINT ck_line_fills CHECK (fills_used <= refills_allowed + 1),
    CONSTRAINT ck_line_not_self CHECK (replaces_line_id <> id),
    CONSTRAINT ck_line_has_dose CHECK (frequency_code IN ('SOS', 'STAT', 'WEEKLY', 'ALT_DAY', 'CUSTOM')
                                       OR dose_morning + dose_afternoon + dose_night > 0
                                       OR status IN ('suggested', 'removed')),
    CONSTRAINT ck_line_confirmed CHECK (status NOT IN ('confirmed', 'limited', 'overridden') OR (
        medicine_id IS NOT NULL AND confirmed_by IS NOT NULL AND confirmed_at IS NOT NULL
        AND approved_quantity IS NOT NULL AND approved_days_supply IS NOT NULL AND valid_until IS NOT NULL)),
    CONSTRAINT ck_line_ended CHECK ((status IN ('replaced', 'stopped', 'removed')) = (ended_at IS NOT NULL)),
    -- coalesce: a comparison with NULL must count as "not reduced", not pass silently
    CONSTRAINT ck_line_limited_is_less CHECK (status <> 'limited'
                                       OR coalesce(approved_days_supply < requested_days_supply, false)
                                       OR coalesce(approved_quantity < prescribed_quantity, false))
);
CREATE INDEX ix_line_prescription ON rx.prescription_line (prescription_id);
CREATE INDEX ix_line_medicine_active ON rx.prescription_line (medicine_id) WHERE status IN ('confirmed', 'limited', 'overridden');
CREATE INDEX ix_line_replaces ON rx.prescription_line (replaces_line_id) WHERE replaces_line_id IS NOT NULL;
CREATE TRIGGER trg_line_updated BEFORE UPDATE ON rx.prescription_line
    FOR EACH ROW EXECUTE FUNCTION common.set_updated_at();

-- A verified prescription's confirmed lines are frozen, except for the
-- refill counter and for ending a line (replaced / stopped).
CREATE OR REPLACE FUNCTION rx.guard_verified_line()
RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    v_status ref.rx_status;
BEGIN
    SELECT status INTO v_status FROM rx.prescription WHERE id = OLD.prescription_id;
    IF v_status = 'verified' AND (
           NEW.medicine_id, NEW.dose_morning, NEW.dose_afternoon, NEW.dose_night, NEW.frequency_code,
           NEW.approved_quantity, NEW.approved_days_supply, NEW.refills_allowed, NEW.valid_until, NEW.food_timing)
       IS DISTINCT FROM (
           OLD.medicine_id, OLD.dose_morning, OLD.dose_afternoon, OLD.dose_night, OLD.frequency_code,
           OLD.approved_quantity, OLD.approved_days_supply, OLD.refills_allowed, OLD.valid_until, OLD.food_timing) THEN
        RAISE EXCEPTION 'Line % of a verified prescription cannot change; upload a new prescription', OLD.id
            USING ERRCODE = 'P0001';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_line_guard_verified BEFORE UPDATE ON rx.prescription_line
    FOR EACH ROW EXECUTE FUNCTION rx.guard_verified_line();

-- ---------------------------------------------------------------------
-- Safety checks. Each evaluation is a run; a decision points to the run
-- the pharmacist saw, so the audit shows exactly what was on screen.
-- ---------------------------------------------------------------------
CREATE TABLE rx.check_run (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    prescription_id uuid NOT NULL REFERENCES rx.prescription(id),
    rule_set_id     uuid NOT NULL REFERENCES catalog.rule_set(id),
    lines_snapshot  jsonb NOT NULL,           -- the confirmed values the checks ran on
    evaluated_by    uuid REFERENCES identity.user_account(id),
    evaluated_at    timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_check_run_prescription ON rx.check_run (prescription_id, evaluated_at DESC);
CREATE TRIGGER trg_check_run_append_only BEFORE UPDATE OR DELETE ON rx.check_run
    FOR EACH ROW EXECUTE FUNCTION audit.block_mutation();

CREATE TABLE rx.safety_check (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    check_run_id uuid NOT NULL REFERENCES rx.check_run(id),
    line_id      uuid REFERENCES rx.prescription_line(id),
    check_type   text NOT NULL CHECK (check_type IN (
                     'days_supply_limit', 'quantity_limit', 'not_orderable', 'allergy', 'duplicate_therapy',
                     'interaction', 'validity', 'signature', 'prescriber', 'tamper', 'refill_eligibility', 'catalogue_match')),
    result       text NOT NULL CHECK (result IN ('pass', 'info', 'warn', 'block')),
    message      text NOT NULL,
    details      jsonb,                    -- e.g. {"limit_days":14,"requested_days":90,"allergen":"Sulfonamides"}
    overridable  boolean NOT NULL DEFAULT false
);
CREATE INDEX ix_safety_check_run ON rx.safety_check (check_run_id);
CREATE INDEX ix_safety_check_line ON rx.safety_check (line_id);
CREATE TRIGGER trg_safety_check_append_only BEFORE UPDATE OR DELETE ON rx.safety_check
    FOR EACH ROW EXECUTE FUNCTION audit.block_mutation();

-- ---------------------------------------------------------------------
-- Decisions: the append-only record of every pharmacist action (7.7).
-- ---------------------------------------------------------------------
CREATE TABLE rx.decision (
    id                    bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    prescription_id       uuid NOT NULL REFERENCES rx.prescription(id),
    decision_type         ref.rx_decision_type NOT NULL,
    actor_id              uuid NOT NULL REFERENCES identity.user_account(id),
    actor_pharmacist_id   uuid REFERENCES pharmacy.pharmacist(id),
    actor_registration_no text,               -- snapshot: registrations change, the record must not
    reason_code           text REFERENCES ref.reason_code(code),
    note                  text CHECK (length(note) <= 2000),
    patient_message       text CHECK (length(patient_message) <= 2000),
    clarify_target        text CHECK (clarify_target IN ('patient', 'doctor')),
    line_id               uuid REFERENCES rx.prescription_line(id),
    check_run_id          uuid REFERENCES rx.check_run(id),
    rule_set_id           uuid REFERENCES catalog.rule_set(id),
    lines_before          jsonb,
    lines_after           jsonb,
    step_up_at            timestamptz,        -- fresh TOTP time for overrides
    responds_to_id        bigint REFERENCES rx.decision(id),   -- second approval -> the override
    duplicate_of_id       uuid REFERENCES rx.prescription(id), -- merge target
    client_ip             inet,
    user_agent            text,
    decided_at            timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_decision_reason CHECK (decision_type IN ('approve', 'second_approval', 'merge_duplicate') OR reason_code IS NOT NULL),
    CONSTRAINT ck_decision_pharmacist CHECK (decision_type = 'merge_duplicate'
                                             OR (actor_pharmacist_id IS NOT NULL AND actor_registration_no IS NOT NULL)),
    CONSTRAINT ck_decision_checks CHECK (decision_type NOT IN ('approve', 'approve_with_limit', 'override')
                                         OR (check_run_id IS NOT NULL AND rule_set_id IS NOT NULL AND lines_after IS NOT NULL)),
    CONSTRAINT ck_decision_clarify CHECK ((decision_type = 'clarify') = (clarify_target IS NOT NULL)),
    CONSTRAINT ck_decision_patient_message CHECK (decision_type NOT IN ('clarify', 'reject') OR patient_message IS NOT NULL),
    CONSTRAINT ck_decision_step_up CHECK (decision_type NOT IN ('override', 'second_approval') OR step_up_at IS NOT NULL),
    CONSTRAINT ck_decision_responds CHECK ((decision_type IN ('second_approval', 'second_approval_declined')) = (responds_to_id IS NOT NULL)),
    CONSTRAINT ck_decision_merge CHECK ((decision_type = 'merge_duplicate') = (duplicate_of_id IS NOT NULL))
);
CREATE INDEX ix_decision_prescription ON rx.decision (prescription_id, decided_at);
CREATE INDEX ix_decision_actor ON rx.decision (actor_id, decided_at DESC);          -- "My decisions today"
CREATE INDEX ix_decision_reason ON rx.decision (reason_code);
CREATE INDEX ix_decision_responds ON rx.decision (responds_to_id) WHERE responds_to_id IS NOT NULL;
CREATE TRIGGER trg_decision_append_only BEFORE UPDATE OR DELETE ON rx.decision
    FOR EACH ROW EXECUTE FUNCTION audit.block_mutation();

-- Reason code must belong to the decision's category, and a second
-- approval must answer an override on the same prescription by someone else.
CREATE OR REPLACE FUNCTION rx.check_decision()
RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    v_category text;
    v_expected text;
    v_first    rx.decision%ROWTYPE;
BEGIN
    IF NEW.reason_code IS NOT NULL THEN
        SELECT category INTO v_category FROM ref.reason_code WHERE code = NEW.reason_code AND is_active;
        v_expected := CASE NEW.decision_type
                          WHEN 'approve_with_limit'       THEN 'rx_limit'
                          WHEN 'override'                 THEN 'override'
                          WHEN 'second_approval_declined' THEN 'override'
                          WHEN 'clarify'                  THEN 'rx_clarify'
                          WHEN 'reject'                   THEN 'rx_reject'
                          WHEN 'report_suspicious'        THEN 'rx_suspicious'
                      END;
        IF v_category IS NULL OR v_expected IS NULL OR v_category <> v_expected THEN
            RAISE EXCEPTION 'Reason % cannot be used for a % decision', NEW.reason_code, NEW.decision_type
                USING ERRCODE = 'P0001';
        END IF;
    END IF;
    IF NEW.responds_to_id IS NOT NULL THEN
        SELECT * INTO v_first FROM rx.decision WHERE id = NEW.responds_to_id;
        IF NOT FOUND OR v_first.decision_type <> 'override' OR v_first.prescription_id <> NEW.prescription_id THEN
            RAISE EXCEPTION 'Decision % is not an override on this prescription', NEW.responds_to_id USING ERRCODE = 'P0001';
        END IF;
        IF v_first.actor_id = NEW.actor_id THEN
            RAISE EXCEPTION 'The second approver must be a different person' USING ERRCODE = 'P0001';
        END IF;
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_decision_check BEFORE INSERT ON rx.decision
    FOR EACH ROW EXECUTE FUNCTION rx.check_decision();

-- Clarification requests and their answers (7.4, 2.6).
CREATE TABLE rx.clarification (
    id                 uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    prescription_id    uuid NOT NULL REFERENCES rx.prescription(id),
    decision_id        bigint NOT NULL UNIQUE REFERENCES rx.decision(id),
    target             text NOT NULL CHECK (target IN ('patient', 'doctor')),
    channels           text[] NOT NULL CHECK (cardinality(channels) > 0 AND channels <@ ARRAY['app', 'sms', 'whatsapp', 'call']),
    line_id            uuid REFERENCES rx.prescription_line(id),
    status             text NOT NULL DEFAULT 'open' CHECK (status IN ('open', 'answered', 'cancelled', 'expired')),
    answer_document_id uuid REFERENCES rx.document(id),
    answer_text        text CHECK (length(answer_text) <= 2000),
    answered_by        uuid REFERENCES identity.user_account(id),
    answered_at        timestamptz,
    created_at         timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_clarification_answer CHECK ((status = 'answered') = (answered_at IS NOT NULL)
                                              AND (status <> 'answered' OR num_nonnulls(answer_document_id, answer_text) >= 1))
);
CREATE UNIQUE INDEX ux_clarification_open ON rx.clarification (prescription_id) WHERE status = 'open';

-- "Report as suspicious" (7.8): Compliance's case. The patient is not told why.
CREATE TABLE rx.suspicion_report (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    prescription_id uuid NOT NULL REFERENCES rx.prescription(id),
    decision_id     bigint NOT NULL UNIQUE REFERENCES rx.decision(id),
    reasons         text[] NOT NULL CHECK (cardinality(reasons) > 0 AND reasons <@ ARRAY[
                        'image_edited', 'prescriber_not_found', 'used_elsewhere', 'unusual_controlled_quantity', 'other']),
    status          text NOT NULL DEFAULT 'open' CHECK (status IN ('open', 'investigating', 'closed_genuine', 'closed_fraud')),
    assigned_to     uuid REFERENCES identity.user_account(id),
    outcome_note    text,
    closed_by       uuid REFERENCES identity.user_account(id),
    closed_at       timestamptz,
    created_at      timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_suspicion_closed CHECK ((status LIKE 'closed\_%') = (closed_at IS NOT NULL AND closed_by IS NOT NULL))
);
CREATE INDEX ix_suspicion_open ON rx.suspicion_report (created_at) WHERE status IN ('open', 'investigating');

-- Every view of a prescription image or detail (BR-CMP-006, 9.13 "Prescription views").
-- Large and append-only; partition by month when it passes ~50 million rows.
CREATE TABLE rx.access_log (
    id              bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    prescription_id uuid NOT NULL REFERENCES rx.prescription(id),
    document_id     uuid REFERENCES rx.document(id),
    viewer_id       uuid NOT NULL REFERENCES identity.user_account(id),
    purpose         text NOT NULL CHECK (purpose IN (
                        'patient_self', 'caregiver', 'pharmacist_review', 'pharmacy_dispense', 'support_ticket', 'compliance')),
    ticket_ref      text,
    client_ip       inet,
    viewed_at       timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_access_support_ticket CHECK (purpose <> 'support_ticket' OR ticket_ref IS NOT NULL)
);
CREATE INDEX ix_access_prescription ON rx.access_log (prescription_id, viewed_at DESC);
CREATE INDEX ix_access_viewer ON rx.access_log (viewer_id, viewed_at DESC);
CREATE TRIGGER trg_access_append_only BEFORE UPDATE OR DELETE ON rx.access_log
    FOR EACH ROW EXECUTE FUNCTION audit.block_mutation();

-- "My doctor changed my prescription" (2.12, MVP1B).
CREATE TABLE rx.change_request (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    patient_id          uuid NOT NULL REFERENCES patient.patient(id),
    change_type         text NOT NULL CHECK (change_type IN ('dose_changed', 'medicine_switched', 'medicine_stopped', 'medicine_added')),
    current_line_id     uuid REFERENCES rx.prescription_line(id),
    new_prescription_id uuid REFERENCES rx.prescription(id),
    note                text CHECK (length(note) <= 1000),
    status              text NOT NULL DEFAULT 'open' CHECK (status IN ('open', 'resolved', 'cancelled')),
    requested_by        uuid NOT NULL REFERENCES identity.user_account(id),
    resolved_by         uuid REFERENCES identity.user_account(id),
    resolved_at         timestamptz,
    created_at          timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_change_needs_line CHECK (change_type = 'medicine_added' OR current_line_id IS NOT NULL),
    CONSTRAINT ck_change_needs_upload CHECK (change_type = 'medicine_stopped' OR status <> 'resolved' OR new_prescription_id IS NOT NULL),
    CONSTRAINT ck_change_resolved CHECK ((status = 'resolved') = (resolved_at IS NOT NULL))
);
CREATE INDEX ix_change_request_patient ON rx.change_request (patient_id) WHERE status = 'open';

-- ---------------------------------------------------------------------
-- Patient-reported current medicines (1.11, 6.6). Referenced by
-- ref.fhir_mapping in 11_standards.sql but never created until now.
-- ---------------------------------------------------------------------
CREATE TABLE patient.self_reported_medicine (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    patient_id          uuid NOT NULL REFERENCES patient.patient(id),
    medicine_id         uuid REFERENCES catalog.medicine(id),
    name_written        text,
    takes_morning       boolean NOT NULL DEFAULT false,
    takes_afternoon     boolean NOT NULL DEFAULT false,
    takes_night         boolean NOT NULL DEFAULT false,
    food_timing         text CHECK (food_timing IN ('before_food', 'after_food', 'not_sure')),
    source              text NOT NULL CHECK (source IN ('typed', 'strip_photo', 'old_rx_photo', 'pharmacist_call')),
    verification        text NOT NULL DEFAULT 'patient_reported'
                        CHECK (verification IN ('patient_reported', 'pharmacist_verified', 'refuted')),
    verified_by         uuid REFERENCES identity.user_account(id),
    verified_at         timestamptz,
    superseded_by_line  uuid REFERENCES rx.prescription_line(id),   -- "the pharmacist's details replace these"
    added_by            uuid REFERENCES identity.user_account(id),
    created_at          timestamptz NOT NULL DEFAULT now(),
    removed_at          timestamptz,
    CONSTRAINT ck_srm_what CHECK (num_nonnulls(medicine_id, name_written) >= 1),
    CONSTRAINT ck_srm_verified CHECK ((verification = 'patient_reported') = (verified_at IS NULL))
);
CREATE INDEX ix_srm_patient ON patient.self_reported_medicine (patient_id) WHERE removed_at IS NULL;

-- ---------------------------------------------------------------------
-- Transactional outbox: domain events written in the same transaction as
-- the change, then published (notifications today, Kafka later).
-- ---------------------------------------------------------------------
CREATE TABLE common.outbox_event (
    id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    aggregate_type text NOT NULL,              -- 'prescription'
    aggregate_id   uuid NOT NULL,
    event_type     text NOT NULL,              -- 'prescription.verified'
    payload        jsonb NOT NULL,             -- ids and codes only; no health details
    occurred_at    timestamptz NOT NULL DEFAULT now(),
    published_at   timestamptz,
    attempts       smallint NOT NULL DEFAULT 0
);
CREATE INDEX ix_outbox_unpublished ON common.outbox_event (id) WHERE published_at IS NULL;

-- ---------------------------------------------------------------------
-- Read models
-- ---------------------------------------------------------------------

-- Pharmacist queue (7.1): oldest first, with waiting time and flags.
CREATE OR REPLACE VIEW rx.v_review_queue AS
SELECT p.id, p.reference_no, p.status, p.channel, p.submitted_at,
       floor(extract(epoch FROM now() - p.submitted_at) / 60)::int AS waiting_minutes,
       pt.id AS patient_id, pt.full_name AS patient_name,
       date_part('year', age(common.today_ist(), pt.date_of_birth))::int AS patient_age,
       pt.gender AS patient_gender,
       coalesce(pr.full_name, ef.raw_text) AS prescriber_label,
       p.claimed_by, p.claimed_until, p.ocr_status, p.lines_detected, p.sent_despite_old_warning,
       EXISTS (SELECT 1 FROM rx.prescription_line l
                 JOIN rx.prescription p2 ON p2.id = l.prescription_id
                WHERE p2.patient_id = p.patient_id AND p2.status = 'verified'
                  AND l.status IN ('confirmed', 'limited', 'overridden')) AS has_active_prescriptions
  FROM rx.prescription p
  JOIN patient.patient pt ON pt.id = p.patient_id
  LEFT JOIN rx.prescriber pr ON pr.id = p.prescriber_id
  LEFT JOIN LATERAL (SELECT f.raw_text FROM rx.extracted_field f
                      WHERE f.prescription_id = p.id AND f.field_type = 'prescriber_name'
                      ORDER BY f.confidence DESC LIMIT 1) ef ON true
 WHERE p.status IN ('in_queue', 'in_review', 'awaiting_second_approval');

-- Vault (2.8, 2.9, 4.x): active lines with derived state.
CREATE OR REPLACE VIEW rx.v_vault AS
SELECT p.patient_id, p.id AS prescription_id, p.reference_no, l.id AS line_id, l.medicine_id,
       l.approved_quantity, l.approved_days_supply, l.refills_allowed, l.fills_used,
       greatest(l.refills_allowed + 1 - l.fills_used, 0) AS fills_left, l.valid_until,
       CASE WHEN l.valid_until < common.today_ist()   THEN 'expired'
            WHEN l.fills_used >= l.refills_allowed + 1 THEN 'used_up'
            ELSE 'active' END AS vault_state
  FROM rx.prescription p
  JOIN rx.prescription_line l ON l.prescription_id = p.id
 WHERE p.status = 'verified'
   AND l.status IN ('confirmed', 'limited', 'overridden');

-- =====================================================================
-- 19  Health profile (screen 1.10 "Before we check it")
-- Allergies, conditions and pregnancy as the patient, or someone acting
-- for them, answered. Every answer records which login gave it, because
-- a family member with ORDER permission may answer for the patient
-- (backend design: health-questions-allergies-conditions.md, decision 1).
--
-- Runs after 18_allergen_starter_list.sql and before the sample data.
-- Re-runnable: existing rows are back-filled before NOT NULL is set.
-- =====================================================================

SET client_encoding = 'UTF8';   -- the file is UTF-8, whatever the console uses

-- ---------------------------------------------------------------------
-- 1. Allergies: the kind of every entry, and who entered it
-- ---------------------------------------------------------------------
ALTER TABLE patient.allergy
    ADD COLUMN IF NOT EXISTS kind        text,
    ADD COLUMN IF NOT EXISTS reported_by uuid REFERENCES identity.user_account(id);

-- A list item takes the kind of its allergen; a typed item written before
-- this script had no tab recorded, so it becomes "other".
UPDATE patient.allergy a
   SET kind = coalesce((SELECT al.kind FROM ref.allergen al WHERE al.id = a.allergen_id), 'other')
 WHERE a.kind IS NULL;

ALTER TABLE patient.allergy ALTER COLUMN kind SET NOT NULL;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_allergy_kind') THEN
        ALTER TABLE patient.allergy
            ADD CONSTRAINT ck_allergy_kind CHECK (kind IN ('drug_class', 'drug', 'food', 'other'));
    END IF;
END $$;

-- The patient's current allergies, read on every 1.10 open and every safety check.
CREATE INDEX IF NOT EXISTS ix_allergy_patient_current
    ON patient.allergy (patient_id) WHERE removed_at IS NULL;

COMMENT ON COLUMN patient.allergy.kind IS
    'drug_class, drug, food or other. Copied from ref.allergen for a list item; from the tab the patient typed it on for free text.';
COMMENT ON COLUMN patient.allergy.reported_by IS
    'The login that entered the allergy: the patient, a guardian or a family member. NULL for rows entered by staff or before this column existed.';

-- ---------------------------------------------------------------------
-- 2. Conditions and the yes/no/unsure answer: who entered them
-- ---------------------------------------------------------------------
ALTER TABLE patient.condition
    ADD COLUMN IF NOT EXISTS reported_by uuid REFERENCES identity.user_account(id);

CREATE INDEX IF NOT EXISTS ix_condition_patient_current
    ON patient.condition (patient_id) WHERE removed_at IS NULL;

COMMENT ON COLUMN patient.condition.reported_by IS
    'The login that entered the condition: the patient, a guardian or a family member. NULL for rows entered by staff.';

ALTER TABLE patient.allergy_declaration
    ADD COLUMN IF NOT EXISTS declared_by uuid REFERENCES identity.user_account(id);

COMMENT ON COLUMN patient.allergy_declaration.declared_by IS
    'The login that last answered "Any allergies?" for the patient.';

-- ---------------------------------------------------------------------
-- 3. Pregnancy or breastfeeding: a dated history, because it changes
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS patient.pregnancy_status (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    patient_id    uuid NOT NULL REFERENCES patient.patient(id),
    status        text NOT NULL
                  CHECK (status IN ('yes', 'no', 'not_applicable', 'prefer_not_to_say')),
    declared_at   timestamptz NOT NULL DEFAULT now(),
    declared_by   uuid REFERENCES identity.user_account(id),
    superseded_at timestamptz,
    CONSTRAINT ck_pregnancy_superseded CHECK (superseded_at IS NULL OR superseded_at >= declared_at)
);

-- At most one current answer per patient.
CREATE UNIQUE INDEX IF NOT EXISTS ux_pregnancy_current
    ON patient.pregnancy_status (patient_id) WHERE superseded_at IS NULL;

COMMENT ON TABLE patient.pregnancy_status IS
    'Whether the patient is pregnant or breastfeeding, as declared on 1.10. A new answer supersedes the previous row, so the history is kept.';
COMMENT ON COLUMN patient.pregnancy_status.declared_by IS
    'The login that gave the answer: the patient, a guardian or a family member.';
COMMENT ON COLUMN patient.pregnancy_status.superseded_at IS
    'When a newer answer replaced this one. NULL for the current answer.';

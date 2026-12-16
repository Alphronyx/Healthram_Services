-- =====================================================================
-- 24  Current medicines (screen 1.11 "Before we check it", step 2)
-- "Do you take any medicines regularly?" Yes / No, then each medicine
-- with when it is taken (morning / afternoon / night, before or after
-- food) and how much each time. The medicines themselves are rows of
-- patient.self_reported_medicine (13_rx.sql).
--
-- Runs after 13_rx.sql and 19_health_profile.sql, before the sample data.
-- Re-runnable.
-- =====================================================================

SET client_encoding = 'UTF8';   -- the file is UTF-8, whatever the console uses

-- ---------------------------------------------------------------------
-- 1. The Yes / No answer, so that "no medicines" is a recorded answer
--    and not a skipped question. One row per patient, replaced on each answer.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS patient.medicine_declaration (
    patient_id      uuid PRIMARY KEY REFERENCES patient.patient(id),
    takes_medicines boolean NOT NULL,
    declared_at     timestamptz NOT NULL DEFAULT now(),
    declared_by     uuid REFERENCES identity.user_account(id)
);

COMMENT ON TABLE patient.medicine_declaration IS
    'Screen 1.11: whether the patient takes medicines regularly. No row means the question was skipped; the pharmacist asks on the call.';
COMMENT ON COLUMN patient.medicine_declaration.declared_by IS
    'The login that last answered: the patient, a guardian or a family member with ORDER or MANAGE_CONSENT.';

-- ---------------------------------------------------------------------
-- 2. How much each time: 1 tablet, half a tablet, 2 puffs, 5 mL.
--    The unit is the medicine's form (ref.dosage_form); typed medicines
--    have no form, so the pharmacist confirms the unit on the call.
-- ---------------------------------------------------------------------
ALTER TABLE patient.self_reported_medicine
    ADD COLUMN IF NOT EXISTS dose_quantity numeric(4,2) NOT NULL DEFAULT 1;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_srm_dose_quantity') THEN
        ALTER TABLE patient.self_reported_medicine
            ADD CONSTRAINT ck_srm_dose_quantity CHECK (dose_quantity > 0 AND dose_quantity <= 50);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_srm_name_written') THEN
        ALTER TABLE patient.self_reported_medicine
            ADD CONSTRAINT ck_srm_name_written
                CHECK (name_written IS NULL OR length(btrim(name_written)) BETWEEN 2 AND 120);
    END IF;
END $$;

COMMENT ON COLUMN patient.self_reported_medicine.dose_quantity IS
    'Amount each time the medicine is taken, in the unit of its dosage form: 1 = one tablet, 0.5 = half a tablet.';
COMMENT ON COLUMN patient.self_reported_medicine.added_by IS
    'The login that added the medicine. The app shows "added by you" when it is the signed-in login.';

-- ---------------------------------------------------------------------
-- 3. Medicine search (GET /v1/medicines): the brand name, other names
--    and generic names are matched on common.match_key, with trigram
--    indexes. Brand names and aliases already have theirs (12_catalog.sql);
--    this one makes "which medicines contain this molecule" fast.
-- ---------------------------------------------------------------------
CREATE INDEX IF NOT EXISTS ix_medicine_ingredient_molecule
    ON catalog.medicine_ingredient (molecule_id);

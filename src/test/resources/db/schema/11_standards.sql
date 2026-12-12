-- =====================================================================
-- 11  Standards: ABDM identifiers, medical coding, FHIR mapping
-- Adds what the standards review found missing, in the schema each
-- item belongs to. Runs after 10_seed_reference.sql (it tags the seeded allergens).
-- (Items for catalog, rx and billing tables are in
--  95_after_full_schema_standards.sql, applied after healthram_schema.sql.)
-- =====================================================================

-- ---------------------------------------------------------------------
-- ref: coding standards
-- ---------------------------------------------------------------------

-- Drug schedules under the Drugs and Cosmetics Rules (plus NDPS and OTC).
CREATE TYPE ref.drug_schedule AS ENUM ('otc', 'g', 'h', 'h1', 'x', 'ndps');

CREATE TYPE ref.abha_verification_method AS ENUM ('aadhaar_otp', 'mobile_otp', 'abha_app', 'demographic');

-- Code systems HealthRam uses, so every coded column can say which one.
CREATE TABLE ref.code_system (
    code        text PRIMARY KEY,
    name        text NOT NULL,
    url         text NOT NULL,
    version     text,
    used_for    text NOT NULL
);

-- WHO ATC classification: a hierarchy from anatomical group (level 1)
-- down to the chemical substance (level 5).
CREATE TABLE ref.atc_class (
    code        text PRIMARY KEY CHECK (code ~ '^[A-Z]([0-9]{2}([A-Z]([A-Z]([0-9]{2})?)?)?)?$'),
    level       smallint NOT NULL CHECK (level BETWEEN 1 AND 5),
    name        text NOT NULL,
    parent_code text REFERENCES ref.atc_class(code),
    CONSTRAINT ck_atc_level_matches_code CHECK (
        (level = 1 AND length(code) = 1) OR (level = 2 AND length(code) = 3) OR
        (level = 3 AND length(code) = 4) OR (level = 4 AND length(code) = 5) OR
        (level = 5 AND length(code) = 7)),
    CONSTRAINT ck_atc_parent CHECK ((level = 1) = (parent_code IS NULL))
);
CREATE INDEX ix_atc_parent ON ref.atc_class(parent_code);

-- Dose and strength units, coded in UCUM so "mg", "MG" and "milligram"
-- never mean three different things.
CREATE TABLE ref.dose_unit (
    ucum_code text PRIMARY KEY,
    display   text NOT NULL,
    kind      text NOT NULL CHECK (kind IN ('mass', 'volume', 'count', 'activity', 'other')),
    is_active boolean NOT NULL DEFAULT true
);

-- Allergens point at the ATC class they cover, so a penicillin allergy can
-- be matched to any medicine whose ATC code starts with J01C.
ALTER TABLE ref.allergen
    ADD COLUMN atc_code       text REFERENCES ref.atc_class(code),
    ADD COLUMN snomed_ct_code text CHECK (snomed_ct_code ~ '^[0-9]{6,18}$');
CREATE INDEX ix_allergen_atc ON ref.allergen(atc_code);

-- How each HealthRam table maps to FHIR R4 / the ABDM implementation guide.
-- Documentation as data: the FHIR export reads it, reviewers query it.
CREATE TABLE ref.fhir_mapping (
    schema_name   text NOT NULL,
    table_name    text NOT NULL,
    fhir_resource text NOT NULL,
    abdm_profile  text,
    notes         text,
    PRIMARY KEY (schema_name, table_name)
);

-- ---------------------------------------------------------------------
-- patient: ABHA (Ayushman Bharat Health Account)
-- ---------------------------------------------------------------------
ALTER TABLE patient.patient
    ADD COLUMN abha_number              char(14) CHECK (abha_number ~ '^[0-9]{14}$'),
    ADD COLUMN abha_address             citext   CHECK (abha_address ~ '^[A-Za-z0-9._-]{3,}@[a-z]+$'),
    ADD COLUMN abha_verified_at         timestamptz,
    ADD COLUMN abha_verification_method ref.abha_verification_method,
    ADD CONSTRAINT ck_abha_verified_how CHECK ((abha_verified_at IS NULL) = (abha_verification_method IS NULL)),
    ADD CONSTRAINT ck_abha_verified_has_id CHECK (abha_verified_at IS NULL OR abha_number IS NOT NULL OR abha_address IS NOT NULL);
-- One ABHA belongs to one person: no two live patients share it.
CREATE UNIQUE INDEX ux_patient_abha_number ON patient.patient(abha_number)
    WHERE abha_number IS NOT NULL AND deleted_at IS NULL AND merged_into_id IS NULL;
CREATE UNIQUE INDEX ux_patient_abha_address ON patient.patient(abha_address)
    WHERE abha_address IS NOT NULL AND deleted_at IS NULL AND merged_into_id IS NULL;

-- Shown as 12-3456-7890-1234 on screens and labels.
CREATE OR REPLACE FUNCTION patient.format_abha(p_abha char(14))
RETURNS text LANGUAGE sql IMMUTABLE AS $$
    SELECT substr(p_abha, 1, 2) || '-' || substr(p_abha, 3, 4) || '-' ||
           substr(p_abha, 7, 4) || '-' || substr(p_abha, 11, 4)
$$;

-- ---------------------------------------------------------------------
-- pharmacy: national registry IDs
-- HFR = Health Facility Registry; HPR = Healthcare Professionals Registry.
-- Formats are kept loose until confirmed in the ABDM sandbox.
-- ---------------------------------------------------------------------
ALTER TABLE pharmacy.pharmacy
    ADD COLUMN hfr_id          text CHECK (hfr_id ~ '^[A-Z0-9-]{6,32}$'),
    ADD COLUMN hfr_verified_at timestamptz;
CREATE UNIQUE INDEX ux_pharmacy_hfr ON pharmacy.pharmacy(hfr_id) WHERE hfr_id IS NOT NULL;

ALTER TABLE pharmacy.pharmacist
    ADD COLUMN hpr_id          text CHECK (hpr_id ~ '^[A-Za-z0-9.@_-]{6,64}$'),
    ADD COLUMN hpr_verified_at timestamptz;
CREATE UNIQUE INDEX ux_pharmacist_hpr ON pharmacy.pharmacist(hpr_id) WHERE hpr_id IS NOT NULL;

-- ---------------------------------------------------------------------
-- patient: coded conditions
-- ---------------------------------------------------------------------
ALTER TABLE patient.condition
    ADD COLUMN snomed_ct_code text CHECK (snomed_ct_code ~ '^[0-9]{6,18}$');

-- ---------------------------------------------------------------------
-- consent: ABDM consent artefacts
-- ABDM's consent manager issues an artefact each time a patient lets a
-- health information user see records HealthRam holds. Kept separately
-- from HealthRam's own consent ledger, because ABDM owns its lifecycle.
-- ---------------------------------------------------------------------
CREATE TABLE consent.abdm_consent_artefact (
    id                uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    artefact_id       text NOT NULL UNIQUE,          -- ABDM's id
    patient_id        uuid NOT NULL REFERENCES patient.patient(id),
    abha_address      citext NOT NULL,
    requester_name    text NOT NULL,                 -- the health information user
    purpose_code      text NOT NULL,                 -- ABDM purpose code (e.g. care management)
    hi_types          text[] NOT NULL CHECK (cardinality(hi_types) > 0),  -- e.g. {Prescription}
    data_from         timestamptz NOT NULL,
    data_to           timestamptz NOT NULL,
    expires_at        timestamptz NOT NULL,
    status            text NOT NULL CHECK (status IN ('requested', 'granted', 'denied', 'revoked', 'expired')),
    received_at       timestamptz NOT NULL DEFAULT now(),
    status_changed_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_abdm_range CHECK (data_to >= data_from)
);
CREATE INDEX ix_abdm_artefact_patient ON consent.abdm_consent_artefact(patient_id);
CREATE INDEX ix_abdm_artefact_live ON consent.abdm_consent_artefact(expires_at) WHERE status = 'granted';

-- ABDM consent types in HealthRam's own ledger.
INSERT INTO consent.consent_type (code, description, is_required, channel_scope) VALUES
    ('abha_link',       'Link my ABHA to my HealthRam records',                         false, NULL),
    ('abdm_record_share', 'Share my HealthRam health records through ABDM when I approve', false, NULL);

-- ---------------------------------------------------------------------
-- Reference data for the standards
-- ---------------------------------------------------------------------
INSERT INTO ref.code_system (code, name, url, version, used_for) VALUES
    ('ICD-10',    'International Classification of Diseases, 10th revision', 'http://hl7.org/fhir/sid/icd-10', '2019', 'Patient conditions'),
    ('ATC',       'WHO Anatomical Therapeutic Chemical classification',       'http://www.whocc.no/atc',        NULL,   'Medicine classes, allergen matching, interactions'),
    ('SNOMED-CT', 'SNOMED Clinical Terms',                                    'http://snomed.info/sct',         NULL,   'Conditions, allergies (optional, where licensed)'),
    ('UCUM',      'Unified Code for Units of Measure',                        'http://unitsofmeasure.org',      NULL,   'Dose and strength units'),
    ('ABHA',      'Ayushman Bharat Health Account number',                    'https://healthid.abdm.gov.in',   NULL,   'Patient identifier'),
    ('HFR',       'ABDM Health Facility Registry',                            'https://facility.abdm.gov.in',   NULL,   'Pharmacy identifier'),
    ('HPR',       'ABDM Healthcare Professionals Registry',                   'https://hpr.abdm.gov.in',        NULL,   'Pharmacist and prescriber identifier');

-- ATC starter set for the pilot's chronic conditions and seeded allergens.
-- The full list comes from the WHO ATC/DDD index (licensed separately).
INSERT INTO ref.atc_class (code, level, name, parent_code) VALUES
    ('A',       1, 'Alimentary tract and metabolism', NULL),
    ('C',       1, 'Cardiovascular system', NULL),
    ('J',       1, 'Antiinfectives for systemic use', NULL),
    ('M',       1, 'Musculo-skeletal system', NULL),
    ('N',       1, 'Nervous system', NULL),
    ('A10',     2, 'Drugs used in diabetes', 'A'),
    ('C09',     2, 'Agents acting on the renin-angiotensin system', 'C'),
    ('J01',     2, 'Antibacterials for systemic use', 'J'),
    ('M01',     2, 'Antiinflammatory and antirheumatic products', 'M'),
    ('N02',     2, 'Analgesics', 'N'),
    ('A10B',    3, 'Blood glucose lowering drugs, excl. insulins', 'A10'),
    ('C09C',    3, 'Angiotensin II receptor blockers, plain', 'C09'),
    ('J01C',    3, 'Beta-lactam antibacterials, penicillins', 'J01'),
    ('J01E',    3, 'Sulfonamides and trimethoprim', 'J01'),
    ('M01A',    3, 'Antiinflammatory and antirheumatic products, non-steroids', 'M01'),
    ('N02B',    3, 'Other analgesics and antipyretics', 'N02'),
    ('A10BA',   4, 'Biguanides', 'A10B'),
    ('C09CA',   4, 'Angiotensin II receptor blockers, plain', 'C09C'),
    ('J01CA',   4, 'Penicillins with extended spectrum', 'J01C'),
    ('N02BA',   4, 'Salicylic acid and derivatives', 'N02B'),
    ('A10BA02', 5, 'Metformin', 'A10BA'),
    ('C09CA01', 5, 'Losartan', 'C09CA'),
    ('J01CA04', 5, 'Amoxicillin', 'J01CA'),
    ('N02BA01', 5, 'Acetylsalicylic acid', 'N02BA');

UPDATE ref.allergen SET atc_code = 'J01C'    WHERE name = 'Penicillins';
UPDATE ref.allergen SET atc_code = 'J01E'    WHERE name = 'Sulfonamides';
UPDATE ref.allergen SET atc_code = 'M01A'    WHERE name = 'NSAIDs';
UPDATE ref.allergen SET atc_code = 'J01CA04' WHERE name = 'Amoxicillin';
UPDATE ref.allergen SET atc_code = 'N02BA01' WHERE name = 'Aspirin';

INSERT INTO ref.dose_unit (ucum_code, display, kind) VALUES
    ('mg',     'mg',        'mass'),
    ('g',      'g',         'mass'),
    ('ug',     'mcg',       'mass'),
    ('mL',     'mL',        'volume'),
    ('{tbl}',  'tablet',    'count'),
    ('{cap}',  'capsule',   'count'),
    ('{puff}', 'puff',      'count'),
    ('{drop}', 'drop',      'count'),
    ('[iU]',   'IU',        'activity'),
    ('{sachet}', 'sachet',  'count');

INSERT INTO ref.fhir_mapping (schema_name, table_name, fhir_resource, abdm_profile, notes) VALUES
    ('patient',  'patient',              'Patient',             'Patient',            'ABHA number and address as identifiers'),
    ('patient',  'allergy',              'AllergyIntolerance',  'AllergyIntolerance', 'Code from ref.allergen (ATC / SNOMED CT)'),
    ('patient',  'condition',            'Condition',           'Condition',          'ICD-10, optional SNOMED CT'),
    ('patient',  'self_reported_medicine','MedicationStatement','MedicationStatement', 'Patient-reported, unverified'),
    ('patient',  'guardian',             'RelatedPerson',       NULL,                 'Guardian of a minor'),
    ('patient',  'account_link',         'RelatedPerson',       NULL,                 'Caregiver acting for the patient'),
    ('pharmacy', 'pharmacy',             'Organization',        'Organization',       'HFR id as identifier'),
    ('pharmacy', 'pharmacist',           'Practitioner',        'Practitioner',       'HPR id and council registration'),
    ('consent',  'consent_ledger',       'Consent',             NULL,                 'HealthRam''s own consents'),
    ('consent',  'abdm_consent_artefact','Consent',             NULL,                 'Mirrors the ABDM consent manager'),
    ('rx',       'prescriber',           'Practitioner',        'Practitioner',       'HPR id once collected'),
    ('rx',       'prescription',         'Composition',         'PrescriptionRecord', 'Bundle of the lines below'),
    ('rx',       'prescription_line',    'MedicationRequest',   'MedicationRequest',  'Dose unit from ref.dose_unit'),
    ('rx',       'patient_medicine',     'MedicationStatement', 'MedicationStatement','Current medicine list'),
    ('fulfil',   'dispense_line',        'MedicationDispense',  NULL,                 'Batch, quantity, pharmacist'),
    ('catalog',  'medicine',             'Medication',          'Medication',         'ATC code; drug schedule as extension');

-- Allergy screening by ATC: is this medicine (by its ATC code) covered by
-- any active allergy of this patient? Matches the allergen's class prefix.
CREATE OR REPLACE FUNCTION patient.allergy_conflicts(p_patient uuid, p_atc_code text)
RETURNS TABLE (allergen text, allergen_atc text, reaction text, verification text)
LANGUAGE sql STABLE AS $$
    SELECT al.name, al.atc_code, a.reaction, a.verification
      FROM patient.allergy a
      JOIN ref.allergen al ON al.id = a.allergen_id
     WHERE a.patient_id = p_patient
       AND a.removed_at IS NULL
       AND a.verification <> 'refuted'
       AND al.atc_code IS NOT NULL
       AND p_atc_code LIKE al.atc_code || '%'
$$;

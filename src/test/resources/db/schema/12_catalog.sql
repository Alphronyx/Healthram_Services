-- =====================================================================
-- 12  Catalog: medicines, composition, OCR aliases, blocks and the
--     versioned supply rules (maker-checker).
-- Runs after 11_standards.sql (needs ref.drug_schedule, ref.atc_class,
-- ref.dose_unit). Column names follow the HealthRam ER export so that
-- 95_after_full_schema_standards.sql keeps working (brand_name, atc_code,
-- drug_schedule).
-- BRD: BR-CAT-001/002/003/004/007, BR-ADH-010, BR-CMP-006.
-- =====================================================================

CREATE EXTENSION IF NOT EXISTS pg_trgm;    -- fuzzy matching of OCR text to medicine names

CREATE SCHEMA IF NOT EXISTS catalog;       -- what may be sold, and the rules for selling it

CREATE TYPE ref.medicine_status AS ENUM ('active', 'inactive', 'blocked', 'recalled');
CREATE TYPE ref.rule_set_status AS ENUM ('draft', 'pending_approval', 'approved', 'rejected');

-- Normalises free text for matching: lower case, letters and digits only.
-- "Telma-40 Tab." and "telma 40 tab" both become "telma40tab".
CREATE OR REPLACE FUNCTION common.match_key(p text)
RETURNS text LANGUAGE sql IMMUTABLE PARALLEL SAFE AS $$
    SELECT lower(regexp_replace(coalesce(p, ''), '[^[:alnum:]]+', '', 'g'))
$$;

-- ---------------------------------------------------------------------
-- Reference: dosage forms (what the OCR parser calls "Tab", "Cap", "Syp")
-- ---------------------------------------------------------------------
CREATE TABLE ref.dosage_form (
    code              text PRIMARY KEY CHECK (code ~ '^[a-z_]+$'),
    display           text NOT NULL,
    ocr_abbreviations text[] NOT NULL DEFAULT '{}',   -- lower case, as written on prescriptions
    count_unit        text REFERENCES ref.dose_unit(ucum_code),
    is_active         boolean NOT NULL DEFAULT true
);

-- ---------------------------------------------------------------------
-- Supply classes: the groups the rules are written for (9.6 table rows:
-- chronic default, sedatives/hypnotics, opioids, insulin, antibiotics).
-- ---------------------------------------------------------------------
CREATE TABLE catalog.supply_class (
    code        text PRIMARY KEY CHECK (code ~ '^[a-z_]+$'),
    name        text NOT NULL,
    description text,
    is_active   boolean NOT NULL DEFAULT true
);

-- ---------------------------------------------------------------------
-- Molecules: the generic ingredient. Clinical checks (allergy, duplicate
-- therapy) work on molecules and ATC classes, never on brand names.
-- ---------------------------------------------------------------------
CREATE TABLE catalog.molecule (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name           text NOT NULL,
    atc_code       text REFERENCES ref.atc_class(code),
    snomed_ct_code text CHECK (snomed_ct_code ~ '^[0-9]{6,18}$'),
    is_active      boolean NOT NULL DEFAULT true,
    created_at     timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_molecule_name ON catalog.molecule (lower(name));
CREATE INDEX ix_molecule_atc ON catalog.molecule (atc_code);
CREATE INDEX ix_molecule_name_trgm ON catalog.molecule USING gin (common.match_key(name) gin_trgm_ops);

-- One molecule can carry several ATC codes (aspirin: N02BA01 as a pain
-- killer, B01AC06 as an antiplatelet). Allergy matching by ATC prefix
-- alone would miss one of them, so every code is listed here.
CREATE TABLE catalog.molecule_atc (
    molecule_id uuid NOT NULL REFERENCES catalog.molecule(id),
    atc_code    text NOT NULL REFERENCES ref.atc_class(code),
    PRIMARY KEY (molecule_id, atc_code)
);
CREATE INDEX ix_molecule_atc_code ON catalog.molecule_atc (atc_code);

-- An allergen covers molecules directly (aspirin) or through an ATC class
-- (penicillins = J01C). This is the explicit list for direct cover.
CREATE TABLE catalog.allergen_molecule (
    allergen_id uuid NOT NULL REFERENCES ref.allergen(id),
    molecule_id uuid NOT NULL REFERENCES catalog.molecule(id),
    PRIMARY KEY (allergen_id, molecule_id)
);
CREATE INDEX ix_allergen_molecule_molecule ON catalog.allergen_molecule (molecule_id);

-- ---------------------------------------------------------------------
-- Medicines: one sellable product (brand + form + strength + pack).
-- ---------------------------------------------------------------------
CREATE SEQUENCE catalog.medicine_code_seq START 10001;

CREATE TABLE catalog.medicine (
    id                         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    medicine_code              text NOT NULL UNIQUE DEFAULT 'MED-' || nextval('catalog.medicine_code_seq'),
    brand_name                 text NOT NULL,
    display_name               text NOT NULL,          -- "Telma 40 mg tablet"
    manufacturer               text NOT NULL,
    dosage_form                text NOT NULL REFERENCES ref.dosage_form(code),
    strength_text              text NOT NULL,          -- "40 mg", "500 mg + 1 mg"; per-ingredient values in medicine_ingredient
    pack_size                  numeric(10,2) NOT NULL CHECK (pack_size > 0),
    pack_unit                  text NOT NULL REFERENCES ref.dose_unit(ucum_code),   -- {tbl}, mL ...
    mrp                        numeric(12,2) NOT NULL CHECK (mrp > 0),              -- reference MRP per pack; batch MRP lives on stock
    hsn_code                   text CHECK (hsn_code ~ '^[0-9]{4,8}$'),
    gst_rate                   numeric(5,2) NOT NULL CHECK (gst_rate BETWEEN 0 AND 28),
    atc_code                   text REFERENCES ref.atc_class(code),                -- primary ATC (95 script)
    drug_schedule              ref.drug_schedule NOT NULL,
    rx_required                boolean GENERATED ALWAYS AS (drug_schedule <> 'otc') STORED,
    supply_class_code          text NOT NULL REFERENCES catalog.supply_class(code),
    is_chronic                 boolean NOT NULL DEFAULT false,
    is_cold_chain              boolean NOT NULL DEFAULT false,
    is_high_risk               boolean NOT NULL DEFAULT false,
    substitution_allowed       boolean NOT NULL DEFAULT true,
    must_stay_in_original_pack boolean NOT NULL DEFAULT false,   -- cannot go into time-of-day pouches (PKG)
    status                     ref.medicine_status NOT NULL DEFAULT 'active',
    status_reason              text,
    snomed_ct_code             text CHECK (snomed_ct_code ~ '^[0-9]{6,18}$'),
    created_by                 uuid REFERENCES identity.user_account(id),
    updated_by                 uuid REFERENCES identity.user_account(id),
    created_at                 timestamptz NOT NULL DEFAULT now(),
    updated_at                 timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_medicine_status_reason CHECK (status IN ('active', 'inactive') OR status_reason IS NOT NULL),
    CONSTRAINT ck_medicine_cold_chain_pack CHECK (NOT is_cold_chain OR must_stay_in_original_pack),
    CONSTRAINT ux_medicine_product UNIQUE (brand_name, manufacturer, dosage_form, strength_text, pack_size)
);
CREATE INDEX ix_medicine_atc ON catalog.medicine (atc_code);
CREATE INDEX ix_medicine_schedule ON catalog.medicine (drug_schedule);
CREATE INDEX ix_medicine_supply_class ON catalog.medicine (supply_class_code);
CREATE INDEX ix_medicine_orderable ON catalog.medicine (status) WHERE status = 'active';
CREATE INDEX ix_medicine_brand_trgm ON catalog.medicine USING gin (common.match_key(brand_name) gin_trgm_ops);
CREATE TRIGGER trg_medicine_updated BEFORE UPDATE ON catalog.medicine
    FOR EACH ROW EXECUTE FUNCTION common.set_updated_at();

-- Composition: one row per active ingredient (combinations have several).
CREATE TABLE catalog.medicine_ingredient (
    medicine_id    uuid NOT NULL REFERENCES catalog.medicine(id),
    molecule_id    uuid NOT NULL REFERENCES catalog.molecule(id),
    strength_value numeric(12,4) NOT NULL CHECK (strength_value > 0),
    strength_unit  text NOT NULL REFERENCES ref.dose_unit(ucum_code),
    position       smallint NOT NULL DEFAULT 1 CHECK (position > 0),
    PRIMARY KEY (medicine_id, molecule_id)
);
CREATE INDEX ix_ingredient_molecule ON catalog.medicine_ingredient (molecule_id);

-- Other ways a medicine is written ("Telma 40", "Glycomet GP 1").
-- Pharmacist corrections of OCR suggestions add rows (source ocr_correction),
-- so matching improves with use.
CREATE TABLE catalog.medicine_alias (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    medicine_id uuid NOT NULL REFERENCES catalog.medicine(id),
    alias       text NOT NULL CHECK (length(alias) BETWEEN 2 AND 120),
    alias_key   text GENERATED ALWAYS AS (common.match_key(alias)) STORED,
    source      text NOT NULL CHECK (source IN ('manual', 'import', 'ocr_correction')),
    created_by  uuid REFERENCES identity.user_account(id),
    created_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ux_alias_per_medicine UNIQUE (medicine_id, alias_key)
);
CREATE INDEX ix_alias_key_trgm ON catalog.medicine_alias USING gin (alias_key gin_trgm_ops);

-- BR-CAT-004: block a medicine, a batch or a distributor for a quality concern.
-- Lifting a block is recorded, never deleted.
CREATE TABLE catalog.block (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    scope            text NOT NULL CHECK (scope IN ('medicine', 'batch', 'distributor')),
    medicine_id      uuid REFERENCES catalog.medicine(id),
    batch_no         text,
    distributor_name text,
    reason           text NOT NULL,
    source           text NOT NULL CHECK (source IN ('cdsco_alert', 'manufacturer_recall', 'quality_complaint', 'audit', 'other')),
    blocked_by       uuid NOT NULL REFERENCES identity.user_account(id),
    blocked_at       timestamptz NOT NULL DEFAULT now(),
    lifted_by        uuid REFERENCES identity.user_account(id),
    lifted_at        timestamptz,
    lift_reason      text,
    CONSTRAINT ck_block_target CHECK (
        (scope = 'medicine'    AND medicine_id IS NOT NULL AND batch_no IS NULL AND distributor_name IS NULL) OR
        (scope = 'batch'       AND medicine_id IS NOT NULL AND batch_no IS NOT NULL) OR
        (scope = 'distributor' AND distributor_name IS NOT NULL)),
    CONSTRAINT ck_block_lift CHECK ((lifted_at IS NULL) = (lifted_by IS NULL) AND (lifted_at IS NULL) = (lift_reason IS NULL))
);
CREATE INDEX ix_block_medicine_live ON catalog.block (medicine_id) WHERE lifted_at IS NULL;

-- ---------------------------------------------------------------------
-- Versioned rules (9.6 / 9.7). A rule set is written as a draft, sent for
-- approval, and approved by a different person. Once it leaves draft its
-- content is frozen. The rule set in force at a moment is the approved
-- one with the latest effective_from not after that moment. Every
-- verification decision records the rule set it used.
-- ---------------------------------------------------------------------
CREATE TABLE catalog.rule_set (
    id                     uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    version                int NOT NULL UNIQUE CHECK (version > 0),
    status                 ref.rule_set_status NOT NULL DEFAULT 'draft',
    change_summary         text NOT NULL,
    -- Prescription intake
    old_rx_warning_days    int NOT NULL CHECK (old_rx_warning_days > 0),       -- 2.11 "looks old"
    -- Refill and supply (used by the refill module; kept here so one approval covers them)
    order_by_buffer_days   int NOT NULL CHECK (order_by_buffer_days >= 0),
    lead_time_own_days     int NOT NULL CHECK (lead_time_own_days >= 0),
    lead_time_partner_days int NOT NULL CHECK (lead_time_partner_days >= 0),
    supply_green_above_days int NOT NULL CHECK (supply_green_above_days > 0),
    pharmacy_accept_minutes int NOT NULL CHECK (pharmacy_accept_minutes > 0),
    -- Maker-checker
    proposed_by            uuid NOT NULL REFERENCES identity.user_account(id),
    proposed_at            timestamptz NOT NULL DEFAULT now(),
    approved_by            uuid REFERENCES identity.user_account(id),
    approved_at            timestamptz,
    effective_from         timestamptz,
    rejected_by            uuid REFERENCES identity.user_account(id),
    rejected_at            timestamptz,
    rejection_reason       text,
    CONSTRAINT ck_rule_maker_checker CHECK (approved_by IS NULL OR approved_by <> proposed_by),
    CONSTRAINT ck_rule_approved CHECK (
        (status = 'approved') = (approved_by IS NOT NULL AND approved_at IS NOT NULL AND effective_from IS NOT NULL)),
    CONSTRAINT ck_rule_rejected CHECK (
        (status = 'rejected') = (rejected_by IS NOT NULL AND rejected_at IS NOT NULL AND rejection_reason IS NOT NULL))
);
CREATE INDEX ix_rule_set_effective ON catalog.rule_set (effective_from DESC) WHERE status = 'approved';

-- One row per supply class, plus optional rows for single medicines that
-- need a stricter or looser rule. A medicine row wins over its class row.
CREATE TABLE catalog.supply_limit (
    id                             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    rule_set_id                    uuid NOT NULL REFERENCES catalog.rule_set(id),
    supply_class_code              text REFERENCES catalog.supply_class(code),
    medicine_id                    uuid REFERENCES catalog.medicine(id),
    orderable                      boolean NOT NULL DEFAULT true,     -- false: blocked (opioids)
    max_days_supply                int CHECK (max_days_supply > 0),   -- NULL: as prescribed
    max_quantity                   numeric(10,2) CHECK (max_quantity > 0),
    quantity_unit                  text REFERENCES ref.dose_unit(ucum_code),
    early_refill_at_pct            numeric(5,2) NOT NULL DEFAULT 80
                                   CHECK (early_refill_at_pct BETWEEN 0 AND 100),  -- 100 = no early refill
    rx_validity_days               int NOT NULL CHECK (rx_validity_days > 0),
    max_refills                    smallint CHECK (max_refills >= 0),  -- NULL: no cap; 0: none
    overridable                    boolean NOT NULL DEFAULT true,
    override_needs_second_approver boolean NOT NULL DEFAULT false,
    note                           text,
    CONSTRAINT ck_limit_one_target CHECK (num_nonnulls(supply_class_code, medicine_id) = 1),
    CONSTRAINT ck_limit_qty_unit CHECK ((max_quantity IS NULL) = (quantity_unit IS NULL)),
    CONSTRAINT ck_limit_blocked_final CHECK (orderable OR NOT overridable)
);
CREATE UNIQUE INDEX ux_limit_class ON catalog.supply_limit (rule_set_id, supply_class_code) WHERE supply_class_code IS NOT NULL;
CREATE UNIQUE INDEX ux_limit_medicine ON catalog.supply_limit (rule_set_id, medicine_id) WHERE medicine_id IS NOT NULL;

-- Content of a rule set is frozen once it leaves draft. Only the status
-- and the approval or rejection columns may change after that.
CREATE OR REPLACE FUNCTION catalog.guard_rule_set()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        IF OLD.status <> 'draft' THEN
            RAISE EXCEPTION 'Rule set v% is % and cannot be deleted', OLD.version, OLD.status USING ERRCODE = 'P0001';
        END IF;
        RETURN OLD;
    END IF;
    IF OLD.status <> 'draft' AND (
           NEW.version, NEW.change_summary, NEW.old_rx_warning_days, NEW.order_by_buffer_days,
           NEW.lead_time_own_days, NEW.lead_time_partner_days, NEW.supply_green_above_days,
           NEW.pharmacy_accept_minutes, NEW.proposed_by)
       IS DISTINCT FROM (
           OLD.version, OLD.change_summary, OLD.old_rx_warning_days, OLD.order_by_buffer_days,
           OLD.lead_time_own_days, OLD.lead_time_partner_days, OLD.supply_green_above_days,
           OLD.pharmacy_accept_minutes, OLD.proposed_by) THEN
        RAISE EXCEPTION 'Rule set v% is % and its content is frozen', OLD.version, OLD.status USING ERRCODE = 'P0001';
    END IF;
    IF OLD.status IN ('approved', 'rejected') AND NEW.status IS DISTINCT FROM OLD.status THEN
        RAISE EXCEPTION 'Rule set v% is already %', OLD.version, OLD.status USING ERRCODE = 'P0001';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_rule_set_guard BEFORE UPDATE OR DELETE ON catalog.rule_set
    FOR EACH ROW EXECUTE FUNCTION catalog.guard_rule_set();

CREATE OR REPLACE FUNCTION catalog.guard_supply_limit()
RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    v_status ref.rule_set_status;
BEGIN
    SELECT status INTO v_status FROM catalog.rule_set
     WHERE id = CASE WHEN TG_OP = 'DELETE' THEN OLD.rule_set_id ELSE NEW.rule_set_id END;
    IF v_status <> 'draft' THEN
        RAISE EXCEPTION 'Limits of a % rule set cannot change', v_status USING ERRCODE = 'P0001';
    END IF;
    IF TG_OP = 'UPDATE' AND NEW.rule_set_id <> OLD.rule_set_id THEN
        RAISE EXCEPTION 'A limit cannot move to another rule set' USING ERRCODE = 'P0001';
    END IF;
    RETURN CASE WHEN TG_OP = 'DELETE' THEN OLD ELSE NEW END;
END $$;
CREATE TRIGGER trg_supply_limit_guard BEFORE INSERT OR UPDATE OR DELETE ON catalog.supply_limit
    FOR EACH ROW EXECUTE FUNCTION catalog.guard_supply_limit();

-- The rule set in force at a moment (default: now).
CREATE OR REPLACE FUNCTION catalog.rule_set_at(p_at timestamptz DEFAULT now())
RETURNS uuid LANGUAGE sql STABLE AS $$
    SELECT id FROM catalog.rule_set
     WHERE status = 'approved' AND effective_from <= p_at
     ORDER BY effective_from DESC, version DESC
     LIMIT 1
$$;

-- The limit that applies to one medicine under one rule set:
-- the medicine's own row if there is one, otherwise its class row.
CREATE OR REPLACE FUNCTION catalog.effective_limit(p_medicine uuid, p_rule_set uuid)
RETURNS SETOF catalog.supply_limit LANGUAGE sql STABLE AS $$
    SELECT l.*
      FROM catalog.supply_limit l
      JOIN catalog.medicine m ON m.id = p_medicine
     WHERE l.rule_set_id = p_rule_set
       AND (l.medicine_id = m.id OR l.supply_class_code = m.supply_class_code)
     ORDER BY (l.medicine_id IS NOT NULL) DESC
     LIMIT 1
$$;

-- Can this medicine be offered at all right now? Status and live blocks.
CREATE OR REPLACE VIEW catalog.v_orderable_medicine AS
SELECT m.*
  FROM catalog.medicine m
 WHERE m.status = 'active'
   AND NOT EXISTS (SELECT 1 FROM catalog.block b
                    WHERE b.scope = 'medicine' AND b.medicine_id = m.id AND b.lifted_at IS NULL);

-- Every allergen that covers a medicine, through any of its molecules:
-- directly (catalog.allergen_molecule) or by ATC class prefix.
CREATE OR REPLACE FUNCTION catalog.allergens_covering(p_medicine uuid)
RETURNS TABLE (allergen_id uuid, molecule_id uuid, matched_by text)
LANGUAGE sql STABLE AS $$
    SELECT am.allergen_id, mi.molecule_id, 'molecule'
      FROM catalog.medicine_ingredient mi
      JOIN catalog.allergen_molecule am ON am.molecule_id = mi.molecule_id
     WHERE mi.medicine_id = p_medicine
    UNION
    SELECT al.id, mi.molecule_id, 'atc:' || al.atc_code
      FROM catalog.medicine_ingredient mi
      JOIN catalog.molecule_atc ma ON ma.molecule_id = mi.molecule_id
      JOIN ref.allergen al ON al.atc_code IS NOT NULL AND ma.atc_code LIKE al.atc_code || '%'
     WHERE mi.medicine_id = p_medicine
$$;

-- Does this medicine conflict with any active allergy of this patient?
-- Checks every molecule in the medicine and every ATC code of each molecule,
-- and walks up the allergen tree (an allergy to "NSAIDs" covers aspirin).
CREATE OR REPLACE FUNCTION patient.medicine_allergy_conflicts(p_patient uuid, p_medicine uuid)
RETURNS TABLE (patient_allergen text, matched_allergen text, matched_by text, reaction text, verification text)
LANGUAGE sql STABLE AS $$
    WITH RECURSIVE patient_allergen AS (
        SELECT a.allergen_id AS root_id, a.allergen_id AS id, a.reaction, a.verification
          FROM patient.allergy a
         WHERE a.patient_id = p_patient AND a.removed_at IS NULL
           AND a.verification <> 'refuted' AND a.allergen_id IS NOT NULL
        UNION
        SELECT pa.root_id, child.id, pa.reaction, pa.verification
          FROM patient_allergen pa
          JOIN ref.allergen child ON child.parent_id = pa.id
    )
    SELECT DISTINCT root.name, hit.name, c.matched_by, pa.reaction, pa.verification
      FROM patient_allergen pa
      JOIN catalog.allergens_covering(p_medicine) c ON c.allergen_id = pa.id
      JOIN ref.allergen root ON root.id = pa.root_id
      JOIN ref.allergen hit  ON hit.id = pa.id
$$;

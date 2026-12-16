-- =====================================================================
-- 18  Allergen starter list (screen 1.10, BR-PAT-001, BR-GAP-001)
--
-- PLACEHOLDER: the PDF marks the allergen master list "To confirm". This
-- is a starter list so screen 1.10 can be built and tested. Every row
-- added here has is_confirmed = false until HealthRam's pharmacy team
-- reviews it; they then set is_confirmed = true, or correct or delete it.
-- The Hindi and Odia aliases need a native speaker's review too.
--
-- What it adds:
--   * ref.allergen_alias: everyday names patients type ("sulfa",
--     "Crocin", "moongphali"), so the search finds the right entry;
--   * a trigram index, so "contains" search stays fast as the list grows;
--   * the ATC classes the new allergens point at (WHO ATC 2025);
--   * about 45 allergens: medicine groups, medicines, foods and other.
--
-- Brand names (Crocin, Brufen, ...) are aliases only, to help patients
-- find the medicine; the allergy is recorded against the medicine.
--
-- Runs after 11_standards.sql (needs ref.atc_class). Re-runnable.
-- =====================================================================

SET client_encoding = 'UTF8';   -- the file is UTF-8 (Hindi and Odia names), whatever the console uses

CREATE EXTENSION IF NOT EXISTS pg_trgm;   -- fast ILIKE '%text%' search

CREATE TABLE IF NOT EXISTS ref.allergen_alias (
    allergen_id uuid NOT NULL REFERENCES ref.allergen(id) ON DELETE CASCADE,
    alias       text NOT NULL CHECK (length(btrim(alias)) BETWEEN 2 AND 60),
    PRIMARY KEY (allergen_id, alias)
);

CREATE INDEX IF NOT EXISTS ix_allergen_name_trgm
    ON ref.allergen USING gin (name gin_trgm_ops);
CREATE INDEX IF NOT EXISTS ix_allergen_alias_trgm
    ON ref.allergen_alias USING gin (alias gin_trgm_ops);

COMMENT ON TABLE ref.allergen_alias IS
    'Other names for an allergen that patients search by: everyday names, Hindi and Odia names, and brand names of a medicine.';

-- ---------------------------------------------------------------------
-- ATC classes the new allergens point at (parents before children)
-- ---------------------------------------------------------------------
INSERT INTO ref.atc_class (code, level, name, parent_code) VALUES
    ('V',       1, 'Various', NULL),
    ('C10',     2, 'Lipid modifying agents', 'C'),
    ('M04',     2, 'Antigout preparations', 'M'),
    ('N01',     2, 'Anesthetics', 'N'),
    ('N03',     2, 'Antiepileptics', 'N'),
    ('V08',     2, 'Contrast media', 'V'),
    ('C09A',    3, 'ACE inhibitors, plain', 'C09'),
    ('C10A',    3, 'Lipid modifying agents, plain', 'C10'),
    ('J01A',    3, 'Tetracyclines', 'J01'),
    ('J01D',    3, 'Other beta-lactam antibacterials', 'J01'),
    ('J01F',    3, 'Macrolides, lincosamides and streptogramins', 'J01'),
    ('J01M',    3, 'Quinolone antibacterials', 'J01'),
    ('M04A',    3, 'Antigout preparations', 'M04'),
    ('N01B',    3, 'Anesthetics, local', 'N01'),
    ('N02A',    3, 'Opioids', 'N02'),
    ('N03A',    3, 'Antiepileptics', 'N03'),
    ('V08A',    3, 'X-ray contrast media, iodinated', 'V08'),
    ('A10BB',   4, 'Sulfonylureas', 'A10B'),
    ('C10AA',   4, 'HMG CoA reductase inhibitors', 'C10A'),
    ('J01AA',   4, 'Tetracyclines', 'J01A'),
    ('J01CE',   4, 'Beta-lactamase sensitive penicillins', 'J01C'),
    ('J01DD',   4, 'Third-generation cephalosporins', 'J01D'),
    ('J01EE',   4, 'Combinations of sulfonamides and trimethoprim, incl. derivatives', 'J01E'),
    ('J01FA',   4, 'Macrolides', 'J01F'),
    ('J01MA',   4, 'Fluoroquinolones', 'J01M'),
    ('M01AB',   4, 'Acetic acid derivatives and related substances', 'M01A'),
    ('M01AE',   4, 'Propionic acid derivatives', 'M01A'),
    ('M04AA',   4, 'Preparations inhibiting uric acid production', 'M04A'),
    ('N01BB',   4, 'Amides', 'N01B'),
    ('N02BB',   4, 'Pyrazolones', 'N02B'),
    ('N02BE',   4, 'Anilides', 'N02B'),
    ('N03AB',   4, 'Hydantoin derivatives', 'N03A'),
    ('N03AF',   4, 'Carboxamide derivatives', 'N03A'),
    ('J01CA01', 5, 'Ampicillin', 'J01CA'),
    ('J01CE02', 5, 'Phenoxymethylpenicillin', 'J01CE'),
    ('J01DD08', 5, 'Cefixime', 'J01DD'),
    ('J01EE01', 5, 'Sulfamethoxazole and trimethoprim', 'J01EE'),
    ('J01FA10', 5, 'Azithromycin', 'J01FA'),
    ('J01MA02', 5, 'Ciprofloxacin', 'J01MA'),
    ('M01AB05', 5, 'Diclofenac', 'M01AB'),
    ('M01AE01', 5, 'Ibuprofen', 'M01AE'),
    ('M04AA01', 5, 'Allopurinol', 'M04AA'),
    ('N01BB02', 5, 'Lidocaine', 'N01BB'),
    ('N02BB02', 5, 'Metamizole sodium', 'N02BB'),
    ('N02BE01', 5, 'Paracetamol', 'N02BE'),
    ('N03AB02', 5, 'Phenytoin', 'N03AB'),
    ('N03AF01', 5, 'Carbamazepine', 'N03AF')
ON CONFLICT (code) DO NOTHING;

-- ---------------------------------------------------------------------
-- Medicine groups (drug_class): shown as "· medicine group"
-- ---------------------------------------------------------------------
INSERT INTO ref.allergen (id, name, kind, is_confirmed, atc_code) VALUES
    ('a0000000-0000-4000-8000-000000000101', 'Cephalosporins',           'drug_class', false, 'J01D'),
    ('a0000000-0000-4000-8000-000000000102', 'Macrolides',               'drug_class', false, 'J01FA'),
    ('a0000000-0000-4000-8000-000000000103', 'Fluoroquinolones',         'drug_class', false, 'J01MA'),
    ('a0000000-0000-4000-8000-000000000104', 'Tetracyclines',            'drug_class', false, 'J01AA'),
    ('a0000000-0000-4000-8000-000000000105', 'Opioids',                  'drug_class', false, 'N02A'),
    ('a0000000-0000-4000-8000-000000000106', 'ACE inhibitors',           'drug_class', false, 'C09A'),
    ('a0000000-0000-4000-8000-000000000107', 'Statins',                  'drug_class', false, 'C10AA'),
    ('a0000000-0000-4000-8000-000000000108', 'Anti-seizure medicines',   'drug_class', false, 'N03A'),
    ('a0000000-0000-4000-8000-000000000109', 'Local anaesthetics',       'drug_class', false, 'N01B'),
    ('a0000000-0000-4000-8000-000000000110', 'Iodinated contrast dye',   'drug_class', false, 'V08A'),
    ('a0000000-0000-4000-8000-000000000111', 'Sulfonylureas',            'drug_class', false, 'A10BB')
ON CONFLICT DO NOTHING;

-- ---------------------------------------------------------------------
-- Medicines (drug): shown as "· medicine"; parent = their group
-- ---------------------------------------------------------------------
INSERT INTO ref.allergen (id, name, kind, parent_id, is_confirmed, atc_code) VALUES
    ('a0000000-0000-4000-8000-000000000201', 'Penicillin V',      'drug', 'a0000000-0000-4000-8000-000000000001', false, 'J01CE02'),
    ('a0000000-0000-4000-8000-000000000202', 'Ampicillin',        'drug', 'a0000000-0000-4000-8000-000000000001', false, 'J01CA01'),
    ('a0000000-0000-4000-8000-000000000203', 'Cefixime',          'drug', 'a0000000-0000-4000-8000-000000000101', false, 'J01DD08'),
    ('a0000000-0000-4000-8000-000000000204', 'Azithromycin',      'drug', 'a0000000-0000-4000-8000-000000000102', false, 'J01FA10'),
    ('a0000000-0000-4000-8000-000000000205', 'Ciprofloxacin',     'drug', 'a0000000-0000-4000-8000-000000000103', false, 'J01MA02'),
    ('a0000000-0000-4000-8000-000000000206', 'Co-trimoxazole',    'drug', 'a0000000-0000-4000-8000-000000000002', false, 'J01EE01'),
    ('a0000000-0000-4000-8000-000000000207', 'Ibuprofen',         'drug', 'a0000000-0000-4000-8000-000000000003', false, 'M01AE01'),
    ('a0000000-0000-4000-8000-000000000208', 'Diclofenac',        'drug', 'a0000000-0000-4000-8000-000000000003', false, 'M01AB05'),
    ('a0000000-0000-4000-8000-000000000209', 'Paracetamol',       'drug', NULL,                                   false, 'N02BE01'),
    ('a0000000-0000-4000-8000-000000000210', 'Metamizole',        'drug', NULL,                                   false, 'N02BB02'),
    ('a0000000-0000-4000-8000-000000000211', 'Carbamazepine',     'drug', 'a0000000-0000-4000-8000-000000000108', false, 'N03AF01'),
    ('a0000000-0000-4000-8000-000000000212', 'Phenytoin',         'drug', 'a0000000-0000-4000-8000-000000000108', false, 'N03AB02'),
    ('a0000000-0000-4000-8000-000000000213', 'Lidocaine',         'drug', 'a0000000-0000-4000-8000-000000000109', false, 'N01BB02'),
    ('a0000000-0000-4000-8000-000000000214', 'Allopurinol',       'drug', NULL,                                   false, 'M04AA01')
ON CONFLICT DO NOTHING;

-- ---------------------------------------------------------------------
-- Foods (food): shown as "· food". Some tablets contain lactose,
-- gluten (wheat starch) or gelatin (capsule shells).
-- ---------------------------------------------------------------------
INSERT INTO ref.allergen (id, name, kind, is_confirmed) VALUES
    ('a0000000-0000-4000-8000-000000000301', 'Lactose',            'food', false),
    ('a0000000-0000-4000-8000-000000000302', 'Milk',               'food', false),
    ('a0000000-0000-4000-8000-000000000303', 'Egg',                'food', false),
    ('a0000000-0000-4000-8000-000000000304', 'Gluten (wheat)',     'food', false),
    ('a0000000-0000-4000-8000-000000000305', 'Soy',                'food', false),
    ('a0000000-0000-4000-8000-000000000306', 'Fish',               'food', false),
    ('a0000000-0000-4000-8000-000000000307', 'Shellfish',          'food', false),
    ('a0000000-0000-4000-8000-000000000308', 'Tree nuts',          'food', false),
    ('a0000000-0000-4000-8000-000000000309', 'Sesame',             'food', false),
    ('a0000000-0000-4000-8000-000000000310', 'Gelatin',            'food', false),
    ('a0000000-0000-4000-8000-000000000311', 'Mustard',            'food', false)
ON CONFLICT DO NOTHING;

-- ---------------------------------------------------------------------
-- Other (other): shown as "· other"
-- ---------------------------------------------------------------------
INSERT INTO ref.allergen (id, name, kind, is_confirmed) VALUES
    ('a0000000-0000-4000-8000-000000000401', 'Latex',                    'other', false),
    ('a0000000-0000-4000-8000-000000000402', 'Hair dye (PPD)',           'other', false),
    ('a0000000-0000-4000-8000-000000000403', 'Dust mites',               'other', false),
    ('a0000000-0000-4000-8000-000000000404', 'Pollen',                   'other', false),
    ('a0000000-0000-4000-8000-000000000405', 'Parthenium (congress grass)', 'other', false),
    ('a0000000-0000-4000-8000-000000000406', 'Insect stings',            'other', false),
    ('a0000000-0000-4000-8000-000000000407', 'Nickel',                   'other', false),
    ('a0000000-0000-4000-8000-000000000408', 'Povidone-iodine',          'other', false),
    ('a0000000-0000-4000-8000-000000000409', 'Adhesive plaster',         'other', false)
ON CONFLICT DO NOTHING;

-- ---------------------------------------------------------------------
-- Everyday names, Hindi and Odia names (Latin and native script), and
-- brand names. Search is case-insensitive.
-- ---------------------------------------------------------------------
INSERT INTO ref.allergen_alias (allergen_id, alias) VALUES
    -- seeded in 10_seed_reference.sql
    ('a0000000-0000-4000-8000-000000000001', 'Penicillin'),
    ('a0000000-0000-4000-8000-000000000001', 'Pencillin'),
    ('a0000000-0000-4000-8000-000000000002', 'Sulfa drugs'),
    ('a0000000-0000-4000-8000-000000000002', 'Sulpha drugs'),
    ('a0000000-0000-4000-8000-000000000002', 'Sulfa'),
    ('a0000000-0000-4000-8000-000000000003', 'Painkillers (NSAID)'),
    ('a0000000-0000-4000-8000-000000000003', 'Pain killer'),
    ('a0000000-0000-4000-8000-000000000004', 'Groundnut'),
    ('a0000000-0000-4000-8000-000000000004', 'Moongphali'),
    ('a0000000-0000-4000-8000-000000000004', 'मूंगफली'),
    ('a0000000-0000-4000-8000-000000000004', 'Chinabadam'),
    ('a0000000-0000-4000-8000-000000000004', 'ଚିନାବାଦାମ'),
    ('a0000000-0000-4000-8000-000000000011', 'Mox'),
    ('a0000000-0000-4000-8000-000000000011', 'Novamox'),
    ('a0000000-0000-4000-8000-000000000011', 'Augmentin'),
    ('a0000000-0000-4000-8000-000000000012', 'Disprin'),
    ('a0000000-0000-4000-8000-000000000012', 'Ecosprin'),
    -- medicine groups
    ('a0000000-0000-4000-8000-000000000101', 'Cephalosporin'),
    ('a0000000-0000-4000-8000-000000000102', 'Macrolide'),
    ('a0000000-0000-4000-8000-000000000103', 'Quinolones'),
    ('a0000000-0000-4000-8000-000000000105', 'Narcotic painkillers'),
    ('a0000000-0000-4000-8000-000000000107', 'Cholesterol medicines'),
    ('a0000000-0000-4000-8000-000000000108', 'Fits medicines'),
    ('a0000000-0000-4000-8000-000000000108', 'Epilepsy medicines'),
    ('a0000000-0000-4000-8000-000000000109', 'Numbing injection'),
    ('a0000000-0000-4000-8000-000000000110', 'CT scan dye'),
    ('a0000000-0000-4000-8000-000000000110', 'Contrast dye'),
    -- medicines
    ('a0000000-0000-4000-8000-000000000201', 'Phenoxymethylpenicillin'),
    ('a0000000-0000-4000-8000-000000000203', 'Taxim-O'),
    ('a0000000-0000-4000-8000-000000000203', 'Zifi'),
    ('a0000000-0000-4000-8000-000000000204', 'Azithral'),
    ('a0000000-0000-4000-8000-000000000204', 'Azee'),
    ('a0000000-0000-4000-8000-000000000205', 'Ciplox'),
    ('a0000000-0000-4000-8000-000000000206', 'Septran'),
    ('a0000000-0000-4000-8000-000000000206', 'Bactrim'),
    ('a0000000-0000-4000-8000-000000000206', 'Sulfamethoxazole'),
    ('a0000000-0000-4000-8000-000000000207', 'Brufen'),
    ('a0000000-0000-4000-8000-000000000207', 'Combiflam'),
    ('a0000000-0000-4000-8000-000000000208', 'Voveran'),
    ('a0000000-0000-4000-8000-000000000208', 'Voltaren'),
    ('a0000000-0000-4000-8000-000000000209', 'Crocin'),
    ('a0000000-0000-4000-8000-000000000209', 'Dolo'),
    ('a0000000-0000-4000-8000-000000000209', 'Calpol'),
    ('a0000000-0000-4000-8000-000000000209', 'Acetaminophen'),
    ('a0000000-0000-4000-8000-000000000210', 'Analgin'),
    ('a0000000-0000-4000-8000-000000000210', 'Novalgin'),
    ('a0000000-0000-4000-8000-000000000211', 'Tegretol'),
    ('a0000000-0000-4000-8000-000000000212', 'Eptoin'),
    ('a0000000-0000-4000-8000-000000000212', 'Dilantin'),
    ('a0000000-0000-4000-8000-000000000213', 'Lignocaine'),
    ('a0000000-0000-4000-8000-000000000213', 'Xylocaine'),
    ('a0000000-0000-4000-8000-000000000214', 'Zyloric'),
    -- foods
    ('a0000000-0000-4000-8000-000000000301', 'Milk sugar'),
    ('a0000000-0000-4000-8000-000000000302', 'Dairy'),
    ('a0000000-0000-4000-8000-000000000302', 'Doodh'),
    ('a0000000-0000-4000-8000-000000000302', 'दूध'),
    ('a0000000-0000-4000-8000-000000000302', 'Khira'),
    ('a0000000-0000-4000-8000-000000000302', 'କ୍ଷୀର'),
    ('a0000000-0000-4000-8000-000000000303', 'Anda'),
    ('a0000000-0000-4000-8000-000000000303', 'अंडा'),
    ('a0000000-0000-4000-8000-000000000303', 'ଅଣ୍ଡା'),
    ('a0000000-0000-4000-8000-000000000304', 'Wheat'),
    ('a0000000-0000-4000-8000-000000000304', 'Gehun'),
    ('a0000000-0000-4000-8000-000000000304', 'गेहूं'),
    ('a0000000-0000-4000-8000-000000000304', 'Atta'),
    ('a0000000-0000-4000-8000-000000000304', 'Maida'),
    ('a0000000-0000-4000-8000-000000000305', 'Soya'),
    ('a0000000-0000-4000-8000-000000000305', 'Soybean'),
    ('a0000000-0000-4000-8000-000000000306', 'Machhli'),
    ('a0000000-0000-4000-8000-000000000306', 'मछली'),
    ('a0000000-0000-4000-8000-000000000306', 'Machha'),
    ('a0000000-0000-4000-8000-000000000306', 'ମାଛ'),
    ('a0000000-0000-4000-8000-000000000307', 'Prawn'),
    ('a0000000-0000-4000-8000-000000000307', 'Shrimp'),
    ('a0000000-0000-4000-8000-000000000307', 'Crab'),
    ('a0000000-0000-4000-8000-000000000307', 'Jhinga'),
    ('a0000000-0000-4000-8000-000000000307', 'झींगा'),
    ('a0000000-0000-4000-8000-000000000307', 'Chingudi'),
    ('a0000000-0000-4000-8000-000000000307', 'ଚିଙ୍ଗୁଡ଼ି'),
    ('a0000000-0000-4000-8000-000000000308', 'Cashew'),
    ('a0000000-0000-4000-8000-000000000308', 'Kaju'),
    ('a0000000-0000-4000-8000-000000000308', 'Almond'),
    ('a0000000-0000-4000-8000-000000000308', 'Badam'),
    ('a0000000-0000-4000-8000-000000000308', 'Walnut'),
    ('a0000000-0000-4000-8000-000000000308', 'Akhrot'),
    ('a0000000-0000-4000-8000-000000000309', 'Til'),
    ('a0000000-0000-4000-8000-000000000309', 'तिल'),
    ('a0000000-0000-4000-8000-000000000309', 'Rasi'),
    ('a0000000-0000-4000-8000-000000000310', 'Capsule shell'),
    ('a0000000-0000-4000-8000-000000000311', 'Sarson'),
    ('a0000000-0000-4000-8000-000000000311', 'सरसों'),
    ('a0000000-0000-4000-8000-000000000311', 'Sorisa'),
    -- other
    ('a0000000-0000-4000-8000-000000000401', 'Rubber gloves'),
    ('a0000000-0000-4000-8000-000000000401', 'Rubber'),
    ('a0000000-0000-4000-8000-000000000402', 'Hair colour'),
    ('a0000000-0000-4000-8000-000000000402', 'Black henna'),
    ('a0000000-0000-4000-8000-000000000402', 'Kala mehendi'),
    ('a0000000-0000-4000-8000-000000000403', 'House dust'),
    ('a0000000-0000-4000-8000-000000000403', 'Dust'),
    ('a0000000-0000-4000-8000-000000000404', 'Hay fever'),
    ('a0000000-0000-4000-8000-000000000405', 'Gajar ghas'),
    ('a0000000-0000-4000-8000-000000000405', 'Congress grass'),
    ('a0000000-0000-4000-8000-000000000406', 'Bee sting'),
    ('a0000000-0000-4000-8000-000000000406', 'Wasp sting'),
    ('a0000000-0000-4000-8000-000000000406', 'Madhumakhi'),
    ('a0000000-0000-4000-8000-000000000407', 'Artificial jewellery'),
    ('a0000000-0000-4000-8000-000000000408', 'Betadine'),
    ('a0000000-0000-4000-8000-000000000408', 'Iodine'),
    ('a0000000-0000-4000-8000-000000000409', 'Band-aid'),
    ('a0000000-0000-4000-8000-000000000409', 'Surgical tape')
ON CONFLICT DO NOTHING;

-- =====================================================================
-- 14  Reference data for catalog and rx (all environments).
-- Runs after 13_rx.sql. Sample medicines and the first rule set are NOT
-- here: in production they are created through the admin console with
-- maker-checker. See 22_sample_catalog_rx.sql for local/test data.
-- =====================================================================

-- ATC classes needed by the pilot medicines (11_standards.sql seeded a starter set).
INSERT INTO ref.atc_class (code, level, name, parent_code) VALUES
    ('B',       1, 'Blood and blood forming organs', NULL),
    ('A02',     2, 'Drugs for acid related disorders', 'A'),
    ('B01',     2, 'Antithrombotic agents', 'B'),
    ('C08',     2, 'Calcium channel blockers', 'C'),
    ('C10',     2, 'Lipid modifying agents', 'C'),
    ('N05',     2, 'Psycholeptics', 'N'),
    ('A02B',    3, 'Drugs for peptic ulcer and gastro-oesophageal reflux disease', 'A02'),
    ('A10A',    3, 'Insulins and analogues', 'A10'),
    ('B01A',    3, 'Antithrombotic agents', 'B01'),
    ('C08C',    3, 'Selective calcium channel blockers with mainly vascular effects', 'C08'),
    ('C10A',    3, 'Lipid modifying agents, plain', 'C10'),
    ('N05C',    3, 'Hypnotics and sedatives', 'N05'),
    ('A02BC',   4, 'Proton pump inhibitors', 'A02B'),
    ('A10AE',   4, 'Insulins and analogues for injection, long-acting', 'A10A'),
    ('A10BB',   4, 'Sulfonylureas', 'A10B'),
    ('B01AC',   4, 'Platelet aggregation inhibitors excl. heparin', 'B01A'),
    ('C08CA',   4, 'Dihydropyridine derivatives', 'C08C'),
    ('C10AA',   4, 'HMG CoA reductase inhibitors', 'C10A'),
    ('N05CF',   4, 'Benzodiazepine related drugs', 'N05C'),
    ('A02BC02', 5, 'Pantoprazole', 'A02BC'),
    ('A10AE04', 5, 'Insulin glargine', 'A10AE'),
    ('A10BB12', 5, 'Glimepiride', 'A10BB'),
    ('B01AC06', 5, 'Acetylsalicylic acid', 'B01AC'),
    ('C08CA01', 5, 'Amlodipine', 'C08CA'),
    ('C09CA07', 5, 'Telmisartan', 'C09CA'),
    ('C10AA05', 5, 'Atorvastatin', 'C10AA'),
    ('N05CF02', 5, 'Zolpidem', 'N05CF')
ON CONFLICT (code) DO NOTHING;   -- 18_allergen_starter_list.sql adds some of these too

INSERT INTO ref.dosage_form (code, display, ocr_abbreviations, count_unit) VALUES
    ('tablet',      'Tablet',      '{tab,tabs,tablet,t}', '{tbl}'),
    ('capsule',     'Capsule',     '{cap,caps,capsule}',  '{cap}'),
    ('syrup',       'Syrup',       '{syp,syr,syrup}',     NULL),
    ('suspension',  'Suspension',  '{susp,suspension}',   NULL),
    ('injection',   'Injection',   '{inj,injection}',     NULL),
    ('insulin_pen', 'Insulin pen', '{pen,flexpen}',       NULL),
    ('drops',       'Drops',       '{gtt,drops,drop}',    '{drop}'),
    ('ointment',    'Ointment',    '{oint,ointment}',     NULL),
    ('cream',       'Cream',       '{crm,cream}',         NULL),
    ('inhaler',     'Inhaler',     '{inh,mdi,inhaler}',   '{puff}'),
    ('sachet',      'Sachet',      '{sac,sachet}',        '{sachet}');

INSERT INTO catalog.supply_class (code, name, description) VALUES
    ('chronic_default',     'Chronic (default)',     'Long-term medicines for diabetes, blood pressure, cholesterol, thyroid'),
    ('sedative_hypnotic',   'Sedatives / hypnotics', 'High-risk; short supply, no early refill'),
    ('opioid_analgesic',    'Opioid analgesics',     'Not supplied in the pilot'),
    ('insulin_cold_chain',  'Insulin (cold-chain)',  'Only where a cold-chain pharmacy delivers'),
    ('antibiotic',          'Antibiotics',           'As prescribed, short course'),
    ('acute_short_course',  'Acute / short course',  'Other short-term prescription medicines'),
    ('controlled_excluded', 'NDPS / Schedule X',     'Excluded in the pilot; cannot be overridden'),
    ('otc_general',         'Over the counter',      'No prescription needed');

-- Allowed prescription status moves (see 02-database-design.md §4).
INSERT INTO ref.rx_status_transition (from_status, to_status) VALUES
    ('draft',                    'received'),
    ('draft',                    'cancelled'),
    ('received',                 'ocr_processing'),
    ('received',                 'in_queue'),          -- OCR off or skipped
    ('received',                 'duplicate'),
    ('received',                 'cancelled'),
    ('ocr_processing',           'in_queue'),          -- OCR done or failed: always reaches a pharmacist
    ('ocr_processing',           'duplicate'),
    ('in_queue',                 'in_review'),
    ('in_queue',                 'duplicate'),
    ('in_queue',                 'cancelled'),
    ('in_review',                'in_queue'),          -- claim released or expired
    ('in_review',                'verified'),
    ('in_review',                'awaiting_second_approval'),
    ('in_review',                'clarification_needed'),
    ('in_review',                'needs_attention'),
    ('in_review',                'under_compliance_review'),
    ('in_review',                'duplicate'),         -- merged
    ('awaiting_second_approval', 'verified'),
    ('awaiting_second_approval', 'in_review'),         -- second approver declined
    ('clarification_needed',     'in_queue'),          -- answered
    ('clarification_needed',     'needs_attention'),   -- no answer in time
    ('clarification_needed',     'cancelled'),
    ('under_compliance_review',  'in_queue'),          -- found genuine
    ('under_compliance_review',  'needs_attention');   -- found not genuine

-- Reason codes. Codes 10_seed_reference.sql already has (RX_UNREADABLE,
-- RX_EXPIRED, RX_SUSPECTED_FAKE, QTY_ABOVE_LIMIT) are reused, not renamed.
INSERT INTO ref.reason_code (code, category, description, requires_second_approver) VALUES
    ('RX_MISSING_SIGNATURE',     'rx_clarify',    'Prescriber signature is missing',                         false),
    ('RX_DATE_UNREADABLE',       'rx_clarify',    'Prescription date cannot be read',                         false),
    ('RX_SUSPECTED_ALTERATION',  'rx_clarify',    'Part of the prescription looks changed; please confirm',   false),
    ('RX_INVALID_PRESCRIBER',    'rx_reject',     'Prescriber registration is missing or not valid',          false),
    ('RX_NOT_ORDERABLE',         'rx_reject',     'Medicine cannot be supplied (blocked, recalled, excluded)', false),
    ('LIMIT_DAYS_SUPPLY',        'rx_limit',      'Days supply reduced to the rule limit',                    false),
    ('LIMIT_QUANTITY',           'rx_limit',      'Quantity reduced to the rule limit',                       false),
    ('OVR_PRESCRIBER_CONFIRMED', 'override',      'Prescriber confirmed by phone',                            false),
    ('OVR_CLINICAL_NEED',        'override',      'Documented clinical need',                                 false),
    ('OVR_ALLERGY_ASSESSED',     'override',      'Allergy assessed as not relevant to this medicine',        true),
    ('SUSPECTED_TAMPERING',      'rx_suspicious', 'Image looks edited or altered',                            true),
    ('SUSPECTED_FRAUD',          'rx_suspicious', 'Prescriber not found or prescription reused',              true);

-- Permissions for this feature.
INSERT INTO identity.permission (code, description) VALUES
    ('rx.override.second_approve', 'Give the second approval for a high-risk override'),
    ('catalog.manage',             'Manage medicines, aliases and blocks'),
    ('catalog.rules.propose',      'Propose a rule-set change (maker)'),
    ('compliance.rx.review',       'Investigate prescriptions reported as suspicious');

-- Clinical lead: a senior HealthRam pharmacist who gives second approvals (7.6).
INSERT INTO identity.role (code, realm, description, is_scoped_to_pharmacy) VALUES
    ('clinical_lead', 'workforce', 'Senior pharmacist: second approval for high-risk overrides', false);

INSERT INTO identity.role_permission (role_code, permission_code) VALUES
    ('clinical_lead', 'rx.review'), ('clinical_lead', 'rx.override.approve'),
    ('clinical_lead', 'rx.override.second_approve'), ('clinical_lead', 'profile.view'),
    ('clinical_lead', 'catalog.rules.propose'),
    ('ops', 'catalog.manage'), ('ops', 'catalog.rules.propose'),
    ('compliance', 'compliance.rx.review');

INSERT INTO ref.fhir_mapping (schema_name, table_name, fhir_resource, abdm_profile, notes) VALUES
    ('catalog', 'molecule', 'Substance', NULL, 'Generic ingredient; ATC and SNOMED CT codes');

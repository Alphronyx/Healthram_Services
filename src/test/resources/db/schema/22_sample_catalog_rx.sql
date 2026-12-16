-- =====================================================================
-- 22  Sample catalog, rule set and prescriptions (local and test only).
-- Runs after 21_sample_data_standards.sql. Medicines, prices and rule
-- values are illustrative, not clinical or commercial truth.
-- Id prefixes: 9a… medicines  9b… prescriptions  9c… documents  9d… molecules
-- Every status change goes through UPDATE so the transition and history
-- triggers are exercised exactly as the application will use them.
-- =====================================================================

-- ---------------------------------------------------------------------
-- Molecules, ATC codes, allergen links
-- ---------------------------------------------------------------------
INSERT INTO catalog.molecule (id, name, atc_code) VALUES
    ('9d000000-0000-4000-8000-000000000001', 'Metformin',        'A10BA02'),
    ('9d000000-0000-4000-8000-000000000002', 'Telmisartan',      'C09CA07'),
    ('9d000000-0000-4000-8000-000000000003', 'Atorvastatin',     'C10AA05'),
    ('9d000000-0000-4000-8000-000000000004', 'Amlodipine',       'C08CA01'),
    ('9d000000-0000-4000-8000-000000000005', 'Acetylsalicylic acid', 'B01AC06'),
    ('9d000000-0000-4000-8000-000000000006', 'Zolpidem',         'N05CF02'),
    ('9d000000-0000-4000-8000-000000000007', 'Pantoprazole',     'A02BC02'),
    ('9d000000-0000-4000-8000-000000000008', 'Insulin glargine', 'A10AE04'),
    ('9d000000-0000-4000-8000-000000000009', 'Glimepiride',      'A10BB12'),
    ('9d000000-0000-4000-8000-000000000010', 'Amoxicillin',      'J01CA04');

INSERT INTO catalog.molecule_atc (molecule_id, atc_code)
SELECT id, atc_code FROM catalog.molecule;
-- Aspirin is also an analgesic: second ATC code.
INSERT INTO catalog.molecule_atc (molecule_id, atc_code) VALUES
    ('9d000000-0000-4000-8000-000000000005', 'N02BA01');

-- The seeded "Aspirin" allergen covers the molecule directly, whatever ATC code a product uses.
INSERT INTO catalog.allergen_molecule (allergen_id, molecule_id) VALUES
    ('a0000000-0000-4000-8000-000000000012', '9d000000-0000-4000-8000-000000000005'),
    ('a0000000-0000-4000-8000-000000000011', '9d000000-0000-4000-8000-000000000010');

-- ---------------------------------------------------------------------
-- Medicines (brands as written on the prototype prescriptions)
-- ---------------------------------------------------------------------
INSERT INTO catalog.medicine (id, brand_name, display_name, manufacturer, dosage_form, strength_text,
                              pack_size, pack_unit, mrp, hsn_code, gst_rate, atc_code, drug_schedule,
                              supply_class_code, is_chronic, is_cold_chain, is_high_risk,
                              substitution_allowed, must_stay_in_original_pack, created_by) VALUES
    ('9a000000-0000-4000-8000-000000000001', 'Glycomet 500', 'Glycomet 500 mg tablet', 'USV', 'tablet', '500 mg',
     20, '{tbl}', 70.66, '30049099', 5, 'A10BA02', 'h', 'chronic_default', true, false, false, true, false,
     'e0000000-0000-4000-8000-000000000006'),
    ('9a000000-0000-4000-8000-000000000002', 'Telma 40', 'Telma 40 mg tablet', 'Glenmark', 'tablet', '40 mg',
     15, '{tbl}', 82.50, '30049099', 5, 'C09CA07', 'h', 'chronic_default', true, false, false, true, false,
     'e0000000-0000-4000-8000-000000000006'),
    ('9a000000-0000-4000-8000-000000000003', 'Atorva 10', 'Atorva 10 mg tablet', 'Zydus', 'tablet', '10 mg',
     15, '{tbl}', 69.00, '30049099', 5, 'C10AA05', 'h', 'chronic_default', true, false, false, true, false,
     'e0000000-0000-4000-8000-000000000006'),
    ('9a000000-0000-4000-8000-000000000004', 'Amlong 5', 'Amlong 5 mg tablet', 'Micro Labs', 'tablet', '5 mg',
     15, '{tbl}', 27.00, '30049099', 5, 'C08CA01', 'h', 'chronic_default', true, false, false, true, false,
     'e0000000-0000-4000-8000-000000000006'),
    ('9a000000-0000-4000-8000-000000000005', 'Ecosprin 75', 'Ecosprin 75 mg tablet', 'USV', 'tablet', '75 mg',
     14, '{tbl}', 5.10, '30049099', 5, 'B01AC06', 'h', 'chronic_default', true, false, false, true, false,
     'e0000000-0000-4000-8000-000000000006'),
    ('9a000000-0000-4000-8000-000000000006', 'Zolfresh 10', 'Zolfresh 10 mg tablet', 'Abbott', 'tablet', '10 mg',
     10, '{tbl}', 98.00, '30049099', 5, 'N05CF02', 'h1', 'sedative_hypnotic', false, false, true, false, false,
     'e0000000-0000-4000-8000-000000000006'),
    ('9a000000-0000-4000-8000-000000000007', 'Pantocid 40', 'Pantocid 40 mg tablet', 'Sun Pharma', 'tablet', '40 mg',
     15, '{tbl}', 155.00, '30049099', 5, 'A02BC02', 'h', 'acute_short_course', false, false, false, true, false,
     'e0000000-0000-4000-8000-000000000006'),
    ('9a000000-0000-4000-8000-000000000008', 'Lantus SoloStar', 'Lantus 100 IU/mL SoloStar pen', 'Sanofi', 'insulin_pen', '100 IU/mL',
     3, 'mL', 620.00, '30043110', 5, 'A10AE04', 'h', 'insulin_cold_chain', true, true, true, false, true,
     'e0000000-0000-4000-8000-000000000006'),
    ('9a000000-0000-4000-8000-000000000009', 'Amaryl 1', 'Amaryl 1 mg tablet', 'Sanofi', 'tablet', '1 mg',
     30, '{tbl}', 140.00, '30049099', 5, 'A10BB12', 'h', 'chronic_default', true, false, false, true, false,
     'e0000000-0000-4000-8000-000000000006');

INSERT INTO catalog.medicine_ingredient (medicine_id, molecule_id, strength_value, strength_unit) VALUES
    ('9a000000-0000-4000-8000-000000000001', '9d000000-0000-4000-8000-000000000001', 500, 'mg'),
    ('9a000000-0000-4000-8000-000000000002', '9d000000-0000-4000-8000-000000000002', 40,  'mg'),
    ('9a000000-0000-4000-8000-000000000003', '9d000000-0000-4000-8000-000000000003', 10,  'mg'),
    ('9a000000-0000-4000-8000-000000000004', '9d000000-0000-4000-8000-000000000004', 5,   'mg'),
    ('9a000000-0000-4000-8000-000000000005', '9d000000-0000-4000-8000-000000000005', 75,  'mg'),
    ('9a000000-0000-4000-8000-000000000006', '9d000000-0000-4000-8000-000000000006', 10,  'mg'),
    ('9a000000-0000-4000-8000-000000000007', '9d000000-0000-4000-8000-000000000007', 40,  'mg'),
    ('9a000000-0000-4000-8000-000000000008', '9d000000-0000-4000-8000-000000000008', 100, '[iU]'),
    ('9a000000-0000-4000-8000-000000000009', '9d000000-0000-4000-8000-000000000009', 1,   'mg');

INSERT INTO catalog.medicine_alias (medicine_id, alias, source, created_by) VALUES
    ('9a000000-0000-4000-8000-000000000001', 'Metformin 500',  'manual', 'e0000000-0000-4000-8000-000000000006'),
    ('9a000000-0000-4000-8000-000000000002', 'Telmisartan 40', 'manual', 'e0000000-0000-4000-8000-000000000006'),
    ('9a000000-0000-4000-8000-000000000003', 'Atorvastatin 10','manual', 'e0000000-0000-4000-8000-000000000006'),
    ('9a000000-0000-4000-8000-000000000004', 'Amlodipine 5',   'manual', 'e0000000-0000-4000-8000-000000000006'),
    ('9a000000-0000-4000-8000-000000000005', 'Aspirin 75',     'manual', 'e0000000-0000-4000-8000-000000000006'),
    ('9a000000-0000-4000-8000-000000000006', 'Zolpidem 10',    'manual', 'e0000000-0000-4000-8000-000000000006'),
    ('9a000000-0000-4000-8000-000000000007', 'Pantoprazole 40','manual', 'e0000000-0000-4000-8000-000000000006'),
    ('9a000000-0000-4000-8000-000000000009', 'Glimepiride 1',  'manual', 'e0000000-0000-4000-8000-000000000006');

-- ---------------------------------------------------------------------
-- Rule set v1: proposed by Ops (Deepak), approved by Admin (Sanjay).
-- Values follow screen 9.6 ("values to confirm").
-- ---------------------------------------------------------------------
INSERT INTO catalog.rule_set (id, version, change_summary, old_rx_warning_days, order_by_buffer_days,
                              lead_time_own_days, lead_time_partner_days, supply_green_above_days,
                              pharmacy_accept_minutes, proposed_by) VALUES
    ('9e000000-0000-4000-8000-000000000001', 1, 'Pilot rules from screen 9.6', 180, 2, 1, 3, 10, 10,
     'e0000000-0000-4000-8000-000000000006');

INSERT INTO catalog.supply_limit (rule_set_id, supply_class_code, orderable, max_days_supply, max_quantity, quantity_unit,
                                  early_refill_at_pct, rx_validity_days, max_refills, overridable,
                                  override_needs_second_approver, note) VALUES
    ('9e000000-0000-4000-8000-000000000001', 'chronic_default',     true,  90,   NULL, NULL,    80,  180, NULL, true,  false, NULL),
    ('9e000000-0000-4000-8000-000000000001', 'sedative_hypnotic',   true,  14,   14,   '{tbl}', 100, 30,  0,    true,  true,  'Schedule H1: 1 month, no refills'),
    ('9e000000-0000-4000-8000-000000000001', 'opioid_analgesic',    false, NULL, NULL, NULL,    100, 30,  0,    false, false, 'Blocked in pilot'),
    ('9e000000-0000-4000-8000-000000000001', 'insulin_cold_chain',  true,  30,   NULL, NULL,    80,  180, NULL, true,  true,  'Cold-chain pharmacy only'),
    ('9e000000-0000-4000-8000-000000000001', 'antibiotic',          true,  14,   NULL, NULL,    100, 30,  0,    true,  false, 'As prescribed, max 14 days'),
    ('9e000000-0000-4000-8000-000000000001', 'acute_short_course',  true,  30,   NULL, NULL,    100, 30,  0,    true,  false, NULL),
    ('9e000000-0000-4000-8000-000000000001', 'controlled_excluded', false, NULL, NULL, NULL,    100, 30,  0,    false, false, 'NDPS / Schedule X excluded in pilot'),
    ('9e000000-0000-4000-8000-000000000001', 'otc_general',         true,  30,   NULL, NULL,    80,  365, NULL, true,  false, NULL);

UPDATE catalog.rule_set SET status = 'pending_approval' WHERE version = 1;
UPDATE catalog.rule_set
   SET status = 'approved', approved_by = 'e0000000-0000-4000-8000-000000000009',
       approved_at = now() - interval '30 days', effective_from = now() - interval '29 days'
 WHERE version = 1;

-- ---------------------------------------------------------------------
-- Patient-reported medicine (1.11) for Sunita
-- ---------------------------------------------------------------------
INSERT INTO patient.medicine_declaration (patient_id, takes_medicines, declared_by) VALUES
    ('b0000000-0000-4000-8000-000000000001', true, 'c0000000-0000-4000-8000-000000000001');

INSERT INTO patient.self_reported_medicine (patient_id, medicine_id, takes_morning, food_timing, source, added_by) VALUES
    ('b0000000-0000-4000-8000-000000000001', '9a000000-0000-4000-8000-000000000009', true, 'before_food', 'typed',
     'c0000000-0000-4000-8000-000000000001');

-- ---------------------------------------------------------------------
-- Prescription 1: verified (chronic: Metformin + Telmisartan)
-- ---------------------------------------------------------------------
INSERT INTO rx.prescriber (id, full_name, registration_no, council, clinic_name, speciality, created_by) VALUES
    ('9f000000-0000-4000-8000-000000000001', 'Dr. A. Menon', 'OCMR-45821', 'Odisha Council of Medical Registration',
     'City Diabetes Clinic', 'Diabetology', 'e0000000-0000-4000-8000-000000000001'),
    ('9f000000-0000-4000-8000-000000000002', 'Dr. S. Rao', 'OCMR-48122', 'Odisha Council of Medical Registration',
     'Heart Care Clinic', 'Cardiology', 'e0000000-0000-4000-8000-000000000001');

INSERT INTO rx.prescription (id, patient_id, channel, uploaded_by, created_at) VALUES
    ('9b000000-0000-4000-8000-000000000001', 'b0000000-0000-4000-8000-000000000001', 'app',
     'c0000000-0000-4000-8000-000000000001', now() - interval '20 days');
INSERT INTO rx.document (id, prescription_id, seq, quarantine_key, storage_key, mime_type, size_bytes, sha256,
                         page_count, upload_status, malware_scan, metadata_stripped, uploaded_by, stored_at) VALUES
    ('9c000000-0000-4000-8000-000000000001', '9b000000-0000-4000-8000-000000000001', 1,
     'quarantine/9c000000-0000-4000-8000-000000000001', 'rx/b0000000-0000-4000-8000-000000000001/9c000000-0000-4000-8000-000000000001.jpg',
     'image/jpeg', 2457600, decode(repeat('a1', 32), 'hex'), 1, 'stored', 'clean', true,
     'c0000000-0000-4000-8000-000000000001', now() - interval '20 days');

UPDATE rx.prescription SET status = 'received', submitted_at = now() - interval '20 days'
 WHERE id = '9b000000-0000-4000-8000-000000000001';
UPDATE rx.prescription SET status = 'in_queue', ocr_status = 'disabled'
 WHERE id = '9b000000-0000-4000-8000-000000000001';

SELECT set_config('app.actor_id', 'e0000000-0000-4000-8000-000000000001', false);
UPDATE rx.prescription SET status = 'in_review', claimed_by = 'e0000000-0000-4000-8000-000000000001',
       claimed_until = now() + interval '15 minutes'
 WHERE id = '9b000000-0000-4000-8000-000000000001';

INSERT INTO rx.prescription_line (id, prescription_id, line_no, status, source, medicine_id, drug_name_written,
                                  dose_morning, dose_afternoon, dose_night, frequency_code, dose_unit, food_timing,
                                  duration_days, prescribed_quantity, requested_days_supply, approved_quantity,
                                  approved_days_supply, refills_allowed, valid_until, confirmed_by, confirmed_at) VALUES
    ('9b100000-0000-4000-8000-000000000001', '9b000000-0000-4000-8000-000000000001', 1, 'confirmed', 'manual',
     '9a000000-0000-4000-8000-000000000001', 'Tab Metformin 500mg', 1, 0, 1, 'BD', '{tbl}', 'after_food',
     30, 60, 30, 60, 30, 2, (common.today_ist() - 20) + 180, 'e0000000-0000-4000-8000-000000000001', now() - interval '20 days'),
    ('9b100000-0000-4000-8000-000000000002', '9b000000-0000-4000-8000-000000000001', 2, 'confirmed', 'manual',
     '9a000000-0000-4000-8000-000000000002', 'Tab Telmisartan 40mg', 1, 0, 0, 'OD', '{tbl}', 'after_food',
     30, 30, 30, 30, 30, 2, (common.today_ist() - 20) + 180, 'e0000000-0000-4000-8000-000000000001', now() - interval '20 days');

INSERT INTO rx.check_run (id, prescription_id, rule_set_id, lines_snapshot, evaluated_by, evaluated_at) VALUES
    ('9b200000-0000-4000-8000-000000000001', '9b000000-0000-4000-8000-000000000001', '9e000000-0000-4000-8000-000000000001',
     '[{"line":1,"medicine":"MED-10001","days":30},{"line":2,"medicine":"MED-10002","days":30}]',
     'e0000000-0000-4000-8000-000000000001', now() - interval '20 days');
INSERT INTO rx.safety_check (check_run_id, line_id, check_type, result, message) VALUES
    ('9b200000-0000-4000-8000-000000000001', '9b100000-0000-4000-8000-000000000001', 'days_supply_limit', 'pass', 'Within 90 days'),
    ('9b200000-0000-4000-8000-000000000001', '9b100000-0000-4000-8000-000000000002', 'days_supply_limit', 'pass', 'Within 90 days'),
    ('9b200000-0000-4000-8000-000000000001', NULL, 'allergy', 'pass', 'No match with Penicillins');

INSERT INTO rx.decision (prescription_id, decision_type, actor_id, actor_pharmacist_id, actor_registration_no,
                         check_run_id, rule_set_id, lines_after, decided_at)
SELECT '9b000000-0000-4000-8000-000000000001', 'approve', ph.user_id, ph.id, ph.registration_no,
       '9b200000-0000-4000-8000-000000000001', '9e000000-0000-4000-8000-000000000001',
       '[{"line":1,"qty":60,"days":30},{"line":2,"qty":30,"days":30}]', now() - interval '20 days'
  FROM pharmacy.pharmacist ph WHERE ph.user_id = 'e0000000-0000-4000-8000-000000000001';

UPDATE rx.prescription
   SET status = 'verified', claimed_by = NULL, claimed_until = NULL,
       prescriber_id = '9f000000-0000-4000-8000-000000000001', prescription_date = common.today_ist() - 20,
       signature_present = true, rule_set_id = '9e000000-0000-4000-8000-000000000001',
       verified_by = 'e0000000-0000-4000-8000-000000000001', verified_at = now() - interval '20 days',
       valid_until = (common.today_ist() - 20) + 180
 WHERE id = '9b000000-0000-4000-8000-000000000001';

-- ---------------------------------------------------------------------
-- Prescription 2: OCR done, waiting in the queue (the 7.2 example)
-- ---------------------------------------------------------------------
INSERT INTO rx.prescription (id, patient_id, channel, uploaded_by, patient_note) VALUES
    ('9b000000-0000-4000-8000-000000000002', 'b0000000-0000-4000-8000-000000000001', 'app',
     'c0000000-0000-4000-8000-000000000001', 'New tablets from the heart doctor');
INSERT INTO rx.document (id, prescription_id, seq, quarantine_key, storage_key, mime_type, size_bytes, sha256,
                         page_count, upload_status, malware_scan, metadata_stripped, uploaded_by, stored_at) VALUES
    ('9c000000-0000-4000-8000-000000000002', '9b000000-0000-4000-8000-000000000002', 1,
     'quarantine/9c000000-0000-4000-8000-000000000002', 'rx/b0000000-0000-4000-8000-000000000001/9c000000-0000-4000-8000-000000000002.jpg',
     'image/jpeg', 1987000, decode(repeat('b2', 32), 'hex'), 1, 'stored', 'clean', true,
     'c0000000-0000-4000-8000-000000000001', now() - interval '12 minutes');

SELECT set_config('app.actor_id', 'c0000000-0000-4000-8000-000000000001', false);
UPDATE rx.prescription SET status = 'received', submitted_at = now() - interval '12 minutes'
 WHERE id = '9b000000-0000-4000-8000-000000000002';
SELECT set_config('app.actor_id', '', false);
UPDATE rx.prescription SET status = 'ocr_processing', ocr_status = 'running'
 WHERE id = '9b000000-0000-4000-8000-000000000002';

INSERT INTO rx.ocr_job (id, document_id, status, attempts, finished_at) OVERRIDING SYSTEM VALUE VALUES
    (900001, '9c000000-0000-4000-8000-000000000002', 'succeeded', 1, now() - interval '11 minutes');
INSERT INTO rx.ocr_result (id, document_id, page_no, job_id, engine, engine_version, feature, status,
                           raw_storage_key, page_width, page_height, mean_confidence, word_count, duration_ms) VALUES
    ('9b300000-0000-4000-8000-000000000001', '9c000000-0000-4000-8000-000000000002', 1, 900001, 'fake', 'test-1',
     'DOCUMENT_TEXT_DETECTION', 'succeeded', 'ocr-raw/9c000000-0000-4000-8000-000000000002/p1.json', 1240, 1754, 91.40, 46, 1830);

INSERT INTO rx.extracted_field (id, prescription_id, ocr_result_id, parser_version, field_type, line_index,
                                raw_text, normalized_value, confidence, bbox) VALUES
    ('9b400000-0000-4000-8000-000000000001', '9b000000-0000-4000-8000-000000000002', '9b300000-0000-4000-8000-000000000001',
     'rxparser-0.1', 'prescription_date', NULL, '18 Oct 2026', jsonb_build_object('date', common.today_ist()::text), 96,
     '{"x":0.62,"y":0.08,"w":0.18,"h":0.03}'),
    ('9b400000-0000-4000-8000-000000000002', '9b000000-0000-4000-8000-000000000002', '9b300000-0000-4000-8000-000000000001',
     'rxparser-0.1', 'prescriber_name', NULL, 'Dr. S. Rao, MD (Cardiology)', NULL, 93, '{"x":0.05,"y":0.05,"w":0.40,"h":0.03}'),
    ('9b400000-0000-4000-8000-000000000003', '9b000000-0000-4000-8000-000000000002', '9b300000-0000-4000-8000-000000000001',
     'rxparser-0.1', 'line_drug', 0, 'Tab Amlodipine 5mg', NULL, 98, '{"x":0.08,"y":0.21,"w":0.35,"h":0.03}'),
    ('9b400000-0000-4000-8000-000000000004', '9b000000-0000-4000-8000-000000000002', '9b300000-0000-4000-8000-000000000001',
     'rxparser-0.1', 'line_dose_pattern', 0, '1-0-0', '{"morning":1,"afternoon":0,"night":0}', 97, NULL),
    ('9b400000-0000-4000-8000-000000000005', '9b000000-0000-4000-8000-000000000002', '9b300000-0000-4000-8000-000000000001',
     'rxparser-0.1', 'line_drug', 1, 'Tab Ecosprin 75mg', NULL, 94, '{"x":0.08,"y":0.25,"w":0.35,"h":0.03}'),
    ('9b400000-0000-4000-8000-000000000006', '9b000000-0000-4000-8000-000000000002', '9b300000-0000-4000-8000-000000000001',
     'rxparser-0.1', 'line_drug', 2, 'Tab Zolpidem 10mg', NULL, 81, '{"x":0.08,"y":0.29,"w":0.35,"h":0.03}'),
    ('9b400000-0000-4000-8000-000000000007', '9b000000-0000-4000-8000-000000000002', '9b300000-0000-4000-8000-000000000001',
     'rxparser-0.1', 'line_duration', 2, 'x 90 days', '{"days":90}', 84, NULL);

INSERT INTO rx.match_candidate (extracted_field_id, medicine_id, rank, score, method) VALUES
    ('9b400000-0000-4000-8000-000000000003', '9a000000-0000-4000-8000-000000000004', 1, 0.97, 'alias'),
    ('9b400000-0000-4000-8000-000000000005', '9a000000-0000-4000-8000-000000000005', 1, 0.99, 'exact'),
    ('9b400000-0000-4000-8000-000000000006', '9a000000-0000-4000-8000-000000000006', 1, 0.95, 'alias');

INSERT INTO rx.prescription_line (prescription_id, line_no, status, source, ocr_line_index, medicine_id, drug_name_written,
                                  dose_morning, dose_afternoon, dose_night, duration_days, requested_days_supply) VALUES
    ('9b000000-0000-4000-8000-000000000002', 1, 'suggested', 'ocr', 0, '9a000000-0000-4000-8000-000000000004', 'Tab Amlodipine 5mg',   1, 0, 0, 30, 30),
    ('9b000000-0000-4000-8000-000000000002', 2, 'suggested', 'ocr', 1, '9a000000-0000-4000-8000-000000000005', 'Tab Ecosprin 75mg',    0, 1, 0, 30, 30),
    ('9b000000-0000-4000-8000-000000000002', 3, 'suggested', 'ocr', 2, '9a000000-0000-4000-8000-000000000006', 'Tab Zolpidem 10mg',    0, 0, 1, 90, 90);

UPDATE rx.prescription
   SET status = 'in_queue', ocr_status = 'done', lines_detected = 3,
       date_read = common.today_ist(), date_read_confidence = 96
 WHERE id = '9b000000-0000-4000-8000-000000000002';

-- ---------------------------------------------------------------------
-- Prescription 3: the same paper sent again on WhatsApp -> duplicate
-- ---------------------------------------------------------------------
INSERT INTO rx.prescription (id, patient_id, channel, external_ref) VALUES
    ('9b000000-0000-4000-8000-000000000003', 'b0000000-0000-4000-8000-000000000001', 'whatsapp', 'WA-30418');
INSERT INTO rx.document (id, prescription_id, seq, quarantine_key, storage_key, mime_type, size_bytes, sha256,
                         page_count, upload_status, malware_scan, metadata_stripped, stored_at) VALUES
    ('9c000000-0000-4000-8000-000000000003', '9b000000-0000-4000-8000-000000000003', 1,
     'quarantine/9c000000-0000-4000-8000-000000000003', 'rx/b0000000-0000-4000-8000-000000000001/9c000000-0000-4000-8000-000000000003.jpg',
     'image/jpeg', 1987000, decode(repeat('b2', 32), 'hex'), 1, 'stored', 'clean', true, now() - interval '5 minutes');
UPDATE rx.prescription SET status = 'received', submitted_at = now() - interval '5 minutes'
 WHERE id = '9b000000-0000-4000-8000-000000000003';
UPDATE rx.prescription SET status = 'duplicate', duplicate_of_id = '9b000000-0000-4000-8000-000000000002'
 WHERE id = '9b000000-0000-4000-8000-000000000003';

SELECT set_config('app.actor_id', '', false);

-- =====================================================================
-- 21  SAMPLE DATA for the standards (dev/test only)
-- Runs after 20_sample_data.sql. ABHA, HFR and HPR values are made up.
-- =====================================================================
BEGIN;

-- ABHA: Sunita linked and verified; Rajesh has a number, not yet verified;
-- Bijay and the children have none yet.
UPDATE patient.patient
   SET abha_number = '91234567890123', abha_address = 'sunita.mohanty@abdm',
       abha_verified_at = now() - interval '20 days', abha_verification_method = 'aadhaar_otp'
 WHERE id = 'b0000000-0000-4000-8000-000000000001';
UPDATE patient.patient
   SET abha_number = '91987654321098'
 WHERE id = 'b0000000-0000-4000-8000-000000000002';

INSERT INTO consent.consent_ledger (patient_id, consent_type, granted, given_by_account, capture_method, captured_at)
VALUES ('b0000000-0000-4000-8000-000000000001', 'abha_link',         true, 'c0000000-0000-4000-8000-000000000001', 'app_otp', now() - interval '20 days'),
       ('b0000000-0000-4000-8000-000000000001', 'abdm_record_share', true, 'c0000000-0000-4000-8000-000000000001', 'app_otp', now() - interval '20 days');

-- Registry IDs
UPDATE pharmacy.pharmacy SET hfr_id = 'IN2110000123', hfr_verified_at = now() - interval '18 days'
 WHERE id = 'f0000000-0000-4000-8000-000000000001';
UPDATE pharmacy.pharmacist SET hpr_id = '71-4472-0000-1111', hpr_verified_at = now() - interval '60 days'
 WHERE registration_no = 'OSPC-12345';
UPDATE pharmacy.pharmacist SET hpr_id = '71-4472-0000-2222'
 WHERE registration_no = 'OSPC-20981';

-- Coded conditions (SNOMED CT codes shown are examples to verify against a licensed release)
UPDATE patient.condition SET snomed_ct_code = '44054006' WHERE icd10_code = 'E11.9';
UPDATE patient.condition SET snomed_ct_code = '38341003' WHERE icd10_code = 'I10';

-- A hospital asked, through ABDM, to see Sunita's prescriptions; she agreed.
INSERT INTO consent.abdm_consent_artefact (artefact_id, patient_id, abha_address, requester_name, purpose_code,
                                           hi_types, data_from, data_to, expires_at, status)
VALUES ('CA-dev-0001', 'b0000000-0000-4000-8000-000000000001', 'sunita.mohanty@abdm',
        'Capital Hospital, Bhubaneswar', 'CAREMGT', '{Prescription}',
        now() - interval '1 year', now(), now() + interval '30 days', 'granted');

COMMIT;

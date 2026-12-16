-- =====================================================================
-- 30  RULE TESTS: each statement below MUST be refused by the database.
-- Every test prints PASS or FAIL. Nothing is kept: the file rolls back.
-- Run after 20_sample_data.sql.
-- =====================================================================
\set ON_ERROR_STOP on
BEGIN;

CREATE FUNCTION pg_temp.expect_refused(label text, stmt text)
RETURNS void LANGUAGE plpgsql AS $$
BEGIN
    BEGIN
        SET CONSTRAINTS ALL IMMEDIATE;   -- run deferred checks now, not at commit
        EXECUTE stmt;
        RAISE NOTICE 'FAIL  %: the database accepted it', label;
    EXCEPTION WHEN OTHERS THEN
        RAISE NOTICE 'PASS  %: %', label, SQLERRM;
    END;
END $$;

SELECT pg_temp.expect_refused('01 Active staff account without TOTP (MFA)',
  $q$INSERT INTO identity.user_account (realm, email, display_name, status)
     VALUES ('workforce', 'no.mfa@healthram.in', 'No MFA', 'active')$q$);

SELECT pg_temp.expect_refused('02 Consumer role given to a staff account',
  $q$INSERT INTO identity.user_role (user_id, role_code)
     VALUES ('e0000000-0000-4000-8000-000000000005', 'caregiver')$q$);

SELECT pg_temp.expect_refused('03 Pharmacy role without a pharmacy',
  $q$INSERT INTO identity.user_role (user_id, role_code)
     VALUES ('e0000000-0000-4000-8000-000000000004', 'pharmacy_staff')$q$);

SELECT pg_temp.expect_refused('04 Staff account linked to a patient',
  $q$INSERT INTO patient.account_link (account_id, patient_id, relationship, scope, granted_via_consent_id)
     SELECT 'e0000000-0000-4000-8000-000000000005', 'b0000000-0000-4000-8000-000000000001', 'carer', '{view}', max(id)
       FROM consent.consent_ledger WHERE patient_id = 'b0000000-0000-4000-8000-000000000001' AND consent_type = 'family_access'$q$);

SELECT pg_temp.expect_refused('05 Link resting on a withdrawn consent',
  $q$INSERT INTO patient.account_link (account_id, patient_id, relationship, scope, granted_via_consent_id)
     SELECT 'c0000000-0000-4000-8000-000000000003', 'b0000000-0000-4000-8000-000000000001', 'other_family', '{view}', max(id)
       FROM consent.consent_ledger WHERE patient_id = 'b0000000-0000-4000-8000-000000000001' AND consent_type = 'marketing' AND NOT granted$q$);

SELECT pg_temp.expect_refused('06 Link resting on another patient''s consent',
  $q$INSERT INTO patient.account_link (account_id, patient_id, relationship, scope, granted_via_consent_id)
     SELECT 'c0000000-0000-4000-8000-000000000003', 'b0000000-0000-4000-8000-000000000002', 'other_family', '{view}', max(id)
       FROM consent.consent_ledger WHERE patient_id = 'b0000000-0000-4000-8000-000000000001' AND consent_type = 'family_access'$q$);

SELECT pg_temp.expect_refused('07 Second "self" account for one patient',
  $q$INSERT INTO patient.account_link (account_id, patient_id, relationship, is_self, scope, granted_via_consent_id)
     SELECT 'c0000000-0000-4000-8000-000000000003', 'b0000000-0000-4000-8000-000000000001', 'self', true, '{view}', max(id)
       FROM consent.consent_ledger WHERE patient_id = 'b0000000-0000-4000-8000-000000000001' AND consent_type = 'terms'$q$);

SELECT pg_temp.expect_refused('08 Caregiver scope outside the fixed list',
  $q$INSERT INTO patient.account_link (account_id, patient_id, relationship, scope, granted_via_consent_id)
     SELECT 'c0000000-0000-4000-8000-000000000003', 'b0000000-0000-4000-8000-000000000001', 'other_family', '{delete_everything}', max(id)
       FROM consent.consent_ledger WHERE patient_id = 'b0000000-0000-4000-8000-000000000001' AND consent_type = 'family_access'$q$);

SELECT pg_temp.expect_refused('09 Same mobile twice in the consumer realm',
  $q$INSERT INTO identity.user_account (realm, mobile_e164, display_name)
     VALUES ('consumer', '+919437000001', 'Duplicate Sunita')$q$);

SELECT pg_temp.expect_refused('10 Pharmacy goes live without GSTIN and approval',
  $q$UPDATE pharmacy.pharmacy SET status = 'active' WHERE id = 'f0000000-0000-4000-8000-000000000002'$q$);

SELECT pg_temp.expect_refused('11 Guardian added for an adult',
  $q$INSERT INTO patient.guardian (patient_id, guardian_name, relationship, mobile_e164)
     VALUES ('b0000000-0000-4000-8000-000000000001', 'Someone', 'other', '+919437000099')$q$);

SELECT pg_temp.expect_refused('12 Consent ledger row changed (append-only)',
  $q$UPDATE consent.consent_ledger SET granted = false WHERE consent_type = 'terms'$q$);

SELECT pg_temp.expect_refused('13 Status history deleted (append-only)',
  $q$DELETE FROM patient.status_history$q$);

SELECT pg_temp.expect_refused('14 Supervising pharmacist with no pharmacy',
  $q$UPDATE pharmacy.pharmacist SET is_supervising = true WHERE registration_no = 'OSPC-12345'$q$);

SELECT pg_temp.expect_refused('15 Same registration number twice in one council',
  $q$INSERT INTO pharmacy.pharmacist (user_id, full_name, council, registration_no, registration_expiry)
     VALUES ('e0000000-0000-4000-8000-000000000005', 'Copy', 'Odisha State Pharmacy Council', 'OSPC-12345', DATE '2030-01-01')$q$);

SELECT pg_temp.expect_refused('16 Staff TOTP revoked while account active',
  $q$UPDATE identity.credential SET revoked_at = now()
      WHERE kind = 'totp' AND user_id = 'e0000000-0000-4000-8000-000000000005'$q$);

SELECT pg_temp.expect_refused('17 OTP attempts above the maximum',
  $q$UPDATE identity.otp_challenge SET attempts = 4 WHERE id = '70000000-0000-4000-8000-000000000003'$q$);

SELECT pg_temp.expect_refused('18 Two default addresses for one patient',
  $q$INSERT INTO patient.address (patient_id, label, recipient_name, recipient_mobile, line1, city, state, pincode, is_default)
     VALUES ('b0000000-0000-4000-8000-000000000001', 'work', 'Sunita', '+919437000001', 'Office 1', 'Bhubaneswar', 'Odisha', '751024', true)$q$);

SELECT pg_temp.expect_refused('19 ABHA number that is not 14 digits',
  $q$UPDATE patient.patient SET abha_number = '1234' WHERE id = 'b0000000-0000-4000-8000-000000000003'$q$);

SELECT pg_temp.expect_refused('20 Same ABHA number on two patients',
  $q$UPDATE patient.patient SET abha_number = '91234567890123' WHERE id = 'b0000000-0000-4000-8000-000000000003'$q$);

SELECT pg_temp.expect_refused('21 ABHA marked verified without saying how',
  $q$UPDATE patient.patient SET abha_verified_at = now() WHERE id = 'b0000000-0000-4000-8000-000000000002'$q$);

SELECT pg_temp.expect_refused('22 ATC code at the wrong level',
  $q$INSERT INTO ref.atc_class (code, level, name, parent_code) VALUES ('J01CA99', 4, 'Wrong level', 'J01CA')$q$);

SELECT pg_temp.expect_refused('23 Allergen pointing at an unknown ATC code',
  $q$INSERT INTO ref.allergen (name, kind, atc_code) VALUES ('Made-up', 'drug', 'ZZZ')$q$);

SELECT pg_temp.expect_refused('24 ABDM consent with an empty data range',
  $q$INSERT INTO consent.abdm_consent_artefact (artefact_id, patient_id, abha_address, requester_name, purpose_code,
       hi_types, data_from, data_to, expires_at, status)
     VALUES ('CA-bad', 'b0000000-0000-4000-8000-000000000001', 'sunita.mohanty@abdm', 'X', 'CAREMGT',
       '{Prescription}', now(), now() - interval '1 day', now() + interval '1 day', 'granted')$q$);

ROLLBACK;

-- =====================================================================
-- 20  SAMPLE DATA (development and testing only, never production)
-- One example of every persona, in one transaction so the deferred
-- "staff need MFA" check runs at COMMIT.
--
-- IDs are fixed and readable:
--   c0…  consumer accounts       e0…  workforce accounts
--   b0…  patients                f0…  pharmacies
--   90…  guardians               70…  OTP challenges    60… devices
-- Secrets below are DEV PLACEHOLDERS, not real hashes or keys.
-- =====================================================================
BEGIN;

-- ---------------------------------------------------------------------
-- Consumer accounts (sign in with mobile + OTP)
-- ---------------------------------------------------------------------
INSERT INTO identity.user_account (id, realm, mobile_e164, display_name, language_code, status, last_login_at) VALUES
    ('c0000000-0000-4000-8000-000000000001', 'consumer', '+919437000001', 'Sunita Mohanty',   'or', 'active', now() - interval '2 hours'),
    ('c0000000-0000-4000-8000-000000000002', 'consumer', '+919437000002', 'Rajesh Mohanty',   'en', 'active', now() - interval '1 day'),
    ('c0000000-0000-4000-8000-000000000003', 'consumer', '+919437000003', 'Priya Das',        'hi', 'active', now() - interval '3 days'),
    -- Decision 1: Subhashree is a HealthRam pharmacist AND a patient: two accounts.
    ('c0000000-0000-4000-8000-000000000004', 'consumer', '+919437000004', 'Subhashree Panda', 'en', 'active', now() - interval '5 days');

-- ---------------------------------------------------------------------
-- Workforce accounts (sign in with email + password + TOTP)
-- ---------------------------------------------------------------------
INSERT INTO identity.user_account (id, realm, email, mobile_e164, display_name, status) VALUES
    ('e0000000-0000-4000-8000-000000000001', 'workforce', 'subhashree.panda@healthram.in', '+919437000004', 'Subhashree Panda', 'active'),
    ('e0000000-0000-4000-8000-000000000002', 'workforce', 'manoj@jagannathmedical.in',     '+919437100001', 'Manoj Sahoo',      'active'),
    ('e0000000-0000-4000-8000-000000000003', 'workforce', 'laxmi@jagannathmedical.in',     '+919437100002', 'Laxmi Behera',     'active'),
    ('e0000000-0000-4000-8000-000000000004', 'workforce', 'ravi@jagannathmedical.in',      '+919437100003', 'Ravi Nayak',       'active'),
    ('e0000000-0000-4000-8000-000000000005', 'workforce', 'ayesha.khan@healthram.in',      NULL,            'Ayesha Khan',      'active'),
    ('e0000000-0000-4000-8000-000000000006', 'workforce', 'deepak.rath@healthram.in',      NULL,            'Deepak Rath',      'active'),
    ('e0000000-0000-4000-8000-000000000007', 'workforce', 'meera.patnaik@healthram.in',    NULL,            'Meera Patnaik',    'active'),
    ('e0000000-0000-4000-8000-000000000008', 'workforce', 'arjun.senapati@healthram.in',   NULL,            'Arjun Senapati',   'active'),
    ('e0000000-0000-4000-8000-000000000009', 'workforce', 'sanjay.mishra@healthram.in',    NULL,            'Sanjay Mishra',    'active'),
    -- Owner of a pharmacy still under review: account pending, no MFA yet (allowed).
    ('e0000000-0000-4000-8000-000000000010', 'workforce', 'pradeep@kalingapharmacy.in',    '+919437200001', 'Pradeep Swain',    'pending');

-- ---------------------------------------------------------------------
-- Credentials: PIN for consumers; password + TOTP for active staff
-- ---------------------------------------------------------------------
INSERT INTO identity.credential (user_id, kind, secret_hash)
SELECT id, 'pin', '$argon2id$v=19$m=65536,t=3,p=4$DEV-ONLY$pin-' || right(id::text, 2)
  FROM identity.user_account WHERE realm = 'consumer';

INSERT INTO identity.credential (user_id, kind, secret_hash)
SELECT id, 'password', '$argon2id$v=19$m=65536,t=3,p=4$DEV-ONLY$pwd-' || right(id::text, 2)
  FROM identity.user_account WHERE realm = 'workforce';

INSERT INTO identity.credential (user_id, kind, secret_encrypted)
SELECT id, 'totp', gen_random_bytes(32)          -- stands in for an encrypted TOTP seed
  FROM identity.user_account WHERE realm = 'workforce' AND status = 'active';

-- ---------------------------------------------------------------------
-- Pharmacies: one live (approved by admin Sanjay), one under review
-- ---------------------------------------------------------------------
INSERT INTO pharmacy.pharmacy (id, name, owner_name, mobile_e164, email, address_line, city, state, pincode,
                               status, drug_licence_no, drug_licence_expiry, gstin, approved_by, approved_at) VALUES
    ('f0000000-0000-4000-8000-000000000001', 'Jagannath Medical Stores', 'Manoj Sahoo', '+919437100001',
     'manoj@jagannathmedical.in', 'Plot 12, Janpath', 'Bhubaneswar', 'Odisha', '751001',
     'active', 'OD-BBSR-20B-04412', DATE '2028-03-31', '21ABCDE1234F1Z5',
     'e0000000-0000-4000-8000-000000000009', now() - interval '20 days'),
    ('f0000000-0000-4000-8000-000000000002', 'Kalinga Pharmacy', 'Pradeep Swain', '+919437200001',
     'pradeep@kalingapharmacy.in', 'College Square', 'Cuttack', 'Odisha', '753001',
     'under_review', 'OD-CTC-20B-01187', DATE '2027-11-30', NULL, NULL, NULL);

-- Pharmacists. Decision 2: Subhashree belongs to no pharmacy.
INSERT INTO pharmacy.pharmacist (user_id, pharmacy_id, full_name, council, registration_no, registration_expiry, is_supervising) VALUES
    ('e0000000-0000-4000-8000-000000000001', NULL, 'Subhashree Panda', 'Odisha State Pharmacy Council', 'OSPC-12345', DATE '2029-12-31', false),
    ('e0000000-0000-4000-8000-000000000003', 'f0000000-0000-4000-8000-000000000001', 'Laxmi Behera', 'Odisha State Pharmacy Council', 'OSPC-20981', DATE '2028-06-30', true);

INSERT INTO pharmacy.staff (pharmacy_id, user_id, staff_role) VALUES
    ('f0000000-0000-4000-8000-000000000001', 'e0000000-0000-4000-8000-000000000002', 'owner'),
    ('f0000000-0000-4000-8000-000000000001', 'e0000000-0000-4000-8000-000000000003', 'pharmacist'),
    ('f0000000-0000-4000-8000-000000000001', 'e0000000-0000-4000-8000-000000000004', 'counter'),
    ('f0000000-0000-4000-8000-000000000002', 'e0000000-0000-4000-8000-000000000010', 'owner');

-- ---------------------------------------------------------------------
-- Roles. Decision 3: pharmacy roles carry the pharmacy they apply to.
-- ---------------------------------------------------------------------
INSERT INTO identity.user_role (user_id, role_code, pharmacy_id, granted_by) VALUES
    ('c0000000-0000-4000-8000-000000000001', 'patient',             NULL, NULL),
    ('c0000000-0000-4000-8000-000000000002', 'patient',             NULL, NULL),
    ('c0000000-0000-4000-8000-000000000002', 'caregiver',           NULL, NULL),
    ('c0000000-0000-4000-8000-000000000003', 'caregiver',           NULL, NULL),
    ('c0000000-0000-4000-8000-000000000004', 'patient',             NULL, NULL),
    ('e0000000-0000-4000-8000-000000000001', 'pharmacist',          NULL, 'e0000000-0000-4000-8000-000000000009'),
    ('e0000000-0000-4000-8000-000000000002', 'pharmacy_owner',      'f0000000-0000-4000-8000-000000000001', 'e0000000-0000-4000-8000-000000000009'),
    ('e0000000-0000-4000-8000-000000000003', 'pharmacy_pharmacist', 'f0000000-0000-4000-8000-000000000001', 'e0000000-0000-4000-8000-000000000002'),
    ('e0000000-0000-4000-8000-000000000004', 'pharmacy_staff',      'f0000000-0000-4000-8000-000000000001', 'e0000000-0000-4000-8000-000000000002'),
    ('e0000000-0000-4000-8000-000000000005', 'support',             NULL, 'e0000000-0000-4000-8000-000000000009'),
    ('e0000000-0000-4000-8000-000000000006', 'ops',                 NULL, 'e0000000-0000-4000-8000-000000000009'),
    ('e0000000-0000-4000-8000-000000000007', 'finance',             NULL, 'e0000000-0000-4000-8000-000000000009'),
    ('e0000000-0000-4000-8000-000000000008', 'compliance',          NULL, 'e0000000-0000-4000-8000-000000000009'),
    ('e0000000-0000-4000-8000-000000000009', 'admin',               NULL, NULL),
    ('e0000000-0000-4000-8000-000000000010', 'pharmacy_owner',      'f0000000-0000-4000-8000-000000000002', 'e0000000-0000-4000-8000-000000000006');

-- ---------------------------------------------------------------------
-- OTP challenges, throttle, devices, sessions, login events
-- otp_hmac = HMAC-SHA256(code, 'dev-otp-key'). The dev code is 123456.
-- ---------------------------------------------------------------------
INSERT INTO identity.otp_challenge (id, purpose, mobile_e164, user_id, otp_hmac, attempts,
                                    created_at, resend_allowed_at, expires_at, verified_at, client_ip) VALUES
    ('70000000-0000-4000-8000-000000000001', 'sign_in', '+919437000001', 'c0000000-0000-4000-8000-000000000001',
     encode(hmac('123456', 'dev-otp-key', 'sha256'), 'hex'), 1,
     now() - interval '2 hours', now() - interval '2 hours' + interval '30 seconds',
     now() - interval '2 hours' + interval '5 minutes', now() - interval '2 hours' + interval '40 seconds', '203.0.113.10'),
    -- Priya proves she is Ananya's and Rohan's guardian by OTP.
    ('70000000-0000-4000-8000-000000000002', 'guardian_consent', '+919437000003', 'c0000000-0000-4000-8000-000000000003',
     encode(hmac('123456', 'dev-otp-key', 'sha256'), 'hex'), 1,
     now() - interval '3 days', now() - interval '3 days' + interval '30 seconds',
     now() - interval '3 days' + interval '5 minutes', now() - interval '3 days' + interval '50 seconds', '203.0.113.33'),
    -- Someone guessing OTPs for an unknown number: 3 wrong tries.
    ('70000000-0000-4000-8000-000000000003', 'sign_in', '+919999900000', NULL,
     encode(hmac('654321', 'dev-otp-key', 'sha256'), 'hex'), 3,
     now() - interval '10 minutes', now() - interval '10 minutes' + interval '30 seconds',
     now() - interval '5 minutes', NULL, '198.51.100.7');

-- Review finding C6: the lock is on the mobile number, for 15 minutes.
INSERT INTO identity.otp_throttle (mobile_e164, failed_attempts, window_started_at, locked_until) VALUES
    ('+919999900000', 3, now() - interval '10 minutes', now() + interval '5 minutes');

INSERT INTO identity.device (id, user_id, device_label, platform, push_token, fingerprint_hash, trusted) VALUES
    ('60000000-0000-4000-8000-000000000001', 'c0000000-0000-4000-8000-000000000001', 'Redmi Note 13', 'android', 'fcm-dev-token-sunita', 'fp-dev-01', true),
    ('60000000-0000-4000-8000-000000000002', 'c0000000-0000-4000-8000-000000000002', 'iPhone 15',     'ios',     'apns-dev-token-rajesh', 'fp-dev-02', true),
    ('60000000-0000-4000-8000-000000000003', 'e0000000-0000-4000-8000-000000000001', 'Chrome on Windows', 'web', NULL,                    'fp-dev-03', false);

-- Patients: 90-day refresh, long idle. Staff: 12-hour session, 30-minute idle.
INSERT INTO identity.session (user_id, device_id, refresh_token_hash, issued_at, expires_at, idle_timeout_minutes) VALUES
    ('c0000000-0000-4000-8000-000000000001', '60000000-0000-4000-8000-000000000001', 'rt-dev-hash-01', now() - interval '2 hours', now() + interval '90 days', 43200),
    ('c0000000-0000-4000-8000-000000000002', '60000000-0000-4000-8000-000000000002', 'rt-dev-hash-02', now() - interval '1 day',   now() + interval '89 days', 43200),
    ('e0000000-0000-4000-8000-000000000001', '60000000-0000-4000-8000-000000000003', 'rt-dev-hash-03', now() - interval '1 hour',  now() + interval '11 hours', 30);

INSERT INTO identity.login_event (occurred_at, user_id, mobile_e164, event, client_ip, device_id) VALUES
    (now() - interval '2 hours',    'c0000000-0000-4000-8000-000000000001', '+919437000001', 'otp_sent',   '203.0.113.10', '60000000-0000-4000-8000-000000000001'),
    (now() - interval '119 minutes','c0000000-0000-4000-8000-000000000001', '+919437000001', 'sign_in',    '203.0.113.10', '60000000-0000-4000-8000-000000000001'),
    (now() - interval '10 minutes', NULL,                                   '+919999900000', 'otp_failed', '198.51.100.7', NULL),
    (now() - interval '9 minutes',  NULL,                                   '+919999900000', 'otp_failed', '198.51.100.7', NULL),
    (now() - interval '8 minutes',  NULL,                                   '+919999900000', 'otp_locked', '198.51.100.7', NULL),
    (now() - interval '1 hour',     'e0000000-0000-4000-8000-000000000001', NULL,            'sign_in',    '10.0.0.21',    '60000000-0000-4000-8000-000000000003');

-- ---------------------------------------------------------------------
-- Patients
-- ---------------------------------------------------------------------
INSERT INTO patient.patient (id, full_name, date_of_birth, gender, mobile_e164, language_code,
                             enrollment_status, primary_pharmacy_id, assisted_packaging, text_size) VALUES
    -- Patient managing herself (diabetes, hypertension). Starts in 'started'; see the updates below.
    ('b0000000-0000-4000-8000-000000000001', 'Sunita Mohanty', DATE '1968-04-12', 'female', '+919437000001', 'or',
     'started', 'f0000000-0000-4000-8000-000000000001', false, 'normal'),
    -- Her son: a patient himself AND caregiver for his parents.
    ('b0000000-0000-4000-8000-000000000002', 'Rajesh Mohanty', DATE '1992-09-03', 'male', '+919437000002', 'en',
     'active', 'f0000000-0000-4000-8000-000000000001', false, 'normal'),
    -- Assisted patient: 81, no phone, needs packaging help. No account.
    ('b0000000-0000-4000-8000-000000000003', 'Bijay Mohanty', DATE '1945-01-20', 'male', NULL, 'or',
     'active', 'f0000000-0000-4000-8000-000000000001', true, 'large'),
    -- Minors with their mother as guardian. Rohan turns 18 on 2026-12-25.
    ('b0000000-0000-4000-8000-000000000004', 'Ananya Das', DATE '2011-06-30', 'female', NULL, 'hi',
     'active', NULL, false, 'normal'),
    ('b0000000-0000-4000-8000-000000000005', 'Rohan Das', DATE '2008-12-25', 'male', NULL, 'hi',
     'active', NULL, false, 'normal'),
    -- HealthRam pharmacist as a patient (her consumer account).
    ('b0000000-0000-4000-8000-000000000006', 'Subhashree Panda', DATE '1988-11-02', 'female', '+919437000004', 'en',
     'active', NULL, false, 'normal');

-- Sunita's enrollment steps: each change lands in patient.status_history.
SELECT set_config('app.reason', 'Consents captured in app', true);
UPDATE patient.patient SET enrollment_status = 'pending_consent' WHERE id = 'b0000000-0000-4000-8000-000000000001';
SELECT set_config('app.reason', 'Profile verified by pharmacist', true);
UPDATE patient.patient SET enrollment_status = 'active' WHERE id = 'b0000000-0000-4000-8000-000000000001';
SELECT set_config('app.reason', '', true);

-- Guardian for both minors (ends_on is set by trigger to each child's 18th birthday).
INSERT INTO patient.guardian (id, patient_id, guardian_name, relationship, mobile_e164, otp_challenge_id, verified_at) VALUES
    ('90000000-0000-4000-8000-000000000001', 'b0000000-0000-4000-8000-000000000004', 'Priya Das', 'mother', '+919437000003',
     '70000000-0000-4000-8000-000000000002', now() - interval '3 days'),
    ('90000000-0000-4000-8000-000000000002', 'b0000000-0000-4000-8000-000000000005', 'Priya Das', 'mother', '+919437000003',
     '70000000-0000-4000-8000-000000000002', now() - interval '3 days');

-- ---------------------------------------------------------------------
-- Consent ledger (append-only)
-- ---------------------------------------------------------------------
-- Adults consenting for themselves: terms, privacy, health data.
INSERT INTO consent.consent_ledger (patient_id, consent_type, granted, terms_doc_id, privacy_doc_id,
                                    given_by_account, capture_method, otp_challenge_id, client_ip, captured_at)
SELECT p.patient_id, t.code, true,
       'd0000000-0000-4000-8000-000000000001', 'd0000000-0000-4000-8000-000000000004',
       p.account_id, 'app_otp', NULL, '203.0.113.10', now() - interval '30 days'
  FROM (VALUES ('b0000000-0000-4000-8000-000000000001'::uuid, 'c0000000-0000-4000-8000-000000000001'::uuid),
               ('b0000000-0000-4000-8000-000000000002', 'c0000000-0000-4000-8000-000000000002'),
               ('b0000000-0000-4000-8000-000000000006', 'c0000000-0000-4000-8000-000000000004')) AS p(patient_id, account_id)
 CROSS JOIN (VALUES ('terms'), ('privacy'), ('health_data_processing')) AS t(code);

-- Sunita lets her son Rajesh act for her.
INSERT INTO consent.consent_ledger (patient_id, consent_type, granted, given_by_account, capture_method, captured_at, evidence_ref)
VALUES ('b0000000-0000-4000-8000-000000000001', 'family_access', true, 'c0000000-0000-4000-8000-000000000001',
        'app_otp', now() - interval '29 days', 'family_access v1.0 for Rajesh Mohanty');

-- Bijay has no phone: consent taken on an assisted call, recorded by Rajesh's account.
INSERT INTO consent.consent_ledger (patient_id, consent_type, granted, terms_doc_id, privacy_doc_id,
                                    given_by_account, capture_method, evidence_ref, captured_at)
SELECT 'b0000000-0000-4000-8000-000000000003', t.code, true,
       'd0000000-0000-4000-8000-000000000003', 'd0000000-0000-4000-8000-000000000006',
       'c0000000-0000-4000-8000-000000000002', 'assisted_call', 'CALL-2026-11-12-0912', now() - interval '28 days'
  FROM (VALUES ('terms'), ('privacy'), ('health_data_processing'), ('family_access')) AS t(code);

-- Minors: their guardian consents.
INSERT INTO consent.consent_ledger (patient_id, consent_type, granted, terms_doc_id, privacy_doc_id,
                                    given_by_guardian_id, capture_method, otp_challenge_id, client_ip, captured_at)
SELECT g.patient_id, t.code, true,
       'd0000000-0000-4000-8000-000000000002', 'd0000000-0000-4000-8000-000000000005',
       g.id, 'app_otp', '70000000-0000-4000-8000-000000000002', '203.0.113.33', now() - interval '3 days'
  FROM patient.guardian g
 CROSS JOIN (VALUES ('terms'), ('privacy'), ('health_data_processing'), ('guardian_consent'), ('family_access')) AS t(code);

-- Sunita opts in to WhatsApp, and later opts out of marketing she had accepted.
INSERT INTO consent.consent_ledger (patient_id, consent_type, granted, given_by_account, capture_method, captured_at) VALUES
    ('b0000000-0000-4000-8000-000000000001', 'whatsapp_messages', true,  'c0000000-0000-4000-8000-000000000001', 'app_otp', now() - interval '30 days'),
    ('b0000000-0000-4000-8000-000000000001', 'marketing',         true,  'c0000000-0000-4000-8000-000000000001', 'app_otp', now() - interval '30 days'),
    ('b0000000-0000-4000-8000-000000000001', 'marketing',         false, 'c0000000-0000-4000-8000-000000000001', 'app_otp', now() - interval '6 days');

-- ---------------------------------------------------------------------
-- Account links. Decision 4: fixed scopes, each resting on a consent row.
-- ---------------------------------------------------------------------
INSERT INTO patient.account_link (account_id, patient_id, relationship, is_self, scope, granted_via_consent_id)
SELECT v.account_id, v.patient_id, v.relationship, v.relationship = 'self', v.scope::ref.link_scope[],
       (SELECT max(cl.id) FROM consent.consent_ledger cl
         WHERE cl.patient_id = v.patient_id AND cl.consent_type = v.via AND cl.granted)
  FROM (VALUES
    -- Patients themselves
    ('c0000000-0000-4000-8000-000000000001'::uuid, 'b0000000-0000-4000-8000-000000000001'::uuid, 'self',     '{view,order,manage_consent,receive_reminders}', 'terms'),
    ('c0000000-0000-4000-8000-000000000002',       'b0000000-0000-4000-8000-000000000002',       'self',     '{view,order,manage_consent,receive_reminders}', 'terms'),
    ('c0000000-0000-4000-8000-000000000004',       'b0000000-0000-4000-8000-000000000006',       'self',     '{view,order,manage_consent,receive_reminders}', 'terms'),
    -- Rajesh for his mother: may view, order and get reminders, but not change her consents
    ('c0000000-0000-4000-8000-000000000002',       'b0000000-0000-4000-8000-000000000001',       'son',      '{view,order,receive_reminders}',                'family_access'),
    -- Rajesh for his father, who has no phone: full care
    ('c0000000-0000-4000-8000-000000000002',       'b0000000-0000-4000-8000-000000000003',       'son',      '{view,order,manage_consent,receive_reminders}', 'family_access'),
    -- Priya for her children
    ('c0000000-0000-4000-8000-000000000003',       'b0000000-0000-4000-8000-000000000004',       'parent',   '{view,order,manage_consent,receive_reminders}', 'guardian_consent'),
    ('c0000000-0000-4000-8000-000000000003',       'b0000000-0000-4000-8000-000000000005',       'parent',   '{view,order,manage_consent,receive_reminders}', 'guardian_consent')
  ) AS v(account_id, patient_id, relationship, scope, via);

-- ---------------------------------------------------------------------
-- Profiles: addresses, allergies, conditions
-- ---------------------------------------------------------------------
INSERT INTO patient.address (patient_id, label, label_name, recipient_name, recipient_mobile, line1, area, landmark, city, state, pincode, is_default) VALUES
    ('b0000000-0000-4000-8000-000000000001', 'home', NULL, 'Sunita Mohanty', '+919437000001', 'House 44, Lane 3', 'Saheed Nagar', 'Near Ram Mandir', 'Bhubaneswar', 'Odisha', '751001', true),
    ('b0000000-0000-4000-8000-000000000002', 'home', NULL, 'Rajesh Mohanty', '+919437000002', 'Flat 6B, Utkal Residency', 'Patia', NULL, 'Bhubaneswar', 'Odisha', '751024', true),
    ('b0000000-0000-4000-8000-000000000003', 'home', NULL, 'Rajesh Mohanty', '+919437000002', 'House 44, Lane 3', 'Saheed Nagar', 'Near Ram Mandir', 'Bhubaneswar', 'Odisha', '751001', true),
    ('b0000000-0000-4000-8000-000000000004', 'home', NULL, 'Priya Das', '+919437000003', '17 Buxi Bazaar', 'Buxi Bazaar', NULL, 'Cuttack', 'Odisha', '753001', true),
    ('b0000000-0000-4000-8000-000000000005', 'home', NULL, 'Priya Das', '+919437000003', '17 Buxi Bazaar', 'Buxi Bazaar', NULL, 'Cuttack', 'Odisha', '753001', true),
    -- Unserved PIN code: allowed on an address, flagged at checkout.
    ('b0000000-0000-4000-8000-000000000006', 'other', 'Parents', 'Subhashree Panda', '+919437000004', 'Gandhi Nagar 2nd Lane', NULL, NULL, 'Berhampur', 'Odisha', '760001', false);

-- Screen 1.9: Subhashree asked to be told when delivery starts at her parents' Berhampur
-- address. Not her default address, so it is not sent even when 760001 opens.
INSERT INTO patient.delivery_waitlist (patient_id, account_id, pincode, mobile_e164, language_code, requested_at, next_attempt_at) VALUES
    ('b0000000-0000-4000-8000-000000000006', 'c0000000-0000-4000-8000-000000000004', '760001', '+919437000004', 'en', now() - interval '3 days', now() - interval '3 days');

INSERT INTO patient.allergy_declaration (patient_id, has_allergies) VALUES
    ('b0000000-0000-4000-8000-000000000001', 'yes'),
    ('b0000000-0000-4000-8000-000000000002', 'no'),
    ('b0000000-0000-4000-8000-000000000003', 'unsure'),
    ('b0000000-0000-4000-8000-000000000004', 'yes'),
    ('b0000000-0000-4000-8000-000000000005', 'no'),
    ('b0000000-0000-4000-8000-000000000006', 'no');

INSERT INTO patient.allergy (patient_id, allergen_id, free_text, kind, reaction, verification, verified_by, verified_at) VALUES
    ('b0000000-0000-4000-8000-000000000001', 'a0000000-0000-4000-8000-000000000001', NULL, 'drug_class', 'Rash and swelling', 'pharmacist_verified',
     'e0000000-0000-4000-8000-000000000001', now() - interval '25 days'),
    ('b0000000-0000-4000-8000-000000000004', 'a0000000-0000-4000-8000-000000000004', NULL, 'food', 'Hives', 'patient_reported', NULL, NULL),
    ('b0000000-0000-4000-8000-000000000003', NULL, 'Some painkiller, name not known', 'drug', 'Stomach upset', 'patient_reported', NULL, NULL);

-- Sunita answered the pregnancy question on 1.10 herself.
INSERT INTO patient.pregnancy_status (patient_id, status, declared_by) VALUES
    ('b0000000-0000-4000-8000-000000000001', 'no', 'c0000000-0000-4000-8000-000000000001');

INSERT INTO patient.condition (patient_id, description, icd10_code, verification, verified_by, verified_at) VALUES
    ('b0000000-0000-4000-8000-000000000001', 'Type 2 diabetes',      'E11.9', 'pharmacist_verified', 'e0000000-0000-4000-8000-000000000001', now() - interval '25 days'),
    ('b0000000-0000-4000-8000-000000000001', 'High blood pressure',  'I10',   'pharmacist_verified', 'e0000000-0000-4000-8000-000000000001', now() - interval '25 days'),
    ('b0000000-0000-4000-8000-000000000003', 'Heart failure',        'I50.9', 'patient_reported',    NULL, NULL),
    ('b0000000-0000-4000-8000-000000000003', 'Type 2 diabetes',      'E11.9', 'patient_reported',    NULL, NULL),
    ('b0000000-0000-4000-8000-000000000004', 'Asthma',               'J45.909', 'patient_reported', NULL, NULL);

COMMIT;

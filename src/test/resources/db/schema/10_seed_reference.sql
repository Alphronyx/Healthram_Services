-- =====================================================================
-- 10  Reference data every environment needs (dev, test, production):
--     languages, pincodes, reason codes, allergens, roles, permissions,
--     consent types, legal documents
-- =====================================================================
BEGIN;

INSERT INTO ref.language (code, name_en, name_native) VALUES
    ('en', 'English', 'English'),
    ('hi', 'Hindi',   'हिन्दी'),
    ('or', 'Odia',    'ଓଡ଼ିଆ');

INSERT INTO ref.pincode_service_area (pincode, city, state, is_serviceable, express_available, cold_chain_available) VALUES
    ('751001', 'Bhubaneswar', 'Odisha', true,  true,  true),
    ('751024', 'Bhubaneswar', 'Odisha', true,  true,  false),
    ('753001', 'Cuttack',     'Odisha', true,  false, false),
    ('760001', 'Berhampur',   'Odisha', false, false, false),
    ('768001', 'Sambalpur',   'Odisha', false, false, false);

INSERT INTO ref.reason_code (code, category, description, requires_second_approver) VALUES
    ('RX_UNREADABLE',     'rx_clarify', 'Prescription image is unreadable',             false),
    ('RX_EXPIRED',        'rx_reject',  'Prescription is past its validity',            false),
    ('RX_SUSPECTED_FAKE', 'rx_reject',  'Prescription appears altered or not genuine',  true),
    ('QTY_ABOVE_LIMIT',   'override',   'Quantity above the supply limit',              true),
    ('ADDRESS_UNSERVED',  'enrollment', 'Delivery PIN code is not served yet',          false);

INSERT INTO ref.allergen (id, name, kind, is_confirmed) VALUES
    ('a0000000-0000-4000-8000-000000000001', 'Penicillins',  'drug_class', true),
    ('a0000000-0000-4000-8000-000000000002', 'Sulfonamides', 'drug_class', true),
    ('a0000000-0000-4000-8000-000000000003', 'NSAIDs',       'drug_class', true),
    ('a0000000-0000-4000-8000-000000000004', 'Peanuts',      'food',       true);
INSERT INTO ref.allergen (id, name, kind, parent_id, is_confirmed) VALUES
    ('a0000000-0000-4000-8000-000000000011', 'Amoxicillin', 'drug', 'a0000000-0000-4000-8000-000000000001', true),
    ('a0000000-0000-4000-8000-000000000012', 'Aspirin',     'drug', 'a0000000-0000-4000-8000-000000000003', true);

-- Roles: one per persona. Realm and pharmacy scope enforced by trigger.
INSERT INTO identity.role (code, realm, description, is_scoped_to_pharmacy) VALUES
    ('patient',             'consumer',  'Patient managing their own care',                         false),
    ('caregiver',           'consumer',  'Family member or carer acting for linked patients',       false),
    ('pharmacist',          'workforce', 'HealthRam pharmacist who reviews prescriptions',          false),
    ('pharmacy_owner',      'workforce', 'Owner of a partner pharmacy',                             true),
    ('pharmacy_pharmacist', 'workforce', 'Registered pharmacist dispensing at a partner pharmacy',  true),
    ('pharmacy_staff',      'workforce', 'Counter or packing staff at a partner pharmacy',          true),
    ('support',             'workforce', 'Customer support agent',                                  false),
    ('ops',                 'workforce', 'Operations: exceptions, pharmacy network',                false),
    ('finance',             'workforce', 'Payments, refunds, payouts',                              false),
    ('compliance',          'workforce', 'Audit, incidents, data protection',                       false),
    ('admin',               'workforce', 'Users, roles, rule approvals',                            false);

INSERT INTO identity.permission (code, description) VALUES
    ('profile.view',              'View a patient profile within scope'),
    ('profile.edit',              'Edit a patient profile within scope'),
    ('rx.upload',                 'Upload a prescription'),
    ('order.place',               'Place an order'),
    ('consent.manage',            'Grant or withdraw consents'),
    ('rx.review',                 'Review prescriptions in the queue'),
    ('rx.override.approve',       'Approve a clinical override'),
    ('callback.handle',           'Handle pharmacist call-back requests'),
    ('pharmacy.orders.view',      'See the pharmacy''s own order queue'),
    ('pharmacy.orders.dispense',  'Dispense and sign accuracy checks'),
    ('pharmacy.orders.pack',      'Pick, pack and hand over orders'),
    ('pharmacy.staff.manage',     'Manage the pharmacy''s own staff'),
    ('pharmacy.onboarding.submit','Submit onboarding documents'),
    ('support.patient.view',      'View patient records for support (logged)'),
    ('support.order.assist',      'Place or change orders for a patient'),
    ('ops.exceptions.manage',     'Work the exceptions queue'),
    ('ops.pharmacy.approve',      'Approve pharmacies to go live'),
    ('finance.refund.approve',    'Approve refunds'),
    ('finance.payout.approve',    'Approve pharmacy payouts'),
    ('compliance.audit.view',     'Read audit logs'),
    ('compliance.incident.manage','Manage security incidents'),
    ('admin.users.manage',        'Create staff accounts and grant roles'),
    ('admin.rules.approve',       'Approve rule-set changes (checker)');

INSERT INTO identity.role_permission (role_code, permission_code) VALUES
    ('patient', 'profile.view'), ('patient', 'profile.edit'), ('patient', 'rx.upload'),
    ('patient', 'order.place'), ('patient', 'consent.manage'),
    ('caregiver', 'profile.view'), ('caregiver', 'profile.edit'), ('caregiver', 'rx.upload'),
    ('caregiver', 'order.place'), ('caregiver', 'consent.manage'),
    ('pharmacist', 'rx.review'), ('pharmacist', 'rx.override.approve'), ('pharmacist', 'callback.handle'),
    ('pharmacist', 'profile.view'),
    ('pharmacy_owner', 'pharmacy.orders.view'), ('pharmacy_owner', 'pharmacy.staff.manage'),
    ('pharmacy_owner', 'pharmacy.onboarding.submit'),
    ('pharmacy_pharmacist', 'pharmacy.orders.view'), ('pharmacy_pharmacist', 'pharmacy.orders.dispense'),
    ('pharmacy_pharmacist', 'pharmacy.orders.pack'),
    ('pharmacy_staff', 'pharmacy.orders.view'), ('pharmacy_staff', 'pharmacy.orders.pack'),
    ('support', 'support.patient.view'), ('support', 'support.order.assist'),
    ('ops', 'ops.exceptions.manage'), ('ops', 'ops.pharmacy.approve'),
    ('finance', 'finance.refund.approve'), ('finance', 'finance.payout.approve'),
    ('compliance', 'compliance.audit.view'), ('compliance', 'compliance.incident.manage'),
    ('admin', 'admin.users.manage'), ('admin', 'admin.rules.approve'), ('admin', 'ops.pharmacy.approve');

INSERT INTO consent.consent_type (code, description, is_required, channel_scope) VALUES
    ('terms',                  'Terms of use',                                       true,  NULL),
    ('privacy',                'Privacy notice',                                     true,  NULL),
    ('health_data_processing', 'Processing of health data to provide the service',  true,  NULL),
    ('family_access',          'Let a linked family member or carer act for me',    false, NULL),
    ('guardian_consent',       'Guardian consent for a patient under 18',           false, NULL),
    ('whatsapp_messages',      'Service messages on WhatsApp',                       false, 'whatsapp'),
    ('marketing',              'Offers and health tips',                             false, 'any');

INSERT INTO consent.legal_document (id, doc_type, version, language_code, body_key) VALUES
    ('d0000000-0000-4000-8000-000000000001', 'terms',            '1.0', 'en', 'legal/terms/1.0/en.html'),
    ('d0000000-0000-4000-8000-000000000002', 'terms',            '1.0', 'hi', 'legal/terms/1.0/hi.html'),
    ('d0000000-0000-4000-8000-000000000003', 'terms',            '1.0', 'or', 'legal/terms/1.0/or.html'),
    ('d0000000-0000-4000-8000-000000000004', 'privacy',          '1.0', 'en', 'legal/privacy/1.0/en.html'),
    ('d0000000-0000-4000-8000-000000000005', 'privacy',          '1.0', 'hi', 'legal/privacy/1.0/hi.html'),
    ('d0000000-0000-4000-8000-000000000006', 'privacy',          '1.0', 'or', 'legal/privacy/1.0/or.html'),
    ('d0000000-0000-4000-8000-000000000007', 'family_access',    '1.0', 'en', 'legal/family_access/1.0/en.html'),
    ('d0000000-0000-4000-8000-000000000008', 'guardian_consent', '1.0', 'en', 'legal/guardian_consent/1.0/en.html');

COMMIT;

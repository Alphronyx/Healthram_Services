-- =====================================================================
-- 16  Sign-up consents (screens 1.12 and 6.7, BR-ENR-004, BR-GAP-031)
-- The consents step asks for one purpose per line; DPDP Act 2023 wants
-- each purpose recorded on its own. These are the purposes 10_seed_reference.sql
-- did not have yet. Existing rows are kept:
--   health_data_processing = "Store my prescriptions securely for orders and refills"
--   whatsapp_messages      = superseded by the two WhatsApp purposes below; kept
--                            because ledger rows refer to it
-- Re-runnable: existing codes are left as they are.
-- =====================================================================

INSERT INTO consent.consent_type (code, description, is_required, channel_scope) VALUES
    ('pharmacy_sharing',        'Share my prescription with the pharmacy that prepares and delivers my order', true,  NULL),
    ('payment_partner_sharing', 'Share my payment details with the payment partner to process payments',      true,  NULL),
    ('whatsapp_reminders',      'Medication dose and refill reminders on WhatsApp',                            false, 'whatsapp'),
    ('whatsapp_order_updates',  'Order updates on WhatsApp',                                                   false, 'whatsapp')
ON CONFLICT (code) DO NOTHING;

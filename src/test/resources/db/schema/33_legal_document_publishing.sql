-- =====================================================================
-- 33  Publishing legal texts from the admin console (screens 1.5, 1.6, 9.6)
-- New versions of the Terms of Use, Privacy Policy and consent texts are
-- published with POST /v1/admin/legal-documents, so the text changes
-- without an app release. English is the authoritative text: a version is
-- published in English first, and translations follow for the current
-- version only. Published versions never change (see 23).
--
-- (Numbered 33 because 30 and 32 are the rule tests.)
-- Runs after 23_legal_document_content.sql. Re-runnable.
-- =====================================================================

-- The apps ask for the latest version of a type in a language; admins list
-- every version of a type.
CREATE INDEX IF NOT EXISTS ix_legal_document_latest
    ON consent.legal_document (doc_type, language_code, published_at DESC);

INSERT INTO identity.permission (code, description) VALUES
    ('compliance.legal_document.publish',
     'Publish new versions and translations of the Terms of Use, Privacy Policy and consent texts')
ON CONFLICT (code) DO NOTHING;

INSERT INTO identity.role_permission (role_code, permission_code) VALUES
    ('compliance', 'compliance.legal_document.publish'),
    ('admin', 'compliance.legal_document.publish')
ON CONFLICT DO NOTHING;

COMMENT ON COLUMN consent.legal_document.published_by IS
    'The staff member who published this version; null for the versions seeded with the database.';

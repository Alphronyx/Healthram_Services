-- =====================================================================
-- 27  Language display order (screens 1.1 and 5.2, BR-ENR-001, BR-PAT-001)
-- The language list is shown in a fixed order: English, Hindi, Odia.
-- Sorting by name would move English down as soon as a language such as
-- Bengali is added, so the order is stored.
--
-- A new language is added with its place in the list and is_active =
-- false; it is switched on once the app, the SMS templates and the server
-- messages are translated.
-- Re-runnable.
-- =====================================================================

ALTER TABLE ref.language ADD COLUMN IF NOT EXISTS display_order smallint;

UPDATE ref.language SET display_order = CASE code
        WHEN 'en' THEN 1
        WHEN 'hi' THEN 2
        WHEN 'or' THEN 3
    END
WHERE display_order IS NULL AND code IN ('en', 'hi', 'or');

-- Any other language without a place goes to the end, by English name.
UPDATE ref.language l SET display_order = n.position
FROM (
    SELECT code,
           (SELECT coalesce(max(display_order), 0) FROM ref.language)
               + row_number() OVER (ORDER BY name_en) AS position
    FROM ref.language
    WHERE display_order IS NULL
) n
WHERE l.code = n.code;

ALTER TABLE ref.language ALTER COLUMN display_order SET NOT NULL;

ALTER TABLE ref.language DROP CONSTRAINT IF EXISTS ck_language_display_order;
ALTER TABLE ref.language ADD CONSTRAINT ck_language_display_order CHECK (display_order > 0);

-- Deferred, so that two languages can swap places in one transaction.
ALTER TABLE ref.language DROP CONSTRAINT IF EXISTS ux_language_display_order;
ALTER TABLE ref.language ADD CONSTRAINT ux_language_display_order
    UNIQUE (display_order) DEFERRABLE INITIALLY DEFERRED;

COMMENT ON COLUMN ref.language.display_order IS
    'Place in the language list on screens 1.1 and 5.2: 1 = first. English is 1.';

-- =====================================================================
-- 34  Where the door is (screen 1.8, "Use my current location")
-- Indian addresses ("Near the post office") often do not lead a delivery
-- rider to the door. The app can send the phone's position fix, or a pin
-- the patient moved on a map; it is kept with the address.
--
-- Optional: an address typed by hand has no position. Only places in
-- India are accepted (the service is India-only; a position elsewhere is
-- a spoofed or mistaken fix). 6 decimals is about 10 cm.
-- Re-runnable.
-- =====================================================================

ALTER TABLE patient.address
    ADD COLUMN IF NOT EXISTS latitude            numeric(9,6),
    ADD COLUMN IF NOT EXISTS longitude           numeric(9,6),
    ADD COLUMN IF NOT EXISTS location_accuracy_m integer,
    ADD COLUMN IF NOT EXISTS location_source     text;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_address_location') THEN
        ALTER TABLE patient.address ADD CONSTRAINT ck_address_location CHECK (
            (latitude IS NULL AND longitude IS NULL
                 AND location_accuracy_m IS NULL AND location_source IS NULL)
            OR (latitude BETWEEN 6.0 AND 37.5
                AND longitude BETWEEN 68.0 AND 97.5
                AND location_source IN ('gps', 'map_pin')
                AND (location_accuracy_m IS NULL OR location_accuracy_m BETWEEN 0 AND 10000)));
    END IF;
END $$;

COMMENT ON COLUMN patient.address.latitude IS
    'Degrees north (WGS 84) of the door, from the phone or a map pin; null for an address typed by hand.';
COMMENT ON COLUMN patient.address.longitude IS 'Degrees east (WGS 84); set together with latitude.';
COMMENT ON COLUMN patient.address.location_accuracy_m IS
    'The phone''s accuracy radius in metres when the position was taken, if it gave one.';
COMMENT ON COLUMN patient.address.location_source IS
    'gps: "Use my current location"; map_pin: the patient placed a pin on a map.';

-- Add a unique human-friendly student code (e.g., SR-482917) to passenger_profiles
ALTER TABLE passenger_profiles
    ADD COLUMN IF NOT EXISTS student_code VARCHAR(16);

-- Backfill any existing passenger profiles with a deterministic unique code
UPDATE passenger_profiles
SET student_code = 'SR-' || LPAD(passenger_id::text, 6, '0')
WHERE student_code IS NULL;

ALTER TABLE passenger_profiles
    ALTER COLUMN student_code SET NOT NULL;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'uk_passenger_profiles_student_code'
    ) THEN
        ALTER TABLE passenger_profiles
            ADD CONSTRAINT uk_passenger_profiles_student_code UNIQUE (student_code);
    END IF;
END $$;

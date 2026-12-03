-- Add student_name to passenger_profiles so van owners/drivers see the student's name instead of only the parent account name
ALTER TABLE passenger_profiles
    ADD COLUMN IF NOT EXISTS student_name VARCHAR(150);

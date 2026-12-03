-- Add persistent journey starting point (home/depot) to vehicles
ALTER TABLE vehicles
    ADD COLUMN IF NOT EXISTS start_address VARCHAR(255),
    ADD COLUMN IF NOT EXISTS start_latitude DECIMAL(10, 7),
    ADD COLUMN IF NOT EXISTS start_longitude DECIMAL(10, 7);

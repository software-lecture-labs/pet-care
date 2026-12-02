ALTER TABLE health_records
    ADD COLUMN IF NOT EXISTS vaccine_product VARCHAR(150);
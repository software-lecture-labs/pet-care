-- PetCare: schema.sql sonrasında çalıştırılır. Mevcut tablolar değiştirilmez.
BEGIN;
CREATE TABLE IF NOT EXISTS pet_sitters (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    city VARCHAR(100) NOT NULL CHECK (length(trim(city)) > 0),
    district VARCHAR(100) NOT NULL CHECK (length(trim(district)) > 0),
    bio VARCHAR(1000) NOT NULL CHECK (length(trim(bio)) > 0),
    experience_years INTEGER NOT NULL CHECK (experience_years BETWEEN 0 AND 70),
    pet_types VARCHAR(100) NOT NULL CHECK (length(trim(pet_types)) > 0),
    home_price NUMERIC(10,2) CHECK (home_price > 0 AND home_price <= 999999.99),
    day_price NUMERIC(10,2) CHECK (day_price > 0 AND day_price <= 999999.99),
    overnight_price NUMERIC(10,2) CHECK (overnight_price > 0 AND overnight_price <= 999999.99),
    walk_price NUMERIC(10,2) CHECK (walk_price > 0 AND walk_price <= 999999.99),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT chk_sitter_service CHECK (home_price IS NOT NULL OR day_price IS NOT NULL OR overnight_price IS NOT NULL OR walk_price IS NOT NULL)
);
CREATE TABLE IF NOT EXISTS pet_sitter_requests (
    id BIGSERIAL PRIMARY KEY,
    sitter_id BIGINT NOT NULL REFERENCES pet_sitters(id) ON DELETE CASCADE,
    owner_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    pet_id BIGINT REFERENCES pets(id) ON DELETE SET NULL,
    pet_name VARCHAR(100) NOT NULL,
    pet_type VARCHAR(30) NOT NULL,
    service_type VARCHAR(20) NOT NULL CHECK (service_type IN ('HOME','DAY','OVERNIGHT','WALK')),
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    unit_price NUMERIC(10,2) NOT NULL CHECK (unit_price > 0 AND unit_price <= 999999.99),
    total_price NUMERIC(12,2) NOT NULL CHECK (total_price > 0),
    message VARCHAR(1000) NOT NULL CHECK (length(trim(message)) > 0),
    reply VARCHAR(1000),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','ACCEPTED','REJECTED','CANCELLED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_sitter_request_dates CHECK (end_date >= start_date AND end_date - start_date <= 29),
    CONSTRAINT chk_sitter_request_duration CHECK ((service_type <> 'WALK' OR end_date = start_date) AND (service_type <> 'OVERNIGHT' OR end_date > start_date)),
    CONSTRAINT chk_sitter_request_total CHECK (total_price = unit_price * (CASE WHEN service_type = 'OVERNIGHT' THEN end_date - start_date ELSE end_date - start_date + 1 END))
);
CREATE INDEX IF NOT EXISTS idx_sitter_requests_owner ON pet_sitter_requests(owner_id);
CREATE INDEX IF NOT EXISTS idx_sitter_requests_pet ON pet_sitter_requests(pet_id);
CREATE INDEX IF NOT EXISTS idx_sitter_requests_schedule ON pet_sitter_requests(sitter_id, status, start_date, end_date);
COMMIT;

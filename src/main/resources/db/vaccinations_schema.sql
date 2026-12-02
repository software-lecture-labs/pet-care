
-- ==========================================
-- PETCARE - AŞI TAKİBİ
-- ==========================================

CREATE TABLE IF NOT EXISTS vaccinations (
                                            id BIGSERIAL PRIMARY KEY,

                                            pet_id BIGINT NOT NULL,

                                            name VARCHAR(150) NOT NULL,

    last_date DATE,

    next_date DATE,

    status VARCHAR(20) NOT NULL DEFAULT 'planned',

    clinic VARCHAR(150),

    description TEXT,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_vaccination_pet
    FOREIGN KEY (pet_id)
    REFERENCES pets(id)
    ON DELETE CASCADE,

    CONSTRAINT chk_vaccination_name
    CHECK (LENGTH(TRIM(name)) > 0),

    CONSTRAINT chk_vaccination_status
    CHECK (status IN ('planned', 'completed')),

    CONSTRAINT chk_vaccination_dates
    CHECK (
              last_date IS NULL
              OR next_date IS NULL
              OR next_date >= last_date
          )
    );

CREATE INDEX IF NOT EXISTS idx_vaccinations_pet_id
    ON vaccinations(pet_id);

CREATE INDEX IF NOT EXISTS idx_vaccinations_next_date
    ON vaccinations(next_date);

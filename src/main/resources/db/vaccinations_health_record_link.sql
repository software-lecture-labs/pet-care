-- ==========================================
-- PETCARE - AŞI / SAĞLIK KAYDI İLİŞKİSİ
-- ==========================================

-- Mevcut sağlık kaydıyla isteğe bağlı bağlantı.
ALTER TABLE vaccinations
    ADD COLUMN IF NOT EXISTS health_record_id BIGINT;

-- Aynı dosya tekrar çalıştırılırsa constraint oluşturulmasın.
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'fk_vaccination_health_record'
          AND conrelid = 'vaccinations'::regclass
    ) THEN
ALTER TABLE vaccinations
    ADD CONSTRAINT fk_vaccination_health_record
        FOREIGN KEY (health_record_id)
            REFERENCES health_records(id)
            ON DELETE SET NULL;
END IF;
END
$$;

-- Bir sağlık kaydı yalnızca bir aşı takvimi kaydına bağlanabilir.
CREATE UNIQUE INDEX IF NOT EXISTS idx_vaccinations_health_record_id
    ON vaccinations(health_record_id);

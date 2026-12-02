-- Randevularim: ortak klinik kaynagi ve kisisel ziyaret plani.
-- appointments_schema.sql ve clinics_schema.sql sonrasinda calistirilir.
BEGIN;

ALTER TABLE appointments
    ADD COLUMN IF NOT EXISTS clinic_id BIGINT,
    ADD COLUMN IF NOT EXISTS planned_at TIMESTAMPTZ,
    ALTER COLUMN availability_id DROP NOT NULL;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'fk_appointment_clinic'
          AND conrelid = 'appointments'::regclass
    ) THEN
        ALTER TABLE appointments ADD CONSTRAINT fk_appointment_clinic
            FOREIGN KEY (clinic_id) REFERENCES clinics(id);
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'chk_appointment_source'
          AND conrelid = 'appointments'::regclass
    ) THEN
        ALTER TABLE appointments ADD CONSTRAINT chk_appointment_source CHECK (
            (availability_id IS NOT NULL AND clinic_id IS NULL AND planned_at IS NULL)
            OR
            (availability_id IS NULL AND clinic_id IS NOT NULL AND planned_at IS NOT NULL)
        );
    END IF;
END
$$;

CREATE INDEX IF NOT EXISTS idx_appointments_clinic_id ON appointments(clinic_id);
-- Ayni hayvan icin ayni anda ikinci aktif plan olusturulamaz.
CREATE UNIQUE INDEX IF NOT EXISTS uq_active_appointment_pet_time
    ON appointments (pet_id, planned_at)
    WHERE status = 'scheduled' AND planned_at IS NOT NULL;

-- Aynı klinik, aynı saat: sadece bir aktif randevu. İptal edilen saat yeniden açılır.
CREATE UNIQUE INDEX IF NOT EXISTS uq_active_appointment_clinic_time
    ON appointments (clinic_id, planned_at)
    WHERE status = 'scheduled' AND clinic_id IS NOT NULL AND planned_at IS NOT NULL;

COMMIT;

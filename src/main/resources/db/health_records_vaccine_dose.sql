
-- Sağlık kayıtlarına aşı dozu bilgisi ekler.
-- Mevcut kayıtlar korunur; eski kayıtların değeri NULL kalır.

ALTER TABLE health_records
    ADD COLUMN IF NOT EXISTS vaccine_dose VARCHAR(30);

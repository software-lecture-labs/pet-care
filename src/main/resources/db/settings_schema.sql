BEGIN;

-- Kullanıcı profil bilgileri
ALTER TABLE users
    ADD COLUMN IF NOT EXISTS phone VARCHAR(30),
    ADD COLUMN IF NOT EXISTS location VARCHAR(150),
    ADD COLUMN IF NOT EXISTS profile_photo_path TEXT;

-- Kullanıcıya özel hatırlatıcı tercihleri
CREATE TABLE IF NOT EXISTS user_settings (
                                             user_id BIGINT PRIMARY KEY,

                                             vaccination_enabled BOOLEAN NOT NULL DEFAULT TRUE,
                                             care_enabled BOOLEAN NOT NULL DEFAULT TRUE,
                                             appointment_enabled BOOLEAN NOT NULL DEFAULT TRUE,
                                             medication_enabled BOOLEAN NOT NULL DEFAULT TRUE,

                                             CONSTRAINT fk_user_settings_user
                                             FOREIGN KEY (user_id)
    REFERENCES users(id)
    ON DELETE CASCADE
    );

COMMIT;
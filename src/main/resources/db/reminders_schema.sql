-- ==========================================
-- PETCARE - HATIRLATICILAR
-- ==========================================

CREATE TABLE IF NOT EXISTS reminders (
                                         id BIGSERIAL PRIMARY KEY,

                                         user_id BIGINT NOT NULL,
                                         pet_id BIGINT NOT NULL,

                                         title VARCHAR(150) NOT NULL,
    type VARCHAR(20) NOT NULL,

    reminder_date DATE NOT NULL,
    reminder_time TIME,

    description TEXT,

    status VARCHAR(20) NOT NULL DEFAULT 'pending',

    created_at TIMESTAMPTZ NOT NULL
    DEFAULT CURRENT_TIMESTAMP,

    completed_at TIMESTAMPTZ,

    CONSTRAINT fk_reminder_user
    FOREIGN KEY (user_id)
    REFERENCES users(id)
    ON DELETE CASCADE,

    CONSTRAINT fk_reminder_pet
    FOREIGN KEY (pet_id)
    REFERENCES pets(id)
    ON DELETE CASCADE,

    CONSTRAINT chk_reminder_title
    CHECK (LENGTH(TRIM(title)) > 0),

    CONSTRAINT chk_reminder_type
    CHECK (type IN (
           'vaccination',
           'care',
           'appointment',
           'medication'
                   )),

    CONSTRAINT chk_reminder_status
    CHECK (status IN (
           'pending',
           'completed'
                     )),

    CONSTRAINT chk_reminder_completion
    CHECK (
(status = 'pending' AND completed_at IS NULL)
    OR
(status = 'completed' AND completed_at IS NOT NULL)
    )
    );

CREATE INDEX IF NOT EXISTS idx_reminders_user_id
    ON reminders(user_id);

CREATE INDEX IF NOT EXISTS idx_reminders_pet_id
    ON reminders(pet_id);

CREATE INDEX IF NOT EXISTS idx_reminders_user_date
    ON reminders(user_id, reminder_date);
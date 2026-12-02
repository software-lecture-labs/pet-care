package com.petcare.service;

import com.petcare.entity.Reminder;
import com.petcare.repository.ReminderRepository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

@ApplicationScoped
public class ReminderService {

    private final ReminderRepository reminderRepository;

    private static final Set<String> VALID_TYPES = Set.of(
            "vaccination",
            "care",
            "appointment",
            "medication"
    );

    // Payara CDI için parametresiz constructor
    protected ReminderService() {
        this.reminderRepository = null;
    }

    @Inject
    public ReminderService(ReminderRepository reminderRepository) {
        this.reminderRepository = reminderRepository;
    }

    // Kullanıcının tüm hatırlatıcılarını listele
    public List<Reminder> getReminders(Long userId) {

        validateUser(userId);

        return reminderRepository.findByUserId(userId);
    }

    // Belirli bir hayvana ait hatırlatıcıları listele
    public List<Reminder> getRemindersByPet(
            Long userId, Long petId) {

        validateUser(userId);
        validatePet(userId, petId);

        return reminderRepository.findByPetId(petId, userId);
    }

    // Yeni hatırlatıcı oluştur
    @Transactional
    public Reminder createReminder(
            Long userId,
            Long petId,
            String title,
            String type,
            LocalDate reminderDate,
            LocalTime reminderTime,
            String description) {

        validateUser(userId);
        validatePet(userId, petId);

        validateReminderData(
                title, type, reminderDate, description
        );

        Reminder reminder = new Reminder();

        reminder.setUserId(userId);
        reminder.setPetId(petId);
        reminder.setTitle(title.trim());
        reminder.setType(type);
        reminder.setReminderDate(reminderDate);
        reminder.setReminderTime(reminderTime);
        reminder.setDescription(description);
        reminder.setStatus("pending");

        reminderRepository.save(reminder);

        return reminder;
    }

    // Hatırlatıcıyı düzenle
    @Transactional
    public Reminder updateReminder(
            Long userId,
            Long reminderId,
            Long petId,
            String title,
            String type,
            LocalDate reminderDate,
            LocalTime reminderTime,
            String description) {

        Reminder reminder = getOwnedReminder(userId, reminderId);

        validatePet(userId, petId);

        validateReminderData(
                title, type, reminderDate, description
        );

        reminder.setPetId(petId);
        reminder.setTitle(title.trim());
        reminder.setType(type);
        reminder.setReminderDate(reminderDate);
        reminder.setReminderTime(reminderTime);
        reminder.setDescription(description);

        reminderRepository.update(reminder);

        return reminder;
    }

    // Hatırlatıcıyı tamamlandı olarak işaretle
    @Transactional
    public Reminder completeReminder(
            Long userId, Long reminderId) {

        Reminder reminder = getOwnedReminder(userId, reminderId);

        if ("completed".equals(reminder.getStatus())) {
            return reminder;
        }

        reminder.setStatus("completed");
        reminder.setCompletedAt(
                OffsetDateTime.now(ZoneOffset.UTC)
        );

        reminderRepository.update(reminder);

        return reminder;
    }

    // Tamamlanan hatırlatıcıyı tekrar beklemeye al
    @Transactional
    public Reminder reopenReminder(
            Long userId, Long reminderId) {

        Reminder reminder = getOwnedReminder(userId, reminderId);

        reminder.setStatus("pending");
        reminder.setCompletedAt(null);

        reminderRepository.update(reminder);

        return reminder;
    }

    // Hatırlatıcıyı sil
    @Transactional
    public void deleteReminder(
            Long userId, Long reminderId) {

        Reminder reminder = getOwnedReminder(userId, reminderId);

        reminderRepository.delete(reminder);
    }

    // Kullanıcıya ait hatırlatıcıyı getir
    private Reminder getOwnedReminder(
            Long userId, Long reminderId) {

        validateUser(userId);

        if (reminderId == null) {
            throw new IllegalArgumentException(
                    "Hatırlatıcı seçilmelidir."
            );
        }

        Reminder reminder =
                reminderRepository.findByIdAndUserId(
                        reminderId, userId
                );

        if (reminder == null) {
            throw new IllegalArgumentException(
                    "Hatırlatıcı bulunamadı."
            );
        }

        return reminder;
    }

    // Oturum kontrolü
    private void validateUser(Long userId) {

        if (userId == null) {
            throw new SecurityException(
                    "Oturum bulunamadı."
            );
        }
    }

    // Hayvan sahipliği kontrolü
    private void validatePet(Long userId, Long petId) {

        if (petId == null) {
            throw new IllegalArgumentException(
                    "Evcil hayvan seçilmelidir."
            );
        }

        if (!reminderRepository.isPetOwnedByUser(
                petId, userId)) {

            throw new IllegalArgumentException(
                    "Seçilen hayvan size ait değil veya bulunamadı."
            );
        }
    }

    // Hatırlatıcı bilgilerinin doğrulanması
    private void validateReminderData(
            String title,
            String type,
            LocalDate reminderDate,
            String description) {

        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException(
                    "Hatırlatıcı başlığı zorunludur."
            );
        }

        if (title.trim().length() > 150) {
            throw new IllegalArgumentException(
                    "Başlık en fazla 150 karakter olabilir."
            );
        }

        if (type == null || !VALID_TYPES.contains(type)) {
            throw new IllegalArgumentException(
                    "Geçerli bir hatırlatıcı türü seçilmelidir."
            );
        }

        if (reminderDate == null) {
            throw new IllegalArgumentException(
                    "Hatırlatıcı tarihi seçilmelidir."
            );
        }

        if (description != null &&
                description.length() > 1000) {

            throw new IllegalArgumentException(
                    "Açıklama en fazla 1000 karakter olabilir."
            );
        }
    }
}
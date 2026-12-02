package com.petcare.service;

import com.petcare.entity.User;
import com.petcare.repository.UserRepository;
import com.petcare.repository.UserSettingsRepository;
import com.petcare.entity.UserSettings;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.OffsetDateTime;

@ApplicationScoped
public class SettingsService {

    private final UserRepository userRepository;
    private final UserSettingsRepository userSettingsRepository;

    protected SettingsService() {
        this.userRepository = null;
        this.userSettingsRepository = null;
    }

    @Inject
    public SettingsService(
            UserRepository userRepository,
            UserSettingsRepository userSettingsRepository
    ) {
        this.userRepository = userRepository;
        this.userSettingsRepository = userSettingsRepository;
    }

    // Kullanıcının profil bilgilerini getirir.
    public ProfileResponse getProfile(Long userId) {
        User user = findUser(userId);
        return toProfileResponse(user);
    }

    // Kullanıcının profil bilgilerini günceller.
    @Transactional
    public ProfileResponse updateProfile(
            Long userId,
            String firstName,
            String lastName,
            String phone,
            String location
    ) {

        if (firstName == null || firstName.isBlank()
                || lastName == null || lastName.isBlank()) {
            throw new IllegalArgumentException(
                    "Ad ve soyad boş bırakılamaz."
            );
        }

        firstName = firstName.trim();
        lastName = lastName.trim();

        if (firstName.length() > 50 || lastName.length() > 50) {
            throw new IllegalArgumentException(
                    "Ad ve soyad en fazla 50 karakter olabilir."
            );
        }

        phone = normalizeOptional(phone);
        location = normalizeOptional(location);

        if (phone != null && phone.length() > 30) {
            throw new IllegalArgumentException(
                    "Telefon numarası en fazla 30 karakter olabilir."
            );
        }

        if (location != null && location.length() > 150) {
            throw new IllegalArgumentException(
                    "Konum en fazla 150 karakter olabilir."
            );
        }

        User user = findUser(userId);

        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setPhone(phone);
        user.setLocation(location);

        User updatedUser = userRepository.update(user);

        return toProfileResponse(updatedUser);
    }

    // Kullanıcının hatırlatıcı tercihlerini getirir.
    public PreferencesResponse getPreferences(Long userId) {

        findUser(userId);

        UserSettings settings = userSettingsRepository
                .findByUserId(userId)
                .orElseGet(() -> {
                    UserSettings defaults = new UserSettings();
                    defaults.setUserId(userId);
                    return defaults;
                });

        return toPreferencesResponse(settings);
    }

    // Kullanıcının hatırlatıcı tercihlerini günceller.
    @Transactional
    public PreferencesResponse updatePreferences(
            Long userId,
            boolean vaccinationEnabled,
            boolean careEnabled,
            boolean appointmentEnabled,
            boolean medicationEnabled
    ) {

        findUser(userId);

        UserSettings settings = userSettingsRepository
                .findByUserId(userId)
                .orElseGet(() -> {
                    UserSettings newSettings = new UserSettings();
                    newSettings.setUserId(userId);
                    return newSettings;
                });

        settings.setVaccinationEnabled(vaccinationEnabled);
        settings.setCareEnabled(careEnabled);
        settings.setAppointmentEnabled(appointmentEnabled);
        settings.setMedicationEnabled(medicationEnabled);

        UserSettings savedSettings =
                userSettingsRepository.save(settings);

        return toPreferencesResponse(savedSettings);
    }

    // Kullanıcıyı ID üzerinden bulur.
    private User findUser(Long userId) {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException(
                    "Geçersiz kullanıcı bilgisi."
            );
        }

        return userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Kullanıcı bulunamadı."
                ));
    }

    // İsteğe bağlı alanları düzenler.
    private String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }
    private PreferencesResponse toPreferencesResponse(
            UserSettings settings
    ) {
        return new PreferencesResponse(
                settings.isVaccinationEnabled(),
                settings.isCareEnabled(),
                settings.isAppointmentEnabled(),
                settings.isMedicationEnabled()
        );
    }

    public record PreferencesResponse(
            boolean vaccinationEnabled,
            boolean careEnabled,
            boolean appointmentEnabled,
            boolean medicationEnabled
    ) {
    }

    // Kullanıcı bilgilerini güvenli API yanıtına dönüştürür.
    private ProfileResponse toProfileResponse(User user) {
        return new ProfileResponse(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getPhone(),
                user.getLocation(),
                user.getCreatedAt(),
                user.getProfilePhotoPath() != null
                        && !user.getProfilePhotoPath().isBlank()
        );
    }

    public record ProfileResponse(
            Long userId,
            String firstName,
            String lastName,
            String email,
            String phone,
            String location,
            OffsetDateTime createdAt,
            boolean hasProfilePhoto
    ) {
    }
}
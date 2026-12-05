package com.petcare.repository;

import com.petcare.entity.UserSettings;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.Optional;

@ApplicationScoped
public class UserSettingsRepository {

    @PersistenceContext(unitName = "PetCarePU")
    private EntityManager entityManager;

    // Kullanıcının mevcut tercihlerini getirir.
    public Optional<UserSettings> findByUserId(Long userId) {
        return Optional.ofNullable(
                entityManager.find(UserSettings.class, userId)
        );
    }

    // Kullanıcı tercihlerini oluşturur veya günceller.
    public UserSettings save(UserSettings settings) {
        UserSettings savedSettings = entityManager.merge(settings);
        entityManager.flush();
        return savedSettings;
    }

}
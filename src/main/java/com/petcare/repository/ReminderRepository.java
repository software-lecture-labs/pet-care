package com.petcare.repository;

import com.petcare.entity.Reminder;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.List;

@ApplicationScoped
public class ReminderRepository {

    @PersistenceContext
    private EntityManager em;

    // Kullanıcının bütün hatırlatıcılarını getirir
    public List<Reminder> findByUserId(Long userId) {
        return em.createQuery(
                        "SELECT r FROM Reminder r " +
                                "WHERE r.userId = :userId " +
                                "ORDER BY r.reminderDate ASC, " +
                                "r.reminderTime ASC",
                        Reminder.class
                )
                .setParameter("userId", userId)
                .getResultList();
    }

    // Kullanıcının belirli bir hayvanına ait hatırlatıcıları getirir
    public List<Reminder> findByPetId(Long petId, Long userId) {
        return em.createQuery(
                        "SELECT r FROM Reminder r " +
                                "WHERE r.petId = :petId " +
                                "AND r.userId = :userId " +
                                "ORDER BY r.reminderDate ASC, " +
                                "r.reminderTime ASC",
                        Reminder.class
                )
                .setParameter("petId", petId)
                .setParameter("userId", userId)
                .getResultList();
    }

    // Kullanıcıya ait hatırlatıcıyı ID ile bulur
    public Reminder findByIdAndUserId(Long id, Long userId) {
        return em.createQuery(
                        "SELECT r FROM Reminder r " +
                                "WHERE r.id = :id " +
                                "AND r.userId = :userId",
                        Reminder.class
                )
                .setParameter("id", id)
                .setParameter("userId", userId)
                .getResultList()
                .stream()
                .findFirst()
                .orElse(null);
    }

    // Yeni hatırlatıcı kaydeder
    public void save(Reminder reminder) {
        em.persist(reminder);
    }

    // Mevcut hatırlatıcıyı günceller
    public void update(Reminder reminder) {
        em.merge(reminder);
    }

    // Hatırlatıcıyı siler
    public void delete(Reminder reminder) {
        em.remove(
                em.contains(reminder)
                        ? reminder
                        : em.merge(reminder)
        );
    }

    // Hayvanın giriş yapan kullanıcıya ait olduğunu kontrol eder
    public boolean isPetOwnedByUser(Long petId, Long userId) {

        Number count = (Number) em.createNativeQuery(
                        "SELECT COUNT(*) FROM pets " +
                                "WHERE id = ?1 AND user_id = ?2"
                )
                .setParameter(1, petId)
                .setParameter(2, userId)
                .getSingleResult();

        return count.longValue() > 0;
    }
}
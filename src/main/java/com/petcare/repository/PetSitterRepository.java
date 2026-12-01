package com.petcare.repository;

import com.petcare.entity.Pet;
import com.petcare.entity.PetSitter;
import com.petcare.entity.PetSitterRequest;
import com.petcare.entity.User;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class PetSitterRepository {
    @PersistenceContext(unitName = "PetCarePU")
    private EntityManager entityManager;

    public List<PetSitter> findActiveExcept(Long userId) {
        return entityManager.createQuery("SELECT s FROM PetSitter s JOIN FETCH s.user WHERE s.active = true AND s.user.id <> :userId ORDER BY s.id", PetSitter.class)
                .setParameter("userId", userId).getResultList();
    }
    public Optional<PetSitter> findByUser(Long userId) {
        return entityManager.createQuery("SELECT s FROM PetSitter s WHERE s.user.id = :userId", PetSitter.class)
                .setParameter("userId", userId).getResultStream().findFirst();
    }
    public Optional<PetSitter> findById(Long id) {
        return Optional.ofNullable(entityManager.find(PetSitter.class, id));
    }
    // Kullanıcı satırını kilitleyerek eşzamanlı iki profil oluşturulmasını engelle.
    public Optional<User> lockUser(Long id) {
        return Optional.ofNullable(entityManager.find(User.class, id, LockModeType.PESSIMISTIC_WRITE));
    }
    // Profil değişiklikleri ve talep işlemleri aynı bakıcı kilidiyle sıralanır.
    public PetSitter lockSitter(PetSitter sitter) {
        entityManager.refresh(sitter, LockModeType.PESSIMISTIC_WRITE);
        return sitter;
    }
    public Optional<Pet> findOwnedPet(Long petId, Long userId) {
        return entityManager.createQuery("SELECT p FROM Pet p WHERE p.id = :petId AND p.user.id = :userId", Pet.class)
                .setParameter("petId", petId).setParameter("userId", userId).getResultStream().findFirst();
    }
    public void saveProfile(PetSitter sitter) { entityManager.persist(sitter); entityManager.flush(); }
    public void saveRequest(PetSitterRequest request) { entityManager.persist(request); entityManager.flush(); }
    public List<PetSitterRequest> findRequests(Long userId) {
        return entityManager.createQuery("SELECT r FROM PetSitterRequest r WHERE r.owner.id = :userId OR r.sitter.user.id = :userId ORDER BY r.createdAt DESC, r.id DESC", PetSitterRequest.class)
                .setParameter("userId", userId).getResultList();
    }
    public Optional<PetSitterRequest> findRequest(Long id, Long userId) {
        return entityManager.createQuery("SELECT r FROM PetSitterRequest r WHERE r.id = :id AND (r.owner.id = :userId OR r.sitter.user.id = :userId)", PetSitterRequest.class)
                .setParameter("id", id).setParameter("userId", userId).getResultStream().findFirst();
    }
    public void refreshRequest(PetSitterRequest request) { entityManager.refresh(request, LockModeType.PESSIMISTIC_WRITE); }
    public boolean hasAcceptedOverlap(Long sitterId, LocalDate start, LocalDate end) {
        return entityManager.createQuery("SELECT COUNT(r) FROM PetSitterRequest r WHERE r.sitter.id = :id AND r.status = :status AND r.startDate <= :end AND r.endDate >= :start", Long.class)
                .setParameter("id", sitterId).setParameter("status", PetSitterRequest.Status.ACCEPTED)
                .setParameter("start", start).setParameter("end", end).getSingleResult() > 0;
    }
    public boolean hasPendingDuplicate(Long sitterId, Long petId, PetSitterRequest.ServiceType service,
                                       LocalDate start, LocalDate end) {
        return entityManager.createQuery("SELECT COUNT(r) FROM PetSitterRequest r WHERE r.sitter.id = :id AND r.pet.id = :petId AND r.serviceType = :service AND r.status = :status AND r.startDate = :start AND r.endDate = :end", Long.class)
                .setParameter("id", sitterId).setParameter("petId", petId).setParameter("service", service)
                .setParameter("status", PetSitterRequest.Status.PENDING).setParameter("start", start)
                .setParameter("end", end).getSingleResult() > 0;
    }
}


package com.petcare.repository;

import com.petcare.entity.Vaccination;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class VaccinationRepository {

    @PersistenceContext(unitName = "PetCarePU")
    private EntityManager entityManager;

    // Yeni aşı kaydını veritabanına ekler.
    public void save(Vaccination vaccination) {
        entityManager.persist(vaccination);
        entityManager.flush();
    }

    // Belirli bir hayvanın aşı kayıtlarını listeler.
    // Yaklaşan aşılar önce, tarihi olmayanlar en sonda gösterilir.
    public List<Vaccination> findByPetId(Long petId) {
        return entityManager
                .createQuery(
                        "SELECT v FROM Vaccination v " +
                                "WHERE v.pet.id = :petId " +
                                "ORDER BY CASE WHEN v.nextDate IS NULL THEN 1 ELSE 0 END, " +
                                "v.nextDate ASC, v.id DESC",
                        Vaccination.class
                )
                .setParameter("petId", petId)
                .getResultList();
    }

    // Aşı kaydını ID bilgisine göre bulur.
    public Optional<Vaccination> findById(Long id) {
        return Optional.ofNullable(
                entityManager.find(Vaccination.class, id)
        );
    }

    // Mevcut aşı kaydını günceller.
    public Vaccination update(Vaccination vaccination) {
        return entityManager.merge(vaccination);
    }

    // Aşı kaydını veritabanından siler.
    public void delete(Vaccination vaccination) {
        Vaccination managedRecord =
                entityManager.contains(vaccination)
                        ? vaccination
                        : entityManager.merge(vaccination);

        entityManager.remove(managedRecord);
    }

    // Sağlık kaydına bağlı bir aşı kaydı zaten var mı?
    public boolean existsByHealthRecordId(Long healthRecordId) {
        Long count = entityManager
                .createQuery(
                        "SELECT COUNT(v) FROM Vaccination v " +
                                "WHERE v.healthRecord.id = :healthRecordId",
                        Long.class
                )
                .setParameter("healthRecordId", healthRecordId)
                .getSingleResult();

        return count > 0;
    }

}

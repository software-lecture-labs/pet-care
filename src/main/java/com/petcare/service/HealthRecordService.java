
package com.petcare.service;

import com.petcare.entity.HealthRecord;
import com.petcare.exception.HealthRecordNotFoundException;
import com.petcare.entity.Pet;
import com.petcare.repository.HealthRecordRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@ApplicationScoped
public class HealthRecordService {

    private static final Set<String> VALID_TYPES = Set.of(
            "examination",
            "vaccination",
            "treatment",
            "test",
            "other"
    );

    private final HealthRecordRepository healthRecordRepository;
    private final PetService petService;

    // CDI'ın proxy oluşturabilmesi için gerekli parametresiz constructor.
    protected HealthRecordService() {
        this.healthRecordRepository = null;
        this.petService = null;
    }

    // Constructor Injection
    @Inject
    public HealthRecordService(
            HealthRecordRepository healthRecordRepository,
            PetService petService
    ) {
        this.healthRecordRepository = healthRecordRepository;
        this.petService = petService;
    }

    // Kullanıcının kendi hayvanına ait sağlık kayıtlarını getir.
    @Transactional
    public List<HealthRecord> getRecordsByPet(
            Long userId,
            Long petId
    ) {
        // Hayvanın kullanıcıya ait olduğunu doğrula.
        petService.getPet(userId, petId);

        return healthRecordRepository.findByPetId(petId);
    }

    // Yeni sağlık kaydı oluştur.
    @Transactional
    public HealthRecord addRecord(
            Long userId,
            Long petId,
            HealthRecord record
    ) {
        Pet pet = petService.getPet(userId, petId);

        normalizeRecord(record);
        validateRecord(record);
        validateVaccineType(record, pet);

        record.setPet(pet);

        healthRecordRepository.save(record);

        return record;
    }

    // Mevcut sağlık kaydını getir.
    @Transactional
    public HealthRecord getRecord(
            Long userId,
            Long recordId
    ) {
        HealthRecord record = healthRecordRepository
                .findById(recordId)
                .orElseThrow(() ->
                        new HealthRecordNotFoundException(
                                "Sağlık kaydı bulunamadı."
                        )
                );


        // Başka kullanıcıya ait kayıtların
        // görüntülenmesini engelle.
        petService.getPet(userId, record.getPet().getId());

        return record;
    }

    // Sağlık kaydını güncelle.
    @Transactional
    public HealthRecord updateRecord(
            Long userId,
            Long recordId,
            HealthRecord updatedRecord
    ) {
        HealthRecord record = getRecord(userId, recordId);

        normalizeRecord(updatedRecord);
        validateRecord(updatedRecord);
        validateVaccineType(updatedRecord, record.getPet());

        record.setType(updatedRecord.getType());
        record.setVaccineType(updatedRecord.getVaccineType());
        record.setVaccineProduct(updatedRecord.getVaccineProduct());
        record.setVaccineDose(updatedRecord.getVaccineDose());
        record.setTitle(updatedRecord.getTitle());
        record.setDescription(updatedRecord.getDescription());
        record.setClinic(updatedRecord.getClinic());
        record.setRecordDate(updatedRecord.getRecordDate());

        return healthRecordRepository.update(record);
    }

    // Sağlık kaydını sil.
    @Transactional
    public void deleteRecord(
            Long userId,
            Long recordId
    ) {
        HealthRecord record = getRecord(userId, recordId);

        healthRecordRepository.delete(record);
    }

    // Metin alanlarının başındaki ve sonundaki boşlukları temizle.
    private String trimOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }

    // Kaydetmeden önce sağlık kaydı metinlerini düzenle.
    private void normalizeRecord(HealthRecord record) {
        if (record == null) {
            return;
        }

        record.setType(trimOrNull(record.getType()));
        record.setVaccineType(trimOrNull(record.getVaccineType()));
        record.setVaccineProduct(trimOrNull(record.getVaccineProduct()));
        record.setVaccineDose(trimOrNull(record.getVaccineDose()));
        record.setTitle(trimOrNull(record.getTitle()));
        record.setClinic(trimOrNull(record.getClinic()));
        record.setDescription(trimOrNull(record.getDescription()));
    }

    private void validateVaccineType(HealthRecord record, Pet pet) {

        String vaccineDose = record.getVaccineDose();

        if (vaccineDose != null) {
            if (!"vaccination".equals(record.getType())) {
                throw new IllegalArgumentException(
                        "Aşı dozu yalnızca aşı kayıtlarında belirtilebilir."
                );
            }

            if (!Set.of("initial", "series", "booster")
                    .contains(vaccineDose)) {
                throw new IllegalArgumentException(
                        "Geçersiz aşı dozu. İzin verilen değerler: "
                                + "initial, series, booster."
                );
            }
        }

        String vaccineProduct = record.getVaccineProduct();

        if (vaccineProduct != null) {
            if (!"vaccination".equals(record.getType())) {
                throw new IllegalArgumentException(
                        "Aşı ürünü yalnızca aşı kayıtlarında belirtilebilir."
                );
            }

            if (vaccineProduct.length() > 150) {
                throw new IllegalArgumentException(
                        "Aşı ürünü en fazla 150 karakter olabilir."
                );
            }
        }
        String vaccineType = record.getVaccineType();

        if (!"vaccination".equals(record.getType())) {
            if (vaccineType != null) {
                throw new IllegalArgumentException(
                        "Aşı türü yalnızca aşı kayıtlarında belirtilebilir."
                );
            }
            return;
        }

        // Eski sağlık kayıtlarıyla uyumluluk için şimdilik boş olabilir.
        if (vaccineType == null) {
            return;
        }

        String petType = pet.getType().trim().toLowerCase(
                java.util.Locale.forLanguageTag("tr-TR")
        );

        boolean isCat = petType.equals("kedi") || petType.equals("cat");
        boolean isDog = petType.equals("köpek") || petType.equals("dog");

        boolean validCatVaccine = isCat && java.util.Set.of(
                "cat-core", "cat-rabies", "cat-felv", "cat-other"
        ).contains(vaccineType);

        boolean validDogVaccine = isDog && java.util.Set.of(
                "dog-core", "dog-rabies", "dog-lepto",
                "dog-bordetella", "dog-other"
        ).contains(vaccineType);

        if (!validCatVaccine && !validDogVaccine) {
            throw new IllegalArgumentException(
                    "Seçilen aşı türü bu hayvan için geçerli değil."
            );
        }
    }

    // Sağlık kaydı bilgilerini doğrula.
    private void validateRecord(HealthRecord record) {

        if (record == null) {
            throw new IllegalArgumentException(
                    "Sağlık kaydı bilgileri gereklidir."
            );
        }

        if (record.getType() == null ||
                !VALID_TYPES.contains(record.getType())) {
            throw new IllegalArgumentException(
                    "Geçerli bir sağlık kaydı türü seçiniz."
            );
        }

        if (record.getTitle() == null ||
                record.getTitle().isBlank() ||
                record.getTitle().length() > 150)  {
            throw new IllegalArgumentException(
                    "Kayıt başlığı 1-150 karakter arasında olmalıdır."
            );
        }

        if (record.getRecordDate() == null ||
                record.getRecordDate().isAfter(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "İşlem tarihi geçerli olmalı ve gelecekte olmamalıdır."
            );
        }

        if (record.getClinic() != null &&
                record.getClinic().length() > 150) {
            throw new IllegalArgumentException(
                    "Klinik adı en fazla 150 karakter olabilir."
            );
        }

        if (record.getDescription() != null &&
                record.getDescription().length() > 2000) {
            throw new IllegalArgumentException(
                    "Açıklama en fazla 2000 karakter olabilir."
            );
        }
    }
}

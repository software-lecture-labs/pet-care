
package com.petcare.service;

import com.petcare.entity.Pet;
import com.petcare.entity.Vaccination;
import com.petcare.exception.VaccinationNotFoundException;
import com.petcare.repository.VaccinationRepository;
import com.petcare.repository.HealthRecordRepository;
import com.petcare.entity.HealthRecord;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@ApplicationScoped
public class VaccinationService {

    private static final Set<String> VALID_STATUSES = Set.of(
            "planned",
            "completed"
    );

    private final VaccinationRepository vaccinationRepository;
    private final PetService petService;
    private final HealthRecordRepository healthRecordRepository;
    private final VaccinationScheduleService vaccinationScheduleService;

    // CDI'ın proxy oluşturabilmesi için gerekli parametresiz constructor.
    protected VaccinationService() {
        this.vaccinationRepository = null;
        this.petService = null;
        this.healthRecordRepository = null;
        this.vaccinationScheduleService = null;
    }

    // Constructor injection
    public VaccinationService(
            VaccinationRepository vaccinationRepository,
            PetService petService,
            HealthRecordRepository healthRecordRepository
    ) {
        this.vaccinationRepository = vaccinationRepository;
        this.petService = petService;
        this.healthRecordRepository = healthRecordRepository;
        this.vaccinationScheduleService = null;
    }

    @Inject
    public VaccinationService(
            VaccinationRepository vaccinationRepository,
            PetService petService,
            HealthRecordRepository healthRecordRepository,
            VaccinationScheduleService vaccinationScheduleService
    ) {
        this.vaccinationRepository = vaccinationRepository;
        this.petService = petService;
        this.healthRecordRepository = healthRecordRepository;
        this.vaccinationScheduleService = vaccinationScheduleService;
    }


    // Kullanıcının kendi hayvanına ait aşı kayıtlarını getir.
    @Transactional
    public List<Vaccination> getVaccinationsByPet(
            Long userId,
            Long petId
    ) {
        petService.getPet(userId, petId);

        return vaccinationRepository.findByPetId(petId);
    }

    // Yeni aşı kaydı oluştur.
    @Transactional
    public Vaccination addVaccination(
            Long userId,
            Long petId,
            Long healthRecordId,
            Vaccination vaccination
    ) {
        Pet pet = petService.getPet(userId, petId);

        normalizeVaccination(vaccination);
        validateVaccination(vaccination);

        if (healthRecordId != null) {
            HealthRecord healthRecord = healthRecordRepository.findById(healthRecordId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "İlişkili sağlık kaydı bulunamadı."
                    ));

            vaccination.setHealthRecord(healthRecord);
        }

        validateHealthRecord(userId, petId, vaccination);

        vaccination.setPet(pet);

        vaccinationRepository.save(vaccination);

        return vaccination;
    }

    // Kullanıcının erişim yetkisi olan aşı kaydını getir.
    @Transactional
    public Vaccination getVaccination(
            Long userId,
            Long vaccinationId
    ) {
        Vaccination vaccination = vaccinationRepository
                .findById(vaccinationId)
                .orElseThrow(() ->
                        new VaccinationNotFoundException(
                                "Aşı kaydı bulunamadı."
                        )
                );

        // Başka kullanıcıya ait aşı kayıtlarına erişimi engelle.
        petService.getPet(
                userId,
                vaccination.getPet().getId()
        );

        return vaccination;
    }

    // Mevcut aşı kaydını güncelle.
    @Transactional
    public Vaccination updateVaccination(
            Long userId,
            Long vaccinationId,
            Long healthRecordId,
            Vaccination updatedVaccination
    ) {
        // Güncellemeden önce kayıt sahipliğini doğrula.
        Vaccination vaccination = getVaccination(
                userId,
                vaccinationId
        );

        normalizeVaccination(updatedVaccination);
        validateVaccination(updatedVaccination);

    // İlişkili sağlık kaydını veritabanından bul.
        if (healthRecordId != null) {
            HealthRecord healthRecord = healthRecordRepository.findById(healthRecordId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "İlişkili sağlık kaydı bulunamadı."
                    ));

            updatedVaccination.setHealthRecord(healthRecord);
        }

    // Sağlık kaydının aynı hayvana ait olduğunu doğrula.
        validateHealthRecord(
                userId,
                vaccination.getPet().getId(),
                updatedVaccination
        );

        vaccination.setName(updatedVaccination.getName());
        vaccination.setLastDate(updatedVaccination.getLastDate());
        vaccination.setNextDate(updatedVaccination.getNextDate());
        vaccination.setStatus(updatedVaccination.getStatus());
        vaccination.setClinic(updatedVaccination.getClinic());
        vaccination.setDescription(updatedVaccination.getDescription());
        vaccination.setHealthRecord(updatedVaccination.getHealthRecord());

        return vaccinationRepository.update(vaccination);
    }

    // Aşı kaydını sil.
    @Transactional
    public void deleteVaccination(
            Long userId,
            Long vaccinationId
    ) {
        Vaccination vaccination = getVaccination(
                userId,
                vaccinationId
        );

        vaccinationRepository.delete(vaccination);
    }

    // Boş veya yalnızca boşluk içeren metinleri null'a dönüştür.
    private String trimOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }

    // İlişkili sağlık kaydının aynı hayvana ait ve aşı türünde olduğunu doğrula.
    private void validateHealthRecord(
            Long userId,
            Long petId,
            Vaccination vaccination
    ) {
        if (vaccination == null || vaccination.getHealthRecord() == null) {
            return;
        }

        Long healthRecordId = vaccination.getHealthRecord().getId();

        if (healthRecordId == null || healthRecordId <= 0) {
            throw new IllegalArgumentException(
                    "Geçerli bir sağlık kaydı ID bilgisi gereklidir."
            );
        }

        var healthRecord = healthRecordRepository.findById(healthRecordId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "İlişkili sağlık kaydı bulunamadı."
                        )
                );

        if (!healthRecord.getPet().getId().equals(petId)
                || !"vaccination".equals(healthRecord.getType())) {
            throw new IllegalArgumentException(
                    "Sağlık kaydı seçilen hayvana ait bir aşı kaydı olmalıdır."
            );
        }

        // İlişkili kaydın kullanıcıya ait olduğunu ayrıca doğrula.
        petService.getPet(userId, healthRecord.getPet().getId());

        // İstemciden gelen nesne yerine veritabanından doğrulanan nesneyi kullan.
        vaccination.setHealthRecord(healthRecord);
    }

    // Kaydetmeden önce metin alanlarını düzenle.
    private void normalizeVaccination(Vaccination vaccination) {
        if (vaccination == null) {
            return;
        }

        vaccination.setName(
                trimOrNull(vaccination.getName())
        );

        vaccination.setStatus(
                trimOrNull(vaccination.getStatus())
        );

        vaccination.setClinic(
                trimOrNull(vaccination.getClinic())
        );

        vaccination.setDescription(
                trimOrNull(vaccination.getDescription())
        );
    }

    // Aşı kaydı bilgilerini doğrula.
    private void validateVaccination(Vaccination vaccination) {

        if (vaccination == null) {
            throw new IllegalArgumentException(
                    "Aşı kaydı bilgileri gereklidir."
            );
        }

        if (vaccination.getName() == null ||
                vaccination.getName().length() > 150) {
            throw new IllegalArgumentException(
                    "Aşı adı 1-150 karakter arasında olmalıdır."
            );
        }

        if (vaccination.getStatus() == null ||
                !VALID_STATUSES.contains(vaccination.getStatus())) {
            throw new IllegalArgumentException(
                    "Geçerli bir aşı durumu seçiniz."
            );
        }

        LocalDate lastDate = vaccination.getLastDate();
        LocalDate nextDate = vaccination.getNextDate();

        if (lastDate != null && lastDate.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "Son uygulama tarihi gelecekte olamaz."
            );
        }

        if (lastDate != null &&
                nextDate != null &&
                nextDate.isBefore(lastDate)) {
            throw new IllegalArgumentException(
                    "Sonraki aşı tarihi son uygulama tarihinden önce olamaz."
            );
        }

        if ("completed".equals(vaccination.getStatus()) &&
                lastDate == null) {
            throw new IllegalArgumentException(
                    "Tamamlanan aşı için uygulama tarihi gereklidir."
            );
        }

        if (vaccination.getClinic() != null &&
                vaccination.getClinic().length() > 150) {
            throw new IllegalArgumentException(
                    "Klinik adı en fazla 150 karakter olabilir."
            );
        }

        if (vaccination.getDescription() != null &&
                vaccination.getDescription().length() > 1000) {
            throw new IllegalArgumentException(
                    "Açıklama en fazla 1000 karakter olabilir."
            );
        }
    }

    public List<VaccinationScheduleService.ScheduleResult> getVaccinationSchedule(
            Long userId,
            Long petId
    ) {
        // Kullanıcının hayvana erişim yetkisini kontrol et.
        petService.getPet(userId, petId);

        // Uygulanmış aşıların geçmişini sağlık kayıtlarından al.
        List<HealthRecord> vaccinationHistory =
                healthRecordRepository.findVaccinationsByPetId(petId);

        // Takvim servisine gönder.
        return vaccinationScheduleService.calculateSchedule(
                vaccinationHistory
        );
    }

    @Transactional
    public List<VaccinationScheduleService.ScheduleEntry>
    getVaccinationScheduleEntries(
            Long userId,
            Long petId
    ) {
        // Kullanıcının hayvana erişim yetkisini doğrula.
        petService.getPet(userId, petId);

        // Aşı geçmişini Sağlık Kayıtları'ndan getir.
        List<HealthRecord> vaccinationHistory =
                healthRecordRepository.findVaccinationsByPetId(petId);

        // Aşı kayıtlarını hesaplama sonuçlarıyla eşleştir.
        return vaccinationScheduleService.calculateScheduleEntries(
                vaccinationHistory
        );
    }

    @Transactional
    public void syncVaccinationsFromHealthRecords(Long userId, Long petId) {
        // Kullanıcının bu hayvana erişim yetkisi olmalı.
        Pet pet = petService.getPet(userId, petId);

        // Hayvanın aşı türündeki sağlık kayıtlarını getir.
        var healthRecords = healthRecordRepository.findVaccinationsByPetId(petId);

        for (HealthRecord healthRecord : healthRecords) {
            // Daha önce eşleştirilmiş kayıtları atla.
            if (vaccinationRepository.existsByHealthRecordId(healthRecord.getId())) {
                continue;
            }

            Vaccination vaccination = new Vaccination();
            vaccination.setPet(pet);
            vaccination.setHealthRecord(healthRecord);
            vaccination.setName(healthRecord.getTitle());
            vaccination.setLastDate(healthRecord.getRecordDate());
            vaccination.setStatus("completed");
            vaccination.setClinic(healthRecord.getClinic());

            // Sonraki aşı tarihini tahmin etmiyoruz.
            vaccination.setNextDate(null);

            vaccinationRepository.save(vaccination);
        }
    }
}

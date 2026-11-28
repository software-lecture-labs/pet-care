package com.petcare.service;

import com.petcare.entity.Pet;
import com.petcare.entity.Vaccination;
import com.petcare.exception.PetNotFoundException;
import com.petcare.repository.VaccinationRepository;
import com.petcare.repository.HealthRecordRepository;
import com.petcare.entity.HealthRecord;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertSame;

class VaccinationServiceTest {

    @Test
    void baskaKullaniciyaAitAsiKaydinaErisimEngellenmeli() {

        VaccinationRepository mockRepository =
                mock(VaccinationRepository.class);

        PetService mockPetService =
                mock(PetService.class);

        HealthRecordRepository mockHealthRecordRepository =
                mock(HealthRecordRepository.class);

        VaccinationService service =
                new VaccinationService(
                        mockRepository,
                        mockPetService,
                        mockHealthRecordRepository
                );

        // Başka bir kullanıcıya ait hayvan.
        Pet pet = mock(Pet.class);
        when(pet.getId()).thenReturn(10L);

        Vaccination vaccination = new Vaccination();
        vaccination.setPet(pet);

        // Aşı kaydı veritabanında mevcut.
        when(mockRepository.findById(5L))
                .thenReturn(Optional.of(vaccination));

        // Kullanıcı 20, hayvan 10'a erişemiyor.
        when(mockPetService.getPet(20L, 10L))
                .thenThrow(new PetNotFoundException("Hayvan bulunamadı."));

        // Yetkisiz erişim reddedilmeli.
        assertThrows(
                PetNotFoundException.class,
                () -> service.getVaccination(20L, 5L)
        );

        verify(mockRepository).findById(5L);
        verify(mockPetService).getPet(20L, 10L);
    }

    @Test
    void farkliHayvanaAitSaglikKaydiAsiyaBaglanamamali() {
        VaccinationRepository mockRepository =
                mock(VaccinationRepository.class);

        PetService mockPetService =
                mock(PetService.class);

        HealthRecordRepository mockHealthRecordRepository =
                mock(HealthRecordRepository.class);

        VaccinationService service = new VaccinationService(
                mockRepository,
                mockPetService,
                mockHealthRecordRepository
        );

        // Aşı eklenecek hayvan: Luna (ID 3).
        Pet luna = mock(Pet.class);
        when(luna.getId()).thenReturn(3L);
        when(mockPetService.getPet(20L, 3L)).thenReturn(luna);

        // Sağlık kaydı başka bir hayvana ait: Pamuk (ID 1).
        Pet pamuk = mock(Pet.class);
        when(pamuk.getId()).thenReturn(1L);

        HealthRecord healthRecord = new HealthRecord();
        healthRecord.setPet(pamuk);
        healthRecord.setType("vaccination");

        when(mockHealthRecordRepository.findById(4L))
                .thenReturn(Optional.of(healthRecord));

        Vaccination vaccination = new Vaccination();
        vaccination.setName("Kuduz Aşısı");
        vaccination.setStatus("planned");

        // Farklı hayvana ait sağlık kaydı reddedilmeli.
        assertThrows(
                IllegalArgumentException.class,
                () -> service.addVaccination(20L, 3L, 4L, vaccination)
        );

        // Hatalı eşleştirme veritabanına kaydedilmemeli.
        verify(mockRepository, never()).save(any(Vaccination.class));
    }

    @Test
    void ayniHayvanaAitSaglikKaydiAsiyaBaglanabilmeli() {
        VaccinationRepository mockRepository =
                mock(VaccinationRepository.class);

        PetService mockPetService =
                mock(PetService.class);

        HealthRecordRepository mockHealthRecordRepository =
                mock(HealthRecordRepository.class);

        VaccinationService service = new VaccinationService(
                mockRepository,
                mockPetService,
                mockHealthRecordRepository
        );

        // Aşının ait olduğu hayvan.
        Pet luna = mock(Pet.class);
        when(luna.getId()).thenReturn(3L);
        when(mockPetService.getPet(20L, 3L)).thenReturn(luna);

        // Aynı hayvana ait sağlık kaydı.
        HealthRecord healthRecord = mock(HealthRecord.class);
        when(healthRecord.getId()).thenReturn(4L);
        when(healthRecord.getPet()).thenReturn(luna);
        when(healthRecord.getType()).thenReturn("vaccination");

        when(mockHealthRecordRepository.findById(4L))
                .thenReturn(Optional.of(healthRecord));

        Vaccination vaccination = new Vaccination();
        vaccination.setName("Kuduz Aşısı");
        vaccination.setStatus("completed");
        vaccination.setLastDate(
                java.time.LocalDate.of(2026, 11, 10)
        );

        Vaccination result = service.addVaccination(
                20L, 3L, 4L, vaccination
        );

        assertSame(healthRecord, result.getHealthRecord());
        assertSame(luna, result.getPet());

        verify(mockRepository).save(vaccination);
    }

    @Test
    void mevcutSaglikKaydindanTekrarAsiOlusturulmamali() {
        VaccinationRepository mockRepository =
                mock(VaccinationRepository.class);

        PetService mockPetService =
                mock(PetService.class);

        HealthRecordRepository mockHealthRecordRepository =
                mock(HealthRecordRepository.class);

        VaccinationService service = new VaccinationService(
                mockRepository,
                mockPetService,
                mockHealthRecordRepository
        );

        Pet luna = mock(Pet.class);
        when(mockPetService.getPet(20L, 3L)).thenReturn(luna);

        HealthRecord healthRecord = mock(HealthRecord.class);
        when(healthRecord.getId()).thenReturn(4L);

        when(mockHealthRecordRepository.findVaccinationsByPetId(3L))
                .thenReturn(java.util.List.of(healthRecord));

        // Bu sağlık kaydı daha önce Aşı Takibi'ne aktarılmış.
        when(mockRepository.existsByHealthRecordId(4L))
                .thenReturn(true);

        service.syncVaccinationsFromHealthRecords(20L, 3L);

        // Aynı aşı ikinci kez kaydedilmemeli.
        verify(mockRepository, never()).save(any(Vaccination.class));
    }

    @Test
    void yeniSaglikKaydiAsiTakibineAktarilmali() {
        VaccinationRepository mockRepository =
                mock(VaccinationRepository.class);

        PetService mockPetService =
                mock(PetService.class);

        HealthRecordRepository mockHealthRecordRepository =
                mock(HealthRecordRepository.class);

        VaccinationService service = new VaccinationService(
                mockRepository,
                mockPetService,
                mockHealthRecordRepository
        );

        Pet luna = mock(Pet.class);
        when(mockPetService.getPet(20L, 3L)).thenReturn(luna);

        HealthRecord healthRecord = mock(HealthRecord.class);
        when(healthRecord.getId()).thenReturn(4L);
        when(healthRecord.getTitle()).thenReturn("Kuduz Aşısı");
        when(healthRecord.getRecordDate())
                .thenReturn(java.time.LocalDate.of(2026, 11, 10));
        when(healthRecord.getClinic()).thenReturn("Pati Veteriner Kliniği");

        when(mockHealthRecordRepository.findVaccinationsByPetId(3L))
                .thenReturn(java.util.List.of(healthRecord));

        when(mockRepository.existsByHealthRecordId(4L))
                .thenReturn(false);

        service.syncVaccinationsFromHealthRecords(20L, 3L);

        org.mockito.ArgumentCaptor<Vaccination> captor =
                org.mockito.ArgumentCaptor.forClass(Vaccination.class);

        verify(mockRepository).save(captor.capture());

        Vaccination saved = captor.getValue();

        assertSame(luna, saved.getPet());
        assertSame(healthRecord, saved.getHealthRecord());
        org.junit.jupiter.api.Assertions.assertEquals(
                "Kuduz Aşısı", saved.getName());
        org.junit.jupiter.api.Assertions.assertEquals(
                "completed", saved.getStatus());
        org.junit.jupiter.api.Assertions.assertEquals(
                java.time.LocalDate.of(2026, 11, 10),
                saved.getLastDate());
        org.junit.jupiter.api.Assertions.assertNull(saved.getNextDate());
    }

    @Test
    void asiGecmisiTakvimServisineAktarilmali() {
        VaccinationRepository mockVaccinationRepository =
                mock(VaccinationRepository.class);

        PetService mockPetService =
                mock(PetService.class);

        HealthRecordRepository mockHealthRecordRepository =
                mock(HealthRecordRepository.class);

        VaccinationScheduleService mockScheduleService =
                mock(VaccinationScheduleService.class);

        VaccinationService service = new VaccinationService(
                mockVaccinationRepository,
                mockPetService,
                mockHealthRecordRepository,
                mockScheduleService
        );

        Pet pet = mock(Pet.class);
        when(mockPetService.getPet(20L, 1L)).thenReturn(pet);

        HealthRecord record = new HealthRecord();
        record.setType("vaccination");

        java.util.List<HealthRecord> history =
                java.util.List.of(record);

        when(mockHealthRecordRepository.findVaccinationsByPetId(1L))
                .thenReturn(history);

        var expectedResults =
                java.util.List.of(
                        new VaccinationScheduleService.ScheduleResult(
                                null,
                                "Veteriner değerlendirmesi gereklidir.",
                                true
                        )
                );

        when(mockScheduleService.calculateSchedule(history))
                .thenReturn(expectedResults);

        var result = service.getVaccinationSchedule(20L, 1L);

        assertSame(expectedResults, result);

        verify(mockPetService).getPet(20L, 1L);
        verify(mockHealthRecordRepository)
                .findVaccinationsByPetId(1L);
        verify(mockScheduleService).calculateSchedule(history);
    }



}

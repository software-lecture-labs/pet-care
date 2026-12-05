package com.petcare.service;
import com.petcare.entity.HealthRecord;
import com.petcare.entity.Pet;
import com.petcare.exception.PetNotFoundException;
import com.petcare.repository.HealthRecordRepository;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

public class HealthRecordServiceTest {
    @Test
    void baskaKullaniciyaAitSaglikKaydinaErisimEngellenmeli() {

        // Testte kullanılacak sahte bağımlılıklar
        HealthRecordRepository mockRepository =
                mock(HealthRecordRepository.class);

        PetService mockPetService =
                mock(PetService.class);

        HealthRecordService service =
                new HealthRecordService(mockRepository, mockPetService);

        // Sağlık kaydının bağlı olduğu hayvan
        Pet pet = mock(Pet.class);

        when(pet.getId()).thenReturn(10L);

        HealthRecord record = new HealthRecord();
        record.setPet(pet);

        // Sağlık kaydı veritabanında bulunuyor.
        when(mockRepository.findById(5L))
                .thenReturn(Optional.of(record));

        // Kullanıcı 20, hayvan 10'a erişmeye çalışıyor.
        // Ancak bu hayvan ona ait değil.
        when(mockPetService.getPet(20L, 10L))
                .thenThrow(new PetNotFoundException("Hayvan bulunamadı."));

        // Yetkisiz erişim engellenmeli.
        assertThrows(
                PetNotFoundException.class,
                () -> service.getRecord(20L, 5L)
        );

        // Sahiplik kontrolünün gerçekten yapıldığını doğrula.
        verify(mockRepository).findById(5L);
        verify(mockPetService).getPet(20L, 10L);
    }

    @Test
    void kediyeKopekAsisiEklenememeli() {
        HealthRecordRepository mockRepository =
                mock(HealthRecordRepository.class);

        PetService mockPetService =
                mock(PetService.class);

        HealthRecordService service =
                new HealthRecordService(mockRepository, mockPetService);

        // Kullanıcıya ait hayvanın kayıtlı türü: Kedi.
        Pet cat = mock(Pet.class);
        when(cat.getType()).thenReturn("Kedi");
        when(mockPetService.getPet(20L, 1L)).thenReturn(cat);

        HealthRecord record = new HealthRecord();
        record.setType("vaccination");
        record.setVaccineType("dog-core");
        record.setTitle("Köpek Karma Aşısı");
        record.setRecordDate(java.time.LocalDate.of(2026, 11, 27));

        // Köpek aşısı kediye kaydedilememeli.
        assertThrows(
                IllegalArgumentException.class,
                () -> service.addRecord(20L, 1L, record)
        );

        // Geçersiz kayıt veritabanına yazılmamalı.
        verify(mockRepository, never()).save(any(HealthRecord.class));
    }

    @Test
    void kediyeUygunAsiEklenebilmeli() {
        HealthRecordRepository mockRepository =
                mock(HealthRecordRepository.class);

        PetService mockPetService =
                mock(PetService.class);

        HealthRecordService service =
                new HealthRecordService(mockRepository, mockPetService);

        // Kayıtlı hayvan türü: Kedi.
        Pet cat = mock(Pet.class);
        when(cat.getType()).thenReturn("Kedi");
        when(mockPetService.getPet(20L, 1L)).thenReturn(cat);

        HealthRecord record = new HealthRecord();
        record.setType("vaccination");
        record.setVaccineType("cat-core");
        record.setTitle("Kedi Karma Aşısı (FVRCP)");
        record.setRecordDate(java.time.LocalDate.of(2026, 11, 27));

        HealthRecord result = service.addRecord(20L, 1L, record);

        assertSame(cat, result.getPet());
        assertEquals("cat-core", result.getVaccineType());

        verify(mockRepository).save(record);
    }

    @Test
    void kopegeUygunAsiEklenebilmeli() {
        HealthRecordRepository mockRepository =
                mock(HealthRecordRepository.class);

        PetService mockPetService =
                mock(PetService.class);

        HealthRecordService service =
                new HealthRecordService(mockRepository, mockPetService);

        Pet dog = mock(Pet.class);
        when(dog.getType()).thenReturn("Köpek");
        when(mockPetService.getPet(20L, 3L)).thenReturn(dog);

        HealthRecord record = new HealthRecord();
        record.setType("vaccination");
        record.setVaccineType("dog-core");
        record.setTitle("Köpek Karma Aşısı (DHPP/DAPP)");
        record.setRecordDate(java.time.LocalDate.of(2026, 11, 27));

        HealthRecord result = service.addRecord(20L, 3L, record);

        assertSame(dog, result.getPet());
        assertEquals("dog-core", result.getVaccineType());

        verify(mockRepository).save(record);
    }

    @Test
    void muayeneKaydinaAsiTuruEklenememeli() {
        HealthRecordRepository mockRepository =
                mock(HealthRecordRepository.class);

        PetService mockPetService =
                mock(PetService.class);

        HealthRecordService service =
                new HealthRecordService(mockRepository, mockPetService);

        Pet pet = mock(Pet.class);
        when(mockPetService.getPet(20L, 1L)).thenReturn(pet);

        HealthRecord record = new HealthRecord();
        record.setType("examination");
        record.setVaccineType("cat-core");
        record.setTitle("Genel Muayene");
        record.setRecordDate(java.time.LocalDate.of(2026, 11, 27));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.addRecord(20L, 1L, record)
        );

        verify(mockRepository, never()).save(any(HealthRecord.class));
    }

    @Test
    void gecersizAsiDozuKaydedilememeli() {
        HealthRecordRepository mockRepository =
                mock(HealthRecordRepository.class);

        PetService mockPetService =
                mock(PetService.class);

        HealthRecordService service =
                new HealthRecordService(mockRepository, mockPetService);

        Pet cat = mock(Pet.class);
        when(cat.getType()).thenReturn("Kedi");
        when(mockPetService.getPet(20L, 1L)).thenReturn(cat);

        HealthRecord record = new HealthRecord();
        record.setType("vaccination");
        record.setVaccineType("cat-core");
        record.setVaccineDose("invalid-dose");
        record.setTitle("Kedi Karma Aşısı");
        record.setRecordDate(java.time.LocalDate.of(2026, 11, 27));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.addRecord(20L, 1L, record)
        );

        verify(mockRepository, never()).save(any(HealthRecord.class));
    }

    @Test
    void gecerliAsiDozlariKaydedilebilmeli() {
        for (String dose : new String[]{"initial", "series", "booster"}) {
            HealthRecordRepository mockRepository =
                    mock(HealthRecordRepository.class);

            PetService mockPetService = mock(PetService.class);

            HealthRecordService service =
                    new HealthRecordService(mockRepository, mockPetService);

            Pet cat = mock(Pet.class);
            when(cat.getType()).thenReturn("Kedi");
            when(mockPetService.getPet(20L, 1L)).thenReturn(cat);

            HealthRecord record = new HealthRecord();
            record.setType("vaccination");
            record.setVaccineType("cat-core");
            record.setVaccineDose(dose);
            record.setTitle("Kedi Karma Aşısı");
            record.setRecordDate(
                    java.time.LocalDate.of(2026, 11, 27)
            );

            HealthRecord result = service.addRecord(20L, 1L, record);

            assertEquals(dose, result.getVaccineDose());
            verify(mockRepository).save(record);
        }
    }

}

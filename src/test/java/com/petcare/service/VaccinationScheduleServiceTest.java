
package com.petcare.service;

import com.petcare.entity.HealthRecord;
import com.petcare.entity.Pet;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VaccinationScheduleServiceTest {

    @Test
    void eksikBilgiyleSonrakiAsiTarihiTahminEdilmemeli() {
        VaccinationScheduleService service =
                new VaccinationScheduleService();

        HealthRecord record = new HealthRecord();
        record.setType("vaccination");
        record.setVaccineType("cat-core");

        VaccinationScheduleService.ScheduleResult result =
                service.calculateNextDose(record);

        assertNull(result.suggestedDate());
        assertTrue(result.veterinarianReviewRequired());
        assertNotNull(result.explanation());
    }

    @Test
    void yavruKediTemelAsisindaVeterinerDegerlendirmesiGerekli() {
        VaccinationScheduleService service =
                new VaccinationScheduleService();

        Pet pet = new Pet();
        pet.setType("Kedi");
        pet.setBirthDate(LocalDate.of(2026, 9, 1));

        HealthRecord record = new HealthRecord();
        record.setPet(pet);
        record.setType("vaccination");
        record.setVaccineType("cat-core");
        record.setRecordDate(LocalDate.of(2026, 11, 1));

        VaccinationScheduleService.ScheduleResult result =
                service.calculateNextDose(record);

        assertNull(result.suggestedDate());
        assertTrue(result.veterinarianReviewRequired());
        assertTrue(result.explanation().contains("WSAVA 2024"));
    }

    @Test
    void yavruKopekTemelAsisindaVeterinerDegerlendirmesiGerekli() {
        VaccinationScheduleService service =
                new VaccinationScheduleService();

        Pet pet = new Pet();
        pet.setType("Köpek");
        pet.setBirthDate(LocalDate.of(2026, 9, 1));

        HealthRecord record = new HealthRecord();
        record.setPet(pet);
        record.setType("vaccination");
        record.setVaccineType("dog-core");
        record.setRecordDate(LocalDate.of(2026, 11, 1));

        VaccinationScheduleService.ScheduleResult result =
                service.calculateNextDose(record);

        assertNull(result.suggestedDate());
        assertTrue(result.veterinarianReviewRequired());
        assertTrue(result.explanation().contains("WSAVA 2024"));
    }

    @Test
    void dogumTarihindenOncekiAsiKaydiKabulEdilmemeli() {
        VaccinationScheduleService service =
                new VaccinationScheduleService();

        Pet pet = new Pet();
        pet.setType("Kedi");
        pet.setBirthDate(LocalDate.of(2026, 9, 1));

        HealthRecord record = new HealthRecord();
        record.setPet(pet);
        record.setType("vaccination");
        record.setVaccineType("cat-core");
        record.setRecordDate(LocalDate.of(2026, 8, 15));

        VaccinationScheduleService.ScheduleResult result =
                service.calculateNextDose(record);

        assertNull(result.suggestedDate());
        assertTrue(result.veterinarianReviewRequired());
        assertTrue(result.explanation().contains("doğum tarihinden önce"));
    }

    @Test
    void gelecektekiAsiKaydiKabulEdilmemeli() {
        VaccinationScheduleService service =
                new VaccinationScheduleService();

        Pet pet = new Pet();
        pet.setType("Kedi");
        pet.setBirthDate(LocalDate.of(2024, 5, 10));

        HealthRecord record = new HealthRecord();
        record.setPet(pet);
        record.setType("vaccination");
        record.setVaccineType("cat-core");
        record.setRecordDate(LocalDate.now().plusDays(15));

        VaccinationScheduleService.ScheduleResult result =
                service.calculateNextDose(record);

        assertNull(result.suggestedDate());
        assertTrue(result.veterinarianReviewRequired());
        assertTrue(result.explanation().contains("gelecekte olamaz"));
    }

    @Test
    void asiUygulamaTarihiEksikseUyariVerilmeli() {
        VaccinationScheduleService service =
                new VaccinationScheduleService();

        HealthRecord record = new HealthRecord();
        record.setType("vaccination");
        record.setVaccineType("cat-core");
        // recordDate özellikle boş bırakılıyor.

        VaccinationScheduleService.ScheduleResult result =
                service.calculateNextDose(record);

        assertNull(result.suggestedDate());
        assertTrue(result.veterinarianReviewRequired());
        assertTrue(result.explanation().contains(
                "Aşı uygulama tarihi belirtilmemiş"
        ));
    }

    @Test
    void evcilHayvanBilgisiEksikseUyariVerilmeli() {
        VaccinationScheduleService service =
                new VaccinationScheduleService();

        HealthRecord record = new HealthRecord();
        record.setType("vaccination");
        record.setVaccineType("cat-core");
        record.setRecordDate(LocalDate.of(2026, 11, 20));
        // Pet bilgisi özellikle eklenmiyor.

        VaccinationScheduleService.ScheduleResult result =
                service.calculateNextDose(record);

        assertNull(result.suggestedDate());
        assertTrue(result.veterinarianReviewRequired());
        assertTrue(result.explanation().contains(
                "bağlı evcil hayvan bulunamadı"
        ));
    }

    @Test
    void dogumTarihiEksikseUyariVerilmeli() {
        VaccinationScheduleService service =
                new VaccinationScheduleService();

        Pet pet = new Pet();
        pet.setType("Kedi");
        // Doğum tarihi özellikle boş bırakılıyor.

        HealthRecord record = new HealthRecord();
        record.setPet(pet);
        record.setType("vaccination");
        record.setVaccineType("cat-core");
        record.setRecordDate(LocalDate.of(2026, 11, 20));

        VaccinationScheduleService.ScheduleResult result =
                service.calculateNextDose(record);

        assertNull(result.suggestedDate());
        assertTrue(result.veterinarianReviewRequired());
        assertTrue(result.explanation().contains(
                "doğum tarihi belirtilmemiş"
        ));
    }

    @Test
    void kediyeKopekAsisiAtanirsaUyariVerilmeli() {
        VaccinationScheduleService service =
                new VaccinationScheduleService();

        Pet pet = new Pet();
        pet.setType("Kedi");
        pet.setBirthDate(LocalDate.of(2024, 5, 10));

        HealthRecord record = new HealthRecord();
        record.setPet(pet);
        record.setType("vaccination");
        record.setVaccineType("dog-core");
        record.setRecordDate(LocalDate.of(2026, 11, 20));

        VaccinationScheduleService.ScheduleResult result =
                service.calculateNextDose(record);

        assertNull(result.suggestedDate());
        assertTrue(result.veterinarianReviewRequired());
        assertTrue(result.explanation().contains(
                "Aşı türü evcil hayvanın türüyle uyumlu değil"
        ));
    }

    @Test
    void birdenFazlaAsiKaydiIslenebilmeli() {
        VaccinationScheduleService service =
                new VaccinationScheduleService();

        Pet pet = new Pet();
        pet.setType("Kedi");
        pet.setBirthDate(LocalDate.of(2024, 5, 10));

        HealthRecord firstRecord = new HealthRecord();
        firstRecord.setPet(pet);
        firstRecord.setType("vaccination");
        firstRecord.setVaccineType("cat-core");
        firstRecord.setRecordDate(LocalDate.of(2026, 5, 10));

        HealthRecord secondRecord = new HealthRecord();
        secondRecord.setPet(pet);
        secondRecord.setType("vaccination");
        secondRecord.setVaccineType("cat-rabies");
        secondRecord.setRecordDate(LocalDate.of(2026, 10, 10));

        List<VaccinationScheduleService.ScheduleResult> results =
                service.calculateSchedule(
                        List.of(firstRecord, secondRecord)
                );

        assertEquals(2, results.size());

        for (var result : results) {
            assertNull(result.suggestedDate());
            assertTrue(result.veterinarianReviewRequired());
        }
    }


    @Test
    void ayniTurAsilarGruplanmaliVeSonKayitKullanilmali() {
        VaccinationScheduleService service =
                new VaccinationScheduleService();

        Pet pet = new Pet();
        pet.setType("Kedi");
        pet.setBirthDate(LocalDate.of(2026, 1, 1));

        HealthRecord newerRecord = new HealthRecord();
        newerRecord.setPet(pet);
        newerRecord.setType("vaccination");
        newerRecord.setVaccineType("cat-core");
        newerRecord.setRecordDate(LocalDate.of(2026, 6, 1));

        HealthRecord olderRecord = new HealthRecord();
        olderRecord.setPet(pet);
        olderRecord.setType("vaccination");
        olderRecord.setVaccineType("cat-core");
        olderRecord.setRecordDate(LocalDate.of(2026, 3, 1));

        var results = service.calculateSchedule(
                List.of(newerRecord, olderRecord)
        );

        // Aynı aşı türündeki iki kayıt tek grupta olmalı.
        assertEquals(1, results.size());

        var result = results.get(0);

        // Son kayıt yetişkinlik dönemine yakın olduğundan
        // yavruluk aşı serisi koşuluna girmemeli.
        assertNull(result.suggestedDate());
        assertTrue(result.veterinarianReviewRequired());
        assertFalse(result.explanation().contains("WSAVA 2024"));
    }

    @Test
    void yavruKedininOncekiDozlariSayilmali() {
        VaccinationScheduleService service =
                new VaccinationScheduleService();

        Pet pet = new Pet();
        pet.setType("Kedi");
        pet.setBirthDate(LocalDate.of(2026, 9, 1));

        HealthRecord firstRecord = new HealthRecord();
        firstRecord.setPet(pet);
        firstRecord.setType("vaccination");
        firstRecord.setVaccineType("cat-core");
        firstRecord.setRecordDate(LocalDate.of(2026, 10, 13));

        HealthRecord secondRecord = new HealthRecord();
        secondRecord.setPet(pet);
        secondRecord.setType("vaccination");
        secondRecord.setVaccineType("cat-core");
        secondRecord.setRecordDate(LocalDate.of(2026, 11, 3));

        var results = service.calculateSchedule(
                List.of(secondRecord, firstRecord)
        );

        // Aynı türdeki iki doz tek takvim değerlendirmesi oluşturmalı.
        assertEquals(1, results.size());

        var result = results.get(0);

        // İki kayıt da hesaplamada dikkate alınmalı.
        assertTrue(result.explanation().contains("Farklı uygulama tarihi sayısı: 2"));

        // Son uygulama 3 Kasım, genel aralık 17 Kasım - 1 Aralık.
        assertTrue(result.explanation().contains("2026-11-17"));
        assertTrue(result.explanation().contains("2026-12-01"));

        // Kesin sonraki doz tarihi henüz belirlenmemeli.
        assertNull(result.suggestedDate());
        assertTrue(result.veterinarianReviewRequired());
    }

    @Test
    void tekAsiKaydiTamAsiGecmisiOlarakKabulEdilmemeli() {
        VaccinationScheduleService service =
                new VaccinationScheduleService();

        Pet pet = new Pet();
        pet.setType("Kedi");
        pet.setBirthDate(LocalDate.of(2026, 9, 1));

        HealthRecord record = new HealthRecord();
        record.setPet(pet);
        record.setType("vaccination");
        record.setVaccineType("cat-core");
        record.setRecordDate(LocalDate.of(2026, 11, 3));

        var results = service.calculateSchedule(
                List.of(record)
        );

        assertEquals(1, results.size());

        var result = results.get(0);

        assertTrue(result.explanation()
                .contains("Farklı uygulama tarihi sayısı: 1"));
        assertNull(result.suggestedDate());
        assertTrue(result.veterinarianReviewRequired());
    }

    @Test
    void ayniTarihtekiTekrarKayitlarIkiDozSayilmamali() {
        VaccinationScheduleService service =
                new VaccinationScheduleService();

        Pet pet = new Pet();
        pet.setType("Kedi");
        pet.setBirthDate(LocalDate.of(2026, 9, 1));

        HealthRecord firstRecord = new HealthRecord();
        firstRecord.setPet(pet);
        firstRecord.setType("vaccination");
        firstRecord.setVaccineType("cat-core");
        firstRecord.setRecordDate(LocalDate.of(2026, 11, 3));

        HealthRecord duplicateRecord = new HealthRecord();
        duplicateRecord.setPet(pet);
        duplicateRecord.setType("vaccination");
        duplicateRecord.setVaccineType("cat-core");
        duplicateRecord.setRecordDate(LocalDate.of(2026, 11, 3));

        var results = service.calculateSchedule(
                List.of(firstRecord, duplicateRecord)
        );

        assertEquals(1, results.size());

        var result = results.get(0);

        // Aynı günkü kayıtlar iki ayrı doğrulanmış doz sayılmamalı.
        assertFalse(result.explanation()
                .contains("Kayıtlı doz sayısı: 2"));

        assertNull(result.suggestedDate());
        assertTrue(result.veterinarianReviewRequired());
    }

    @Test
    void kuduzAsisindaUrunBilgisiEksikseVeterinerOnayiGerekli() {
        VaccinationScheduleService service =
                new VaccinationScheduleService();

        Pet pet = new Pet();
        pet.setType("Köpek");
        pet.setBirthDate(LocalDate.of(2024, 6, 10));

        HealthRecord record = new HealthRecord();
        record.setPet(pet);
        record.setType("vaccination");
        record.setVaccineType("dog-rabies");
        record.setRecordDate(LocalDate.of(2026, 11, 10));

        // Ürün bilgisi özellikle boş bırakılıyor.

        var result = service.calculateNextDose(record);

        assertNull(result.suggestedDate());
        assertTrue(result.veterinarianReviewRequired());
        assertTrue(result.explanation().contains("ürün bilgisi eksik"));
    }

    @Test
    void kuduzAsisindaUrunBilgisiOlsaBileKesinTarihVerilmemeli() {
        VaccinationScheduleService service =
                new VaccinationScheduleService();

        Pet pet = new Pet();
        pet.setType("Köpek");
        pet.setBirthDate(LocalDate.of(2024, 6, 10));

        HealthRecord record = new HealthRecord();
        record.setPet(pet);
        record.setType("vaccination");
        record.setVaccineType("dog-rabies");
        record.setVaccineProduct("Test Aşı Ürünü");
        record.setRecordDate(LocalDate.of(2026, 11, 10));

        var result = service.calculateNextDose(record);

        assertNull(result.suggestedDate());
        assertTrue(result.veterinarianReviewRequired());
        assertTrue(result.explanation()
                .contains("ürünün ruhsatlı aşılama aralığı"));
    }

    @Test
    void digerAsiTurleriIcinOzelDegerlendirmeYapilmali() {
        VaccinationScheduleService service =
                new VaccinationScheduleService();

        String[] vaccineTypes = {
                "cat-felv",
                "dog-lepto",
                "dog-bordetella"
        };

        String[] expectedMessages = {
                "FeLV",
                "Leptospiroz",
                "Bordetella"
        };

        for (int i = 0; i < vaccineTypes.length; i++) {
            Pet pet = new Pet();

            pet.setType(i == 0 ? "Kedi" : "Köpek");
            pet.setBirthDate(LocalDate.of(2024, 5, 10));

            HealthRecord record = new HealthRecord();
            record.setPet(pet);
            record.setType("vaccination");
            record.setVaccineType(vaccineTypes[i]);
            record.setRecordDate(LocalDate.of(2026, 11, 10));

            var result = service.calculateNextDose(record);

            assertNull(result.suggestedDate());
            assertTrue(result.veterinarianReviewRequired());

            assertTrue(
                    result.explanation().contains(expectedMessages[i]),
                    "Beklenen açıklama bulunamadı: " + vaccineTypes[i]
            );
        }
    }

    @Test
    void dozAsamasiEksikseAciklamaGosterilmeli() {
        VaccinationScheduleService service =
                new VaccinationScheduleService();

        Pet pet = new Pet();
        pet.setType("Kedi");
        pet.setBirthDate(LocalDate.of(2026, 9, 1));

        HealthRecord record = new HealthRecord();
        record.setPet(pet);
        record.setType("vaccination");
        record.setVaccineType("cat-core");
        record.setRecordDate(LocalDate.of(2026, 11, 3));

        // Doz aşaması özellikle boş bırakılıyor.
        record.setVaccineDose(null);

        var result = service.calculateNextDose(record);

        assertTrue(result.explanation()
                .contains("Doz aşaması belirtilmemiş"));

        assertNull(result.suggestedDate());
        assertTrue(result.veterinarianReviewRequired());
    }

    @Test
    void farkliDozAsamalariDogruAciklanmali() {
        VaccinationScheduleService service =
                new VaccinationScheduleService();

        String[] doseTypes = {
                "initial", "series", "booster"
        };

        String[] expectedMessages = {
                "ilk doz",
                "devam dozu",
                "hatırlatma dozu"
        };

        for (int i = 0; i < doseTypes.length; i++) {
            Pet pet = new Pet();
            pet.setType("Kedi");
            pet.setBirthDate(LocalDate.of(2026, 9, 1));

            HealthRecord record = new HealthRecord();
            record.setPet(pet);
            record.setType("vaccination");
            record.setVaccineType("cat-core");
            record.setVaccineDose(doseTypes[i]);
            record.setRecordDate(LocalDate.of(2026, 11, 3));

            var result = service.calculateNextDose(record);

            assertTrue(
                    result.explanation().contains(expectedMessages[i]),
                    "Yanlış doz açıklaması: " + doseTypes[i]
            );

            assertNull(result.suggestedDate());
            assertTrue(result.veterinarianReviewRequired());
        }
    }

    @Test
    void asiGecmisindeEksikTarihVarsaUyariVerilmeli() {
        VaccinationScheduleService service =
                new VaccinationScheduleService();

        Pet pet = new Pet();
        pet.setType("Kedi");
        pet.setBirthDate(LocalDate.of(2026, 9, 1));

        HealthRecord validRecord = new HealthRecord();
        validRecord.setPet(pet);
        validRecord.setType("vaccination");
        validRecord.setVaccineType("cat-core");
        validRecord.setRecordDate(LocalDate.of(2026, 11, 3));

        HealthRecord missingDateRecord = new HealthRecord();
        missingDateRecord.setPet(pet);
        missingDateRecord.setType("vaccination");
        missingDateRecord.setVaccineType("cat-core");
        missingDateRecord.setRecordDate(null);

        var results = service.calculateSchedule(
                List.of(validRecord, missingDateRecord)
        );

        assertEquals(1, results.size());

        var result = results.get(0);

        assertNull(result.suggestedDate());
        assertTrue(result.veterinarianReviewRequired());

        assertTrue(result.explanation().contains(
                "Aşı geçmişinde uygulama tarihi eksik kayıt"
        ));
    }

}

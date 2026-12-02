package com.petcare.service;
import com.petcare.entity.HealthRecord;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.LocalDate;
import java.util.List;
import java.util.Comparator;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.ArrayList;

@ApplicationScoped
public class VaccinationScheduleService {

    public record ScheduleResult(
            LocalDate suggestedDate,
            String explanation,
            boolean veterinarianReviewRequired
    ) {
    }

    public record ScheduleEntry(
            HealthRecord healthRecord,
            ScheduleResult result
    ) {
    }

    public ScheduleResult calculateNextDose(HealthRecord record) {
        return calculateNextDose(record, List.of(record));
    }

    public ScheduleResult calculateNextDose(
            HealthRecord record,
            List<HealthRecord> vaccinationHistory
    ) {
        if (record == null || !"vaccination".equals(record.getType())) {
            throw new IllegalArgumentException(
                    "Geçerli bir aşı kaydı gereklidir."
            );
        }

        if (record.getPet() != null
                && record.getPet().getBirthDate() != null
                && record.getRecordDate() != null
                && record.getRecordDate().isBefore(
                record.getPet().getBirthDate())) {

            return new ScheduleResult(
                    null,
                    "Aşı tarihi, hayvanın doğum tarihinden önce olamaz. "
                            + "Sağlık kaydı kontrol edilmelidir.",
                    true
            );
        }

        if (record.getRecordDate() != null
                && record.getRecordDate().isAfter(LocalDate.now())) {

            return new ScheduleResult(
                    null,
                    "Aşı uygulama tarihi gelecekte olamaz. "
                            + "Sağlık kaydı kontrol edilmelidir.",
                    true
            );
        }

        if (record.getRecordDate() == null) {
            return new ScheduleResult(
                    null,
                    "Aşı uygulama tarihi belirtilmemiş. "
                            + "Sonraki doz hesaplanmadan önce kayıt tamamlanmalıdır.",
                    true
            );
        }

        if (record.getPet() == null) {
            return new ScheduleResult(
                    null,
                    "Aşı kaydına bağlı evcil hayvan bulunamadı. "
                            + "Aşı takvimi oluşturulmadan önce kayıt kontrol edilmelidir.",
                    true
            );
        }

        if (record.getPet().getBirthDate() == null) {
            return new ScheduleResult(
                    null,
                    "Evcil hayvanın doğum tarihi belirtilmemiş. "
                            + "Yaşa dayalı aşı takvimi için bu bilgi gereklidir.",
                    true
            );
        }

        String petType = record.getPet().getType();
        String vaccineType = record.getVaccineType();

        if (petType != null && vaccineType != null) {
            String normalizedType = petType.trim()
                    .toLowerCase(java.util.Locale.forLanguageTag("tr-TR"));

            boolean isCat = normalizedType.equals("kedi")
                    || normalizedType.equals("cat");

            boolean isDog = normalizedType.equals("köpek")
                    || normalizedType.equals("dog");

            boolean incompatible =
                    (isCat && vaccineType.startsWith("dog-"))
                            || (isDog && vaccineType.startsWith("cat-"));

            if (incompatible) {
                return new ScheduleResult(
                        null,
                        "Aşı türü evcil hayvanın türüyle uyumlu değil. "
                                + "Sağlık kaydı kontrol edilmelidir.",
                        true
                );
            }
        }

        if (record.getPet() != null
                && record.getPet().getBirthDate() != null
                && record.getRecordDate() != null
                && ("cat-core".equals(record.getVaccineType())
                || "dog-core".equals(record.getVaccineType()))) {

            long ageInDays = java.time.temporal.ChronoUnit.DAYS.between(
                    record.getPet().getBirthDate(),
                    record.getRecordDate()
            );


            if (ageInDays >= 42 && ageInDays < 112) {

                // Aynı aşı türündeki kayıtlı dozları say.
                long doseCount = vaccinationHistory.stream()
                        .filter(previous ->
                                previous != null
                                        && previous.getRecordDate() != null
                                        && record.getVaccineType().equals(
                                        previous.getVaccineType()))
                        .map(HealthRecord::getRecordDate)
                        .distinct()
                        .count();


                // WSAVA 2024: Genel uygulama aralığı 2-4 hafta.
                LocalDate earliestDate =
                        record.getRecordDate().plusWeeks(2);

                LocalDate latestDate =
                        record.getRecordDate().plusWeeks(4);

                // Yavru temel aşı serisi en az 16 haftalık
                // yaşa kadar devam etmelidir.
                LocalDate sixteenWeekDate =
                        record.getPet().getBirthDate().plusWeeks(16);
                String doseType = record.getVaccineDose();

                String doseExplanation;

                if (doseType == null || doseType.isBlank()) {
                    doseExplanation =
                            "Doz aşaması belirtilmemiş. "
                                    + "Kayıtlı doz sayısı, aşı serisinin "
                                    + "tamamlandığını göstermez. ";
                } else {
                    doseExplanation = switch (doseType) {
                        case "initial" -> "Kayıt ilk doz olarak işaretlenmiş. ";
                        case "series" -> "Kayıt devam dozu olarak işaretlenmiş. ";
                        case "booster" -> "Kayıt hatırlatma dozu olarak işaretlenmiş. ";
                        default -> "Doz aşaması doğrulanamadı. ";
                    };
                }

                String explanation =
                        doseExplanation
                                + "WSAVA 2024 temel aşı değerlendirmesi. "
                                +"Farklı uygulama tarihi sayısı: " + doseCount + ". "
                                + "Genel sonraki doz aralığı: "
                                + earliestDate + " - " + latestDate + ". "
                                + "Son yavruluk dozu 16 haftalık yaşta ("
                                + sixteenWeekDate
                                + ") veya sonrasında uygulanmalıdır. "
                                + "Bu tarihler kesin randevu değildir; "
                                + "ürün ve aşı geçmişi veteriner tarafından "
                                + "değerlendirilmelidir.";

                return new ScheduleResult(
                        null,
                        explanation,
                        true
                );
            }

        }

        if ("cat-rabies".equals(vaccineType)
                || "dog-rabies".equals(vaccineType)) {

            if (record.getVaccineProduct() == null
                    || record.getVaccineProduct().isBlank()) {

                return new ScheduleResult(
                        null,
                        "Kuduz aşısının ürün bilgisi eksik. "
                                + "Sonraki uygulama tarihi; ürünün ruhsatlı "
                                + "aşılama aralığı, önceki doz geçmişi "
                                + "ve geçerli mevzuata göre "
                                + "veteriner tarafından belirlenmelidir.",
                        true
                );
            }

            return new ScheduleResult(
                    null,
                    "Kuduz aşısı ürün bilgisi kayıtlı. "
                            + "Ancak ürünün ruhsatlı aşılama aralığı "
                            + "ve önceki dozlar doğrulanmadan "
                            + "sonraki uygulama tarihi belirlenemez. "
                            + "Veteriner değerlendirmesi gereklidir.",
                    true
            );
        }

        if ("cat-felv".equals(vaccineType)) {
            return new ScheduleResult(
                    null,
                    "FeLV (Kedi Lösemi) aşısı için sonraki doz; "
                            + "kedinin yaşı, risk durumu, önceki dozları "
                            + "ve kullanılan aşı ürününe göre "
                            + "veteriner tarafından planlanmalıdır.",
                    true
            );
        }

        if ("dog-lepto".equals(vaccineType)) {
            return new ScheduleResult(
                    null,
                    "Leptospiroz aşısı için uygulama takvimi; "
                            + "önceki doz geçmişi, kullanılan ürün "
                            + "ve risk durumuna göre belirlenmelidir. "
                            + "Veteriner değerlendirmesi gereklidir.",
                    true
            );
        }

        if ("dog-bordetella".equals(vaccineType)) {
            return new ScheduleResult(
                    null,
                    "Bordetella aşısı için sonraki uygulama; "
                            + "ürünün uygulama şekline, önceki "
                            + "dozlara ve hayvanın maruz kalma "
                            + "riskine göre planlanmalıdır. "
                            + "Veteriner değerlendirmesi gereklidir.",
                    true
            );
        }

        return new ScheduleResult(
                null,
                "Sonraki doz tarihi için veteriner değerlendirmesi gereklidir.",
                true
        );
    }

    public List<ScheduleResult> calculateSchedule(
                    List<HealthRecord> vaccinationHistory
    ) {
        if (vaccinationHistory == null) {
            throw new IllegalArgumentException(
                    "Aşı geçmişi null olamaz."
            );
        }

        Map<String, List<HealthRecord>> groupedVaccinations =
                new LinkedHashMap<>();

        // Aşı kayıtlarını türlerine göre grupla.
        for (int i = 0; i < vaccinationHistory.size(); i++) {

            HealthRecord record = vaccinationHistory.get(i);

            if (record == null ||
                    !"vaccination".equals(record.getType())) {
                throw new IllegalArgumentException(
                        "Aşı geçmişinde geçersiz kayıt bulundu."
                );
            }

            String vaccineType = record.getVaccineType();

            // Eski kayıtlarda aşı türü bilinmiyorsa
            // farklı aşıları yanlışlıkla birleştirme.
            String groupKey =
                    vaccineType == null || vaccineType.isBlank()
                            ? "unknown-" + i
                            : vaccineType;

            groupedVaccinations
                    .computeIfAbsent(
                            groupKey,
                            key -> new ArrayList<>()
                    )
                    .add(record);
        }

        List<ScheduleResult> results = new ArrayList<>();

        for (List<HealthRecord> records :
                groupedVaccinations.values()) {

            // Aynı türdeki aşıları tarihe göre sırala.
            records.sort(Comparator.comparing(
                    HealthRecord::getRecordDate,
                    Comparator.nullsFirst(
                            Comparator.naturalOrder()
                    )
            ));



            // Son uygulanan aşı kaydını belirle.
            HealthRecord latestRecord =
                    records.get(records.size() - 1);

        // Aşı geçmişinde tarihi eksik kayıt var mı?
            boolean hasMissingDate = records.stream()
                    .anyMatch(record -> record.getRecordDate() == null);

            if (hasMissingDate) {
                results.add(new ScheduleResult(
                        null,
                        "Aşı geçmişinde uygulama tarihi eksik kayıt bulundu. "
                                + "Sonraki doz güvenilir şekilde "
                                + "hesaplanamıyor. Sağlık kayıtları "
                                + "kontrol edilmeli ve veteriner "
                                + "değerlendirmesi yapılmalıdır.",
                        true
                ));
                continue;
            }

        // Tarihler eksiksizse normal değerlendirmeyi yap.
            results.add(calculateNextDose(latestRecord, records));

        }

        return results;
    }

    public List<ScheduleEntry> calculateScheduleEntries(
            List<HealthRecord> vaccinationHistory
    ) {
        if (vaccinationHistory == null) {
            throw new IllegalArgumentException(
                    "Aşı geçmişi null olamaz."
            );
        }

        Map<String, List<HealthRecord>> groupedVaccinations =
                new LinkedHashMap<>();

        for (int i = 0; i < vaccinationHistory.size(); i++) {
            HealthRecord record = vaccinationHistory.get(i);

            if (record == null ||
                    !"vaccination".equals(record.getType())) {
                throw new IllegalArgumentException(
                        "Aşı geçmişinde geçersiz kayıt bulundu."
                );
            }

            String vaccineType = record.getVaccineType();

            String groupKey =
                    vaccineType == null || vaccineType.isBlank()
                            ? "unknown-" + i
                            : vaccineType;

            groupedVaccinations
                    .computeIfAbsent(groupKey, key -> new ArrayList<>())
                    .add(record);
        }

        List<ScheduleEntry> entries = new ArrayList<>();

        for (List<HealthRecord> records : groupedVaccinations.values()) {
            records.sort(Comparator.comparing(
                    HealthRecord::getRecordDate,
                    Comparator.nullsFirst(Comparator.naturalOrder())
            ));

            HealthRecord latestRecord =
                    records.get(records.size() - 1);

            boolean hasMissingDate = records.stream()
                    .anyMatch(record -> record.getRecordDate() == null);

            ScheduleResult result;

            if (hasMissingDate) {
                result = new ScheduleResult(
                        null,
                        "Aşı geçmişinde uygulama tarihi eksik kayıt bulundu. "
                                + "Sağlık kayıtları kontrol edilmeli ve "
                                + "veteriner değerlendirmesi yapılmalıdır.",
                        true
                );
            } else {
                result = calculateNextDose(latestRecord, records);
            }

            entries.add(new ScheduleEntry(latestRecord, result));
        }

        return entries;
    }


}
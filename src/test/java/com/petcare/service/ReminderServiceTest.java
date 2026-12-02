package com.petcare.service;

import com.petcare.entity.Reminder;
import com.petcare.repository.ReminderRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReminderServiceTest {

    private ReminderRepository reminderRepository;
    private ReminderService reminderService;

    private static final Long USER_ID = 1L;
    private static final Long PET_ID = 2L;
    private static final Long REMINDER_ID = 3L;

    private static final LocalDate REMINDER_DATE =
            LocalDate.now().plusDays(5);

    @BeforeEach
    void setUp() {
        reminderRepository = mock(ReminderRepository.class);
        reminderService = new ReminderService(reminderRepository);

        when(reminderRepository.isPetOwnedByUser(
                PET_ID, USER_ID
        )).thenReturn(true);
    }

    // 1. Geçerli bilgilerle hatırlatıcı oluşturma
    @Test
    void gecerliBilgilerleHatirlaticiOlusturulmali() {

        Reminder reminder = reminderService.createReminder(
                USER_ID,
                PET_ID,
                "Tırnak bakımı",
                "care",
                REMINDER_DATE,
                LocalTime.of(10, 0),
                "Bakım zamanı"
        );

        assertEquals(USER_ID, reminder.getUserId());
        assertEquals(PET_ID, reminder.getPetId());
        assertEquals("Tırnak bakımı", reminder.getTitle());
        assertEquals("care", reminder.getType());
        assertEquals("pending", reminder.getStatus());
        assertEquals(REMINDER_DATE, reminder.getReminderDate());
        assertEquals(LocalTime.of(10, 0), reminder.getReminderTime());
        assertNull(reminder.getCompletedAt());

        verify(reminderRepository).save(reminder);
    }

    // 2. Boş başlık kabul edilmemeli
    @Test
    void bosBasliklaHatirlaticiOlusturulmamali() {

        assertThrows(
                IllegalArgumentException.class,
                () -> reminderService.createReminder(
                        USER_ID, PET_ID, " ",
                        "care", REMINDER_DATE,
                        null, null
                )
        );

        verify(reminderRepository, never())
                .save(any(Reminder.class));
    }

    // 3. Geçersiz kategori kabul edilmemeli
    @Test
    void gecersizKategoriReddedilmeli() {

        assertThrows(
                IllegalArgumentException.class,
                () -> reminderService.createReminder(
                        USER_ID, PET_ID, "Test",
                        "invalid", REMINDER_DATE,
                        null, null
                )
        );

        verify(reminderRepository, never())
                .save(any(Reminder.class));
    }

    // 4. Tarih zorunlu olmalı
    @Test
    void tarihOlmadanHatirlaticiOlusturulmamali() {

        assertThrows(
                IllegalArgumentException.class,
                () -> reminderService.createReminder(
                        USER_ID, PET_ID, "Bakım",
                        "care", null,
                        null, null
                )
        );

        verify(reminderRepository, never())
                .save(any(Reminder.class));
    }

    // 5. Başkasına ait hayvan seçilememeli
    @Test
    void baskasinaAitHayvanIcinHatirlaticiOlusturulmamali() {

        when(reminderRepository.isPetOwnedByUser(
                PET_ID, USER_ID
        )).thenReturn(false);

        assertThrows(
                IllegalArgumentException.class,
                () -> reminderService.createReminder(
                        USER_ID, PET_ID, "Bakım",
                        "care", REMINDER_DATE,
                        null, null
                )
        );

        verify(reminderRepository, never())
                .save(any(Reminder.class));
    }

    // 6. Oturum olmadan işlem yapılamamalı
    @Test
    void oturumOlmadanHatirlaticiOlusturulmamali() {

        assertThrows(
                SecurityException.class,
                () -> reminderService.createReminder(
                        null, PET_ID, "Bakım",
                        "care", REMINDER_DATE,
                        null, null
                )
        );

        verifyNoInteractions(reminderRepository);
    }

    // 7. Kullanıcının hatırlatıcıları listelenmeli
    @Test
    void kullanicininHatirlaticilariListelenmeli() {

        Reminder reminder = createSampleReminder();

        when(reminderRepository.findByUserId(USER_ID))
                .thenReturn(List.of(reminder));

        List<Reminder> result =
                reminderService.getReminders(USER_ID);

        assertEquals(1, result.size());
        assertEquals(reminder, result.getFirst());

        verify(reminderRepository).findByUserId(USER_ID);
    }

    // 8. Hatırlatıcı düzenlenebilmeli
    @Test
    void hatirlaticiGuncellenebilmeli() {

        Reminder reminder = createSampleReminder();

        when(reminderRepository.findByIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(reminder);

        Reminder result = reminderService.updateReminder(
                USER_ID,
                REMINDER_ID,
                PET_ID,
                "İlaç zamanı",
                "medication",
                REMINDER_DATE.plusDays(1),
                LocalTime.of(12, 0),
                "Güncellenen açıklama"
        );

        assertEquals("İlaç zamanı", result.getTitle());
        assertEquals("medication", result.getType());
        assertEquals(
                REMINDER_DATE.plusDays(1),
                result.getReminderDate()
        );
        assertEquals(
                LocalTime.of(12, 0),
                result.getReminderTime()
        );

        verify(reminderRepository).update(reminder);
    }

    // 9. Hatırlatıcı tamamlanabilmeli
    @Test
    void hatirlaticiTamamlanabilmeli() {

        Reminder reminder = createSampleReminder();

        when(reminderRepository.findByIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(reminder);

        Reminder result = reminderService.completeReminder(
                USER_ID, REMINDER_ID
        );

        assertEquals("completed", result.getStatus());
        assertNotNull(result.getCompletedAt());

        verify(reminderRepository).update(reminder);
    }

    // 10. Tamamlanan hatırlatıcı geri alınabilmeli
    @Test
    void tamamlananHatirlaticiGeriAlinabilmeli() {

        Reminder reminder = createSampleReminder();

        reminder.setStatus("completed");
        reminder.setCompletedAt(
                java.time.OffsetDateTime.now()
        );

        when(reminderRepository.findByIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(reminder);

        Reminder result = reminderService.reopenReminder(
                USER_ID, REMINDER_ID
        );

        assertEquals("pending", result.getStatus());
        assertNull(result.getCompletedAt());

        verify(reminderRepository).update(reminder);
    }

    // 11. Kullanıcı kendi hatırlatıcısını silebilmeli
    @Test
    void hatirlaticiSilinebilmeli() {

        Reminder reminder = createSampleReminder();

        when(reminderRepository.findByIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(reminder);

        reminderService.deleteReminder(
                USER_ID, REMINDER_ID
        );

        verify(reminderRepository).delete(reminder);
    }

    // 12. Başkasının hatırlatıcısı düzenlenememeli
    @Test
    void baskasininHatirlaticisiGuncellenememeli() {

        when(reminderRepository.findByIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(null);

        assertThrows(
                IllegalArgumentException.class,
                () -> reminderService.updateReminder(
                        USER_ID,
                        REMINDER_ID,
                        PET_ID,
                        "Yeni başlık",
                        "care",
                        REMINDER_DATE,
                        null,
                        null
                )
        );

        verify(reminderRepository, never())
                .update(any(Reminder.class));
    }

    // 13. Başkasının hatırlatıcısı silinememeli
    @Test
    void baskasininHatirlaticisiSilinememeli() {

        when(reminderRepository.findByIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(null);

        assertThrows(
                IllegalArgumentException.class,
                () -> reminderService.deleteReminder(
                        USER_ID, REMINDER_ID
                )
        );

        verify(reminderRepository, never())
                .delete(any(Reminder.class));
    }

    // Testlerde kullanılacak örnek hatırlatıcı
    private Reminder createSampleReminder() {

        Reminder reminder = new Reminder();

        reminder.setUserId(USER_ID);
        reminder.setPetId(PET_ID);
        reminder.setTitle("Bakım zamanı");
        reminder.setType("care");
        reminder.setReminderDate(REMINDER_DATE);
        reminder.setStatus("pending");

        return reminder;
    }
}
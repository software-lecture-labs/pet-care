package com.petcare.service;

import com.petcare.entity.User;
import com.petcare.entity.UserSettings;
import com.petcare.repository.UserRepository;
import com.petcare.repository.UserSettingsRepository;
import com.petcare.storage.PetPhotoStorage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SettingsServiceTest {

    private UserRepository userRepository;
    private UserSettingsRepository userSettingsRepository;
    private SettingsService settingsService;
    private User user;

    @BeforeEach
    void setUp() {

        userRepository = mock(UserRepository.class);
        userSettingsRepository = mock(UserSettingsRepository.class);

        settingsService = new SettingsService(
                userRepository,
                userSettingsRepository,
                mock(PetPhotoStorage.class)
        );

        user = new User();
        user.setFirstName("Test");
        user.setLastName("Kullanıcı");
        user.setEmail("test@example.com");

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        when(userRepository.update(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(userSettingsRepository.save(any(UserSettings.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void profilBilgileriGetirilmeli() {

        var result = settingsService.getProfile(1L);

        assertEquals("Test", result.firstName());
        assertEquals("Kullanıcı", result.lastName());
        assertEquals("test@example.com", result.email());
        assertFalse(result.hasProfilePhoto());
    }

    @Test
    void profilBilgileriGuncellenmeli() {

        var result = settingsService.updateProfile(
                1L,
                "Yeni",
                "Kullanıcı",
                "05551234567",
                "İstanbul"
        );

        assertEquals("Yeni", result.firstName());
        assertEquals("Kullanıcı", result.lastName());
        assertEquals("05551234567", result.phone());
        assertEquals("İstanbul", result.location());

        verify(userRepository).update(user);
    }

    @Test
    void bosIsimKabulEdilmemeli() {

        assertThrows(
                IllegalArgumentException.class,
                () -> settingsService.updateProfile(
                        1L, "", "Kullanıcı", null, null
                )
        );

        verify(userRepository, never()).update(any());
    }

    @Test
    void uzunTelefonNumarasiKabulEdilmemeli() {

        assertThrows(
                IllegalArgumentException.class,
                () -> settingsService.updateProfile(
                        1L,
                        "Test",
                        "Kullanıcı",
                        "1".repeat(31),
                        null
                )
        );
    }

    @Test
    void istegeBagliBosAlanlarNullOlmali() {

        var result = settingsService.updateProfile(
                1L, "Test", "Kullanıcı", " ", ""
        );

        assertNull(result.phone());
        assertNull(result.location());
    }

    @Test
    void olmayanKullaniciReddedilmeli() {

        when(userRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> settingsService.getProfile(99L)
        );
    }

    @Test
    void varsayilanTercihlerAcikOlmali() {

        when(userSettingsRepository.findByUserId(1L))
                .thenReturn(Optional.empty());

        var result = settingsService.getPreferences(1L);

        assertTrue(result.vaccinationEnabled());
        assertTrue(result.careEnabled());
        assertTrue(result.appointmentEnabled());
        assertTrue(result.medicationEnabled());

        verify(userSettingsRepository, never()).save(any());
    }

    @Test
    void yeniTercihlerKaydedilmeli() {

        when(userSettingsRepository.findByUserId(1L))
                .thenReturn(Optional.empty());

        var result = settingsService.updatePreferences(
                1L, false, true, false, true
        );

        assertFalse(result.vaccinationEnabled());
        assertTrue(result.careEnabled());
        assertFalse(result.appointmentEnabled());
        assertTrue(result.medicationEnabled());

        verify(userSettingsRepository).save(
                argThat(settings -> Long.valueOf(1L)
                        .equals(settings.getUserId()))
        );
    }

    @Test
    void mevcutTercihlerGuncellenmeli() {

        UserSettings existingSettings = new UserSettings();
        existingSettings.setUserId(1L);

        when(userSettingsRepository.findByUserId(1L))
                .thenReturn(Optional.of(existingSettings));

        var result = settingsService.updatePreferences(
                1L, false, false, false, false
        );

        assertFalse(result.vaccinationEnabled());
        assertFalse(result.careEnabled());
        assertFalse(result.appointmentEnabled());
        assertFalse(result.medicationEnabled());

        verify(userSettingsRepository).save(existingSettings);
    }
}
package com.petcare.service;

import com.petcare.entity.User;
import com.petcare.repository.UserRepository;
import com.petcare.repository.UserSettingsRepository;
import com.petcare.storage.PetPhotoStorage;

import jakarta.transaction.Status;
import jakarta.transaction.Synchronization;
import jakarta.transaction.TransactionSynchronizationRegistry;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.ByteArrayInputStream;
import java.lang.reflect.Field;
import java.nio.file.NoSuchFileException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProfilePhotoServiceTest {

    private UserRepository userRepository;
    private PetPhotoStorage petPhotoStorage;
    private TransactionSynchronizationRegistry transactionRegistry;

    private SettingsService settingsService;
    private User user;

    @BeforeEach
    void setUp() throws Exception {

        userRepository = mock(UserRepository.class);
        petPhotoStorage = mock(PetPhotoStorage.class);

        transactionRegistry =
                mock(TransactionSynchronizationRegistry.class);

        settingsService = new SettingsService(
                userRepository,
                mock(UserSettingsRepository.class),
                petPhotoStorage
        );

        Field field = SettingsService.class
                .getDeclaredField("transactionRegistry");

        field.setAccessible(true);
        field.set(settingsService, transactionRegistry);

        user = new User();
        user.setFirstName("Test");
        user.setLastName("User");
        user.setEmail("test@example.com");

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        when(userRepository.update(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private Synchronization getSynchronization() {

        ArgumentCaptor<Synchronization> captor =
                ArgumentCaptor.forClass(Synchronization.class);

        verify(transactionRegistry)
                .registerInterposedSynchronization(captor.capture());

        return captor.getValue();
    }

    @Test
    void profilFotografiYuklenebilmeli() throws Exception {

        var input = new ByteArrayInputStream(new byte[]{1, 2, 3});

        when(petPhotoStorage.savePhoto(input))
                .thenReturn("new-photo.png");

        var result = settingsService.uploadProfilePhoto(1L, input);

        assertTrue(result.hasProfilePhoto());
        assertEquals("new-photo.png", user.getProfilePhotoPath());

        verify(userRepository).update(user);
    }

    @Test
    void eskiFotografCommitSonrasindaSilinmeli() throws Exception {

        user.setProfilePhotoPath("old-photo.jpg");

        var input = new ByteArrayInputStream(new byte[]{1, 2, 3});

        when(petPhotoStorage.savePhoto(input))
                .thenReturn("new-photo.png");

        settingsService.uploadProfilePhoto(1L, input);

        verify(petPhotoStorage, never())
                .deletePhoto("old-photo.jpg");

        getSynchronization()
                .afterCompletion(Status.STATUS_COMMITTED);

        verify(petPhotoStorage)
                .deletePhoto("old-photo.jpg");

        verify(petPhotoStorage, never())
                .deletePhoto("new-photo.png");
    }

    @Test
    void rollbackDurumundaYeniFotografSilinmeli() throws Exception {

        user.setProfilePhotoPath("old-photo.jpg");

        var input = new ByteArrayInputStream(new byte[]{1, 2, 3});

        when(petPhotoStorage.savePhoto(input))
                .thenReturn("new-photo.png");

        settingsService.uploadProfilePhoto(1L, input);

        getSynchronization()
                .afterCompletion(Status.STATUS_ROLLEDBACK);

        verify(petPhotoStorage)
                .deletePhoto("new-photo.png");

        verify(petPhotoStorage, never())
                .deletePhoto("old-photo.jpg");
    }

    @Test
    void gecersizFotografKaydedilmemeli() throws Exception {

        var input = new ByteArrayInputStream(new byte[]{1});

        when(petPhotoStorage.savePhoto(input))
                .thenThrow(new IllegalArgumentException(
                        "Geçersiz fotoğraf."
                ));

        assertThrows(
                IllegalArgumentException.class,
                () -> settingsService.uploadProfilePhoto(1L, input)
        );

        verify(userRepository, never())
                .update(any(User.class));

        assertNull(user.getProfilePhotoPath());
    }

    @Test
    void profilFotografiGoruntulenebilmeli() throws Exception {

        user.setProfilePhotoPath("profile.png");

        byte[] photoBytes = {1, 2, 3};

        when(petPhotoStorage.readPhoto("profile.png"))
                .thenReturn(photoBytes);

        var result = settingsService.getProfilePhoto(1L);

        assertArrayEquals(photoBytes, result.photoBytes());
        assertEquals("image/png", result.contentType());
    }

    @Test
    void fotografYoksaHataDonmeli() {

        assertThrows(
                NoSuchFileException.class,
                () -> settingsService.getProfilePhoto(1L)
        );
    }

    @Test
    void profilFotografiKaldirilabilmeli() throws Exception {

        user.setProfilePhotoPath("profile.jpg");

        var result = settingsService.deleteProfilePhoto(1L);

        assertFalse(result.hasProfilePhoto());
        assertNull(user.getProfilePhotoPath());

        verify(userRepository).update(user);

        verify(petPhotoStorage, never())
                .deletePhoto("profile.jpg");

        getSynchronization()
                .afterCompletion(Status.STATUS_COMMITTED);

        verify(petPhotoStorage)
                .deletePhoto("profile.jpg");
    }

    @Test
    void silmeBasarisizsaDosyaKorunmali() throws Exception {

        user.setProfilePhotoPath("profile.jpg");

        settingsService.deleteProfilePhoto(1L);

        getSynchronization()
                .afterCompletion(Status.STATUS_ROLLEDBACK);

        verify(petPhotoStorage, never())
                .deletePhoto("profile.jpg");
    }

    @Test
    void fotografYokkenSilmeHataOlusturmamali() {

        var result = settingsService.deleteProfilePhoto(1L);

        assertFalse(result.hasProfilePhoto());

        verify(userRepository, never())
                .update(any(User.class));

        verifyNoInteractions(transactionRegistry);
    }
}
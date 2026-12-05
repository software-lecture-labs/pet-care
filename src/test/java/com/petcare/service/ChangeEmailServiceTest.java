package com.petcare.service;

import com.petcare.entity.User;
import com.petcare.repository.UserRepository;
import com.petcare.repository.PetRepository;
import com.petcare.storage.PetPhotoStorage;

import jakarta.security.enterprise.identitystore.Pbkdf2PasswordHash;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ChangeEmailServiceTest {

    private UserRepository userRepository;
    private Pbkdf2PasswordHash passwordHash;
    private AuthService authService;
    private User user;

    @BeforeEach
    void setUp() {

        userRepository = mock(UserRepository.class);
        passwordHash = mock(Pbkdf2PasswordHash.class);

        authService = new AuthService(
                userRepository,
                passwordHash,
                mock(PetRepository.class),
                mock(PetPhotoStorage.class)
        );

        user = new User();
        user.setEmail("eski@example.com");
        user.setPasswordHash("test-hash");

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        when(passwordHash.verify(
                "TestSifre123".toCharArray(),
                "test-hash"
        )).thenReturn(true);
    }

    @Test
    void emailBasariylaDegistirilmeli() {

        authService.changeEmail(
                1L, "TestSifre123", "yeni@example.com"
        );

        assertEquals("yeni@example.com", user.getEmail());

        verify(userRepository).update(user);
    }

    @Test
    void emailNormalizeEdilmeli() {

        authService.changeEmail(
                1L, "TestSifre123", " YENI@EXAMPLE.COM "
        );

        assertEquals("yeni@example.com", user.getEmail());

        verify(userRepository).update(user);
    }

    @Test
    void hataliSifreReddedilmeli() {

        assertThrows(
                IllegalArgumentException.class,
                () -> authService.changeEmail(
                        1L, "YanlisSifre", "yeni@example.com"
                )
        );

        assertEquals("eski@example.com", user.getEmail());

        verify(userRepository, never()).update(any());
    }

    @Test
    void gecersizEmailReddedilmeli() {

        assertThrows(
                IllegalArgumentException.class,
                () -> authService.changeEmail(
                        1L, "TestSifre123", "gecersiz-email"
                )
        );

        verify(userRepository, never()).update(any());
    }

    @Test
    void ayniEmailReddedilmeli() {

        assertThrows(
                IllegalArgumentException.class,
                () -> authService.changeEmail(
                        1L, "TestSifre123", "eski@example.com"
                )
        );

        verify(userRepository, never()).update(any());
    }

    @Test
    void kullanilanEmailReddedilmeli() {

        when(userRepository.existsByEmail("dolu@example.com"))
                .thenReturn(true);

        assertThrows(
                IllegalArgumentException.class,
                () -> authService.changeEmail(
                        1L, "TestSifre123", "dolu@example.com"
                )
        );

        assertEquals("eski@example.com", user.getEmail());

        verify(userRepository, never()).update(any());
    }

    @Test
    void olmayanKullaniciReddedilmeli() {

        when(userRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> authService.changeEmail(
                        99L, "TestSifre123", "yeni@example.com"
                )
        );

        verify(userRepository, never()).update(any());
    }
}
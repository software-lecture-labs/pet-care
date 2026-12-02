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

class ChangePasswordServiceTest {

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
        user.setPasswordHash("eski-hash");

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));
    }

    @Test
    void sifreBasariylaDegistirilmeli() {

        when(passwordHash.verify(
                "EskiSifre123".toCharArray(),
                "eski-hash"
        )).thenReturn(true);

        when(passwordHash.generate(
                "YeniSifre456".toCharArray()
        )).thenReturn("yeni-hash");

        authService.changePassword(
                1L, "EskiSifre123", "YeniSifre456"
        );

        assertEquals("yeni-hash", user.getPasswordHash());

        verify(userRepository).update(user);
    }

    @Test
    void hataliMevcutSifreReddedilmeli() {

        when(passwordHash.verify(
                "YanlisSifre123".toCharArray(),
                "eski-hash"
        )).thenReturn(false);

        assertThrows(
                IllegalArgumentException.class,
                () -> authService.changePassword(
                        1L, "YanlisSifre123", "YeniSifre456"
                )
        );

        assertEquals("eski-hash", user.getPasswordHash());

        verify(userRepository, never()).update(any());
    }

    @Test
    void kisaYeniSifreReddedilmeli() {

        assertThrows(
                IllegalArgumentException.class,
                () -> authService.changePassword(
                        1L, "EskiSifre123", "123"
                )
        );

        verify(userRepository, never()).update(any());
    }

    @Test
    void ayniSifreReddedilmeli() {

        when(passwordHash.verify(
                "EskiSifre123".toCharArray(),
                "eski-hash"
        )).thenReturn(true);

        assertThrows(
                IllegalArgumentException.class,
                () -> authService.changePassword(
                        1L, "EskiSifre123", "EskiSifre123"
                )
        );

        verify(userRepository, never()).update(any());
    }

    @Test
    void olmayanKullaniciReddedilmeli() {

        when(userRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> authService.changePassword(
                        99L, "EskiSifre123", "YeniSifre456"
                )
        );

        verify(userRepository, never()).update(any());
    }
}
package com.petcare.controller;

import com.petcare.service.SettingsService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.core.Response;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SettingsControllerTest {

    private SettingsService settingsService;
    private SettingsController controller;
    private HttpServletRequest request;
    private HttpSession session;

    @BeforeEach
    void setUp() {

        settingsService = mock(SettingsService.class);
        request = mock(HttpServletRequest.class);
        session = mock(HttpSession.class);

        controller = new SettingsController(settingsService);

        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("userId")).thenReturn(1L);
        when(session.getAttribute("csrfToken"))
                .thenReturn("test-token");
    }

    @Test
    void oturumOlmadanProfilGetirilememeli() {

        when(request.getSession(false)).thenReturn(null);

        Response response = controller.getProfile(request);

        assertEquals(401, response.getStatus());
        verifyNoInteractions(settingsService);
    }

    @Test
    void profilBilgileriGetirilmeli() {

        when(settingsService.getProfile(1L))
                .thenReturn(new SettingsService.ProfileResponse(
                        1L,
                        "Test",
                        "Kullanıcı",
                        "test@example.com",
                        null,
                        null,
                        null,
                        false
                ));

        Response response = controller.getProfile(request);

        assertEquals(200, response.getStatus());
        verify(settingsService).getProfile(1L);
    }

    @Test
    void gecersizCsrfIleProfilGuncellenmemeli() {

        var profile = new SettingsController.ProfileRequest(
                "Test", "Kullanıcı", null, null
        );

        Response response = controller.updateProfile(
                profile, "yanlis-token", request
        );

        assertEquals(403, response.getStatus());
        verifyNoInteractions(settingsService);
    }

    @Test
    void gecerliCsrfIleProfilGuncellenmeli() {

        var profile = new SettingsController.ProfileRequest(
                "Yeni", "Kullanıcı", "05551234567", "İstanbul"
        );

        when(settingsService.updateProfile(
                1L, "Yeni", "Kullanıcı",
                "05551234567", "İstanbul"
        )).thenReturn(new SettingsService.ProfileResponse(
                1L, "Yeni", "Kullanıcı",
                "test@example.com",
                "05551234567", "İstanbul",
                null, false
        ));

        Response response = controller.updateProfile(
                profile, "test-token", request
        );

        assertEquals(200, response.getStatus());

        verify(settingsService).updateProfile(
                1L, "Yeni", "Kullanıcı",
                "05551234567", "İstanbul"
        );
    }

    @Test
    void oturumOlmadanTercihlerGetirilememeli() {

        when(request.getSession(false)).thenReturn(null);

        Response response = controller.getPreferences(request);

        assertEquals(401, response.getStatus());
        verifyNoInteractions(settingsService);
    }

    @Test
    void tercihlerGetirilmeli() {

        when(settingsService.getPreferences(1L))
                .thenReturn(
                        new SettingsService.PreferencesResponse(
                                true, true, true, true
                        )
                );

        Response response = controller.getPreferences(request);

        assertEquals(200, response.getStatus());
        verify(settingsService).getPreferences(1L);
    }

    @Test
    void eksikCsrfIleTercihlerGuncellenmemeli() {

        var preferences = new SettingsController.PreferencesRequest(
                true, false, true, false
        );

        Response response = controller.updatePreferences(
                preferences, null, request
        );

        assertEquals(403, response.getStatus());
        verifyNoInteractions(settingsService);
    }

    @Test
    void eksikTercihBilgileriReddedilmeli() {

        var preferences = new SettingsController.PreferencesRequest(
                true, null, true, false
        );

        Response response = controller.updatePreferences(
                preferences, "test-token", request
        );

        assertEquals(400, response.getStatus());
        verifyNoInteractions(settingsService);
    }

    @Test
    void gecerliTercihlerGuncellenmeli() {

        var preferences = new SettingsController.PreferencesRequest(
                false, true, false, true
        );

        when(settingsService.updatePreferences(
                1L, false, true, false, true
        )).thenReturn(
                new SettingsService.PreferencesResponse(
                        false, true, false, true
                )
        );

        Response response = controller.updatePreferences(
                preferences, "test-token", request
        );

        assertEquals(200, response.getStatus());

        verify(settingsService).updatePreferences(
                1L, false, true, false, true
        );
    }
}
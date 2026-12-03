package com.petcare.controller;

import com.petcare.entity.User;
import com.petcare.service.AuthService;
import com.petcare.service.LoginAttemptService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.core.Response;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ChangePasswordControllerTest {

    private AuthService authService;
    private LoginAttemptService loginAttemptService;
    private AuthController controller;
    private HttpServletRequest request;
    private HttpSession session;

    @BeforeEach
    void setUp() {

        authService = mock(AuthService.class);
        loginAttemptService = mock(LoginAttemptService.class);

        request = mock(HttpServletRequest.class);
        session = mock(HttpSession.class);

        controller = new AuthController(
                authService,
                loginAttemptService
        );

        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("userId")).thenReturn(1L);
        when(session.getAttribute("csrfToken"))
                .thenReturn("test-token");

        User user = new User();
        user.setEmail("test@example.com");

        when(authService.currentUser(1L))
                .thenReturn(Optional.of(user));
    }

    private AuthController.ChangePasswordRequest validRequest() {
        return new AuthController.ChangePasswordRequest(
                "EskiSifre123",
                "YeniSifre456"
        );
    }

    @Test
    void oturumOlmadanSifreDegistirilememeli() {

        when(request.getSession(false)).thenReturn(null);

        Response response = controller.changePassword(
                validRequest(), "test-token", request
        );

        assertEquals(401, response.getStatus());
        verifyNoInteractions(authService);
    }

    @Test
    void gecersizCsrfReddedilmeli() {

        Response response = controller.changePassword(
                validRequest(), "yanlis-token", request
        );

        assertEquals(403, response.getStatus());
        verifyNoInteractions(authService);
    }

    @Test
    void kisaYeniSifreReddedilmeli() {

        var passwordRequest =
                new AuthController.ChangePasswordRequest(
                        "EskiSifre123", "123"
                );

        Response response = controller.changePassword(
                passwordRequest, "test-token", request
        );

        assertEquals(400, response.getStatus());
        verifyNoInteractions(authService);
    }

    @Test
    void ayniSifreReddedilmeli() {

        var passwordRequest =
                new AuthController.ChangePasswordRequest(
                        "EskiSifre123", "EskiSifre123"
                );

        Response response = controller.changePassword(
                passwordRequest, "test-token", request
        );

        assertEquals(400, response.getStatus());
        verifyNoInteractions(authService);
    }

    @Test
    void hataliMevcutSifreReddedilmeli() {

        doThrow(new IllegalArgumentException(
                "Mevcut şifre hatalı."
        )).when(authService).changePassword(
                1L, "EskiSifre123", "YeniSifre456"
        );

        Response response = controller.changePassword(
                validRequest(), "test-token", request
        );

        assertEquals(403, response.getStatus());

        verify(loginAttemptService)
                .recordFailedAttempt("test@example.com");

        verify(session, never()).invalidate();
    }

    @Test
    void cokFazlaBasarisizDenemeEngellenmeli() {

        when(loginAttemptService.isBlocked("test@example.com"))
                .thenReturn(true);

        Response response = controller.changePassword(
                validRequest(), "test-token", request
        );

        assertEquals(429, response.getStatus());

        verify(authService, never())
                .changePassword(anyLong(), anyString(), anyString());
    }

    @Test
    void basariliSifreDegisikligindeOturumKapatilmali() {

        Response response = controller.changePassword(
                validRequest(), "test-token", request
        );

        assertEquals(200, response.getStatus());

        verify(authService).changePassword(
                1L, "EskiSifre123", "YeniSifre456"
        );

        verify(session).invalidate();
    }
}
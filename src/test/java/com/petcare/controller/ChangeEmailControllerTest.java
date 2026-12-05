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

class ChangeEmailControllerTest {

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
        user.setEmail("eski@example.com");

        when(authService.currentUser(1L))
                .thenReturn(Optional.of(user));
    }

    private AuthController.ChangeEmailRequest validRequest() {
        return new AuthController.ChangeEmailRequest(
                "TestSifre123",
                "yeni@example.com"
        );
    }

    @Test
    void oturumOlmadanEmailDegistirilememeli() {

        when(request.getSession(false)).thenReturn(null);

        Response response = controller.changeEmail(
                validRequest(), "test-token", request
        );

        assertEquals(401, response.getStatus());
        verifyNoInteractions(authService);
    }

    @Test
    void gecersizCsrfReddedilmeli() {

        Response response = controller.changeEmail(
                validRequest(), "yanlis-token", request
        );

        assertEquals(403, response.getStatus());
        verifyNoInteractions(authService);
    }

    @Test
    void bosEmailReddedilmeli() {

        var emailRequest =
                new AuthController.ChangeEmailRequest(
                        "TestSifre123", ""
                );

        Response response = controller.changeEmail(
                emailRequest, "test-token", request
        );

        assertEquals(400, response.getStatus());
        verifyNoInteractions(authService);
    }

    @Test
    void hataliSifreReddedilmeli() {

        doThrow(new IllegalArgumentException(
                "Mevcut şifre hatalı."
        )).when(authService).changeEmail(
                1L, "TestSifre123", "yeni@example.com"
        );

        Response response = controller.changeEmail(
                validRequest(), "test-token", request
        );

        assertEquals(403, response.getStatus());

        verify(loginAttemptService)
                .recordFailedAttempt("eski@example.com");

        verify(session, never()).invalidate();
    }

    @Test
    void kullanilanEmailReddedilmeli() {

        doThrow(new IllegalArgumentException(
                "Bu e-posta adresi zaten kullanılıyor."
        )).when(authService).changeEmail(
                1L, "TestSifre123", "yeni@example.com"
        );

        Response response = controller.changeEmail(
                validRequest(), "test-token", request
        );

        assertEquals(400, response.getStatus());

        verify(loginAttemptService, never())
                .recordFailedAttempt(anyString());

        verify(session, never()).invalidate();
    }

    @Test
    void cokFazlaBasarisizDenemeEngellenmeli() {

        when(loginAttemptService.isBlocked("eski@example.com"))
                .thenReturn(true);

        Response response = controller.changeEmail(
                validRequest(), "test-token", request
        );

        assertEquals(429, response.getStatus());

        verify(authService, never())
                .changeEmail(anyLong(), anyString(), anyString());
    }

    @Test
    void basariliEmailDegisikligindeOturumKapatilmali() {

        Response response = controller.changeEmail(
                validRequest(), "test-token", request
        );

        assertEquals(200, response.getStatus());

        verify(authService).changeEmail(
                1L, "TestSifre123", "yeni@example.com"
        );

        verify(session).invalidate();
    }
}
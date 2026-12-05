package com.petcare.controller;

import com.petcare.dto.PetSitterDto.ActiveInput;
import com.petcare.dto.PetSitterDto.DecisionInput;
import com.petcare.service.PetSitterService;
import com.petcare.service.PetSitterService.SitterConflictException;
import com.petcare.service.PetSitterService.SitterNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PetSitterControllerTest {
    private PetSitterService service;
    private PetSitterController controller;
    private HttpServletRequest request;
    private HttpSession session;

    @BeforeEach
    void setup() {
        service = mock(PetSitterService.class);
        controller = new PetSitterController(service);
        request = mock(HttpServletRequest.class);
        session = mock(HttpSession.class);
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("userId")).thenReturn(1L);
        when(session.getAttribute("csrfToken")).thenReturn("valid-token");
        when(request.getHeader("X-CSRF-Token")).thenReturn("valid-token");
    }
    @Test void anonymousRequestIsUnauthorized() {
        when(request.getSession(false)).thenReturn(null);
        assertEquals(401,controller.getRequests(request).getStatus()); verifyNoInteractions(service);
    }
    @Test void missingCsrfTokenRejectsMutation() {
        when(request.getHeader("X-CSRF-Token")).thenReturn(null);
        assertEquals(403,controller.setActive(new ActiveInput(false),request).getStatus()); verifyNoInteractions(service);
    }
    @Test void missingProfileReturnsNoContent() {
        when(service.getOwnProfile(1L)).thenReturn(Optional.empty());
        assertEquals(204,controller.ownProfile(request).getStatus());
    }
    @Test void inaccessibleRequestReturns404() {
        DecisionInput input = new DecisionInput("ACCEPTED",null);
        when(service.decide(1L,5L,input)).thenThrow(new SitterNotFoundException("Bakım talebi bulunamadı."));
        assertEquals(404,controller.decide(5L,input,request).getStatus());
    }
    @Test void expectedConflictReturns409() {
        DecisionInput input = new DecisionInput("ACCEPTED",null);
        when(service.decide(1L,5L,input)).thenThrow(new SitterConflictException("Çakışma."));
        assertEquals(409,controller.decide(5L,input,request).getStatus());
    }
    @Test void unexpectedErrorIsNotMaskedAsConflict() {
        DecisionInput input = new DecisionInput("ACCEPTED",null);
        when(service.decide(1L,5L,input)).thenThrow(new IllegalStateException("Beklenmeyen hata."));
        assertThrows(IllegalStateException.class,()->controller.decide(5L,input,request));
    }
}

package com.petcare.controller;

import com.petcare.service.SettingsService;

import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

@Path("/settings")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class SettingsController {

    private final SettingsService settingsService;

    protected SettingsController() {
        this.settingsService = null;
    }

    @Inject
    public SettingsController(SettingsService settingsService) {
        this.settingsService = settingsService;
    }

    // Profil bilgilerini getirir.
    @GET
    @Path("/profile")
    public Response getProfile(
            @Context HttpServletRequest request
    ) {
        Long userId = getUserId(request);

        if (userId == null) {
            return unauthorized();
        }

        try {
            return Response.ok(
                    settingsService.getProfile(userId)
            ).build();

        } catch (IllegalArgumentException exception) {
            return unauthorized();
        }
    }

    // Profil bilgilerini günceller.
    @PUT
    @Path("/profile")
    public Response updateProfile(
            @Valid @NotNull ProfileRequest profile,
            @HeaderParam("X-CSRF-Token") String csrfToken,
            @Context HttpServletRequest request
    ) {
        Long userId = getUserId(request);

        if (userId == null) {
            return unauthorized();
        }

        if (!isValidCsrfToken(request, csrfToken)) {
            return forbidden();
        }

        if (profile == null) {
            return badRequest("Profil bilgileri eksik.");
        }

        try {
            return Response.ok(
                    settingsService.updateProfile(
                            userId,
                            profile.firstName(),
                            profile.lastName(),
                            profile.phone(),
                            profile.location()
                    )
            ).build();

        } catch (IllegalArgumentException exception) {
            return badRequest(exception.getMessage());
        }
    }

    // Hatırlatıcı tercihlerini getirir.
    @GET
    @Path("/preferences")
    public Response getPreferences(
            @Context HttpServletRequest request
    ) {
        Long userId = getUserId(request);

        if (userId == null) {
            return unauthorized();
        }

        try {
            return Response.ok(
                    settingsService.getPreferences(userId)
            ).build();

        } catch (IllegalArgumentException exception) {
            return unauthorized();
        }
    }

    // Hatırlatıcı tercihlerini günceller.
    @PUT
    @Path("/preferences")
    public Response updatePreferences(
            @Valid @NotNull PreferencesRequest preferences,
            @HeaderParam("X-CSRF-Token") String csrfToken,
            @Context HttpServletRequest request
    ) {
        Long userId = getUserId(request);

        if (userId == null) {
            return unauthorized();
        }

        if (!isValidCsrfToken(request, csrfToken)) {
            return forbidden();
        }

        if (preferences == null
                || preferences.vaccinationEnabled() == null
                || preferences.careEnabled() == null
                || preferences.appointmentEnabled() == null
                || preferences.medicationEnabled() == null) {

            return badRequest("Tercih bilgileri eksik.");
        }

        try {
            return Response.ok(
                    settingsService.updatePreferences(
                            userId,
                            preferences.vaccinationEnabled(),
                            preferences.careEnabled(),
                            preferences.appointmentEnabled(),
                            preferences.medicationEnabled()
                    )
            ).build();

        } catch (IllegalArgumentException exception) {
            return badRequest(exception.getMessage());
        }
    }

    // Oturumdaki kullanıcı kimliğini getirir.
    private Long getUserId(HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session == null) {
            return null;
        }

        Object userId = session.getAttribute("userId");

        return userId instanceof Long id ? id : null;
    }

    // CSRF token doğrulaması.
    private boolean isValidCsrfToken(
            HttpServletRequest request,
            String requestToken
    ) {

        HttpSession session = request.getSession(false);

        if (session == null || requestToken == null) {
            return false;
        }

        Object token = session.getAttribute("csrfToken");

        if (!(token instanceof String sessionToken)) {
            return false;
        }

        return MessageDigest.isEqual(
                sessionToken.getBytes(StandardCharsets.UTF_8),
                requestToken.getBytes(StandardCharsets.UTF_8)
        );
    }

    private Response unauthorized() {
        return Response.status(Response.Status.UNAUTHORIZED)
                .entity(Map.of(
                        "message", "Lütfen giriş yapın."
                ))
                .build();
    }

    private Response forbidden() {
        return Response.status(Response.Status.FORBIDDEN)
                .entity(Map.of(
                        "message", "Geçersiz CSRF token."
                ))
                .build();
    }

    private Response badRequest(String message) {
        return Response.status(Response.Status.BAD_REQUEST)
                .entity(Map.of("message", message))
                .build();
    }

    public record ProfileRequest(
            @NotBlank @Size(max = 50) String firstName,
            @NotBlank @Size(max = 50) String lastName,
            @Size(max = 30) String phone,
            @Size(max = 150) String location
    ) {
    }

    public record PreferencesRequest(
            @NotNull Boolean vaccinationEnabled,
            @NotNull Boolean careEnabled,
            @NotNull Boolean appointmentEnabled,
            @NotNull Boolean medicationEnabled
    ) {
    }
}
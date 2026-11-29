package com.petcare.controller;

import com.petcare.dto.PetSitterDto.*;
import com.petcare.service.PetSitterService;
import com.petcare.service.PetSitterService.SitterNotFoundException;
import com.petcare.service.PetSitterService.SitterConflictException;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.function.Function;

@Path("/pet-sitters")
@RequestScoped
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class PetSitterController {
    private final PetSitterService service;

    // Normal scope için CDI proxy constructor'ı.
    protected PetSitterController() { this.service = null; }
    @Inject
    public PetSitterController(PetSitterService service) { this.service = service; }

    @GET
    public Response search(@QueryParam("name") String name, @QueryParam("city") String city,
                           @QueryParam("district") String district, @QueryParam("petType") String petType,
                           @QueryParam("service") String serviceType, @Context HttpServletRequest request) {
        return execute(request, false, userId -> Response.ok(service.search(userId, name, city, district, petType, serviceType)));
    }
    @GET
    @Path("/{id}")
    public Response detail(@PathParam("id") Long id, @Context HttpServletRequest request) {
        return execute(request, false, userId -> Response.ok(service.getProfile(userId, id)));
    }
    @GET
    @Path("/me")
    public Response ownProfile(@Context HttpServletRequest request) {
        return execute(request, false, userId -> service.getOwnProfile(userId)
                .map(Response::ok).orElseGet(Response::noContent));
    }
    @PUT
    @Path("/me")
    public Response saveProfile(ProfileInput input, @Context HttpServletRequest request) {
        return execute(request, true, userId -> Response.ok(service.saveProfile(userId, input)));
    }
    @PUT
    @Path("/me/active")
    public Response setActive(ActiveInput input, @Context HttpServletRequest request) {
        return execute(request, true, userId -> Response.ok(service.setActive(userId, input)));
    }
    @GET
    @Path("/requests")
    public Response getRequests(@Context HttpServletRequest request) {
        return execute(request, false, userId -> Response.ok(service.getRequests(userId)));
    }
    @POST
    @Path("/requests")
    public Response createRequest(CareInput input, @Context HttpServletRequest request) {
        return execute(request, true, userId -> Response.status(Response.Status.CREATED).entity(service.createRequest(userId, input)));
    }
    @PUT
    @Path("/requests/{id}/status")
    public Response decide(@PathParam("id") Long id, DecisionInput input, @Context HttpServletRequest request) {
        return execute(request, true, userId -> Response.ok(service.decide(userId, id, input)));
    }

    private Response execute(HttpServletRequest request, boolean mutation, Function<Long, Response.ResponseBuilder> action) {
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute("userId") instanceof Long userId))
            return error(Response.Status.UNAUTHORIZED, "Lütfen giriş yapın.");
        if (mutation && !validCsrf(session, request.getHeader("X-CSRF-Token")))
            return error(Response.Status.FORBIDDEN, "Güvenlik doğrulaması başarısız. Sayfayı yenileyin.");
        try {
            return action.apply(userId).header("Cache-Control", "no-store").build();
        } catch (IllegalArgumentException e) {
            return error(Response.Status.BAD_REQUEST, e.getMessage());
        } catch (SitterNotFoundException e) {
            return error(Response.Status.NOT_FOUND, e.getMessage());
        } catch (SitterConflictException e) {
            return error(Response.Status.CONFLICT, e.getMessage());
        }
    }
    private boolean validCsrf(HttpSession session, String token) {
        return session.getAttribute("csrfToken") instanceof String expected && token != null
                && MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8));
    }
    private Response error(Response.Status status, String message) {
        return Response.status(status).header("Cache-Control", "no-store")
                .entity(Map.of("message", message == null ? "İşlem gerçekleştirilemedi." : message)).build();
    }
}

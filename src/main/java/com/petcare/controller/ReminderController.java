package com.petcare.controller;

import com.petcare.entity.Reminder;
import com.petcare.service.ReminderService;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

@Path("/reminders")
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ReminderController {

    private final ReminderService reminderService;

    // Payara CDI için parametresiz constructor
    protected ReminderController() {
        this.reminderService = null;
    }

    @Inject
    public ReminderController(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    @Context
    private HttpServletRequest request;

    // Oturum açmış kullanıcının ID'si
    private Long getCurrentUserId() {

        HttpSession session = request.getSession(false);

        if (session == null) {
            return null;
        }

        Object userId = session.getAttribute("userId");

        if (userId instanceof Number) {
            return ((Number) userId).longValue();
        }

        return null;
    }

    // Hata cevabı oluştur
    private Response error(int status, String message) {

        return Response.status(status)
                .entity(Map.of("message", message))
                .build();
    }

    // GET /api/reminders
    // Hatırlatıcıları listele
    @GET
    public Response getReminders(
            @QueryParam("petId") Long petId) {

        Long userId = getCurrentUserId();

        if (userId == null) {
            return error(401, "Oturum açmanız gerekiyor.");
        }

        try {

            List<Reminder> reminders;

            if (petId == null) {
                reminders = reminderService.getReminders(userId);
            } else {
                reminders = reminderService.getRemindersByPet(
                        userId, petId
                );
            }

            return Response.ok(reminders).build();

        } catch (IllegalArgumentException e) {
            return error(400, e.getMessage());
        }
    }

    // POST /api/reminders
    // Yeni hatırlatıcı oluştur
    @POST
    public Response createReminder(ReminderRequest data) {

        Long userId = getCurrentUserId();

        if (userId == null) {
            return error(401, "Oturum açmanız gerekiyor.");
        }

        if (data == null) {
            return error(400, "Hatırlatıcı bilgileri eksik.");
        }

        try {

            Reminder reminder = reminderService.createReminder(
                    userId,
                    data.getPetId(),
                    data.getTitle(),
                    data.getType(),
                    parseDate(data.getReminderDate()),
                    parseTime(data.getReminderTime()),
                    data.getDescription()
            );

            return Response
                    .status(Response.Status.CREATED)
                    .entity(reminder)
                    .build();

        } catch (DateTimeParseException e) {
            return error(400, "Tarih veya saat formatı geçersiz.");

        } catch (IllegalArgumentException e) {
            return error(400, e.getMessage());
        }
    }

    // PUT /api/reminders/{id}
    // Hatırlatıcıyı düzenle
    @PUT
    @Path("/{id}")
    public Response updateReminder(
            @PathParam("id") Long reminderId,
            ReminderRequest data) {

        Long userId = getCurrentUserId();

        if (userId == null) {
            return error(401, "Oturum açmanız gerekiyor.");
        }

        if (data == null) {
            return error(400, "Hatırlatıcı bilgileri eksik.");
        }

        try {

            Reminder reminder = reminderService.updateReminder(
                    userId,
                    reminderId,
                    data.getPetId(),
                    data.getTitle(),
                    data.getType(),
                    parseDate(data.getReminderDate()),
                    parseTime(data.getReminderTime()),
                    data.getDescription()
            );

            return Response.ok(reminder).build();

        } catch (DateTimeParseException e) {
            return error(400, "Tarih veya saat formatı geçersiz.");

        } catch (IllegalArgumentException e) {
            return error(400, e.getMessage());
        }
    }

    // PUT /api/reminders/{id}/complete
    // Hatırlatıcıyı tamamlandı olarak işaretle
    @PUT
    @Path("/{id}/complete")
    public Response completeReminder(
            @PathParam("id") Long reminderId) {

        Long userId = getCurrentUserId();

        if (userId == null) {
            return error(401, "Oturum açmanız gerekiyor.");
        }

        try {

            Reminder reminder =
                    reminderService.completeReminder(
                            userId, reminderId
                    );

            return Response.ok(reminder).build();

        } catch (IllegalArgumentException e) {
            return error(404, e.getMessage());
        }
    }

    // PUT /api/reminders/{id}/reopen
    // Hatırlatıcıyı tekrar beklemeye al
    @PUT
    @Path("/{id}/reopen")
    public Response reopenReminder(
            @PathParam("id") Long reminderId) {

        Long userId = getCurrentUserId();

        if (userId == null) {
            return error(401, "Oturum açmanız gerekiyor.");
        }

        try {

            Reminder reminder =
                    reminderService.reopenReminder(
                            userId, reminderId
                    );

            return Response.ok(reminder).build();

        } catch (IllegalArgumentException e) {
            return error(404, e.getMessage());
        }
    }

    // DELETE /api/reminders/{id}
    // Hatırlatıcıyı sil
    @DELETE
    @Path("/{id}")
    public Response deleteReminder(
            @PathParam("id") Long reminderId) {

        Long userId = getCurrentUserId();

        if (userId == null) {
            return error(401, "Oturum açmanız gerekiyor.");
        }

        try {

            reminderService.deleteReminder(
                    userId, reminderId
            );

            return Response.ok(
                    Map.of("message", "Hatırlatıcı silindi.")
            ).build();

        } catch (IllegalArgumentException e) {
            return error(404, e.getMessage());
        }
    }

    // Frontend'den gelen tarihi dönüştür
    private LocalDate parseDate(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        return LocalDate.parse(value);
    }

    // Frontend'den gelen saati dönüştür
    private LocalTime parseTime(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        return LocalTime.parse(value);
    }

    // Frontend'den gelen JSON verisi
    public static class ReminderRequest {

        private Long petId;
        private String title;
        private String type;
        private String reminderDate;
        private String reminderTime;
        private String description;

        public ReminderRequest() {
        }

        public Long getPetId() {
            return petId;
        }

        public void setPetId(Long petId) {
            this.petId = petId;
        }

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }

        public String getType() {
            return type;
        }

        public void setType(String type) {
            this.type = type;
        }

        public String getReminderDate() {
            return reminderDate;
        }

        public void setReminderDate(String reminderDate) {
            this.reminderDate = reminderDate;
        }

        public String getReminderTime() {
            return reminderTime;
        }

        public void setReminderTime(String reminderTime) {
            this.reminderTime = reminderTime;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }
    }
}
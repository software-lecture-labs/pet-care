package com.petcare.controller;

import com.petcare.entity.Vaccination;
import com.petcare.exception.PetNotFoundException;
import com.petcare.exception.VaccinationNotFoundException;
import com.petcare.service.VaccinationService;
import com.petcare.service.VaccinationScheduleService;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Path("/vaccinations")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class VaccinationController {

    private final VaccinationService vaccinationService;

    @Inject
    public VaccinationController(VaccinationService vaccinationService) {
        this.vaccinationService = vaccinationService;
    }

    // Giriş yapan kullanıcının kimliğini oturumdan al.
    private Long getCurrentUserId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);

        if (session == null) {
            return null;
        }

        Object userId = session.getAttribute("userId");
        return userId instanceof Long ? (Long) userId : null;
    }

    public record VaccinationScheduleResponse(
            Long petId,
            String petName,
            Long healthRecordId,
            String vaccineName,
            String vaccineType,
            LocalDate lastDate,
            LocalDate suggestedDateFrom,
            LocalDate suggestedDateTo,
            String explanation,
            boolean veterinarianReviewRequired
    ) {
    }

    // API yanıtı: Entity yerine yalnızca gerekli alanları döndür.
    public record VaccinationResponse(
            Long id,
            Long petId,
            Long healthRecordId,
            String name,
            LocalDate lastDate,
            LocalDate nextDate,
            String status,
            String clinic,
            String description
    ) {
        public static VaccinationResponse from(Vaccination vaccination) {
            return new VaccinationResponse(
                    vaccination.getId(),
                    vaccination.getPet().getId(),
                    vaccination.getHealthRecord() != null
                            ? vaccination.getHealthRecord().getId()
                            : null,
                    vaccination.getName(),
                    vaccination.getLastDate(),
                    vaccination.getNextDate(),
                    vaccination.getStatus(),
                    vaccination.getClinic(),
                    vaccination.getDescription()
            );
        }
    }

    // Formdan gelen aşı bilgileri.
    public record VaccinationRequest(
            Long petId,
            Long healthRecordId,
            String name,
            LocalDate lastDate,
            LocalDate nextDate,
            String status,
            String clinic,
            String description
    ) {
    }

    private Vaccination toVaccination(VaccinationRequest request) {
        Vaccination vaccination = new Vaccination();

        vaccination.setName(request.name());
        vaccination.setLastDate(request.lastDate());
        vaccination.setNextDate(request.nextDate());
        vaccination.setStatus(request.status());
        vaccination.setClinic(request.clinic());
        vaccination.setDescription(request.description());

        return vaccination;
    }

    // GET /api/vaccinations?petId=1
    // Belirli bir hayvana ait aşıları getir.
    @GET
    public Response getVaccinations(
            @QueryParam("petId") Long petId,
            @Context HttpServletRequest request
    ) {
        Long userId = getCurrentUserId(request);

        if (userId == null) {
            return unauthorized();
        }

        if (petId == null || petId <= 0) {
            return error(
                    Response.Status.BAD_REQUEST,
                    "Geçerli bir hayvan ID bilgisi gereklidir."
            );
        }


        try {
            // Önce sağlık kayıtlarındaki aşıları eşleştir.
            vaccinationService.syncVaccinationsFromHealthRecords(userId, petId);

            // Ardından güncel aşı listesini getir.
            List<VaccinationResponse> vaccinations =
                    vaccinationService.getVaccinationsByPet(userId, petId)
                            .stream()
                            .map(VaccinationResponse::from)
                            .toList();

            return Response.ok(vaccinations).build();

        } catch (PetNotFoundException exception) {
            return error(
                    Response.Status.NOT_FOUND,
                    "Hayvan bulunamadı."
            );
        } catch (IllegalArgumentException exception) {
            return error(
                    Response.Status.BAD_REQUEST,
                    exception.getMessage()
            );
        }
    }

    // GET /api/vaccinations/schedule?petId=1
    // Hayvanın sağlık kayıtlarından aşı takvimi değerlendirmelerini getir.
    @GET
    @Path("/schedule")
    public Response getVaccinationSchedule(
            @QueryParam("petId") Long petId,
            @Context HttpServletRequest request
    ) {
        Long userId = getCurrentUserId(request);

        if (userId == null) {
            return unauthorized();
        }

        if (petId == null || petId <= 0) {
            return error(
                    Response.Status.BAD_REQUEST,
                    "Geçerli bir hayvan ID bilgisi gereklidir."
            );
        }

        try {

            List<VaccinationScheduleService.ScheduleEntry> entries =
                    vaccinationService.getVaccinationScheduleEntries(
                            userId, petId
                    );

            List<VaccinationScheduleResponse> schedule = entries.stream()
                    .map(entry -> {
                        var record = entry.healthRecord();
                        var result = entry.result();

                        return new VaccinationScheduleResponse(
                                record.getPet().getId(),
                                record.getPet().getName(),
                                record.getId(),
                                record.getTitle(),
                                record.getVaccineType(),
                                record.getRecordDate(),
                                null,
                                null,
                                result.explanation(),
                                result.veterinarianReviewRequired()
                        );
                    })
                    .toList();

            return Response.ok(schedule).build();


        } catch (PetNotFoundException exception) {
            return error(
                    Response.Status.NOT_FOUND,
                    "Hayvan bulunamadı."
            );
        } catch (IllegalArgumentException exception) {
            return error(
                    Response.Status.BAD_REQUEST,
                    exception.getMessage()
            );
        }
    }

    // POST /api/vaccinations
    // Yeni aşı kaydı oluştur.
    @POST
    public Response addVaccination(
            VaccinationRequest vaccinationRequest,
            @Context HttpServletRequest request
    ) {
        Long userId = getCurrentUserId(request);

        if (userId == null) {
            return unauthorized();
        }

        if (vaccinationRequest == null) {
            return error(
                    Response.Status.BAD_REQUEST,
                    "Aşı kaydı bilgileri gereklidir."
            );
        }

        if (vaccinationRequest.petId() == null ||
                vaccinationRequest.petId() <= 0) {
            return error(
                    Response.Status.BAD_REQUEST,
                    "Geçerli bir hayvan ID bilgisi gereklidir."
            );
        }

        try {
            Vaccination vaccination = vaccinationService.addVaccination(
                    userId,
                    vaccinationRequest.petId(),
                    vaccinationRequest.healthRecordId(),
                    toVaccination(vaccinationRequest)
            );

            return Response.status(Response.Status.CREATED)
                    .entity(VaccinationResponse.from(vaccination))
                    .build();

        } catch (PetNotFoundException exception) {
            return error(
                    Response.Status.NOT_FOUND,
                    "Hayvan bulunamadı."
            );
        } catch (IllegalArgumentException exception) {
            return error(
                    Response.Status.BAD_REQUEST,
                    exception.getMessage()
            );
        }
    }

    // GET /api/vaccinations/1
    // Tek bir aşı kaydını getir.
    @GET
    @Path("/{id}")
    public Response getVaccination(
            @PathParam("id") Long vaccinationId,
            @Context HttpServletRequest request
    ) {
        Long userId = getCurrentUserId(request);

        if (userId == null) {
            return unauthorized();
        }

        try {
            Vaccination vaccination = vaccinationService.getVaccination(
                    userId,
                    vaccinationId
            );

            return Response.ok(VaccinationResponse.from(vaccination)).build();

        } catch (VaccinationNotFoundException | PetNotFoundException exception) {
            return notFound();
        } catch (IllegalArgumentException exception) {
            return error(Response.Status.BAD_REQUEST, exception.getMessage());
        }
    }

    // PUT /api/vaccinations/1
    // Mevcut aşı kaydını güncelle.
    @PUT
    @Path("/{id}")
    public Response updateVaccination(
            @PathParam("id") Long vaccinationId,
            VaccinationRequest vaccinationRequest,
            @Context HttpServletRequest request
    ) {
        Long userId = getCurrentUserId(request);

        if (userId == null) {
            return unauthorized();
        }

        if (vaccinationRequest == null) {
            return error(
                    Response.Status.BAD_REQUEST,
                    "Güncellenecek bilgiler gereklidir."
            );
        }

        try {
            Vaccination vaccination = vaccinationService.updateVaccination(
                    userId,
                    vaccinationId,
                    vaccinationRequest.healthRecordId(),
                    toVaccination(vaccinationRequest)
            );

            return Response.ok(VaccinationResponse.from(vaccination)).build();

        } catch (VaccinationNotFoundException | PetNotFoundException exception) {
            return notFound();
        } catch (IllegalArgumentException exception) {
            return error(Response.Status.BAD_REQUEST, exception.getMessage());
        }
    }

    // DELETE /api/vaccinations/1
    // Aşı kaydını sil.
    @DELETE
    @Path("/{id}")
    public Response deleteVaccination(
            @PathParam("id") Long vaccinationId,
            @Context HttpServletRequest request
    ) {
        Long userId = getCurrentUserId(request);

        if (userId == null) {
            return unauthorized();
        }

        try {
            vaccinationService.deleteVaccination(userId, vaccinationId);
            return Response.noContent().build();

        } catch (VaccinationNotFoundException | PetNotFoundException exception) {
            return notFound();
        } catch (IllegalArgumentException exception) {
            return error(Response.Status.BAD_REQUEST, exception.getMessage());
        }
    }

    private Response unauthorized() {
        return error(
                Response.Status.UNAUTHORIZED,
                "Lütfen giriş yapın."
        );
    }

    // Bulunamayan veya kullanıcıya ait olmayan kayıtlar için aynı yanıt.
    private Response notFound() {
        return error(
                Response.Status.NOT_FOUND,
                "Aşı kaydı bulunamadı."
        );
    }

    private Response error(Response.Status status, String message) {
        return Response.status(status)
                .entity(Map.of("message", message))
                .build();
    }
}

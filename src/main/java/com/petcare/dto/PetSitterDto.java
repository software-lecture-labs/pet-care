package com.petcare.dto;

import com.petcare.entity.PetSitter;
import com.petcare.entity.PetSitterRequest;
import com.petcare.entity.User;
import jakarta.json.bind.annotation.JsonbNillable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

// İstek ve yanıt modelleri; User entity'si veya şifre/e-posta dışarı açılmaz.
public final class PetSitterDto {
    private PetSitterDto() {}

    public record ProfileInput(String city, String district, String bio, Integer experienceYears,
                               List<String> petTypes, BigDecimal homePrice, BigDecimal dayPrice,
                               BigDecimal overnightPrice, BigDecimal walkPrice, Boolean active) {}

    @JsonbNillable
    public record ProfileResponse(Long id, String name, String city, String district, String bio,
                                  int experienceYears, List<String> petTypes, BigDecimal homePrice,
                                  BigDecimal dayPrice, BigDecimal overnightPrice, BigDecimal walkPrice,
                                  boolean active) {
        public static ProfileResponse from(PetSitter sitter) {
            return new ProfileResponse(sitter.getId(), fullName(sitter.getUser()), sitter.getCity(),
                    sitter.getDistrict(), sitter.getBio(), sitter.getExperienceYears(),
                    List.of(sitter.getPetTypes().split(",")), sitter.getHomePrice(), sitter.getDayPrice(),
                    sitter.getOvernightPrice(), sitter.getWalkPrice(), sitter.isActive());
        }
    }
    public record CareInput(Long sitterId, Long petId, String serviceType, LocalDate startDate,
                            LocalDate endDate, String message, BigDecimal expectedUnitPrice) {}
    public record DecisionInput(String status, String reply) {}
    public record ActiveInput(Boolean active) {}

    @JsonbNillable
    public record CareResponse(Long id, String sitterName, String ownerName, boolean incoming,
                               String petName, String petType, String serviceType,
                               LocalDate startDate, LocalDate endDate, BigDecimal unitPrice,
                               BigDecimal totalPrice, String message, String reply, String status,
                               OffsetDateTime createdAt) {
        public static CareResponse from(PetSitterRequest request, Long userId) {
            return new CareResponse(request.getId(), fullName(request.getSitter().getUser()),
                    fullName(request.getOwner()), request.getSitter().getUser().getId().equals(userId),
                    request.getPetName(), request.getPetType(), request.getServiceType().name(),
                    request.getStartDate(), request.getEndDate(), request.getUnitPrice(),
                    request.getTotalPrice(), request.getMessage(), request.getReply(),
                    request.getStatus().name(), request.getCreatedAt());
        }
    }
    private static String fullName(User user) { return user.getFirstName() + " " + user.getLastName(); }
}

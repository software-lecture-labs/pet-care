package com.petcare.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Entity
@Cacheable(false)
@Table(name = "pet_sitter_requests")
public class PetSitterRequest {
    public enum Status { PENDING, ACCEPTED, REJECTED, CANCELLED }
    public enum ServiceType { HOME, DAY, OVERNIGHT, WALK }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sitter_id", nullable = false)
    private PetSitter sitter;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pet_id")
    private Pet pet;
    // Hayvan silinse veya adı değişse bile talebin özeti korunur.
    @Column(name = "pet_name", nullable = false, length = 100)
    private String petName;
    @Column(name = "pet_type", nullable = false, length = 30)
    private String petType;
    @Enumerated(EnumType.STRING)
    @Column(name = "service_type", nullable = false, length = 20)
    private ServiceType serviceType;
    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;
    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;
    @Column(name = "unit_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal unitPrice;
    @Column(name = "total_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalPrice;
    @Column(nullable = false, length = 1000)
    private String message;
    @Column(length = 1000)
    private String reply;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.PENDING;
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    public PetSitterRequest() {}

    public PetSitterRequest(PetSitter sitter, User owner, Pet pet, ServiceType serviceType,
                            LocalDate startDate, LocalDate endDate, BigDecimal unitPrice,
                            BigDecimal totalPrice, String message) {
        this.sitter = sitter;
        this.owner = owner;
        this.pet = pet;
        this.petName = pet.getName();
        this.petType = pet.getType();
        this.serviceType = serviceType;
        this.startDate = startDate;
        this.endDate = endDate;
        this.unitPrice = unitPrice;
        this.totalPrice = totalPrice;
        this.message = message;
    }
    @PrePersist
    public void onCreate() { if (createdAt == null) createdAt = OffsetDateTime.now(ZoneOffset.UTC); }

    public void decide(Status status, String reply) { this.status = status; this.reply = reply; }
    public void cancel() { this.status = Status.CANCELLED; }
    public Long getId() { return id; }
    public PetSitter getSitter() { return sitter; }
    public User getOwner() { return owner; }
    public Pet getPet() { return pet; }
    public String getPetName() { return petName; }
    public String getPetType() { return petType; }
    public ServiceType getServiceType() { return serviceType; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getTotalPrice() { return totalPrice; }
    public String getMessage() { return message; }
    public String getReply() { return reply; }
    public Status getStatus() { return status; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}

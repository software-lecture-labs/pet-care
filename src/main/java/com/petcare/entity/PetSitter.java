package com.petcare.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Cacheable(false)
@Table(name = "pet_sitters")
public class PetSitter {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(nullable = false, length = 100)
    private String city;
    @Column(nullable = false, length = 100)
    private String district;
    @Column(nullable = false, length = 1000)
    private String bio;
    @Column(name = "experience_years", nullable = false)
    private int experienceYears;
    @Column(name = "pet_types", nullable = false, length = 100)
    private String petTypes;
    @Column(name = "home_price", precision = 10, scale = 2)
    private BigDecimal homePrice;
    @Column(name = "day_price", precision = 10, scale = 2)
    private BigDecimal dayPrice;
    @Column(name = "overnight_price", precision = 10, scale = 2)
    private BigDecimal overnightPrice;
    @Column(name = "walk_price", precision = 10, scale = 2)
    private BigDecimal walkPrice;
    @Column(name = "is_active", nullable = false)
    private boolean active;

    public PetSitter() {}

    public PetSitter(User user) { this.user = user; }

    public void updateProfile(String city, String district, String bio, int experienceYears,
                              String petTypes, BigDecimal homePrice, BigDecimal dayPrice,
                              BigDecimal overnightPrice, BigDecimal walkPrice, boolean active) {
        this.city = city;
        this.district = district;
        this.bio = bio;
        this.experienceYears = experienceYears;
        this.petTypes = petTypes;
        this.homePrice = homePrice;
        this.dayPrice = dayPrice;
        this.overnightPrice = overnightPrice;
        this.walkPrice = walkPrice;
        this.active = active;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getCity() { return city; }
    public String getDistrict() { return district; }
    public String getBio() { return bio; }
    public int getExperienceYears() { return experienceYears; }
    public String getPetTypes() { return petTypes; }
    public BigDecimal getHomePrice() { return homePrice; }
    public BigDecimal getDayPrice() { return dayPrice; }
    public BigDecimal getOvernightPrice() { return overnightPrice; }
    public BigDecimal getWalkPrice() { return walkPrice; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}

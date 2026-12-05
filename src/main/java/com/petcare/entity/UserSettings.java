package com.petcare.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "user_settings")
public class UserSettings {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "vaccination_enabled", nullable = false)
    private boolean vaccinationEnabled = true;

    @Column(name = "care_enabled", nullable = false)
    private boolean careEnabled = true;

    @Column(name = "appointment_enabled", nullable = false)
    private boolean appointmentEnabled = true;

    @Column(name = "medication_enabled", nullable = false)
    private boolean medicationEnabled = true;

    public UserSettings() {
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public boolean isVaccinationEnabled() {
        return vaccinationEnabled;
    }

    public void setVaccinationEnabled(boolean vaccinationEnabled) {
        this.vaccinationEnabled = vaccinationEnabled;
    }

    public boolean isCareEnabled() {
        return careEnabled;
    }

    public void setCareEnabled(boolean careEnabled) {
        this.careEnabled = careEnabled;
    }

    public boolean isAppointmentEnabled() {
        return appointmentEnabled;
    }

    public void setAppointmentEnabled(boolean appointmentEnabled) {
        this.appointmentEnabled = appointmentEnabled;
    }

    public boolean isMedicationEnabled() {
        return medicationEnabled;
    }

    public void setMedicationEnabled(boolean medicationEnabled) {
        this.medicationEnabled = medicationEnabled;
    }
}
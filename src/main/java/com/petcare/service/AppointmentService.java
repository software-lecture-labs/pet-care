
package com.petcare.service;

import com.petcare.entity.Appointment;
import com.petcare.repository.AppointmentRepository;
import com.petcare.exception.AppointmentSlotConflictException;
import com.petcare.dto.AppointmentDetail;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.List;
import java.time.*;
import java.time.format.DateTimeParseException;

@ApplicationScoped
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;

    // Payara CDI için parametresiz constructor
    protected AppointmentService() {
        this.appointmentRepository = null;
    }

    // Constructor Injection
    @Inject
    public AppointmentService(AppointmentRepository appointmentRepository) {
        this.appointmentRepository = appointmentRepository;
    }

    // Kullanıcının randevularını listele
    public List<Appointment> getAppointments(Long userId) {

        if (userId == null) {
            throw new SecurityException("Oturum bulunamadı.");
        }

        return appointmentRepository.findByUserId(userId);
    }

    // Kullanıcının randevularını detaylarıyla listele
    public List<AppointmentDetail> getAppointmentDetails(Long userId) {
        if (userId == null) {
            throw new SecurityException("Oturum bulunamadı.");
        }

        return appointmentRepository.findDetailsByUserId(userId);
    }

    // Yeni randevu oluştur
    @Transactional
    public Appointment createAppointment(
            Long userId,
            Long petId,
            Long availabilityId,
            String reason,
            String notes) {

        if (userId == null) {
            throw new SecurityException("Oturum bulunamadı.");
        }

        if (petId == null || availabilityId == null) {
            throw new IllegalArgumentException(
                    "Hayvan ve randevu saati seçilmelidir."
            );
        }

        // Randevu nedeni uzunluk kontrolü
        if (reason != null && reason.length() > 255) {
            throw new IllegalArgumentException(
                    "Randevu nedeni en fazla 255 karakter olabilir."
            );
        }

        // Randevu notu uzunluk kontrolü
        if (notes != null && notes.length() > 1000) {
            throw new IllegalArgumentException(
                    "Randevu notu en fazla 1000 karakter olabilir."
            );
        }

        // Hayvan bu kullanıcıya mı ait?
        if (!appointmentRepository.isPetOwnedByUser(petId, userId)) {
            throw new IllegalArgumentException(
                    "Seçilen hayvan size ait değil veya bulunamadı."
            );
        }

        // Veteriner ve seçilen saat aktif ve gelecekte mi?
        if (!appointmentRepository.isAvailabilityValid(availabilityId)) {
            throw new IllegalArgumentException(
                    "Seçilen randevu saati uygun değil."
            );
        }

        // Aynı saat daha önce alınmış mı?
        if (appointmentRepository.isAvailabilityBooked(availabilityId)) {
            throw new AppointmentSlotConflictException(
                    "Bu randevu saati dolu."
            );
        }

        Appointment appointment = new Appointment();

        appointment.setUserId(userId);
        appointment.setPetId(petId);
        appointment.setAvailabilityId(availabilityId);
        appointment.setReason(reason);
        appointment.setNotes(notes);
        appointment.setStatus("scheduled");

        appointmentRepository.save(appointment);

        // Veritabanı kısıtlarını hemen kontrol et
        appointmentRepository.flush();

        return appointment;
    }

    private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");

    private LocalDate validateClinicDate(Long clinicId, String date) {
        if (clinicId == null || !appointmentRepository.isClinicBookable(clinicId)) {
            throw new IllegalArgumentException("Geçerli bir veteriner kliniği seçilmelidir.");
        }
        LocalDate day;
        try {
            day = LocalDate.parse(date == null ? "" : date);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Geçerli bir tarih seçilmelidir.");
        }
        LocalDate today = LocalDate.now(ISTANBUL);
        if (day.isBefore(today) || day.isAfter(today.plusDays(60))) {
            throw new IllegalArgumentException("Bugünden itibaren 60 gün içinde bir tarih seçilmelidir.");
        }
        return day;
    }

    public List<String> getBookedClinicTimes(Long clinicId, String date) {
        LocalDate day = validateClinicDate(clinicId, date);
        return appointmentRepository.findBookedClinicTimes(clinicId, day.toString());
    }

    @Transactional
    public Appointment createClinicAppointment(Long userId, Long petId, Long clinicId,
                                               String date, String time, String reason, String notes) {
        if (userId == null) throw new SecurityException("Oturum bulunamadı.");
        if (petId == null || !appointmentRepository.isPetOwnedByUser(petId, userId)) {
            throw new IllegalArgumentException("Seçilen hayvan size ait değil veya bulunamadı.");
        }
        if (reason == null || reason.isBlank() || reason.length() > 255) {
            throw new IllegalArgumentException("Geçerli bir randevu nedeni seçilmelidir.");
        }
        if (notes != null && notes.length() > 1000) {
            throw new IllegalArgumentException("Randevu notu en fazla 1000 karakter olabilir.");
        }
        LocalDate day = validateClinicDate(clinicId, date);
        if (time == null || !time.matches("(?:09|1[0-9]|20):(?:00|30)|21:00")) {
            throw new IllegalArgumentException("09:00–21:00 arasında 30 dakikalık bir saat seçilmelidir.");
        }
        OffsetDateTime planned = day.atTime(LocalTime.parse(time)).atZone(ISTANBUL).toOffsetDateTime();
        if (!planned.isAfter(OffsetDateTime.now(ISTANBUL))) {
            throw new IllegalArgumentException("Geçmiş bir saate randevu alınamaz.");
        }
        if (appointmentRepository.findBookedClinicTimes(clinicId, day.toString()).contains(time)) {
            throw new AppointmentSlotConflictException("Bu randevu saati dolu.");
        }
        Appointment appointment = new Appointment();
        appointment.setUserId(userId);
        appointment.setPetId(petId);
        appointment.setClinicId(clinicId);
        appointment.setPlannedAt(planned);
        appointment.setReason(reason);
        appointment.setNotes(notes);
        appointment.setStatus("scheduled");
        appointmentRepository.save(appointment);
        appointmentRepository.flush();
        return appointment;
    }

    // Randevu iptal et
    @Transactional
    public void cancelAppointment(Long userId, Long appointmentId) {

        if (userId == null) {
            throw new SecurityException("Oturum bulunamadı.");
        }

        Appointment appointment =
                appointmentRepository.findById(appointmentId);

        if (appointment == null ||
                !userId.equals(appointment.getUserId())) {
            throw new IllegalArgumentException(
                    "Randevu bulunamadı."
            );
        }

        if (!"scheduled".equals(appointment.getStatus())) {
            throw new IllegalStateException(
                    "Bu randevu iptal edilemez."
            );
        }

        appointment.setStatus("cancelled");
        appointmentRepository.update(appointment);
    }
}
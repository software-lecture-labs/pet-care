package com.petcare.service;

import com.petcare.entity.Appointment;
import com.petcare.exception.AppointmentSlotConflictException;
import com.petcare.repository.AppointmentRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ClinicAppointmentTest {
    private final AppointmentRepository repository = mock(AppointmentRepository.class);
    private final AppointmentService service = new AppointmentService(repository);
    private final String tomorrow = LocalDate.now(ZoneId.of("Europe/Istanbul")).plusDays(1).toString();

    private void validClinic() {
        when(repository.isClinicBookable(3L)).thenReturn(true);
        when(repository.isPetOwnedByUser(2L, 1L)).thenReturn(true);
        when(repository.findBookedClinicTimes(3L, tomorrow)).thenReturn(List.of());
    }

    @Test
    void clinicAppointmentUsesExistingClinicAndPlannedTime() {
        validClinic();
        Appointment a = service.createClinicAppointment(1L, 2L, 3L, tomorrow, "21:00", "Aşı", "");
        assertEquals(3L, a.getClinicId());
        assertNull(a.getAvailabilityId());
        assertEquals(tomorrow + "T21:00+03:00", a.getPlannedAt().toString());
        assertEquals("scheduled", a.getStatus());
        verify(repository).save(a);
        verify(repository).flush();
    }

    @Test
    void nonHalfHourAndOutsideHoursAreRejected() {
        validClinic();
        for (String time : List.of("08:30", "09:15", "17:42", "21:30", "23:00")) {
            assertThrows(IllegalArgumentException.class, () ->
                    service.createClinicAppointment(1L, 2L, 3L, tomorrow, time, "Aşı", ""));
        }
        verify(repository, never()).save(any());
    }

    @Test
    void bookedTimeIsRejected() {
        validClinic();
        when(repository.findBookedClinicTimes(3L, tomorrow)).thenReturn(List.of("10:30"));
        assertEquals(List.of("10:30"), service.getBookedClinicTimes(3L, tomorrow));
        assertThrows(AppointmentSlotConflictException.class, () ->
                service.createClinicAppointment(1L, 2L, 3L, tomorrow, "10:30", "Aşı", ""));
        verify(repository, never()).save(any());
    }

    @Test
    void otherUsersPetAndInactiveClinicAreRejected() {
        assertThrows(IllegalArgumentException.class, () ->
                service.createClinicAppointment(1L, 2L, 3L, tomorrow, "09:00", "Aşı", ""));
        when(repository.isPetOwnedByUser(2L, 1L)).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () ->
                service.createClinicAppointment(1L, 2L, 3L, tomorrow, "09:00", "Aşı", ""));
        verify(repository, never()).save(any());
    }
}

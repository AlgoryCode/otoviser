package com.otoviser.backend.appointment.dto;

import com.otoviser.backend.appointment.model.Appointment;
import com.otoviser.backend.appointment.model.AppointmentStatus;
import com.otoviser.backend.appointment.model.AppointmentType;
import com.otoviser.backend.user.dto.UserRef;
import com.otoviser.backend.vehicle.dto.VehicleRef;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/** @param vehicle {@code null} while the car is not registered */
public record AppointmentResponse(
        Long id,
        VehicleRef vehicle,
        String plate,
        String customerName,
        String customerPhone,
        AppointmentType type,
        LocalDate date,
        LocalTime startTime,
        LocalTime endTime,
        AppointmentStatus status,
        String notes,
        String statusNote,
        UserRef createdBy,
        Long workOrderId,
        Instant createdAt
) {

    public static AppointmentResponse from(Appointment appointment, LocalTime endTime) {
        return new AppointmentResponse(appointment.getId(),
                appointment.getVehicle() == null ? null : VehicleRef.from(appointment.getVehicle()),
                appointment.getPlate(), appointment.getCustomerName(), appointment.getCustomerPhone(),
                appointment.getType(), appointment.getDate(), appointment.getStartTime(), endTime,
                appointment.getStatus(), appointment.getNotes(), appointment.getStatusNote(),
                UserRef.from(appointment.getCreatedBy()), appointment.getWorkOrderId(), appointment.getCreatedAt());
    }
}

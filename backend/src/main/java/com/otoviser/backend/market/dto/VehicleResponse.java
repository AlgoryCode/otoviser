package com.otoviser.backend.market.dto;

import com.otoviser.backend.market.model.CustomerVehicle;

import java.time.LocalDate;

/** @param nextMaintenanceDate / nextMaintenanceKm {@code null} until the last maintenance is known */
public record VehicleResponse(
        Long id,
        String plate,
        String description,
        Integer mileage,
        LocalDate inspectionDue,
        LocalDate lastMaintenanceDate,
        Integer lastMaintenanceKm,
        int maintenanceIntervalKm,
        int maintenanceIntervalMonths,
        LocalDate nextMaintenanceDate,
        Integer nextMaintenanceKm
) {

    public static VehicleResponse from(CustomerVehicle vehicle) {
        return new VehicleResponse(vehicle.getId(), vehicle.getPlate(), vehicle.getDescription(), vehicle.getMileage(),
                vehicle.getInspectionDue(), vehicle.getLastMaintenanceDate(), vehicle.getLastMaintenanceKm(),
                vehicle.getMaintenanceIntervalKm(), vehicle.getMaintenanceIntervalMonths(), vehicle.nextMaintenanceDate(),
                vehicle.nextMaintenanceKm());
    }
}

package com.otoviser.backend.tag.publictag.dto;

import com.otoviser.backend.market.model.CustomerVehicle;

import java.time.Instant;

/** What a QR scanner sees; fields the owner chose to hide are left out. */
public record PublicVehicleResponse(
        String plate,
        String brand,
        String model,
        String color,
        String ownerNote,
        String ownerPhone,
        boolean acceptsCalls,
        boolean available
) {

    public static PublicVehicleResponse from(CustomerVehicle vehicle, Instant now) {
        boolean showInfo = vehicle.isShowVehicleInfo();
        return new PublicVehicleResponse(
                vehicle.isShowPlate() ? vehicle.getPlate() : null,
                // OtoViser keeps one free-text description ("Renault Clio 2019") instead of brand / model / colour.
                showInfo ? vehicle.getDescription() : null,
                null,
                null,
                vehicle.getOwnerNote(),
                vehicle.isShowOwnerPhone() ? vehicle.getOwner().getPhone() : null,
                vehicle.isAcceptsCalls(),
                !vehicle.isPausedAt(now)
        );
    }
}

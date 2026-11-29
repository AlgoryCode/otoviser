package com.otoviser.backend.vehiclemark.dto;

import com.otoviser.backend.user.dto.UserRef;
import com.otoviser.backend.vehiclemark.model.CarView;
import com.otoviser.backend.vehiclemark.model.MarkType;
import com.otoviser.backend.vehiclemark.model.VehicleMark;
import com.otoviser.backend.workorder.model.VehiclePart;

import java.time.Instant;
import java.util.List;

public record VehicleMarkResponse(
        Long id,
        Long vehicleId,
        CarView view,
        double x,
        double y,
        Double z,
        MarkType type,
        VehiclePart part,
        String note,
        Long workOrderId,
        UserRef createdBy,
        Instant createdAt,
        List<MarkPhotoResponse> photos
) {

    public static VehicleMarkResponse from(VehicleMark mark) {
        return new VehicleMarkResponse(mark.getId(), mark.getVehicle().getId(), mark.getView(), mark.getPosX(),
                mark.getPosY(), mark.getPosZ(), mark.getType(), mark.getPart(), mark.getNote(),
                mark.getWorkOrder() == null ? null : mark.getWorkOrder().getId(), UserRef.from(mark.getCreatedBy()),
                mark.getCreatedAt(), mark.getPhotos().stream().map(MarkPhotoResponse::from).toList());
    }
}

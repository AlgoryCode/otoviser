package com.otoviser.backend.workorder.dto;

import com.otoviser.backend.workorder.model.WorkOrderStatus;
import jakarta.validation.constraints.NotNull;

public record StatusRequest(@NotNull(message = "{validation.status.required}") WorkOrderStatus status) {
}

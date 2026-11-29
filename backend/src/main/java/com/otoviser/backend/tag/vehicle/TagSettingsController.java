package com.otoviser.backend.tag.vehicle;

import com.otoviser.backend.security.AuthUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** The owner's QR settings per car. */
@RestController
@RequestMapping("/api/v1/tag/vehicles")
@RequiredArgsConstructor
public class TagSettingsController {

    private final TagVehicleService service;

    @GetMapping
    public List<TagDtos.TagSettingsResponse> list(@AuthenticationPrincipal AuthUser user) {
        return service.list(user.id());
    }

    @GetMapping("/{vehicleId}")
    public TagDtos.TagSettingsResponse get(@AuthenticationPrincipal AuthUser user, @PathVariable Long vehicleId) {
        return service.settings(user.id(), vehicleId);
    }

    @PutMapping("/{vehicleId}")
    public TagDtos.TagSettingsResponse update(@AuthenticationPrincipal AuthUser user, @PathVariable Long vehicleId,
                                              @Valid @RequestBody TagDtos.TagSettingsRequest request) {
        return service.update(user.id(), vehicleId, request);
    }

    @PutMapping("/{vehicleId}/availability")
    public TagDtos.TagSettingsResponse availability(@AuthenticationPrincipal AuthUser user, @PathVariable Long vehicleId,
                                                    @Valid @RequestBody TagDtos.AvailabilityRequest request) {
        return service.updateAvailability(user.id(), vehicleId, request);
    }
}

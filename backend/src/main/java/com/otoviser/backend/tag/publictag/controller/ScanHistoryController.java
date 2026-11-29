package com.otoviser.backend.tag.publictag.controller;

import com.otoviser.backend.tag.publictag.dto.ScanEventResponse;
import com.otoviser.backend.tag.publictag.service.ScanHistoryService;
import com.otoviser.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tag/vehicles/{vehicleId}/scans")
@RequiredArgsConstructor
public class ScanHistoryController {

    private final ScanHistoryService scanHistoryService;

    @GetMapping
    public List<ScanEventResponse> history(@AuthenticationPrincipal AuthUser user, @PathVariable Long vehicleId) {
        return scanHistoryService.history(user.id(), vehicleId);
    }
}

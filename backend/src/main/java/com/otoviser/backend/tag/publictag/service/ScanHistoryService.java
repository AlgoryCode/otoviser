package com.otoviser.backend.tag.publictag.service;

import com.otoviser.backend.tag.message.service.MessageService;
import com.otoviser.backend.tag.publictag.dto.ScanEventResponse;
import com.otoviser.backend.tag.scan.model.QrScan;
import com.otoviser.backend.tag.scan.repository.QrScanRepository;
import com.otoviser.backend.tag.vehicle.TagVehicleService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Shows when a vehicle's QR was opened and whether the visitor then got in touch. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ScanHistoryService {

    private static final int HISTORY_SIZE = 50;
    /** A contact within this window after a scan is attributed to that scan. */
    private static final Duration CONTACT_WINDOW = Duration.ofMinutes(30);

    private final TagVehicleService vehicleService;
    private final QrScanRepository scanRepository;
    private final MessageService messageService;

    public List<ScanEventResponse> history(Long ownerId, Long vehicleId) {
        vehicleService.getOwned(ownerId, vehicleId);
        List<QrScan> scans = scanRepository.findAllByVehicleIdOrderByScannedAtDesc(vehicleId, PageRequest.of(0, HISTORY_SIZE));
        if (scans.isEmpty()) {
            return List.of();
        }
        List<Instant> contacts = messageService.contactTimesSince(vehicleId, scans.getLast().getScannedAt());
        return scans.stream()
                .map(scan -> new ScanEventResponse(scan.getScannedAt(), contacts.stream().anyMatch(contact ->
                        !contact.isBefore(scan.getScannedAt())
                                && contact.isBefore(scan.getScannedAt().plus(CONTACT_WINDOW)))))
                .toList();
    }
}

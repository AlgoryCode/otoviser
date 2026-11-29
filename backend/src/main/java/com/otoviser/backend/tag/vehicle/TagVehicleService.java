package com.otoviser.backend.tag.vehicle;

import com.otoviser.backend.common.exception.ResourceNotFoundException;
import com.otoviser.backend.market.model.CustomerVehicle;
import com.otoviser.backend.market.repository.CustomerVehicleRepository;
import com.otoviser.backend.tag.message.repository.MessageRepository;
import com.otoviser.backend.tag.qr.service.QrLinkFactory;
import com.otoviser.backend.tag.scan.model.QrScan;
import com.otoviser.backend.tag.scan.repository.QrScanRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The QR side of a customer's car: finding it by its code, counting scans, and the owner's QR settings. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TagVehicleService {

    private final CustomerVehicleRepository vehicleRepository;
    private final QrScanRepository scanRepository;
    private final MessageRepository messageRepository;
    private final QrLinkFactory links;

    /** The owner's car; cars added before the QR existed get their code here, on first use. */
    @Transactional
    public CustomerVehicle getOwned(Long ownerId, Long vehicleId) {
        CustomerVehicle vehicle = vehicleRepository.findByIdAndCustomerId(vehicleId, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("vehicle"));
        if (vehicle.getQrToken() == null) {
            vehicle.setQrToken(newQrToken());
        }
        return vehicle;
    }

    public CustomerVehicle getByQrToken(String qrToken) {
        return vehicleRepository.findByQrToken(qrToken).orElseThrow(() -> new ResourceNotFoundException("vehicle"));
    }

    /** Called when a windshield QR is opened; counts the scan and returns the vehicle behind it. */
    @Transactional
    public CustomerVehicle registerScan(String qrToken) {
        Instant now = Instant.now();
        if (vehicleRepository.incrementScanCount(qrToken, now) == 0) {
            throw new ResourceNotFoundException("vehicle");
        }
        CustomerVehicle vehicle = getByQrToken(qrToken);
        scanRepository.save(QrScan.builder().vehicle(vehicle).scannedAt(now).build());
        return vehicle;
    }

    /** The scanned page's data, built inside the transaction because it reads the owner's phone. */
    @Transactional
    public com.otoviser.backend.tag.publictag.dto.PublicVehicleResponse scanAndView(String qrToken) {
        return com.otoviser.backend.tag.publictag.dto.PublicVehicleResponse.from(registerScan(qrToken), Instant.now());
    }

    @Transactional
    public List<TagDtos.TagSettingsResponse> list(Long ownerId) {
        return vehicleRepository.findAllByCustomerIdOrderByCreatedAtAsc(ownerId).stream()
                .map(v -> settings(ownerId, v.getId())).toList();
    }

    @Transactional
    public TagDtos.TagSettingsResponse settings(Long ownerId, Long vehicleId) {
        return toResponse(getOwned(ownerId, vehicleId));
    }

    @Transactional
    public TagDtos.TagSettingsResponse update(Long ownerId, Long vehicleId, TagDtos.TagSettingsRequest request) {
        CustomerVehicle vehicle = getOwned(ownerId, vehicleId);
        vehicle.setAcceptsCalls(request.acceptsCalls());
        vehicle.setShowPlate(request.showPlate());
        vehicle.setShowVehicleInfo(request.showVehicleInfo());
        vehicle.setShowOwnerPhone(request.showOwnerPhone());
        vehicle.setOwnerNote(StringUtils.hasText(request.ownerNote()) ? request.ownerNote().trim() : null);
        if (request.readReceipts() != null) {
            vehicle.setReadReceipts(request.readReceipts());
        }
        return toResponse(vehicle);
    }

    @Transactional
    public TagDtos.TagSettingsResponse updateAvailability(Long ownerId, Long vehicleId, TagDtos.AvailabilityRequest request) {
        CustomerVehicle vehicle = getOwned(ownerId, vehicleId);
        vehicle.setPaused(request.paused());
        vehicle.setPausedUntil(request.paused() ? request.pausedUntil() : null);
        return toResponse(vehicle);
    }

    /** A new code: the printed sticker stops working (for a lost or copied sticker). */
    @Transactional
    public TagDtos.TagSettingsResponse rotateQrToken(Long ownerId, Long vehicleId) {
        CustomerVehicle vehicle = getOwned(ownerId, vehicleId);
        vehicle.setQrToken(newQrToken());
        return toResponse(vehicle);
    }

    private TagDtos.TagSettingsResponse toResponse(CustomerVehicle vehicle) {
        return TagDtos.TagSettingsResponse.from(vehicle, links.linkFor(vehicle.getQrToken()),
                messageRepository.countByVehicleIdAndReadFalseAndArchivedFalse(vehicle.getId()));
    }

    private static String newQrToken() {
        return UUID.randomUUID().toString();
    }
}

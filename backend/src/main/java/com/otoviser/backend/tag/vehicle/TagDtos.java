package com.otoviser.backend.tag.vehicle;

import com.otoviser.backend.market.model.CustomerVehicle;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** The owner's view of a car's QR: the link, what the QR page shows, whether it is paused, and how often it was scanned. */
public final class TagDtos {

    private TagDtos() {
    }

    public record TagSettingsResponse(
            Long vehicleId,
            String plate,
            String description,
            String qrLink,
            boolean acceptsCalls,
            boolean showPlate,
            boolean showVehicleInfo,
            boolean showOwnerPhone,
            String ownerNote,
            boolean readReceipts,
            long scanCount,
            Instant lastScannedAt,
            boolean paused,
            Instant pausedUntil,
            /** Not paused right now (a pause may have run out). */
            boolean available,
            long unreadMessages
    ) {
        public static TagSettingsResponse from(CustomerVehicle v, String link, long unread) {
            return new TagSettingsResponse(v.getId(), v.getPlate(), v.getDescription(), link, v.isAcceptsCalls(), v.isShowPlate(),
                    v.isShowVehicleInfo(), v.isShowOwnerPhone(), v.getOwnerNote(), v.isReadReceipts(), v.getScanCount(), v.getLastScannedAt(),
                    v.isPaused(), v.getPausedUntil(), !v.isPausedAt(Instant.now()), unread);
        }
    }

    /** What the QR page may show and whether scanners can ask for a call back. */
    public record TagSettingsRequest(
            boolean acceptsCalls,
            boolean showPlate,
            boolean showVehicleInfo,
            boolean showOwnerPhone,
            @Size(max = 160, message = "{validation.note.size}") String ownerNote,
            /** Absent from older apps: keeps the current setting. */
            Boolean readReceipts
    ) {
    }

    /** Pauses or resumes the QR page; {@code pausedUntil} is optional and only used while pausing. */
    public record AvailabilityRequest(
            @NotNull Boolean paused,
            @Future Instant pausedUntil
    ) {
    }
}

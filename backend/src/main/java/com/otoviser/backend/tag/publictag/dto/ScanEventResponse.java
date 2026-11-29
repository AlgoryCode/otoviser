package com.otoviser.backend.tag.publictag.dto;

import java.time.Instant;

/** @param contacted whether a message, call request or damage report followed this scan */
public record ScanEventResponse(Instant scannedAt, boolean contacted) {
}

package com.otoviser.backend.tag.scan.service;

import com.otoviser.backend.tag.TagProperties;
import com.otoviser.backend.tag.scan.repository.QrScanRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** Scan history follows the same retention as inbox messages. */
@Component
@RequiredArgsConstructor
public class QrScanRetentionJob {

    private final QrScanRepository scanRepository;
    private final TagProperties properties;

    @Scheduled(cron = "0 40 3 * * *")
    @Transactional
    public void purgeExpiredScans() {
        scanRepository.deleteScannedBefore(Instant.now().minus(properties.retention().messages()));
    }
}

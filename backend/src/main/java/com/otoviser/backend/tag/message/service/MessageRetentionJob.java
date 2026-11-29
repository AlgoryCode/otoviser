package com.otoviser.backend.tag.message.service;

import com.otoviser.backend.tag.TagProperties;
import com.otoviser.backend.tag.message.repository.MessageRepository;
import com.otoviser.backend.tag.vehicle.TagPhotoStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** Deletes conversations quiet for longer than {@code app.retention.messages} so visitor numbers are not kept forever. */
@Slf4j
@Component
@RequiredArgsConstructor
public class MessageRetentionJob {

    private final MessageRepository messageRepository;
    private final TagPhotoStore photoStorage;
    private final TagProperties properties;

    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void purgeExpiredMessages() {
        Instant cutoff = Instant.now().minus(properties.retention().messages());
        messageRepository.findPhotoPathsInactiveSince(cutoff).forEach(photoStorage::deleteAfterCommit);
        int deleted = messageRepository.deleteInactiveSince(cutoff);
        log.info("Message retention removed {} messages", deleted);
    }
}

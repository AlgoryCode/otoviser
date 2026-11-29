package com.otoviser.backend.common.push;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

/** Registers phones and delivers pushes once the change that caused them has been committed. */
@Slf4j
@Service
@RequiredArgsConstructor
public class PushService {

    /** Published inside the notifying transaction; delivered after commit on a background thread. */
    public record PushRequested(Long userId, PushMessage message) {
    }

    private final DeviceTokenRepository repository;
    private final FirebasePushSender sender;
    private final TransactionTemplate transactions;

    /**
     * A token moves to whoever signed in last on that phone. The app may send the same token twice at once (sign-in
     * and Firebase's new-token callback); the loser of that race finds the row on its second try and updates it.
     */
    public void register(Long userId, String token, String platform) {
        try {
            transactions.executeWithoutResult(status -> upsert(userId, token, platform));
        } catch (DataIntegrityViolationException raced) {
            transactions.executeWithoutResult(status -> upsert(userId, token, platform));
        }
    }

    private void upsert(Long userId, String token, String platform) {
        DeviceToken device = repository.findById(token)
                .orElseGet(() -> DeviceToken.builder().token(token).build());
        device.setUserId(userId);
        device.setPlatform(platform);
        repository.saveAndFlush(device);
    }

    @Transactional
    public void unregister(Long userId, String token) {
        repository.deleteByTokenAndUserId(token, userId);
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void deliver(PushRequested event) {
        if (!sender.enabled()) {
            return;
        }
        List<DeviceToken> devices = repository.findAllByUserId(event.userId());
        for (DeviceToken device : devices) {
            if (sender.send(device.getToken(), event.message()) == FirebasePushSender.Result.INVALID_TOKEN) {
                repository.delete(device);
            }
        }
    }
}

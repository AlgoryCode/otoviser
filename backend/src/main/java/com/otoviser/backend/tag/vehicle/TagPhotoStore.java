package com.otoviser.backend.tag.vehicle;

import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.common.exception.ResourceNotFoundException;
import com.otoviser.backend.common.storage.ImageType;
import com.otoviser.backend.common.storage.PhotoStorage;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.UUID;

/** Damage report photos in the shared photo store, under {@code tag/<ownerId>/<vehicleId>/<uuid>.<ext>}. */
@Component
@RequiredArgsConstructor
public class TagPhotoStore {

    private static final int MAX_BYTES = 8 * 1024 * 1024;

    private final PhotoStorage storage;

    public String store(Long ownerId, Long vehicleId, byte[] content) {
        if (content.length > MAX_BYTES) {
            throw new ApiException(ErrorCode.PHOTO_TOO_LARGE);
        }
        ImageType type = ImageType.detect(content);
        if (type == null) {
            throw new ApiException(ErrorCode.PHOTO_INVALID);
        }
        String key = "tag/" + ownerId + "/" + vehicleId + "/" + UUID.randomUUID() + "." + type.extension();
        storage.put(key, content, type.contentType());
        return key;
    }

    public PhotoFile read(String key) {
        byte[] bytes = storage.get(key);
        if (bytes == null) {
            throw new ResourceNotFoundException("photo");
        }
        ImageType type = ImageType.detect(bytes);
        return new PhotoFile(bytes, type == null ? MediaType.APPLICATION_OCTET_STREAM : MediaType.parseMediaType(type.contentType()));
    }

    /** Removes the file only once the database change that dropped its reference has committed. */
    public void deleteAfterCommit(String key) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            storage.deleteQuietly(key);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                storage.deleteQuietly(key);
            }
        });
    }
}

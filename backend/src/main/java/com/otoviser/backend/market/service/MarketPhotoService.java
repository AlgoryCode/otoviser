package com.otoviser.backend.market.service;

import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.common.exception.ResourceNotFoundException;
import com.otoviser.backend.common.storage.ImageType;
import com.otoviser.backend.common.storage.PhotoStorage;
import com.otoviser.backend.common.storage.StorageProperties;
import com.otoviser.backend.market.model.MarketPhoto;
import com.otoviser.backend.market.repository.MarketPhotoRepository;
import com.otoviser.backend.vehiclemark.service.VehicleMarkService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Photos the customer attaches to a booking or a quote request, at most [MAX_PHOTOS] each. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MarketPhotoService {

    public static final int MAX_PHOTOS = 4;

    private final MarketPhotoRepository repository;
    private final PhotoStorage storage;
    private final StorageProperties storageProperties;

    @Transactional
    public Long addToBooking(Long bookingId, byte[] bytes) {
        if (repository.countByBookingId(bookingId) >= MAX_PHOTOS) {
            throw new ApiException(ErrorCode.PHOTO_LIMIT_REACHED);
        }
        return save(bytes, "bookings/" + bookingId, bookingId, null, null);
    }

    @Transactional
    public Long addToRequest(Long requestId, byte[] bytes) {
        if (repository.countByRequestId(requestId) >= MAX_PHOTOS) {
            throw new ApiException(ErrorCode.PHOTO_LIMIT_REACHED);
        }
        return save(bytes, "quotes/" + requestId, null, requestId, null);
    }

    @Transactional
    public Long addToReview(Long reviewId, byte[] bytes) {
        if (repository.countByReviewId(reviewId) >= MAX_PHOTOS) {
            throw new ApiException(ErrorCode.PHOTO_LIMIT_REACHED);
        }
        return save(bytes, "reviews/" + reviewId, null, null, reviewId);
    }

    /** Photo ids per review, oldest first; reviews without photos are missing from the map. */
    public java.util.Map<Long, List<Long>> ofReviews(java.util.Collection<Long> reviewIds) {
        if (reviewIds.isEmpty()) {
            return java.util.Map.of();
        }
        return repository.findAllByReviewIdInOrderByIdAsc(reviewIds).stream().collect(java.util.stream.Collectors.groupingBy(
                MarketPhoto::getReviewId, java.util.LinkedHashMap::new,
                java.util.stream.Collectors.mapping(MarketPhoto::getId, java.util.stream.Collectors.toList())));
    }

    /** A review photo; reviews are public to signed-in customers and businesses, like the reviews themselves. */
    public VehicleMarkService.StoredPhoto readReviewPhoto(Long photoId, Long reviewId) {
        MarketPhoto photo = repository.findById(photoId)
                .filter(p -> reviewId.equals(p.getReviewId()))
                .orElseThrow(() -> new ResourceNotFoundException("photo"));
        return new VehicleMarkService.StoredPhoto(storage.get(photo.getObjectKey()), photo.getContentType());
    }

    public List<Long> ofBooking(Long bookingId) {
        return repository.findAllByBookingIdOrderByIdAsc(bookingId).stream().map(MarketPhoto::getId).toList();
    }

    public List<Long> ofRequest(Long requestId) {
        return repository.findAllByRequestIdOrderByIdAsc(requestId).stream().map(MarketPhoto::getId).toList();
    }

    /** The photo, if it belongs to the given booking or request; the caller has already checked access to that. */
    public VehicleMarkService.StoredPhoto read(Long photoId, Long bookingId, Long requestId) {
        MarketPhoto photo = repository.findById(photoId)
                .filter(p -> (bookingId != null && bookingId.equals(p.getBookingId()))
                        || (requestId != null && requestId.equals(p.getRequestId())))
                .orElseThrow(() -> new ResourceNotFoundException("photo"));
        return new VehicleMarkService.StoredPhoto(storage.get(photo.getObjectKey()), photo.getContentType());
    }

    private Long save(byte[] bytes, String folder, Long bookingId, Long requestId, Long reviewId) {
        if (bytes.length > storageProperties.maxFileSizeBytes()) {
            throw new ApiException(ErrorCode.PHOTO_TOO_LARGE);
        }
        ImageType type = ImageType.detect(bytes);
        if (type == null) {
            throw new ApiException(ErrorCode.PHOTO_INVALID);
        }
        String key = "market/%s/%s.%s".formatted(folder, UUID.randomUUID(), type.extension());
        storage.put(key, bytes, type.contentType());
        try {
            return repository.saveAndFlush(MarketPhoto.builder().bookingId(bookingId).requestId(requestId).reviewId(reviewId)
                    .objectKey(key).contentType(type.contentType()).build()).getId();
        } catch (RuntimeException ex) {
            storage.deleteQuietly(key);
            throw ex;
        }
    }
}

package com.otoviser.backend.vehiclemark.service;

import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.common.exception.ResourceNotFoundException;
import com.otoviser.backend.common.storage.ImageType;
import com.otoviser.backend.common.storage.PhotoStorage;
import com.otoviser.backend.common.storage.StorageProperties;
import com.otoviser.backend.security.AuthUser;
import com.otoviser.backend.user.service.StaffService;
import com.otoviser.backend.vehicle.model.Vehicle;
import com.otoviser.backend.vehicle.service.VehicleService;
import com.otoviser.backend.vehiclemark.dto.MarkPhotoResponse;
import com.otoviser.backend.vehiclemark.dto.VehicleMarkRequest;
import com.otoviser.backend.vehiclemark.dto.VehicleMarkResponse;
import com.otoviser.backend.vehiclemark.model.CarView;
import com.otoviser.backend.vehiclemark.model.VehicleMark;
import com.otoviser.backend.vehiclemark.model.VehicleMarkPhoto;
import com.otoviser.backend.vehiclemark.repository.VehicleMarkPhotoRepository;
import com.otoviser.backend.vehiclemark.repository.VehicleMarkRepository;
import com.otoviser.backend.workorder.model.WorkOrder;
import com.otoviser.backend.workorder.repository.WorkOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VehicleMarkService {

    /** Enough to show a mark from a few angles; more is usually the same photo again. */
    static final int MAX_PHOTOS_PER_MARK = 6;

    private final VehicleMarkRepository markRepository;
    private final VehicleMarkPhotoRepository photoRepository;
    private final WorkOrderRepository workOrderRepository;
    private final VehicleService vehicleService;
    private final StaffService staffService;
    private final PhotoStorage storage;
    private final StorageProperties storageProperties;

    public List<VehicleMarkResponse> list(Long vehicleId) {
        vehicleService.getVehicle(vehicleId);
        return markRepository.findAllByVehicleIdOrderByCreatedAtDesc(vehicleId).stream()
                .map(VehicleMarkResponse::from)
                .toList();
    }

    @Transactional
    public VehicleMarkResponse create(AuthUser user, Long vehicleId, VehicleMarkRequest request) {
        Vehicle vehicle = vehicleService.getVehicle(vehicleId);
        VehicleMark mark = VehicleMark.builder()
                .vehicle(vehicle)
                .createdBy(staffService.getUser(user.id()))
                .build();
        apply(mark, request);
        return VehicleMarkResponse.from(markRepository.save(mark));
    }

    @Transactional
    public VehicleMarkResponse update(AuthUser user, Long id, VehicleMarkRequest request) {
        VehicleMark mark = getOwnedMark(user, id);
        apply(mark, request);
        return VehicleMarkResponse.from(mark);
    }

    @Transactional
    public void delete(AuthUser user, Long id) {
        VehicleMark mark = getOwnedMark(user, id);
        List<String> keys = mark.getPhotos().stream().map(VehicleMarkPhoto::getObjectKey).toList();
        markRepository.delete(mark);
        afterCommit(() -> removeStoredPhotos(keys));
    }

    /** Any member of staff may add photos to a mark, e.g. a second angle taken by the technician. */
    @Transactional
    public MarkPhotoResponse addPhoto(Long markId, byte[] bytes) {
        VehicleMark mark = getMark(markId);
        if (mark.getPhotos().size() >= MAX_PHOTOS_PER_MARK) {
            throw new ApiException(ErrorCode.PHOTO_LIMIT_REACHED);
        }
        if (bytes.length > storageProperties.maxFileSizeBytes()) {
            throw new ApiException(ErrorCode.PHOTO_TOO_LARGE);
        }
        ImageType type = ImageType.detect(bytes);
        if (type == null) {
            throw new ApiException(ErrorCode.PHOTO_INVALID);
        }
        String key = "vehicles/%d/marks/%d/%s.%s".formatted(mark.getVehicle().getId(), mark.getId(), UUID.randomUUID(), type.extension());
        storage.put(key, bytes, type.contentType());
        try {
            VehicleMarkPhoto photo = VehicleMarkPhoto.builder().mark(mark).objectKey(key).contentType(type.contentType()).build();
            mark.getPhotos().add(photo);
            photoRepository.saveAndFlush(photo);
            return MarkPhotoResponse.from(photo);
        } catch (RuntimeException ex) {
            storage.deleteQuietly(key);
            throw ex;
        }
    }

    public StoredPhoto getPhoto(Long photoId) {
        VehicleMarkPhoto photo = getPhotoRow(photoId);
        return new StoredPhoto(storage.get(photo.getObjectKey()), photo.getContentType());
    }

    @Transactional
    public void deletePhoto(AuthUser user, Long photoId) {
        VehicleMarkPhoto photo = getPhotoRow(photoId);
        checkOwner(user, photo.getMark());
        photo.getMark().getPhotos().remove(photo);
        String key = photo.getObjectKey();
        afterCommit(() -> storage.deleteQuietly(key));
    }

    /** Taken before the vehicle row goes, since the cascade removes the photo rows that point at the files. */
    public List<String> photoKeysOfVehicle(Long vehicleId) {
        return markRepository.findPhotoKeysByVehicleId(vehicleId);
    }

    public void removeStoredPhotos(List<String> keys) {
        keys.forEach(storage::deleteQuietly);
    }

    private void apply(VehicleMark mark, VehicleMarkRequest request) {
        mark.setView(request.view());
        mark.setPosX(request.x());
        mark.setPosY(request.y());
        mark.setPosZ(request.view() == CarView.MODEL ? request.z() : null);
        mark.setType(request.type());
        mark.setPart(request.part());
        mark.setNote(StringUtils.hasText(request.note()) ? request.note().trim() : null);
        mark.setWorkOrder(request.workOrderId() == null ? null : workOrderOf(mark.getVehicle(), request.workOrderId()));
    }

    private WorkOrder workOrderOf(Vehicle vehicle, Long workOrderId) {
        WorkOrder order = workOrderRepository.findById(workOrderId).orElseThrow(() -> new ResourceNotFoundException("work-order"));
        if (!Objects.equals(order.getVehicle().getId(), vehicle.getId())) {
            throw new ApiException(ErrorCode.WORK_ORDER_OTHER_VEHICLE);
        }
        return order;
    }

    private VehicleMark getMark(Long id) {
        return markRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("mark"));
    }

    private VehicleMarkPhoto getPhotoRow(Long id) {
        return photoRepository.findWithMarkById(id).orElseThrow(() -> new ResourceNotFoundException("photo"));
    }

    /** Staff can fix their own marks; anyone else's only the admin can change or remove. */
    private VehicleMark getOwnedMark(AuthUser user, Long id) {
        VehicleMark mark = getMark(id);
        checkOwner(user, mark);
        return mark;
    }

    private static void checkOwner(AuthUser user, VehicleMark mark) {
        boolean own = mark.getCreatedBy() != null && Objects.equals(mark.getCreatedBy().getId(), user.id());
        if (!own && !user.isAdmin()) {
            throw new ApiException(ErrorCode.ACCESS_DENIED);
        }
    }

    /** Files are removed only once the rows are really gone, so a rolled-back delete keeps its photos. */
    private static void afterCommit(Runnable action) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }

    public record StoredPhoto(byte[] bytes, String contentType) {
    }
}

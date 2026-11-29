package com.otoviser.backend.market.service;

import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.common.exception.ResourceNotFoundException;
import com.otoviser.backend.common.schedule.SlotCalendar;
import com.otoviser.backend.market.dto.VehicleRequest;
import com.otoviser.backend.market.dto.VehicleResponse;
import com.otoviser.backend.market.model.CustomerVehicle;
import com.otoviser.backend.market.model.NotificationType;
import com.otoviser.backend.market.repository.CustomerVehicleRepository;
import com.otoviser.backend.vehicle.service.VehicleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

/** "Araçlarım": a customer's own cars and their inspection reminders. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CustomerVehicleService {

    /** How long before the due date the inspection reminder goes out. */
    static final int INSPECTION_NOTICE_DAYS = 30;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("tr"));

    private final CustomerVehicleRepository repository;
    private final NotificationService notifications;
    private final SlotCalendar slotCalendar;

    public List<VehicleResponse> list(Long customerId) {
        return repository.findAllByCustomerIdOrderByCreatedAtAsc(customerId).stream().map(VehicleResponse::from).toList();
    }

    @Transactional
    public VehicleResponse create(Long customerId, VehicleRequest request) {
        CustomerVehicle vehicle = CustomerVehicle.builder().customerId(customerId)
                .qrToken(java.util.UUID.randomUUID().toString()).build();
        apply(vehicle, request);
        return VehicleResponse.from(repository.save(vehicle));
    }

    @Transactional
    public VehicleResponse update(Long customerId, Long id, VehicleRequest request) {
        CustomerVehicle vehicle = getOwn(customerId, id);
        apply(vehicle, request);
        return VehicleResponse.from(vehicle);
    }

    @Transactional
    public void delete(Long customerId, Long id) {
        repository.delete(getOwn(customerId, id));
    }

    public List<com.otoviser.backend.market.dto.BookingResponse> history(Long customerId, Long id,
                                                                         java.util.function.BiFunction<Long, String, List<com.otoviser.backend.market.dto.BookingResponse>> lookup) {
        return lookup.apply(customerId, getOwn(customerId, id).getPlate());
    }

    /** A completed maintenance booking moves the car's last maintenance to that day and its current mileage. */
    @Transactional
    public void recordMaintenance(Long customerId, String plate, LocalDate date) {
        repository.findByCustomerIdAndPlate(customerId, plate).ifPresent(vehicle -> {
            if (vehicle.getLastMaintenanceDate() == null || !date.isBefore(vehicle.getLastMaintenanceDate())) {
                vehicle.setLastMaintenanceDate(date);
                if (vehicle.getMileage() != null) {
                    vehicle.setLastMaintenanceKm(vehicle.getMileage());
                }
            }
        });
    }

    /**
     * "Bakım zamanı yaklaştı": within 30 days of the next date, or within 1.000 km of the next mileage. One reminder
     * per due point; a new maintenance gives a new due point.
     */
    @Transactional
    public int sendMaintenanceReminders() {
        LocalDate today = slotCalendar.today();
        int sent = 0;
        for (CustomerVehicle vehicle : repository.findAllByLastMaintenanceDateIsNotNullOrLastMaintenanceKmIsNotNull()) {
            LocalDate nextDate = vehicle.nextMaintenanceDate();
            Integer nextKm = vehicle.nextMaintenanceKm();
            boolean byDate = nextDate != null && !nextDate.isAfter(today.plusDays(INSPECTION_NOTICE_DAYS));
            boolean byKm = nextKm != null && vehicle.getMileage() != null && vehicle.getMileage() >= nextKm - 1000;
            String point = nextDate + "|" + nextKm;
            if (!(byDate || byKm) || point.equals(vehicle.getMaintenanceNotified())) {
                continue;
            }
            String why = byKm && nextKm != null
                    ? "Aracınız %s km'de; bakım %s km'de.".formatted(vehicle.getMileage(), nextKm)
                    : "Son bakımın üzerinden %d ay geçmek üzere (%s).".formatted(vehicle.getMaintenanceIntervalMonths(), nextDate.format(DATE));
            notifications.notify(vehicle.getCustomerId(), NotificationType.MAINTENANCE_DUE,
                    "Bakım zamanı yaklaştı · " + vehicle.getPlate(), why + " Periyodik bakım için randevu alabilirsiniz.", null);
            vehicle.setMaintenanceNotified(point);
            sent++;
        }
        return sent;
    }

    /** One reminder per due date, from 30 days ahead; run by {@link ReminderJob}. */
    @Transactional
    public int sendInspectionReminders() {
        LocalDate today = slotCalendar.today();
        List<CustomerVehicle> due = repository.inspectionsToRemind(today.plusDays(INSPECTION_NOTICE_DAYS));
        for (CustomerVehicle vehicle : due) {
            long days = ChronoUnit.DAYS.between(today, vehicle.getInspectionDue());
            String when = days > 0 ? days + " gün sonra" : days == 0 ? "bugün" : "tarihi geçti";
            notifications.notify(vehicle.getCustomerId(), NotificationType.INSPECTION_DUE,
                    "Muayene hatırlatması · " + vehicle.getPlate(),
                    "Muayeneniz %s (%s). Muayene hazırlığı için randevu alabilirsiniz.".formatted(when, vehicle.getInspectionDue().format(DATE)),
                    null);
            vehicle.setInspectionNotified(vehicle.getInspectionDue());
        }
        return due.size();
    }

    private void apply(CustomerVehicle vehicle, VehicleRequest request) {
        String plate = VehicleService.normalizePlate(request.plate());
        Long id = vehicle.getId() == null ? -1L : vehicle.getId();
        if (repository.existsByCustomerIdAndPlateAndIdNot(vehicle.getCustomerId(), plate, id)) {
            throw new ApiException(ErrorCode.PLATE_ALREADY_REGISTERED);
        }
        vehicle.setPlate(plate);
        vehicle.setDescription(StringUtils.hasText(request.description()) ? request.description().trim() : null);
        vehicle.setMileage(request.mileage());
        vehicle.setInspectionDue(request.inspectionDue());
        vehicle.setLastMaintenanceDate(request.lastMaintenanceDate());
        vehicle.setLastMaintenanceKm(request.lastMaintenanceKm());
        if (request.maintenanceIntervalKm() != null) {
            vehicle.setMaintenanceIntervalKm(request.maintenanceIntervalKm());
        }
        if (request.maintenanceIntervalMonths() != null) {
            vehicle.setMaintenanceIntervalMonths(request.maintenanceIntervalMonths());
        }
    }

    private CustomerVehicle getOwn(Long customerId, Long id) {
        return repository.findById(id)
                .filter(vehicle -> vehicle.getCustomerId().equals(customerId))
                .orElseThrow(() -> new ResourceNotFoundException("vehicle"));
    }
}

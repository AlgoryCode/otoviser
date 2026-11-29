package com.otoviser.backend.market.repository;

import com.otoviser.backend.market.model.CustomerVehicle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

public interface CustomerVehicleRepository extends JpaRepository<CustomerVehicle, Long> {

    List<CustomerVehicle> findAllByCustomerIdOrderByCreatedAtAsc(Long customerId);

    java.util.Optional<CustomerVehicle> findByCustomerIdAndPlate(Long customerId, String plate);

    /** Vehicles whose last maintenance is known, for the reminder sweep. */
    List<CustomerVehicle> findAllByLastMaintenanceDateIsNotNullOrLastMaintenanceKmIsNotNull();

    boolean existsByCustomerIdAndPlateAndIdNot(Long customerId, String plate, Long id);

    /** Inspections due by [limit] whose reminder has not gone out for that due date yet. */
    @Query("""
            select v from CustomerVehicle v
            where v.inspectionDue is not null and v.inspectionDue <= :limit
              and (v.inspectionNotified is null or v.inspectionNotified <> v.inspectionDue)
            """)
    List<CustomerVehicle> inspectionsToRemind(LocalDate limit);

    java.util.Optional<CustomerVehicle> findByQrToken(String qrToken);

    java.util.Optional<CustomerVehicle> findByIdAndCustomerId(Long id, Long customerId);

    /** One atomic step per scan, so two people scanning at once are both counted. */
    @org.springframework.data.jpa.repository.Modifying(clearAutomatically = true)
    @Query("update CustomerVehicle v set v.scanCount = v.scanCount + 1, v.lastScannedAt = :scannedAt where v.qrToken = :qrToken")
    int incrementScanCount(@org.springframework.data.repository.query.Param("qrToken") String qrToken,
                           @org.springframework.data.repository.query.Param("scannedAt") java.time.Instant scannedAt);
}

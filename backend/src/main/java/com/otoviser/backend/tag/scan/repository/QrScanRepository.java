package com.otoviser.backend.tag.scan.repository;

import com.otoviser.backend.tag.scan.model.QrScan;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface QrScanRepository extends JpaRepository<QrScan, Long> {

    List<QrScan> findAllByVehicleIdOrderByScannedAtDesc(Long vehicleId, Pageable pageable);

    @Modifying
    @Query("delete from QrScan s where s.scannedAt < :cutoff")
    int deleteScannedBefore(@Param("cutoff") Instant cutoff);
}

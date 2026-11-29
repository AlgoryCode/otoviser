package com.otoviser.backend.market.repository;

import com.otoviser.backend.market.model.BusinessStaff;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BusinessStaffRepository extends JpaRepository<BusinessStaff, Long> {

    List<BusinessStaff> findAllByBusinessIdAndActiveTrueOrderByNameAsc(Long businessId);

    List<BusinessStaff> findAllByBusinessIdInAndActiveTrue(java.util.Collection<Long> businessIds);

    List<BusinessStaff> findAllByBusinessIdOrderByActiveDescNameAsc(Long businessId);
}

package com.otoviser.backend.market.repository;

import com.otoviser.backend.market.model.BusinessCustomer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BusinessCustomerRepository extends JpaRepository<BusinessCustomer, Long> {

    /** Accounts of the saved customers who have one. */
    @org.springframework.data.jpa.repository.Query(
            "select c.user.id from BusinessCustomer c where c.business.id = :businessId and c.user is not null")
    java.util.Set<Long> userIdsOf(Long businessId);

    List<BusinessCustomer> findAllByBusinessIdOrderByFullNameAsc(Long businessId);

    Optional<BusinessCustomer> findFirstByBusinessIdAndUserId(Long businessId, Long userId);
}

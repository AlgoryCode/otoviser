package com.otoviser.backend.market.repository;

import com.otoviser.backend.market.model.Business;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BusinessRepository extends JpaRepository<Business, Long> {

    Optional<Business> findByOwnerId(Long ownerId);

    List<Business> findAllByActiveTrueOrderByNameAsc();

    /** Listed businesses: active, and the owner has confirmed the sign-up e-mail. */
    List<Business> findAllByActiveTrueAndOwnerEmailVerifiedTrueOrderByNameAsc();

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "owner")
    List<Business> findAllByOrderByCreatedAtDesc();

    long countByActiveTrue();

    long countByVerificationStatus(com.otoviser.backend.market.model.VerificationStatus status);
}

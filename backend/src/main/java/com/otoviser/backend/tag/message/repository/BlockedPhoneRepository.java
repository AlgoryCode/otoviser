package com.otoviser.backend.tag.message.repository;

import com.otoviser.backend.tag.message.model.BlockedPhone;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BlockedPhoneRepository extends JpaRepository<BlockedPhone, Long> {

    List<BlockedPhone> findAllByOwnerIdOrderByCreatedAtDesc(Long ownerId);

    Optional<BlockedPhone> findByIdAndOwnerId(Long id, Long ownerId);

    Optional<BlockedPhone> findByOwnerIdAndPhone(Long ownerId, String phone);

    boolean existsByOwnerIdAndPhone(Long ownerId, String phone);
}

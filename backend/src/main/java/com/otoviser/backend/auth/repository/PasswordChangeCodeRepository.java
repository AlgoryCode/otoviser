package com.otoviser.backend.auth.repository;

import com.otoviser.backend.auth.model.PasswordChangeCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PasswordChangeCodeRepository extends JpaRepository<PasswordChangeCode, Long> {

    List<PasswordChangeCode> findByUserIdAndStatusAndRevokedFalseOrderByCreatedAtDesc(Long userId, String status);
}

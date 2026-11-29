package com.otoviser.backend.common.push;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DeviceTokenRepository extends JpaRepository<DeviceToken, String> {

    List<DeviceToken> findAllByUserId(Long userId);

    void deleteByTokenAndUserId(String token, Long userId);
}

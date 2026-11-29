package com.otoviser.backend.tag.message.dto;

import com.otoviser.backend.tag.message.model.BlockedPhone;

import java.time.Instant;

public record BlockedPhoneResponse(Long id, String phone, Instant createdAt) {

    public static BlockedPhoneResponse from(BlockedPhone blockedPhone) {
        return new BlockedPhoneResponse(blockedPhone.getId(), blockedPhone.getPhone(), blockedPhone.getCreatedAt());
    }
}

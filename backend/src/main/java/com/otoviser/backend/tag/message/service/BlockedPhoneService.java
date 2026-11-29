package com.otoviser.backend.tag.message.service;

import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.common.exception.ResourceNotFoundException;
import com.otoviser.backend.tag.util.PhoneNumbers;
import com.otoviser.backend.tag.message.dto.BlockedPhoneResponse;
import com.otoviser.backend.tag.message.model.BlockedPhone;
import com.otoviser.backend.tag.message.model.Message;
import com.otoviser.backend.tag.message.repository.BlockedPhoneRepository;
import com.otoviser.backend.tag.message.repository.MessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BlockedPhoneService {

    private final BlockedPhoneRepository blockedPhoneRepository;
    private final MessageRepository messageRepository;

    public List<BlockedPhoneResponse> list(Long ownerId) {
        return blockedPhoneRepository.findAllByOwnerIdOrderByCreatedAtDesc(ownerId).stream()
                .map(BlockedPhoneResponse::from)
                .toList();
    }

    /** Normalised numbers this owner blocked, for marking many messages at once. */
    public Set<String> blockedPhones(Long ownerId) {
        return blockedPhoneRepository.findAllByOwnerIdOrderByCreatedAtDesc(ownerId).stream()
                .map(BlockedPhone::getPhone)
                .collect(Collectors.toUnmodifiableSet());
    }

    public boolean isBlocked(Long ownerId, String phone) {
        return phone != null && blockedPhoneRepository.existsByOwnerIdAndPhone(ownerId, PhoneNumbers.normalize(phone));
    }

    @Transactional
    public BlockedPhoneResponse blockSenderOf(Long ownerId, Long messageId) {
        Message message = messageRepository.findByIdAndVehicleOwnerId(messageId, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("message"));
        if (message.getSenderPhone() == null) {
            throw new ApiException(ErrorCode.NO_PHONE_TO_BLOCK);
        }
        String phone = PhoneNumbers.normalize(message.getSenderPhone());
        BlockedPhone blocked = blockedPhoneRepository.findByOwnerIdAndPhone(ownerId, phone)
                .orElseGet(() -> blockedPhoneRepository.save(BlockedPhone.builder()
                        .owner(message.getVehicle().getOwner())
                        .phone(phone)
                        .build()));
        return BlockedPhoneResponse.from(blocked);
    }

    @Transactional
    public void unblock(Long ownerId, Long blockedPhoneId) {
        blockedPhoneRepository.delete(blockedPhoneRepository.findByIdAndOwnerId(blockedPhoneId, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("blocked-phone")));
    }
}

package com.otoviser.backend.tag.message.controller;

import com.otoviser.backend.tag.message.dto.BlockPhoneRequest;
import com.otoviser.backend.tag.message.dto.BlockedPhoneResponse;
import com.otoviser.backend.tag.message.service.BlockedPhoneService;
import com.otoviser.backend.security.AuthUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tag/blocked-phones")
@RequiredArgsConstructor
public class BlockedPhoneController {

    private final BlockedPhoneService blockedPhoneService;

    @GetMapping
    public List<BlockedPhoneResponse> list(@AuthenticationPrincipal AuthUser user) {
        return blockedPhoneService.list(user.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BlockedPhoneResponse block(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody BlockPhoneRequest request) {
        return blockedPhoneService.blockSenderOf(user.id(), request.messageId());
    }

    @DeleteMapping("/{blockedPhoneId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unblock(@AuthenticationPrincipal AuthUser user, @PathVariable Long blockedPhoneId) {
        blockedPhoneService.unblock(user.id(), blockedPhoneId);
    }
}

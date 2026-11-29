package com.otoviser.backend.support.controller;

import com.otoviser.backend.security.AuthUser;
import com.otoviser.backend.support.dto.SupportDtos.AdminTicket;
import com.otoviser.backend.support.dto.SupportDtos.ResolveBody;
import com.otoviser.backend.support.dto.SupportDtos.Ticket;
import com.otoviser.backend.support.dto.SupportDtos.TicketBody;
import com.otoviser.backend.support.model.SupportStatus;
import com.otoviser.backend.support.service.SupportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** "Sorun bildir" for OtoViser users ({@code /support}) and its inbox in the admin panel ({@code /admin/support}). */
@RestController
@RequiredArgsConstructor
public class SupportController {

    private final SupportService support;

    @PostMapping("/api/v1/support")
    @ResponseStatus(HttpStatus.CREATED)
    public Ticket send(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody TicketBody body) {
        return support.create(user.id(), body);
    }

    @GetMapping("/api/v1/support")
    public List<Ticket> mine(@AuthenticationPrincipal AuthUser user) {
        return support.mine(user.id());
    }

    @GetMapping("/api/v1/admin/support")
    public List<AdminTicket> inbox(@RequestParam(required = false) SupportStatus status) {
        return support.forAdmin(status);
    }

    @PutMapping("/api/v1/admin/support/{id}/resolve")
    public AdminTicket resolve(@PathVariable Long id, @Valid @RequestBody ResolveBody body) {
        return support.resolve(id, body.answer());
    }
}

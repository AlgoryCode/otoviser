package com.otoviser.backend.tag.publictag.controller;

import com.otoviser.backend.tag.message.dto.CallRequestRequest;
import com.otoviser.backend.tag.message.dto.DamageReportRequest;
import com.otoviser.backend.tag.message.dto.SendMessageRequest;
import com.otoviser.backend.tag.message.dto.SubmissionResponse;
import com.otoviser.backend.tag.message.service.MessageService;
import com.otoviser.backend.tag.publictag.dto.PublicVehicleResponse;
import com.otoviser.backend.tag.vehicle.TagVehicleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;

@RestController
@RequestMapping("/api/v1/public/tags/{qrToken}")
@RequiredArgsConstructor
public class PublicTagController {

    private final TagVehicleService vehicleService;
    private final MessageService messageService;

    @GetMapping
    public PublicVehicleResponse vehicle(@PathVariable String qrToken) {
        return vehicleService.scanAndView(qrToken);
    }

    @PostMapping("/messages")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public SubmissionResponse sendMessage(@PathVariable String qrToken, @Valid @RequestBody SendMessageRequest request) {
        return messageService.sendMessage(qrToken, request);
    }

    @PostMapping("/call-requests")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public SubmissionResponse requestCall(@PathVariable String qrToken, @Valid @RequestBody CallRequestRequest request) {
        return messageService.requestCall(qrToken, request);
    }

    @PostMapping(path = "/damage-reports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public SubmissionResponse reportDamage(@PathVariable String qrToken,
                                           @Valid @ModelAttribute DamageReportRequest request,
                                           @RequestParam("photo") MultipartFile photo) throws IOException {
        return messageService.reportDamage(qrToken, request, photo.getBytes());
    }
}

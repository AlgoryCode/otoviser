package com.otoviser.backend.tag.scan.controller;

import com.otoviser.backend.tag.qr.model.LabelSize;
import com.otoviser.backend.tag.qr.model.LabelTheme;
import com.otoviser.backend.tag.qr.service.QrCodeGenerator;
import com.otoviser.backend.tag.qr.service.QrLabelPdfRenderer;
import com.otoviser.backend.tag.qr.service.QrLinkFactory;
import com.otoviser.backend.security.AuthUser;
import com.otoviser.backend.market.model.CustomerVehicle;
import com.otoviser.backend.tag.vehicle.TagVehicleService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tag/vehicles/{vehicleId}/qr-code")
@RequiredArgsConstructor
public class VehicleQrController {

    private final TagVehicleService vehicleService;
    private final QrCodeGenerator qrCodeGenerator;
    private final QrLinkFactory qrLinkFactory;
    private final QrLabelPdfRenderer qrLabelPdfRenderer;

    @GetMapping(produces = MediaType.IMAGE_PNG_VALUE)
    public byte[] qrCode(@AuthenticationPrincipal AuthUser user,
                         @PathVariable Long vehicleId,
                         @RequestParam(defaultValue = "720")
                         @Min(value = 200, message = "{validation.qr-size.min}")
                         @Max(value = 2000, message = "{validation.qr-size.max}")
                         int size) {
        CustomerVehicle vehicle = vehicleService.getOwned(user.id(), vehicleId);
        return qrCodeGenerator.png(qrLinkFactory.linkFor(vehicle.getQrToken()), size);
    }

    @GetMapping(path = "/label", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> printableLabel(@AuthenticationPrincipal AuthUser user,
                                                 @PathVariable Long vehicleId,
                                                 @RequestParam(defaultValue = "LARGE") LabelSize size,
                                                 @RequestParam(defaultValue = "LIGHT") LabelTheme theme,
                                                 @RequestParam(defaultValue = "true") boolean showPlate) {
        CustomerVehicle vehicle = vehicleService.getOwned(user.id(), vehicleId);
        byte[] pdf = qrLabelPdfRenderer.render(
                qrLinkFactory.linkFor(vehicle.getQrToken()),
                showPlate ? vehicle.getPlate() : null,
                size,
                theme);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("otoviser-qr-" + vehicle.getPlate().replace(" ", "") + ".pdf")
                        .build()
                        .toString())
                .body(pdf);
    }

    @PostMapping("/rotate")
    public com.otoviser.backend.tag.vehicle.TagDtos.TagSettingsResponse rotate(@AuthenticationPrincipal AuthUser user, @PathVariable Long vehicleId) {
        return vehicleService.rotateQrToken(user.id(), vehicleId);
    }
}

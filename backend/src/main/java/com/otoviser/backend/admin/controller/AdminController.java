package com.otoviser.backend.admin.controller;

import com.otoviser.backend.admin.dto.AdminDtos.ActiveBody;
import com.otoviser.backend.admin.dto.AdminDtos.AdminBusiness;
import com.otoviser.backend.admin.dto.AdminDtos.AdminReport;
import com.otoviser.backend.admin.dto.AdminDtos.AdminReview;
import com.otoviser.backend.admin.dto.AdminDtos.AdminUser;
import com.otoviser.backend.admin.dto.AdminDtos.HiddenBody;
import com.otoviser.backend.admin.dto.AdminDtos.ReportDecisionBody;
import com.otoviser.backend.admin.dto.AdminDtos.Stats;
import com.otoviser.backend.admin.dto.AdminDtos.SuspensionBody;
import com.otoviser.backend.admin.dto.AdminDtos.VerificationBody;
import com.otoviser.backend.admin.service.AdminService;
import com.otoviser.backend.market.model.VerificationStatus;
import com.otoviser.backend.report.model.ReportStatus;
import com.otoviser.backend.user.model.Role;
import com.otoviser.backend.vehiclemark.service.VehicleMarkService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** OtoViser admin panel API; only {@code PLATFORM_ADMIN} accounts get in (see SecurityConfig). */
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/stats")
    public Stats stats() {
        return adminService.stats();
    }

    @GetMapping("/businesses")
    public List<AdminBusiness> businesses(@RequestParam(required = false) VerificationStatus verification,
                                          @RequestParam(required = false) String q) {
        return adminService.businesses(verification, q);
    }

    @GetMapping("/businesses/{id}")
    public AdminBusiness business(@PathVariable Long id) {
        return adminService.business(id);
    }

    @GetMapping("/businesses/{id}/document")
    public ResponseEntity<byte[]> document(@PathVariable Long id) {
        return file(adminService.document(id));
    }

    @GetMapping("/businesses/{id}/photo")
    public ResponseEntity<byte[]> photo(@PathVariable Long id) {
        return file(adminService.photo(id));
    }

    @GetMapping("/businesses/{id}/reviews")
    public List<AdminReview> reviews(@PathVariable Long id) {
        return adminService.reviews(id);
    }

    @GetMapping("/businesses/{id}/reports")
    public List<AdminReport> businessReports(@PathVariable Long id) {
        return adminService.reportsOf(id);
    }

    @PutMapping("/businesses/{id}/verification")
    public AdminBusiness verification(@PathVariable Long id, @Valid @RequestBody VerificationBody body) {
        return adminService.decideVerification(id, body);
    }

    @PutMapping("/businesses/{id}/suspension")
    public AdminBusiness suspension(@PathVariable Long id, @Valid @RequestBody SuspensionBody body) {
        return adminService.setSuspended(id, body);
    }

    @PutMapping("/reviews/{id}/hidden")
    public AdminReview hideReview(@PathVariable Long id, @RequestBody HiddenBody body) {
        return adminService.setReviewHidden(id, body.hidden());
    }

    @GetMapping("/reports")
    public List<AdminReport> reports(@RequestParam(required = false) ReportStatus status) {
        return adminService.reports(status);
    }

    @PutMapping("/reports/{id}")
    public AdminReport decideReport(@PathVariable Long id, @Valid @RequestBody ReportDecisionBody body) {
        return adminService.decideReport(id, body);
    }

    @GetMapping("/users")
    public List<AdminUser> users(@RequestParam(required = false) Role role, @RequestParam(required = false) String q) {
        return adminService.users(role, q);
    }

    @PutMapping("/users/{id}/active")
    public AdminUser setActive(@PathVariable Long id, @RequestBody ActiveBody body) {
        return adminService.setUserActive(id, body);
    }

    /** Documents are private: never cached by the browser. */
    private static ResponseEntity<byte[]> file(VehicleMarkService.StoredPhoto stored) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(stored.contentType()))
                .cacheControl(CacheControl.noStore())
                .body(stored.bytes());
    }
}

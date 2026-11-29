package com.otoviser.backend.market.controller;

import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.market.dto.BookingResponse;
import com.otoviser.backend.market.dto.CampaignBody;
import com.otoviser.backend.market.dto.CampaignResponse;
import com.otoviser.backend.market.dto.OfferBody;
import com.otoviser.backend.market.dto.QuoteResponse;
import com.otoviser.backend.market.dto.InsightDtos;
import com.otoviser.backend.market.dto.ReviewResponse;
import com.otoviser.backend.market.dto.StaffDtos;
import com.otoviser.backend.market.dto.CustomerDtos;
import com.otoviser.backend.market.service.CampaignService;
import com.otoviser.backend.market.service.QuoteService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import com.otoviser.backend.market.dto.BookingStatusRequest;
import com.otoviser.backend.market.dto.BusinessRequest;
import com.otoviser.backend.market.dto.BusinessResponse;
import com.otoviser.backend.market.model.BookingStatus;
import com.otoviser.backend.market.service.BookingService;
import com.otoviser.backend.market.service.BusinessService;
import com.otoviser.backend.security.AuthUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

import java.util.List;
import java.util.Set;

/** OtoViser business side: the owner's listing and the bookings it receives. */
@RestController
@RequestMapping("/api/v1/provider")
@RequiredArgsConstructor
public class ProviderController {

    private final BusinessService businessService;
    private final BookingService bookingService;
    private final QuoteService quoteService;
    private final CampaignService campaignService;
    private final com.otoviser.backend.market.service.ProviderInsightsService insightsService;
    private final com.otoviser.backend.market.service.TechnicianService technicianService;
    private final com.otoviser.backend.market.service.BusinessCustomerService customerService;

    @GetMapping("/business")
    public BusinessResponse business(@AuthenticationPrincipal AuthUser user) {
        return businessService.mine(user.id());
    }

    @PutMapping("/business")
    public BusinessResponse update(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody BusinessRequest request) {
        return businessService.update(user.id(), request);
    }

    @PutMapping(value = "/business/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public BusinessResponse uploadPhoto(@AuthenticationPrincipal AuthUser user, @RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            throw new ApiException(ErrorCode.PHOTO_INVALID);
        }
        try {
            return businessService.setPhoto(user.id(), file.getBytes());
        } catch (IOException ex) {
            throw new ApiException(ErrorCode.PHOTO_INVALID);
        }
    }

    /** The verified-badge application by tax number (VKN or TCKN) and tax office, instead of a document. */
    @PutMapping("/business/tax-number")
    public BusinessResponse applyWithTaxNumber(@AuthenticationPrincipal AuthUser user,
                                               @Valid @RequestBody com.otoviser.backend.market.dto.TaxNumberBody body) {
        return businessService.applyWithTaxNumber(user.id(), body.taxNumber(), body.taxOffice());
    }

    /** Tax certificate (vergi levhası) for the verified badge: JPEG, PNG, WebP or PDF. */
    @PutMapping(value = "/business/document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public BusinessResponse uploadDocument(@AuthenticationPrincipal AuthUser user, @RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            throw new ApiException(ErrorCode.DOCUMENT_INVALID);
        }
        try {
            return businessService.setDocument(user.id(), file.getBytes());
        } catch (IOException ex) {
            throw new ApiException(ErrorCode.DOCUMENT_INVALID);
        }
    }

    /** Pins the listing on the map, for distances and "yakınımdakiler". */
    @PutMapping("/business/location")
    public BusinessResponse setLocation(@AuthenticationPrincipal AuthUser user,
                                        @Valid @RequestBody com.otoviser.backend.market.dto.LocationBody body) {
        return businessService.setLocation(user.id(), body.latitude(), body.longitude());
    }

    @DeleteMapping("/business/location")
    public BusinessResponse removeLocation(@AuthenticationPrincipal AuthUser user) {
        return businessService.removeLocation(user.id());
    }

    @DeleteMapping("/business/photo")
    public BusinessResponse removePhoto(@AuthenticationPrincipal AuthUser user) {
        return businessService.removePhoto(user.id());
    }

    @GetMapping("/quotes")
    public List<QuoteResponse> quotes(@AuthenticationPrincipal AuthUser user) {
        return quoteService.openForBusiness(user.id());
    }

    @GetMapping("/quotes/{id}")
    public QuoteResponse quote(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return quoteService.getForBusiness(user.id(), id);
    }

    @PutMapping("/quotes/{id}/offer")
    public QuoteResponse offer(@AuthenticationPrincipal AuthUser user, @PathVariable Long id, @Valid @RequestBody OfferBody body) {
        return quoteService.offer(user.id(), id, body);
    }

    @GetMapping("/campaigns")
    public List<CampaignResponse> campaigns(@AuthenticationPrincipal AuthUser user) {
        return campaignService.mine(user.id());
    }

    @PostMapping("/campaigns")
    @ResponseStatus(HttpStatus.CREATED)
    public CampaignResponse createCampaign(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody CampaignBody body) {
        return campaignService.create(user.id(), body);
    }

    @PutMapping("/campaigns/{id}")
    public CampaignResponse updateCampaign(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                           @Valid @RequestBody CampaignBody body) {
        return campaignService.update(user.id(), id, body);
    }

    /** Optional campaign image: JPEG, PNG or WebP. */
    @PutMapping(value = "/campaigns/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CampaignResponse uploadCampaignPhoto(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                                @RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            throw new ApiException(ErrorCode.PHOTO_INVALID);
        }
        try {
            return campaignService.setPhoto(user.id(), id, file.getBytes());
        } catch (IOException ex) {
            throw new ApiException(ErrorCode.PHOTO_INVALID);
        }
    }

    @DeleteMapping("/campaigns/{id}/photo")
    public CampaignResponse removeCampaignPhoto(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return campaignService.removePhoto(user.id(), id);
    }

    @DeleteMapping("/campaigns/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCampaign(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        campaignService.delete(user.id(), id);
    }

    /** "Raporlar": one week, month, quarter or year; {@code offset} 1 is the period before the current one. */
    @GetMapping("/reports")
    public InsightDtos.Report report(@AuthenticationPrincipal AuthUser user,
                                     @RequestParam(defaultValue = "MONTH") InsightDtos.Period period,
                                     @RequestParam(defaultValue = "0") int offset) {
        return insightsService.report(user.id(), period, offset);
    }

    @GetMapping("/reviews")
    public List<ReviewResponse> reviews(@AuthenticationPrincipal AuthUser user) {
        return insightsService.reviews(user.id());
    }

    @PutMapping("/reviews/{id}/reply")
    public ReviewResponse reply(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                @Valid @RequestBody InsightDtos.ReplyBody body) {
        return insightsService.reply(user.id(), id, body.reply());
    }

    @GetMapping("/staff")
    public List<StaffDtos.StaffResponse> staff(@AuthenticationPrincipal AuthUser user) {
        return technicianService.mine(user.id());
    }

    @PostMapping("/staff")
    @ResponseStatus(HttpStatus.CREATED)
    public StaffDtos.StaffResponse addStaff(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody StaffDtos.StaffBody body) {
        return technicianService.create(user.id(), body);
    }

    @PutMapping("/staff/{id}")
    public StaffDtos.StaffResponse updateStaff(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                               @Valid @RequestBody StaffDtos.StaffBody body) {
        return technicianService.update(user.id(), id, body);
    }

    /** Removing keeps the technician for history; their upcoming bookings become unassigned. */
    @DeleteMapping("/staff/{id}")
    public StaffDtos.StaffResponse removeStaff(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return technicianService.setActive(user.id(), id, false);
    }

    @PutMapping("/staff/{id}/restore")
    public StaffDtos.StaffResponse restoreStaff(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return technicianService.setActive(user.id(), id, true);
    }

    /** Technician calendar of one day. */
    @GetMapping("/calendar")
    public StaffDtos.CalendarResponse calendar(@AuthenticationPrincipal AuthUser user,
                                               @RequestParam @org.springframework.format.annotation.DateTimeFormat(
                                                       iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
                                               java.time.LocalDate date) {
        return bookingService.calendar(user.id(), date);
    }

    @PutMapping("/bookings/{id}/staff")
    public BookingResponse assignStaff(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                       @RequestBody StaffDtos.AssignBody body) {
        return bookingService.assignStaff(user.id(), id, body.staffId());
    }

    @GetMapping("/customers")
    public List<CustomerDtos.CustomerResponse> customers(@AuthenticationPrincipal AuthUser user, @RequestParam(required = false) String q) {
        return customerService.list(user.id(), q);
    }

    @GetMapping("/customers/{id}")
    public CustomerDtos.CustomerDetail customer(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return customerService.get(user.id(), id);
    }

    @PostMapping("/customers")
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerDtos.CustomerResponse addCustomer(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody CustomerDtos.CustomerBody body) {
        return customerService.create(user.id(), body);
    }

    @PutMapping("/customers/{id}")
    public CustomerDtos.CustomerResponse updateCustomer(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                                        @Valid @RequestBody CustomerDtos.CustomerBody body) {
        return customerService.update(user.id(), id, body);
    }

    @DeleteMapping("/customers/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCustomer(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        customerService.delete(user.id(), id);
    }

    /** Saves the booking's customer (or returns the record already kept for that account). */
    @PostMapping("/bookings/{id}/save-customer")
    public CustomerDtos.CustomerResponse saveCustomer(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return customerService.saveFromBooking(user.id(), id);
    }

    @GetMapping("/bookings")
    public List<BookingResponse> bookings(@AuthenticationPrincipal AuthUser user,
                                          @RequestParam(required = false) Set<BookingStatus> status,
                                          @RequestParam(required = false) String q,
                                          @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(
                                                  iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate from,
                                          @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(
                                                  iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate to) {
        return bookingService.forBusiness(user.id(), status, q, from, to);
    }

    @PutMapping("/bookings/{id}/status")
    public BookingResponse changeStatus(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                        @Valid @RequestBody BookingStatusRequest request) {
        return bookingService.changeStatus(user.id(), id, request);
    }
}

package com.otoviser.backend.market.controller;

import com.otoviser.backend.appointment.dto.SlotsResponse;
import com.otoviser.backend.market.dto.BookingRequest;
import com.otoviser.backend.market.dto.BookingResponse;
import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.market.dto.BusinessResponse;
import com.otoviser.backend.market.dto.CampaignNotificationDtos;
import com.otoviser.backend.market.dto.CampaignResponse;
import com.otoviser.backend.market.dto.QuoteRequestBody;
import com.otoviser.backend.market.dto.QuoteResponse;
import com.otoviser.backend.market.service.CampaignService;
import com.otoviser.backend.market.service.QuoteService;
import org.springframework.web.multipart.MultipartFile;
import com.otoviser.backend.market.dto.ReviewRequest;
import com.otoviser.backend.market.dto.ReviewResponse;
import com.otoviser.backend.market.dto.VehicleRequest;
import com.otoviser.backend.market.dto.VehicleResponse;
import com.otoviser.backend.market.service.CustomerVehicleService;
import com.otoviser.backend.user.model.Role;
import com.otoviser.backend.market.model.ServiceCategory;
import com.otoviser.backend.market.service.BookingService;
import com.otoviser.backend.market.service.BusinessService;
import com.otoviser.backend.security.AuthUser;
import com.otoviser.backend.vehiclemark.service.VehicleMarkService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** OtoViser customer side: find a business and book it. Browsing is open to providers too (see SecurityConfig). */
@RestController
@RequestMapping("/api/v1/market")
@RequiredArgsConstructor
public class MarketController {

    private final BusinessService businessService;
    private final com.otoviser.backend.market.service.TechnicianService technicianService;
    private final BookingService bookingService;
    private final CustomerVehicleService vehicleService;
    private final QuoteService quoteService;
    private final CampaignService campaignService;
    private final com.otoviser.backend.market.service.CampaignNotificationService campaignNotifications;

    /** {@code category} may repeat ({@code ?category=REPAIR&category=MAINTENANCE}): businesses offering any of them. */
    @GetMapping("/businesses")
    public List<BusinessResponse> search(@AuthenticationPrincipal AuthUser user,
                                         @RequestParam(required = false) java.util.Set<ServiceCategory> category,
                                         @RequestParam(required = false) String city,
                                         @RequestParam(required = false) String q,
                                         @RequestParam(defaultValue = "false") boolean favorites,
                                         @RequestParam(defaultValue = "false") boolean openNow,
                                         @RequestParam(defaultValue = "false") boolean verified,
                                         @RequestParam(required = false) Integer minPrice,
                                         @RequestParam(required = false) Integer maxPrice,
                                         @RequestParam(defaultValue = "NAME") com.otoviser.backend.market.dto.BusinessSearch.Sort sort,
                                         @RequestParam(required = false) Double lat,
                                         @RequestParam(required = false) Double lng,
                                         @RequestParam(defaultValue = "false") boolean desc) {
        return businessService.search(customerId(user), new com.otoviser.backend.market.dto.BusinessSearch(
                category == null ? java.util.Set.of() : category, city, q, favorites, openNow, verified, minPrice, maxPrice,
                sort, lat, lng, desc));
    }

    @GetMapping("/businesses/{id}")
    public BusinessResponse get(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return businessService.get(customerId(user), id);
    }

    /** @param sort NEWEST (default), HIGHEST or LOWEST rating first */
    @GetMapping("/businesses/{id}/reviews")
    public List<ReviewResponse> reviews(@PathVariable Long id,
                                        @RequestParam(defaultValue = "NEWEST") BusinessService.ReviewSort sort) {
        return businessService.reviews(id, sort);
    }

    /** A photo on a review; open to customers and businesses like the reviews themselves. */
    @GetMapping("/businesses/{id}/reviews/{reviewId}/photos/{photoId}")
    public org.springframework.http.ResponseEntity<byte[]> reviewPhoto(@PathVariable Long id, @PathVariable Long reviewId,
                                                                      @PathVariable Long photoId) {
        var photo = businessService.reviewPhoto(id, reviewId, photoId);
        return org.springframework.http.ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.contentType()))
                .cacheControl(org.springframework.http.CacheControl.maxAge(java.time.Duration.ofDays(30)).cachePrivate().immutable())
                .body(photo.bytes());
    }

    @PutMapping("/favorites/{businessId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void addFavorite(@AuthenticationPrincipal AuthUser user, @PathVariable Long businessId) {
        businessService.setFavorite(user.id(), businessId, true);
    }

    @DeleteMapping("/favorites/{businessId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeFavorite(@AuthenticationPrincipal AuthUser user, @PathVariable Long businessId) {
        businessService.setFavorite(user.id(), businessId, false);
    }

    /** The URL carries {@code ?v=photoVersion}, so the response can be cached for good. */
    @GetMapping("/businesses/{id}/photo")
    public ResponseEntity<byte[]> photo(@PathVariable Long id) {
        VehicleMarkService.StoredPhoto photo = businessService.photo(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePrivate().immutable())
                .body(photo.bytes());
    }

    @GetMapping("/businesses/{id}/slots")
    public SlotsResponse slots(@PathVariable Long id, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                               @RequestParam(required = false) Long staffId) {
        return businessService.slots(id, date, staffId);
    }

    /** Technicians the customer may pick when booking; empty when the business lists none. */
    @GetMapping("/businesses/{id}/staff")
    public List<com.otoviser.backend.market.dto.StaffDtos.StaffResponse> staff(@PathVariable Long id) {
        return technicianService.ofBusiness(id);
    }

    @PostMapping("/bookings")
    @ResponseStatus(HttpStatus.CREATED)
    public BookingResponse book(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody BookingRequest request) {
        return bookingService.create(user.id(), request);
    }

    @GetMapping("/bookings")
    public List<BookingResponse> myBookings(@AuthenticationPrincipal AuthUser user) {
        return bookingService.mine(user.id());
    }

    @PostMapping("/bookings/{id}/review")
    public BookingResponse review(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                  @Valid @RequestBody ReviewRequest request) {
        return bookingService.review(user.id(), id, request);
    }

    @GetMapping("/vehicles")
    public List<VehicleResponse> vehicles(@AuthenticationPrincipal AuthUser user) {
        return vehicleService.list(user.id());
    }

    @PostMapping("/vehicles")
    @ResponseStatus(HttpStatus.CREATED)
    public VehicleResponse addVehicle(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody VehicleRequest request) {
        return vehicleService.create(user.id(), request);
    }

    @PutMapping("/vehicles/{id}")
    public VehicleResponse updateVehicle(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                         @Valid @RequestBody VehicleRequest request) {
        return vehicleService.update(user.id(), id, request);
    }

    @DeleteMapping("/vehicles/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteVehicle(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        vehicleService.delete(user.id(), id);
    }

    @GetMapping("/vehicles/{id}/history")
    public List<BookingResponse> vehicleHistory(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return vehicleService.history(user.id(), id, bookingService::history);
    }

    /** A photo for the customer's review of this booking (after the review was written). */
    @PostMapping(value = "/bookings/{id}/review/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public BookingResponse addReviewPhoto(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                          @RequestParam("file") MultipartFile file) {
        return bookingService.addReviewPhoto(user.id(), id, bytes(file));
    }

    @PostMapping(value = "/bookings/{id}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public BookingResponse addBookingPhoto(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                           @RequestParam("file") MultipartFile file) {
        return bookingService.addPhoto(user.id(), id, bytes(file));
    }

    @GetMapping("/campaigns")
    public List<CampaignResponse> campaigns(@RequestParam(required = false) String city) {
        return campaignService.active(city);
    }

    @GetMapping("/businesses/{id}/campaigns")
    public List<CampaignResponse> businessCampaigns(@PathVariable Long id) {
        return campaignService.activeOfBusiness(id);
    }

    /** A campaign's image; the URL carries {@code ?v=photoVersion}, so it can be cached for good. Open to both roles. */
    @GetMapping("/businesses/{businessId}/campaigns/{id}/photo")
    public ResponseEntity<byte[]> campaignPhoto(@PathVariable Long businessId, @PathVariable Long id) {
        VehicleMarkService.StoredPhoto photo = campaignService.photo(businessId, id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePrivate().immutable())
                .body(photo.bytes());
    }

    /** The campaign a notification points at, with this business's notification switch. */
    @GetMapping("/campaigns/{id}")
    public CampaignNotificationDtos.CampaignDetail campaign(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return campaignNotifications.detail(user.id(), id);
    }

    /** "Bu işletmeden kampanya bildirimi alma" ({@code enabled: false}) and back. */
    @PutMapping("/businesses/{id}/campaign-notifications")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void campaignNotifications(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                      @Valid @RequestBody CampaignNotificationDtos.Toggle body) {
        campaignNotifications.setBusinessNotifications(user.id(), id, body.enabled());
    }

    /** The customer's general yes / no to campaign notifications ({@code null} = not asked yet). */
    @GetMapping("/campaign-consent")
    public CampaignNotificationDtos.Consent campaignConsent(@AuthenticationPrincipal AuthUser user) {
        return campaignNotifications.consent(user.id());
    }

    @PutMapping("/campaign-consent")
    public CampaignNotificationDtos.Consent setCampaignConsent(@AuthenticationPrincipal AuthUser user,
                                                              @Valid @RequestBody CampaignNotificationDtos.Toggle body) {
        return campaignNotifications.setConsent(user.id(), body.enabled());
    }

    @PostMapping("/quotes")
    @ResponseStatus(HttpStatus.CREATED)
    public QuoteResponse requestQuote(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody QuoteRequestBody body) {
        return quoteService.create(user.id(), body);
    }

    @GetMapping("/quotes")
    public List<QuoteResponse> myQuotes(@AuthenticationPrincipal AuthUser user) {
        return quoteService.mine(user.id());
    }

    @GetMapping("/quotes/{id}")
    public QuoteResponse quote(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return quoteService.get(user.id(), id);
    }

    @PostMapping(value = "/quotes/{id}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public QuoteResponse addQuotePhoto(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                       @RequestParam("file") MultipartFile file) {
        quoteService.addPhoto(user.id(), id, bytes(file));
        return quoteService.get(user.id(), id);
    }

    @PutMapping("/quotes/{id}/cancel")
    public QuoteResponse cancelQuote(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return quoteService.cancel(user.id(), id);
    }

    @PutMapping("/quotes/{id}/offers/{offerId}/accept")
    public QuoteResponse acceptOffer(@AuthenticationPrincipal AuthUser user, @PathVariable Long id, @PathVariable Long offerId) {
        return quoteService.accept(user.id(), id, offerId);
    }

    private static byte[] bytes(MultipartFile file) {
        try {
            if (file.isEmpty()) {
                throw new ApiException(ErrorCode.PHOTO_INVALID);
            }
            return file.getBytes();
        } catch (java.io.IOException ex) {
            throw new ApiException(ErrorCode.PHOTO_INVALID);
        }
    }

    /** Providers browse too; only customers have favourites. */
    private static Long customerId(AuthUser user) {
        return user.role() == Role.CUSTOMER ? user.id() : null;
    }

    /** Body is optional: {@code {"note": "..."}}. */
    @PutMapping("/bookings/{id}/cancel")
    public BookingResponse cancel(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                  @RequestBody(required = false) Map<String, String> body) {
        return bookingService.cancel(user.id(), id, body != null ? body.get("note") : null);
    }
}

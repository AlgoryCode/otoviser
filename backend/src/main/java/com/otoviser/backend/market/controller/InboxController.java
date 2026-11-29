package com.otoviser.backend.market.controller;

import com.otoviser.backend.common.push.PushService;
import com.otoviser.backend.market.dto.ConversationResponse;
import com.otoviser.backend.market.dto.MessageRequest;
import com.otoviser.backend.market.dto.MessageResponse;
import com.otoviser.backend.market.dto.NotificationResponse;
import com.otoviser.backend.market.service.BookingService;
import com.otoviser.backend.market.service.NotificationService;
import com.otoviser.backend.market.service.QuoteService;
import com.otoviser.backend.user.model.Role;
import com.otoviser.backend.vehiclemark.service.VehicleMarkService;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import java.time.Duration;
import com.otoviser.backend.security.AuthUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Shared by OtoViser customers and providers: notifications and the messages on a booking. */
@RestController
@RequestMapping("/api/v1/inbox")
@RequiredArgsConstructor
public class InboxController {

    private final NotificationService notificationService;
    private final BookingService bookingService;
    private final PushService pushService;
    private final QuoteService quoteService;
    private final com.otoviser.backend.market.service.InquiryService inquiryService;

    @GetMapping("/notifications")
    public List<NotificationResponse> notifications(@AuthenticationPrincipal AuthUser user) {
        return notificationService.list(user.id());
    }

    @GetMapping("/notifications/unread-count")
    public Map<String, Long> unreadCount(@AuthenticationPrincipal AuthUser user) {
        return Map.of("count", notificationService.unreadCount(user.id()));
    }

    @PutMapping("/notifications/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markAllRead(@AuthenticationPrincipal AuthUser user) {
        notificationService.markAllRead(user.id());
    }

    /** The app calls this after sign-in and whenever Firebase hands it a new token. */
    @PutMapping("/devices")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void registerDevice(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody DeviceRequest request) {
        pushService.register(user.id(), request.token(), request.platform());
    }

    /** Called on sign-out, so the phone stops getting this account's notifications. */
    @PostMapping("/devices/remove")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeDevice(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody DeviceRequest request) {
        pushService.unregister(user.id(), request.token());
    }

    public record DeviceRequest(
            @NotBlank @Size(max = 255) String token,
            @NotBlank @Pattern(regexp = "ANDROID|IOS") String platform) {
    }

    @GetMapping("/conversations")
    public List<ConversationResponse> conversations(@AuthenticationPrincipal AuthUser user,
                                                    @RequestParam(required = false) String q) {
        // Booking conversations and "Soru sor" threads in one list, newest first.
        return java.util.stream.Stream.concat(bookingService.conversations(user.id(), q).stream(),
                        inquiryService.conversations(user.id(), q).stream())
                .sorted(java.util.Comparator.comparing(ConversationResponse::lastAt).reversed())
                .toList();
    }

    @GetMapping("/conversations/unread-count")
    public Map<String, Long> unreadMessages(@AuthenticationPrincipal AuthUser user) {
        return Map.of("count", bookingService.unreadMessages(user.id()) + inquiryService.unreadMessages(user.id()));
    }

    /** Photos are served through the API, behind the login, like the workshop's vehicle photos. */
    @GetMapping("/bookings/{id}/photos/{photoId}")
    public ResponseEntity<byte[]> bookingPhoto(@AuthenticationPrincipal AuthUser user, @PathVariable Long id, @PathVariable Long photoId) {
        return image(bookingService.photo(user.id(), id, photoId));
    }

    @GetMapping("/quotes/{id}/photos/{photoId}")
    public ResponseEntity<byte[]> quotePhoto(@AuthenticationPrincipal AuthUser user, @PathVariable Long id, @PathVariable Long photoId) {
        return image(quoteService.photo(user.id(), user.role() == Role.PROVIDER, id, photoId));
    }

    private static ResponseEntity<byte[]> image(VehicleMarkService.StoredPhoto photo) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePrivate().immutable())
                .body(photo.bytes());
    }

    /** "Soru sor": the customer's thread with a business, created on first use. Customers only. */
    @PostMapping("/businesses/{businessId}/inquiry")
    public com.otoviser.backend.market.service.InquiryService.Opened openInquiry(@AuthenticationPrincipal AuthUser user, @PathVariable Long businessId) {
        if (user.role() != Role.CUSTOMER) {
            throw new com.otoviser.backend.common.exception.ApiException(com.otoviser.backend.common.exception.ErrorCode.ACCESS_DENIED);
        }
        return inquiryService.open(user.id(), businessId);
    }

    @GetMapping("/inquiries/{id}/messages")
    public List<MessageResponse> inquiryMessages(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return inquiryService.messages(user.id(), id);
    }

    @PostMapping("/inquiries/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse sendInquiryMessage(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                              @Valid @RequestBody MessageRequest request) {
        return inquiryService.send(user.id(), id, request.body());
    }

    @GetMapping("/bookings/{id}/messages")
    public List<MessageResponse> messages(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return bookingService.messages(user.id(), id);
    }

    @PostMapping("/bookings/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse send(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                @Valid @RequestBody MessageRequest request) {
        return bookingService.sendMessage(user.id(), id, request.body());
    }
}

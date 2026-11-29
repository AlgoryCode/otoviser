package com.otoviser.backend.auth.service;

import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.common.push.DeviceTokenRepository;
import com.otoviser.backend.common.storage.PhotoStorage;
import com.otoviser.backend.market.model.Booking;
import com.otoviser.backend.market.model.BookingStatus;
import com.otoviser.backend.market.model.Business;
import com.otoviser.backend.market.model.NotificationType;
import com.otoviser.backend.market.model.QuoteStatus;
import com.otoviser.backend.market.repository.BookingRepository;
import com.otoviser.backend.market.repository.BusinessRepository;
import com.otoviser.backend.market.repository.CampaignRepository;
import com.otoviser.backend.market.repository.CustomerVehicleRepository;
import com.otoviser.backend.market.repository.FavoriteRepository;
import com.otoviser.backend.market.repository.NotificationRepository;
import com.otoviser.backend.market.repository.QuoteRequestRepository;
import com.otoviser.backend.market.service.NotificationService;
import com.otoviser.backend.user.model.Role;
import com.otoviser.backend.user.model.User;
import com.otoviser.backend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * "Hesabımı sil" (KVKK, store rules): an OtoViser customer or provider deletes their own account.
 * <p>
 * The row stays so that the other side's history (bookings, messages, reviews) keeps working, but everything that
 * identifies the person is cleared: name, e-mail, phone and password; vehicles, favourites, notifications and devices
 * are removed. Open bookings and quote requests are cancelled. A provider's listing is taken down and its campaigns,
 * cover photo and tax certificate are removed. The e-mail address is free to sign up again afterwards.
 */
@Service
@RequiredArgsConstructor
public class AccountDeletionService {

    static final String DELETED_NAME = "Silinmiş kullanıcı";

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokens;
    private final BookingRepository bookings;
    private final BusinessRepository businesses;
    private final CampaignRepository campaigns;
    private final CustomerVehicleRepository vehicles;
    private final FavoriteRepository favorites;
    private final com.otoviser.backend.market.repository.CampaignMuteRepository campaignMutes;
    private final NotificationRepository notificationRepository;
    private final QuoteRequestRepository quotes;
    private final DeviceTokenRepository devices;
    private final NotificationService notifications;
    private final PhotoStorage storage;

    @Transactional
    public void delete(Long userId, String password) {
        User user = users.findById(userId).filter(u -> u.getDeletedAt() == null)
                .orElseThrow(() -> new ApiException(ErrorCode.AUTHENTICATION_REQUIRED));
        if (user.getRole() != Role.CUSTOMER && user.getRole() != Role.PROVIDER) {
            throw new ApiException(ErrorCode.ACCOUNT_DELETE_NOT_ALLOWED);
        }
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new ApiException(ErrorCode.PASSWORD_MISMATCH);
        }
        if (user.getRole() == Role.CUSTOMER) {
            clearCustomer(user);
        } else {
            businesses.findByOwnerId(user.getId()).ifPresent(this::closeBusiness);
        }
        favorites.deleteAllOfCustomer(user.getId());
        campaignMutes.deleteAllOfCustomer(user.getId());
        user.setCampaignConsent(null);
        notificationRepository.deleteAllOfUser(user.getId());
        devices.deleteAll(devices.findAllByUserId(user.getId()));
        refreshTokens.revokeAll(user.getId());
        anonymise(user);
    }

    private void clearCustomer(User user) {
        for (Booking booking : bookings.findAllByCustomerIdAndStatusIn(user.getId(), BookingStatus.ACTIVE)) {
            booking.setStatus(BookingStatus.CANCELLED);
            booking.setStatusNote("Müşteri hesabını sildi");
            notifications.notify(booking.getBusiness().getOwner().getId(), NotificationType.BOOKING_CANCELLED,
                    "Randevu iptal edildi", "%s · %s %s · müşteri hesabını sildi".formatted(
                            booking.getPlate(), booking.getDate(), booking.getStartTime()), booking.getId());
        }
        quotes.findAllByCustomerIdAndStatus(user.getId(), QuoteStatus.OPEN).forEach(q -> q.setStatus(QuoteStatus.CANCELLED));
        vehicles.deleteAll(vehicles.findAllByCustomerIdOrderByCreatedAtAsc(user.getId()));
    }

    private void closeBusiness(Business business) {
        for (Booking booking : bookings.findAllByBusinessIdAndStatusInOrderByDateAscStartTimeAsc(business.getId(), BookingStatus.ACTIVE)) {
            booking.setStatus(BookingStatus.CANCELLED);
            booking.setStatusNote("İşletme hizmet vermeyi bıraktı");
            notifications.notify(booking.getCustomer().getId(), NotificationType.BOOKING_CANCELLED,
                    "Randevunuz iptal edildi", business.getName() + " · işletme OtoViser'dan ayrıldı", booking.getId());
        }
        java.util.List<com.otoviser.backend.market.model.Campaign> own = campaigns.findAllByBusinessIdOrderByStartsOnDesc(business.getId());
        own.stream().map(com.otoviser.backend.market.model.Campaign::getPhotoKey).filter(java.util.Objects::nonNull)
                .forEach(storage::deleteQuietly);
        campaigns.deleteAll(own);
        business.setActive(false);
        String photo = business.getPhotoKey();
        String document = business.getDocumentKey();
        business.setPhotoKey(null);
        business.setPhotoContentType(null);
        business.setDocumentKey(null);
        business.setDocumentContentType(null);
        business.setPhone("-");
        if (photo != null) {
            storage.deleteQuietly(photo);
        }
        if (document != null) {
            storage.deleteQuietly(document);
        }
    }

    private void anonymise(User user) {
        user.setEmail("deleted-%d-%s@deleted.otoviser.invalid".formatted(user.getId(), UUID.randomUUID().toString().substring(0, 8)));
        user.setFullName(DELETED_NAME);
        user.setPhone(null);
        user.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setActive(false);
        user.setDeletedAt(Instant.now());
    }
}

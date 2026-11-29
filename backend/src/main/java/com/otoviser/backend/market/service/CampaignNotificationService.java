package com.otoviser.backend.market.service;

import com.otoviser.backend.common.exception.ResourceNotFoundException;
import com.otoviser.backend.common.schedule.SlotCalendar;
import com.otoviser.backend.market.dto.CampaignNotificationDtos.CampaignDetail;
import com.otoviser.backend.market.dto.CampaignNotificationDtos.Consent;
import com.otoviser.backend.market.dto.CampaignResponse;
import com.otoviser.backend.market.model.BookingStatus;
import com.otoviser.backend.market.model.Business;
import com.otoviser.backend.market.model.Campaign;
import com.otoviser.backend.market.model.CampaignMute;
import com.otoviser.backend.market.repository.BookingRepository;
import com.otoviser.backend.market.repository.BusinessCustomerRepository;
import com.otoviser.backend.market.repository.CampaignMuteRepository;
import com.otoviser.backend.market.repository.CampaignRepository;
import com.otoviser.backend.market.repository.FavoriteRepository;
import com.otoviser.backend.market.repository.NotificationRepository;
import com.otoviser.backend.user.model.Role;
import com.otoviser.backend.user.model.User;
import com.otoviser.backend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Campaign notifications. When a campaign starts, the customers who know the business hear about it: those who
 * saved it as a favourite, had a job done there, or are on its customer list. Only customers who said yes to campaign
 * notifications get them, never from a business they muted, at most one per business a week and two a day overall.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CampaignNotificationService {

    /** Per customer: one campaign notification per business a week, two a day overall. */
    static final Duration PER_BUSINESS = Duration.ofDays(7);
    static final Duration PER_DAY = Duration.ofDays(1);
    static final int DAILY_LIMIT = 2;

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("tr"));

    private final CampaignRepository campaigns;
    private final CampaignMuteRepository mutes;
    private final FavoriteRepository favorites;
    private final BookingRepository bookings;
    private final BusinessCustomerRepository businessCustomers;
    private final NotificationRepository notificationRepository;
    private final NotificationService notifications;
    private final UserRepository users;
    private final SlotCalendar slotCalendar;

    /** The campaign a notification points at; still shown after it ended, so an old notification does not fail. */
    public CampaignDetail detail(Long customerId, Long campaignId) {
        Campaign campaign = campaigns.findById(campaignId).filter(c -> c.getBusiness().isActive())
                .orElseThrow(() -> new ResourceNotFoundException("campaign"));
        boolean running = !slotCalendar.today().isBefore(campaign.getStartsOn()) && !slotCalendar.today().isAfter(campaign.getEndsOn());
        boolean muted = mutes.existsById(new CampaignMute.Key(customerId, campaign.getBusiness().getId()));
        return new CampaignDetail(CampaignResponse.from(campaign), running, !muted, user(customerId).getCampaignConsent());
    }

    /** "Bu işletmeden kampanya bildirimi alma" and back. */
    @Transactional
    public void setBusinessNotifications(Long customerId, Long businessId, boolean enabled) {
        CampaignMute.Key key = new CampaignMute.Key(customerId, businessId);
        if (enabled) {
            mutes.deleteById(key);
        } else if (!mutes.existsById(key)) {
            mutes.save(CampaignMute.builder().id(key).build());
        }
    }

    public Consent consent(Long customerId) {
        return new Consent(user(customerId).getCampaignConsent());
    }

    @Transactional
    public Consent setConsent(Long customerId, boolean enabled) {
        User user = user(customerId);
        user.setCampaignConsent(enabled);
        return new Consent(enabled);
    }

    /** Announces the campaigns that started and have not gone out yet. @return notifications sent */
    @Transactional
    public int sendDue() {
        Instant now = Instant.now();
        int sent = 0;
        for (Campaign campaign : campaigns.dueForNotification(slotCalendar.today())) {
            Business business = campaign.getBusiness();
            Set<Long> audience = new HashSet<>(favorites.customerIdsOf(business.getId()));
            audience.addAll(bookings.customerIdsWithStatus(business.getId(), BookingStatus.COMPLETED));
            audience.addAll(businessCustomers.userIdsOf(business.getId()));
            audience.removeAll(mutes.customerIdsOf(business.getId()));
            String title = business.getName();
            String body = (campaign.getDiscountPercent() == null ? "" : "%" + campaign.getDiscountPercent() + " · ")
                    + campaign.getTitle() + " · Son gün " + DAY.format(campaign.getEndsOn());
            int count = 0;
            for (User user : users.findAllById(audience)) {
                boolean reachable = user.getRole() == Role.CUSTOMER && user.isActive() && user.getDeletedAt() == null
                        && Boolean.TRUE.equals(user.getCampaignConsent());
                if (!reachable
                        || notificationRepository.countCampaignsOfBusinessSince(user.getId(), business.getId(), now.minus(PER_BUSINESS)) > 0
                        || notificationRepository.countCampaignsSince(user.getId(), now.minus(PER_DAY)) >= DAILY_LIMIT) {
                    continue;
                }
                notifications.notifyCampaign(user.getId(), title, body, campaign.getId());
                count++;
            }
            campaign.setNotifiedAt(now);
            campaign.setNotifiedCount(count);
            sent += count;
        }
        return sent;
    }

    private User user(Long id) {
        return users.findById(id).orElseThrow(() -> new ResourceNotFoundException("user"));
    }
}

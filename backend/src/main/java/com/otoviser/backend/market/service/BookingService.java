package com.otoviser.backend.market.service;

import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.common.exception.ResourceNotFoundException;
import com.otoviser.backend.common.schedule.SlotCalendar;
import com.otoviser.backend.market.dto.BookingRequest;
import com.otoviser.backend.market.dto.BookingResponse;
import com.otoviser.backend.market.dto.BookingStatusRequest;
import com.otoviser.backend.market.dto.ConversationResponse;
import com.otoviser.backend.market.dto.MessageResponse;
import com.otoviser.backend.market.dto.ReviewRequest;
import com.otoviser.backend.market.model.Booking;
import com.otoviser.backend.market.model.BookingMessage;
import com.otoviser.backend.market.model.BookingStatus;
import com.otoviser.backend.market.model.ConversationRead;
import com.otoviser.backend.market.model.MarketPhoto;
import com.otoviser.backend.market.model.Business;
import com.otoviser.backend.market.model.Campaign;
import com.otoviser.backend.market.model.BusinessStaff;
import com.otoviser.backend.market.dto.StaffDtos;
import com.otoviser.backend.market.model.NotificationType;
import com.otoviser.backend.market.model.Review;
import com.otoviser.backend.market.repository.BookingMessageRepository;
import com.otoviser.backend.market.repository.BookingRepository;
import com.otoviser.backend.market.repository.CampaignRepository;
import com.otoviser.backend.market.repository.ConversationReadRepository;
import com.otoviser.backend.market.repository.MarketPhotoRepository;
import com.otoviser.backend.market.repository.ReviewRepository;
import com.otoviser.backend.user.model.User;
import com.otoviser.backend.user.repository.UserRepository;
import com.otoviser.backend.vehicle.service.VehicleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BookingService {

    /** What the business may turn a booking into, from each open state. */
    private static final Map<BookingStatus, Set<BookingStatus>> PROVIDER_TRANSITIONS = Map.of(
            BookingStatus.REQUESTED, EnumSet.of(BookingStatus.CONFIRMED, BookingStatus.REJECTED),
            BookingStatus.CONFIRMED, EnumSet.of(BookingStatus.COMPLETED, BookingStatus.CANCELLED));

    private static final Locale TURKISH = Locale.forLanguageTag("tr");

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM EEEE", Locale.forLanguageTag("tr"));
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final BookingRepository bookingRepository;
    private final ReviewRepository reviewRepository;
    private final CampaignRepository campaignRepository;
    private final BookingMessageRepository messageRepository;
    private final ConversationReadRepository readRepository;
    private final UserRepository userRepository;
    private final BusinessService businessService;
    private final NotificationService notifications;
    private final SlotCalendar slotCalendar;
    private final MarketPhotoService photoService;
    private final MarketPhotoRepository photoRepository;
    private final CustomerVehicleService vehicleService;

    /** A customer asks for a slot; it holds the slot until the business answers. */
    @Transactional
    public BookingResponse create(Long customerId, BookingRequest request) {
        Business business = businessService.getActive(request.businessId());
        if (!business.getCategories().contains(request.category())) {
            throw new ApiException(ErrorCode.SERVICE_NOT_OFFERED);
        }
        if (businessService.isClosed(business, request.date())) {
            throw new ApiException(ErrorCode.APPOINTMENT_CLOSED_DAY);
        }
        if (!businessService.slotTimes(business).contains(request.startTime())) {
            throw new ApiException(ErrorCode.APPOINTMENT_INVALID_TIME);
        }
        if (!slotCalendar.isUpcoming(request.date(), request.startTime())) {
            throw new ApiException(ErrorCode.APPOINTMENT_IN_PAST);
        }
        String plate = VehicleService.normalizePlate(request.plate());
        List<Booking> sameDay = bookingRepository.findAllByBusinessIdAndDateAndStatusIn(
                business.getId(), request.date(), BookingStatus.ACTIVE);
        if (sameDay.stream().anyMatch(booking -> booking.getPlate().equals(plate))) {
            throw new ApiException(ErrorCode.APPOINTMENT_DUPLICATE);
        }
        List<Booking> inSlot = sameDay.stream().filter(booking -> booking.getStartTime().equals(request.startTime())).toList();
        List<BusinessStaff> staff = businessService.activeStaff(business.getId());
        if (inSlot.size() >= businessService.capacity(business, staff)) {
            throw new ApiException(ErrorCode.APPOINTMENT_SLOT_FULL);
        }
        BusinessStaff chosen = null;
        if (request.staffId() != null) {
            chosen = staff.stream().filter(s -> s.getId().equals(request.staffId())).findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("staff"));
            requireFree(inSlot, chosen, null);
        }
        Campaign campaign = request.campaignId() == null ? null : applicableCampaign(business, request);
        User customer = userRepository.getReferenceById(customerId);
        Booking booking = bookingRepository.save(Booking.builder()
                .business(business)
                .customer(customer)
                .category(request.category())
                .date(request.date())
                .startTime(request.startTime())
                .plate(plate)
                .vehicle(clean(request.vehicle()))
                .note(clean(request.note()))
                .status(BookingStatus.REQUESTED)
                .staff(chosen)
                .campaign(campaign)
                .campaignTitle(campaign == null ? null : campaign.getTitle())
                .campaignDiscount(campaign == null ? null : campaign.getDiscountPercent())
                .build());
        String campaignNote = campaign == null ? "" : " · Kampanya: " + campaign.getTitle();
        notifications.notify(business.getOwner().getId(), NotificationType.BOOKING_REQUESTED, "Yeni randevu talebi",
                "%s · %s · %s%s".formatted(customer.getFullName(), when(booking), plate, campaignNote), booking.getId());
        return toResponse(booking, null);
    }

    /**
     * The campaign must be this business's, still running, cover the booking date and, when it names a service,
     * be for the chosen one.
     */
    private Campaign applicableCampaign(Business business, BookingRequest request) {
        Campaign campaign = campaignRepository.findById(request.campaignId())
                .filter(c -> c.getBusiness().getId().equals(business.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("campaign"));
        boolean dateOk = !request.date().isBefore(campaign.getStartsOn()) && !request.date().isAfter(campaign.getEndsOn())
                && !campaign.getEndsOn().isBefore(slotCalendar.today());
        boolean serviceOk = campaign.getCategory() == null || campaign.getCategory() == request.category();
        if (!dateOk || !serviceOk) {
            throw new ApiException(ErrorCode.CAMPAIGN_NOT_APPLICABLE);
        }
        return campaign;
    }

    public List<BookingResponse> mine(Long customerId) {
        return toResponses(bookingRepository.findAllByCustomerIdOrderByDateDescStartTimeDesc(customerId));
    }

    /** The customer withdraws a booking that is still open and has not started yet. */
    @Transactional
    public BookingResponse cancel(Long customerId, Long id, String note) {
        Booking booking = getCustomersBooking(customerId, id);
        if (!booking.getStatus().isActive() || !slotCalendar.isUpcoming(booking.getDate(), booking.getStartTime())) {
            throw new ApiException(ErrorCode.APPOINTMENT_STATUS_INVALID);
        }
        booking.setStatus(BookingStatus.CANCELLED);
        booking.setStatusNote(clean(note));
        notifications.notify(booking.getBusiness().getOwner().getId(), NotificationType.BOOKING_CANCELLED,
                "Randevu iptal edildi", "%s · %s".formatted(booking.getCustomer().getFullName(), when(booking)), booking.getId());
        return toResponse(booking, null);
    }

    /** A completed booking can be rated once by its customer. */
    @Transactional
    public BookingResponse review(Long customerId, Long id, ReviewRequest request) {
        Booking booking = getCustomersBooking(customerId, id);
        if (booking.getStatus() != BookingStatus.COMPLETED) {
            throw new ApiException(ErrorCode.REVIEW_NOT_ALLOWED);
        }
        if (reviewRepository.existsByBookingId(id)) {
            throw new ApiException(ErrorCode.REVIEW_ALREADY_EXISTS);
        }
        reviewRepository.save(Review.builder()
                .booking(booking)
                .business(booking.getBusiness())
                .customer(booking.getCustomer())
                .rating(request.rating())
                .comment(clean(request.comment()))
                .build());
        notifications.notify(booking.getBusiness().getOwner().getId(), NotificationType.NEW_REVIEW, "Yeni değerlendirme",
                "%s %d yıldız verdi".formatted(booking.getCustomer().getFullName(), request.rating()), booking.getId());
        return toResponse(booking, request.rating());
    }

    /**
     * The business's bookings; open ones by default, soonest first. {@code query} matches the customer's name
     * (Turkish case rules) or the plate (spaces ignored); {@code from} and {@code to} bound the appointment day.
     */
    public List<BookingResponse> forBusiness(Long ownerId, Set<BookingStatus> statuses, String query, LocalDate from, LocalDate to) {
        Business business = businessService.getOwned(ownerId);
        Set<BookingStatus> filter = statuses == null || statuses.isEmpty() ? BookingStatus.ACTIVE : statuses;
        String text = StringUtils.hasText(query) ? query.trim().toLowerCase(TURKISH) : null;
        String plate = text == null ? null : VehicleService.normalizePlate(query);
        return toResponses(bookingRepository.findAllByBusinessIdAndStatusInOrderByDateAscStartTimeAsc(business.getId(), filter).stream()
                .filter(b -> from == null || !b.getDate().isBefore(from))
                .filter(b -> to == null || !b.getDate().isAfter(to))
                .filter(b -> text == null || b.getCustomer().getFullName().toLowerCase(TURKISH).contains(text)
                        || (!plate.isEmpty() && b.getPlate().contains(plate)))
                .toList());
    }

    @Transactional
    public BookingResponse changeStatus(Long ownerId, Long id, BookingStatusRequest request) {
        Business business = businessService.getOwned(ownerId);
        Booking booking = bookingRepository.findById(id)
                .filter(candidate -> candidate.getBusiness().getId().equals(business.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("booking"));
        if (!PROVIDER_TRANSITIONS.getOrDefault(booking.getStatus(), Set.of()).contains(request.status())) {
            throw new ApiException(ErrorCode.APPOINTMENT_STATUS_INVALID);
        }
        booking.setStatus(request.status());
        booking.setStatusNote(clean(request.note()));
        if (booking.getStatus() == BookingStatus.COMPLETED) {
            booking.setCompletedAt(java.time.Instant.now());
        }
        if (booking.getStatus() == BookingStatus.COMPLETED && booking.getCategory() == com.otoviser.backend.market.model.ServiceCategory.MAINTENANCE) {
            vehicleService.recordMaintenance(booking.getCustomer().getId(), booking.getPlate(), booking.getDate());
        }
        notifyCustomerOfStatus(booking);
        return toResponse(booking, null);
    }

    /** The owner gives an open booking to one of the technicians, or takes it off them ({@code staffId} null). */
    @Transactional
    public BookingResponse assignStaff(Long ownerId, Long id, Long staffId) {
        Business business = businessService.getOwned(ownerId);
        Booking booking = bookingRepository.findById(id)
                .filter(candidate -> candidate.getBusiness().getId().equals(business.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("booking"));
        if (!booking.getStatus().isActive()) {
            throw new ApiException(ErrorCode.APPOINTMENT_STATUS_INVALID);
        }
        if (staffId == null) {
            booking.setStaff(null);
            return toResponse(booking, null);
        }
        BusinessStaff staff = businessService.activeStaff(business.getId()).stream().filter(s -> s.getId().equals(staffId))
                .findFirst().orElseThrow(() -> new ResourceNotFoundException("staff"));
        List<Booking> inSlot = bookingRepository.findAllByBusinessIdAndDateAndStatusIn(business.getId(), booking.getDate(), BookingStatus.ACTIVE)
                .stream().filter(b -> b.getStartTime().equals(booking.getStartTime())).toList();
        requireFree(inSlot, staff, booking.getId());
        booking.setStaff(staff);
        return toResponse(booking, null);
    }

    /** One day of the business for the technician calendar. */
    public StaffDtos.CalendarResponse calendar(Long ownerId, LocalDate date) {
        Business business = businessService.getOwned(ownerId);
        List<BusinessStaff> active = businessService.activeStaff(business.getId());
        List<Booking> day = bookingRepository.findAllByBusinessIdAndDateAndStatusInOrderByStartTimeAsc(business.getId(), date,
                EnumSet.of(BookingStatus.REQUESTED, BookingStatus.CONFIRMED, BookingStatus.COMPLETED));
        java.util.LinkedHashMap<Long, BusinessStaff> staff = new java.util.LinkedHashMap<>();
        active.forEach(s -> staff.put(s.getId(), s));
        day.stream().map(Booking::getStaff).filter(java.util.Objects::nonNull).forEach(s -> staff.putIfAbsent(s.getId(), s));
        return new StaffDtos.CalendarResponse(date, businessService.isClosed(business, date), businessService.capacity(business, active),
                businessService.slotTimes(business), staff.values().stream().map(StaffDtos.StaffResponse::from).toList(),
                toResponses(day));
    }

    private static void requireFree(List<Booking> inSlot, BusinessStaff staff, Long exceptBookingId) {
        boolean busy = inSlot.stream().anyMatch(b -> !b.getId().equals(exceptBookingId)
                && b.getStaff() != null && b.getStaff().getId().equals(staff.getId()));
        if (busy) {
            throw new ApiException(ErrorCode.STAFF_BUSY);
        }
    }

    /** The customer adds a photo of the fault or damage while the booking is open. */
    @Transactional
    public BookingResponse addPhoto(Long customerId, Long id, byte[] bytes) {
        Booking booking = getCustomersBooking(customerId, id);
        if (!booking.getStatus().isActive()) {
            throw new ApiException(ErrorCode.APPOINTMENT_STATUS_INVALID);
        }
        photoService.addToBooking(id, bytes);
        return toResponse(booking, null);
    }

    /** Adds a photo (up to {@link MarketPhotoService#MAX_PHOTOS}) to the customer's own review of a booking. */
    @Transactional
    public BookingResponse addReviewPhoto(Long customerId, Long id, byte[] bytes) {
        Booking booking = getCustomersBooking(customerId, id);
        Review review = reviewRepository.findByBookingId(id)
                .orElseThrow(() -> new ApiException(ErrorCode.REVIEW_NOT_ALLOWED));
        photoService.addToReview(review.getId(), bytes);
        return toResponse(booking, review.getRating());
    }

    /**
     * Morning of the day: "Bugün randevunuz var", sent from 08:00 and at the latest about three hours before the start,
     * so an early booking is not announced after it began. Each booking gets it once.
     */
    @Transactional
    public int sendSameDayReminders() {
        java.time.LocalDateTime now = slotCalendar.now();
        LocalDate today = now.toLocalDate();
        int sent = 0;
        for (Booking booking : bookingRepository.findAllByDateAndStatusAndSameDayReminderSentFalse(today, BookingStatus.CONFIRMED)) {
            java.time.LocalDateTime start = today.atTime(booking.getStartTime());
            if (!now.isBefore(start)) {
                booking.setSameDayReminderSent(true);
                continue;
            }
            java.time.LocalDateTime earliest = today.atTime(8, 0);
            java.time.LocalDateTime threeHoursBefore = start.minusHours(3);
            java.time.LocalDateTime sendFrom = threeHoursBefore.isBefore(earliest) ? threeHoursBefore : earliest;
            if (now.isBefore(sendFrom)) {
                continue;
            }
            notifications.notify(booking.getCustomer().getId(), NotificationType.BOOKING_REMINDER,
                    "Bugün randevunuz var",
                    "%s · %s · %s".formatted(booking.getBusiness().getName(), booking.getStartTime().format(TIME), booking.getPlate()),
                    booking.getId());
            booking.setSameDayReminderSent(true);
            sent++;
        }
        return sent;
    }

    /** Both sides of a booking see its photos. */
    public com.otoviser.backend.vehiclemark.service.VehicleMarkService.StoredPhoto photo(Long userId, Long bookingId, Long photoId) {
        getParticipatingBooking(userId, bookingId);
        return photoService.read(photoId, bookingId, null);
    }

    /** Completed services of one of the customer's cars, newest first. */
    public List<BookingResponse> history(Long customerId, String plate) {
        return toResponses(bookingRepository.findAllByCustomerIdAndPlateAndStatusOrderByDateDesc(customerId, plate, BookingStatus.COMPLETED));
    }

    /** Both sides of a booking can read and write its messages; reading them marks them read. */
    @Transactional
    public List<MessageResponse> messages(Long userId, Long bookingId) {
        getParticipatingBooking(userId, bookingId);
        List<BookingMessage> messages = messageRepository.findAllByBookingIdOrderByCreatedAtAsc(bookingId);
        if (!messages.isEmpty()) {
            markRead(userId, bookingId, messages.getLast().getCreatedAt());
        }
        return messages.stream().map(message -> MessageResponse.from(message, userId)).toList();
    }

    /**
     * The Messages tab: every booking with messages the user takes part in, newest conversation first. With {@code query}
     * only the ones whose other side, plate or service matches, or that have a message containing it (Turkish case
     * rules; the plate ignores spaces).
     */
    public List<ConversationResponse> conversations(Long userId, String query) {
        List<Long> ids = messageRepository.conversationBookingIds(userId);
        if (ids.isEmpty()) {
            return List.of();
        }
        String text = StringUtils.hasText(query) ? query.trim().toLowerCase(TURKISH) : null;
        Map<Long, String> matches = new HashMap<>();
        if (text != null) {
            for (BookingMessage m : messageRepository.findAllByBookingIdInOrderByCreatedAtDesc(ids)) {
                if (!matches.containsKey(m.getBookingId()) && m.getBody().toLowerCase(TURKISH).contains(text)) {
                    matches.put(m.getBookingId(), snippet(m.getBody(), text));
                }
            }
        }
        String plateKey = text == null ? null : VehicleService.normalizePlate(text);
        Map<Long, BookingMessage> last = new HashMap<>();
        messageRepository.lastMessages(ids).forEach(message -> last.put(message.getBookingId(), message));
        Map<Long, Long> unread = new HashMap<>();
        messageRepository.unreadCounts(ids, userId).forEach(row -> unread.put((Long) row[0], ((Number) row[1]).longValue()));
        return bookingRepository.findAllById(ids).stream()
                .map(booking -> {
                    BookingMessage message = last.get(booking.getId());
                    boolean customer = booking.getCustomer().getId().equals(userId);
                    Business business = booking.getBusiness();
                    return new ConversationResponse(booking.getId(),
                            customer ? business.getName() : booking.getCustomer().getFullName(),
                            business.getId(), photoVersion(business), booking.getCategory(), booking.getDate(),
                            booking.getStartTime(), booking.getStatus(), booking.getPlate(), message.getBody(),
                            message.getSenderId().equals(userId), message.getCreatedAt(), unread.getOrDefault(booking.getId(), 0L),
                            matches.get(booking.getId()), null);
                })
                .filter(c -> text == null || c.match() != null
                        || c.counterpart().toLowerCase(TURKISH).contains(text)
                        || (!plateKey.isEmpty() && c.plate().contains(plateKey)))
                .sorted(java.util.Comparator.comparing(ConversationResponse::lastAt).reversed())
                .toList();
    }

    /** About 60 characters around the first hit, with "…" where cut. */
    static String snippet(String body, String lowerText) {
        String flat = body.replaceAll("\\s+", " ").trim();
        int at = flat.toLowerCase(TURKISH).indexOf(lowerText);
        if (flat.length() <= 70 || at < 0) {
            return flat.length() <= 70 ? flat : flat.substring(0, 69) + "…";
        }
        int from = Math.max(0, at - 25);
        int to = Math.min(flat.length(), from + 70);
        return (from > 0 ? "…" : "") + flat.substring(from, to).trim() + (to < flat.length() ? "…" : "");
    }

    /** Unread messages across all conversations, for the tab badge. */
    public long unreadMessages(Long userId) {
        List<Long> ids = messageRepository.conversationBookingIds(userId);
        if (ids.isEmpty()) {
            return 0;
        }
        return messageRepository.unreadCounts(ids, userId).stream().mapToLong(row -> ((Number) row[1]).longValue()).sum();
    }

    private void markRead(Long userId, Long bookingId, java.time.Instant until) {
        ConversationRead.Key key = new ConversationRead.Key(bookingId, userId);
        ConversationRead read = readRepository.findById(key).orElseGet(() -> new ConversationRead(key, until));
        if (read.getLastReadAt().isBefore(until)) {
            read.setLastReadAt(until);
        }
        readRepository.save(read);
    }

    private static String photoVersion(Business business) {
        String key = business.getPhotoKey();
        return key == null ? null : key.substring(key.lastIndexOf('/') + 1, key.lastIndexOf('.'));
    }

    @Transactional
    public MessageResponse sendMessage(Long userId, Long bookingId, String body) {
        Booking booking = getParticipatingBooking(userId, bookingId);
        BookingMessage message = messageRepository.saveAndFlush(BookingMessage.builder()
                .bookingId(bookingId)
                .senderId(userId)
                .body(body.trim())
                .build());
        markRead(userId, bookingId, message.getCreatedAt());
        boolean fromCustomer = booking.getCustomer().getId().equals(userId);
        Long recipient = fromCustomer ? booking.getBusiness().getOwner().getId() : booking.getCustomer().getId();
        String sender = fromCustomer ? booking.getCustomer().getFullName() : booking.getBusiness().getName();
        notifications.notify(recipient, NotificationType.NEW_MESSAGE, "Yeni mesaj · " + sender, body.trim(), bookingId);
        return MessageResponse.from(message, userId);
    }

    /** Day-before reminders for confirmed bookings; run by {@link ReminderJob}. */
    @Transactional
    public int sendReminders() {
        LocalDate tomorrow = slotCalendar.today().plusDays(1);
        List<Booking> due = bookingRepository.findAllByDateAndStatusAndReminderSentFalse(tomorrow, BookingStatus.CONFIRMED);
        for (Booking booking : due) {
            notifications.notify(booking.getCustomer().getId(), NotificationType.BOOKING_REMINDER,
                    "Yarın randevunuz var",
                    "%s · %s · %s".formatted(booking.getBusiness().getName(), booking.getStartTime().format(TIME), booking.getPlate()),
                    booking.getId());
            booking.setReminderSent(true);
        }
        return due.size();
    }

    /** Hours after completion before the "Nasıldı?" reminder. */
    static final java.time.Duration REVIEW_REMINDER_AFTER = java.time.Duration.ofHours(3);

    /**
     * "Nasıldı?": a few hours after a job is done, one reminder to review it; none if it was reviewed already.
     * @return reminders sent
     */
    @Transactional
    public int sendReviewReminders() {
        java.time.Instant cutoff = java.time.Instant.now().minus(REVIEW_REMINDER_AFTER);
        int sent = 0;
        for (Booking booking : bookingRepository.findAllByStatusAndReviewReminderSentFalseAndCompletedAtBefore(BookingStatus.COMPLETED, cutoff)) {
            booking.setReviewReminderSent(true);
            if (reviewRepository.existsByBookingId(booking.getId()) || !booking.getCustomer().isActive()
                    || booking.getCustomer().getDeletedAt() != null) {
                continue;
            }
            notifications.notify(booking.getCustomer().getId(), NotificationType.REVIEW_REMINDER, "Nasıldı?",
                    "%s · %s · Değerlendirmeniz diğer araç sahiplerine yol gösterir".formatted(
                            booking.getBusiness().getName(), when(booking)), booking.getId());
            sent++;
        }
        return sent;
    }

    private void notifyCustomerOfStatus(Booking booking) {
        String business = booking.getBusiness().getName();
        String note = booking.getStatusNote() != null ? " · " + booking.getStatusNote() : "";
        switch (booking.getStatus()) {
            case CONFIRMED -> notifications.notify(booking.getCustomer().getId(), NotificationType.BOOKING_CONFIRMED,
                    "Randevunuz onaylandı", "%s · %s".formatted(business, when(booking)), booking.getId());
            case REJECTED -> notifications.notify(booking.getCustomer().getId(), NotificationType.BOOKING_REJECTED,
                    "Randevu talebiniz reddedildi", business + note, booking.getId());
            case CANCELLED -> notifications.notify(booking.getCustomer().getId(), NotificationType.BOOKING_CANCELLED,
                    "Randevunuz iptal edildi", business + note, booking.getId());
            case COMPLETED -> notifications.notify(booking.getCustomer().getId(), NotificationType.BOOKING_COMPLETED,
                    "Hizmet tamamlandı", business + " · Deneyiminizi değerlendirin", booking.getId());
            default -> {
            }
        }
    }

    private Booking getCustomersBooking(Long customerId, Long id) {
        return bookingRepository.findById(id)
                .filter(candidate -> candidate.getCustomer().getId().equals(customerId))
                .orElseThrow(() -> new ResourceNotFoundException("booking"));
    }

    private Booking getParticipatingBooking(Long userId, Long id) {
        return bookingRepository.findById(id)
                .filter(b -> b.getCustomer().getId().equals(userId) || b.getBusiness().getOwner().getId().equals(userId))
                .orElseThrow(() -> new ResourceNotFoundException("booking"));
    }

    private List<BookingResponse> toResponses(List<Booking> bookings) {
        Map<Long, Integer> ratings = new HashMap<>();
        Map<Long, List<Long>> photos = new HashMap<>();
        if (!bookings.isEmpty()) {
            List<Long> ids = bookings.stream().map(Booking::getId).toList();
            for (Object[] row : reviewRepository.ratingsForBookings(ids)) {
                ratings.put((Long) row[0], ((Number) row[1]).intValue());
            }
            photoRepository.findAllByBookingIdIn(ids).stream()
                    .sorted(java.util.Comparator.comparing(MarketPhoto::getId))
                    .forEach(p -> photos.computeIfAbsent(p.getBookingId(), k -> new java.util.ArrayList<>()).add(p.getId()));
        }
        return bookings.stream()
                .map(booking -> response(booking, ratings.get(booking.getId()), photos.getOrDefault(booking.getId(), List.of())))
                .toList();
    }

    /** Responses with ratings and photos, for other services (e.g. a customer's history at a business). */
    public List<BookingResponse> responses(List<Booking> bookings) {
        return toResponses(bookings);
    }

    private BookingResponse toResponse(Booking booking, Integer rating) {
        return response(booking, rating, booking.getId() == null ? List.of() : photoService.ofBooking(booking.getId()));
    }

    private BookingResponse response(Booking booking, Integer rating, List<Long> photoIds) {
        LocalTime end = booking.getStartTime().plus(slotCalendar.slotLength());
        return BookingResponse.from(booking, end, rating, photoIds);
    }

    private static String when(Booking booking) {
        return booking.getDate().format(DAY) + " " + booking.getStartTime().format(TIME);
    }

    private static String clean(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}

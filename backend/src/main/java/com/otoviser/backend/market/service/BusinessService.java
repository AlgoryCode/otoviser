package com.otoviser.backend.market.service;

import com.otoviser.backend.appointment.dto.SlotsResponse;
import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.common.exception.ResourceNotFoundException;
import com.otoviser.backend.common.schedule.SlotCalendar;
import com.otoviser.backend.common.storage.ImageType;
import com.otoviser.backend.common.storage.PhotoStorage;
import com.otoviser.backend.common.storage.StorageProperties;
import com.otoviser.backend.market.dto.BusinessRequest;
import com.otoviser.backend.market.dto.BusinessResponse;
import java.util.Comparator;
import com.otoviser.backend.market.dto.BusinessSearch;
import com.otoviser.backend.market.dto.PriceDto;
import com.otoviser.backend.market.dto.ReviewResponse;
import com.otoviser.backend.market.model.Booking;
import com.otoviser.backend.market.model.BookingStatus;
import com.otoviser.backend.market.model.Business;
import com.otoviser.backend.market.model.BusinessStaff;
import com.otoviser.backend.market.model.Favorite;
import com.otoviser.backend.market.model.PriceRange;
import com.otoviser.backend.market.model.Review;
import com.otoviser.backend.market.model.ServiceCategory;
import com.otoviser.backend.market.model.VerificationStatus;
import com.otoviser.backend.market.repository.BookingRepository;
import com.otoviser.backend.market.repository.BusinessRepository;
import com.otoviser.backend.market.repository.FavoriteRepository;
import com.otoviser.backend.market.repository.ReviewRepository;
import com.otoviser.backend.user.model.User;
import com.otoviser.backend.vehiclemark.service.VehicleMarkService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BusinessService {

    private static final Locale TURKISH = Locale.forLanguageTag("tr");

    private final BusinessRepository businessRepository;
    private final BookingRepository bookingRepository;
    private final ReviewRepository reviewRepository;
    private final com.otoviser.backend.market.repository.BusinessStaffRepository staffRepository;
    private final FavoriteRepository favoriteRepository;
    private final SlotCalendar slotCalendar;
    private final PhotoStorage storage;
    private final StorageProperties storageProperties;
    private final MarketPhotoService photoService;

    /**
     * Active businesses, optionally narrowed to a category, a city, a name or district query and the caller's
     * favourites. Matching is done in memory with Turkish case rules ("İ"/"ı"), which the database's
     * {@code lower()} gets wrong.
     *
     * @param viewerId the customer asking, for the favourite flags; {@code null} for a provider
     */
    public List<BusinessResponse> search(Long viewerId, BusinessSearch search) {
        String cityKey = key(search.city());
        String queryKey = key(search.query());
        Set<ServiceCategory> categories = search.categories() == null ? Set.of() : search.categories();
        Set<Long> favorites = favoritesOf(viewerId);
        LocalDateTime now = slotCalendar.now();
        boolean priceFilter = search.minPrice() != null || search.maxPrice() != null;
        List<Business> matches = businessRepository.findAllByActiveTrueAndOwnerEmailVerifiedTrueOrderByNameAsc().stream()
                .filter(business -> !search.favoritesOnly() || favorites.contains(business.getId()))
                .filter(business -> categories.isEmpty() || business.getCategories().stream().anyMatch(categories::contains))
                .filter(business -> cityKey == null || key(business.getCity()).equals(cityKey))
                .filter(business -> queryKey == null
                        || key(business.getName()).contains(queryKey)
                        || key(business.getDistrict()).contains(queryKey))
                .filter(business -> !search.openNow() || isOpen(business, now))
                .filter(business -> !search.verifiedOnly() || business.getVerificationStatus() == VerificationStatus.VERIFIED)
                .filter(business -> !priceFilter || relevantPrices(business, categories).stream().anyMatch(p ->
                        (search.maxPrice() == null || p.min() <= search.maxPrice())
                                && (search.minPrice() == null || (p.max() == null ? p.min() : p.max()) >= search.minPrice())))
                .toList();
        Map<Long, Double> distances = new HashMap<>();
        if (search.hasPosition()) {
            matches.stream().filter(b -> b.getLatitude() != null && b.getLongitude() != null).forEach(b -> distances.put(b.getId(),
                    distanceKm(search.latitude(), search.longitude(), b.getLatitude(), b.getLongitude())));
        }
        Map<Long, BusinessResponse.Rating> ratings = ratings(matches.stream().map(Business::getId).toList());
        boolean desc = search.descending();
        // The key's own direction flips; a missing key stays last either way.
        Comparator<Double> doubles = Comparator.nullsLast(desc ? Comparator.<Double>reverseOrder() : Comparator.<Double>naturalOrder());
        Comparator<Integer> ints = Comparator.nullsLast(desc ? Comparator.<Integer>reverseOrder() : Comparator.<Integer>naturalOrder());
        BusinessSearch.Sort sort = search.sort() == null ? BusinessSearch.Sort.NAME : search.sort();
        Comparator<Business> order = switch (sort) {
            case NAME -> Comparator.comparing(b -> 0);
            case RATING -> Comparator.comparing((Business b) -> ratings.getOrDefault(b.getId(), BusinessResponse.Rating.NONE).average(), doubles)
                    .thenComparing(b -> ratings.getOrDefault(b.getId(), BusinessResponse.Rating.NONE).count(), Comparator.reverseOrder());
            case PRICE -> Comparator.comparing((Business b) -> relevantPrices(b, categories).stream()
                    .map(PriceRange::min).min(Integer::compare).orElse(null), ints);
            case DISTANCE -> Comparator.comparing((Business b) -> distances.get(b.getId()), doubles);
        };
        // Stable sort: equal ones keep the name order. Z→A is the A→Z list turned round.
        List<Business> ordered = new java.util.ArrayList<>(matches.stream().sorted(order).toList());
        if (sort == BusinessSearch.Sort.NAME && desc) java.util.Collections.reverse(ordered);
        Map<Long, LocalDateTime> nextFree = nextFreeSlots(ordered);
        return ordered.stream()
                .map(business -> BusinessResponse.from(business, ratings.getOrDefault(business.getId(), BusinessResponse.Rating.NONE),
                        isOpen(business, now), favorites.contains(business.getId()), false, distances.get(business.getId()))
                        .withNextFreeSlot(nextFree.get(business.getId())))
                .toList();
    }

    /** Prices of the chosen services, or of all services when none is chosen. */
    private static List<PriceRange> relevantPrices(Business business, Set<ServiceCategory> categories) {
        return business.getPrices().entrySet().stream()
                .filter(e -> categories.isEmpty() || categories.contains(e.getKey()))
                .map(Map.Entry::getValue).toList();
    }

    /** Great-circle distance, rounded to 100 m. */
    static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double km = 6371.0 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return Math.round(km * 10) / 10.0;
    }

    /** The owner pins the listing on the map, usually from the phone while at the shop. */
    @Transactional
    public BusinessResponse setLocation(Long ownerId, double latitude, double longitude) {
        Business business = getOwned(ownerId);
        business.setLatitude(latitude);
        business.setLongitude(longitude);
        return view(business);
    }

    @Transactional
    public BusinessResponse removeLocation(Long ownerId) {
        Business business = getOwned(ownerId);
        business.setLatitude(null);
        business.setLongitude(null);
        return view(business);
    }

    public BusinessResponse get(Long viewerId, Long id) {
        Business business = getActive(id);
        return toResponses(List.of(business), favoritesOf(viewerId), false).getFirst()
                .withNextFreeSlot(nextFreeSlots(List.of(business)).get(id));
    }

    /** How far ahead "ilk müsait saat" looks. */
    static final int NEXT_FREE_DAYS = 14;

    /**
     * The first slot each business can still take within {@link #NEXT_FREE_DAYS} days, with the same rules as the
     * booking calendar (opening hours, days off, capacity, nothing in the past). Two queries for the whole list.
     */
    Map<Long, LocalDateTime> nextFreeSlots(List<Business> businesses) {
        Map<Long, LocalDateTime> result = new HashMap<>();
        if (businesses.isEmpty()) {
            return result;
        }
        List<Long> ids = businesses.stream().map(Business::getId).toList();
        LocalDate today = slotCalendar.today();
        LocalDate last = today.plusDays(NEXT_FREE_DAYS - 1);
        Map<Long, Map<LocalDate, Map<LocalTime, Long>>> taken = new HashMap<>();
        for (Booking booking : bookingRepository.findAllByBusinessIdInAndDateBetweenAndStatusIn(ids, today, last, BookingStatus.ACTIVE)) {
            taken.computeIfAbsent(booking.getBusiness().getId(), k -> new HashMap<>())
                    .computeIfAbsent(booking.getDate(), k -> new HashMap<>())
                    .merge(booking.getStartTime(), 1L, Long::sum);
        }
        Map<Long, Long> staffCount = new HashMap<>();
        staffRepository.findAllByBusinessIdInAndActiveTrue(ids)
                .forEach(staff -> staffCount.merge(staff.getBusiness().getId(), 1L, Long::sum));
        for (Business business : businesses) {
            long staff = staffCount.getOrDefault(business.getId(), 0L);
            long capacity = staff == 0 ? business.getSlotCapacity() : staff;
            List<LocalTime> times = slotTimes(business);
            Map<LocalDate, Map<LocalTime, Long>> byDay = taken.getOrDefault(business.getId(), Map.of());
            search:
            for (LocalDate day = today; !day.isAfter(last); day = day.plusDays(1)) {
                if (isClosed(business, day)) {
                    continue;
                }
                Map<LocalTime, Long> counts = byDay.getOrDefault(day, Map.of());
                for (LocalTime time : times) {
                    if (counts.getOrDefault(time, 0L) < capacity && slotCalendar.isUpcoming(day, time)) {
                        result.put(business.getId(), day.atTime(time));
                        break search;
                    }
                }
            }
        }
        return result;
    }

    /** How a business's reviews are listed: newest first (default), best or worst rating first. */
    public enum ReviewSort { NEWEST, HIGHEST, LOWEST }

    public List<ReviewResponse> reviews(Long businessId, ReviewSort sort) {
        getActive(businessId);
        List<Review> list = switch (sort == null ? ReviewSort.NEWEST : sort) {
            case NEWEST -> reviewRepository.findTop50ByBusinessIdAndHiddenFalseOrderByCreatedAtDesc(businessId);
            case HIGHEST -> reviewRepository.findTop50ByBusinessIdAndHiddenFalseOrderByRatingDescCreatedAtDesc(businessId);
            case LOWEST -> reviewRepository.findTop50ByBusinessIdAndHiddenFalseOrderByRatingAscCreatedAtDesc(businessId);
        };
        return withPhotos(list);
    }

    /** Reviews with their photo ids, loaded in one query. */
    public List<ReviewResponse> withPhotos(List<Review> list) {
        java.util.Map<Long, List<Long>> photos = photoService.ofReviews(list.stream().map(Review::getId).toList());
        return list.stream().map(r -> ReviewResponse.from(r, photos.get(r.getId()))).toList();
    }

    /** A review photo of an active business; reviews are visible to every signed-in customer and business. */
    public com.otoviser.backend.vehiclemark.service.VehicleMarkService.StoredPhoto reviewPhoto(Long businessId, Long reviewId, Long photoId) {
        getActive(businessId);
        Review review = reviewRepository.findById(reviewId)
                .filter(r -> r.getBusiness().getId().equals(businessId) && !r.isHidden())
                .orElseThrow(() -> new ResourceNotFoundException("review"));
        return photoService.readReviewPhoto(photoId, review.getId());
    }

    /**
     * Bookable slots of a business on one day, using its own hours, days off and capacity. With [staffId] a slot is
     * free only if that technician is not already booked into it.
     */
    public SlotsResponse slots(Long id, LocalDate date, Long staffId) {
        Business business = getActive(id);
        List<BusinessStaff> staff = activeStaff(id);
        if (staffId != null && staff.stream().noneMatch(s -> s.getId().equals(staffId))) {
            throw new ResourceNotFoundException("staff");
        }
        int capacity = capacity(business, staff);
        if (isClosed(business, date)) {
            return new SlotsResponse(date, true, capacity, List.of());
        }
        List<Booking> booked = bookingRepository.findAllByBusinessIdAndDateAndStatusIn(id, date, BookingStatus.ACTIVE);
        List<SlotsResponse.Slot> slots = slotTimes(business).stream().map(time -> {
            List<Booking> inSlot = booked.stream().filter(booking -> booking.getStartTime().equals(time)).toList();
            boolean staffFree = staffId == null
                    || inSlot.stream().noneMatch(b -> b.getStaff() != null && b.getStaff().getId().equals(staffId));
            return new SlotsResponse.Slot(time, inSlot.size(),
                    inSlot.size() < capacity && staffFree && slotCalendar.isUpcoming(date, time));
        }).toList();
        return new SlotsResponse(date, false, capacity, slots);
    }

    /** Vehicles a slot takes: one per active technician, or the owner's own figure while there are none. */
    public int capacity(Business business, List<BusinessStaff> activeStaff) {
        return activeStaff.isEmpty() ? business.getSlotCapacity() : activeStaff.size();
    }

    public List<BusinessStaff> activeStaff(Long businessId) {
        return staffRepository.findAllByBusinessIdAndActiveTrueOrderByNameAsc(businessId);
    }

    public List<LocalTime> slotTimes(Business business) {
        return slotCalendar.slotTimes(business.getOpeningTime(), business.getClosingTime());
    }

    public boolean isClosed(Business business, LocalDate date) {
        return business.closedDaySet().contains(date.getDayOfWeek());
    }

    @Transactional
    public void setFavorite(Long customerId, Long businessId, boolean favorite) {
        getActive(businessId);
        Favorite.Key key = new Favorite.Key(customerId, businessId);
        if (favorite && !favoriteRepository.existsById(key)) {
            favoriteRepository.save(Favorite.builder().id(key).build());
        } else if (!favorite) {
            favoriteRepository.deleteById(key);
        }
    }

    @Transactional
    public Business create(User owner, BusinessRequest request) {
        Business business = Business.builder().uuid(owner.getBusinessUuid()).owner(owner).build();
        apply(business, request);
        return businessRepository.save(business);
    }

    public BusinessResponse mine(Long ownerId) {
        return view(getOwned(ownerId));
    }

    @Transactional
    public BusinessResponse update(Long ownerId, BusinessRequest request) {
        Business business = getOwned(ownerId);
        apply(business, request);
        return view(business);
    }

    /** Replaces the owner's cover photo; the old file is removed once the new one is saved. */
    @Transactional
    public BusinessResponse setPhoto(Long ownerId, byte[] bytes) {
        Business business = getOwned(ownerId);
        if (bytes.length > storageProperties.maxFileSizeBytes()) {
            throw new ApiException(ErrorCode.PHOTO_TOO_LARGE);
        }
        ImageType type = ImageType.detect(bytes);
        if (type == null) {
            throw new ApiException(ErrorCode.PHOTO_INVALID);
        }
        String key = "businesses/%s/%s.%s".formatted(business.getUuid(), UUID.randomUUID(), type.extension());
        storage.put(key, bytes, type.contentType());
        String previous = business.getPhotoKey();
        business.setPhotoKey(key);
        business.setPhotoContentType(type.contentType());
        businessRepository.saveAndFlush(business);
        if (previous != null) {
            storage.deleteQuietly(previous);
        }
        return view(business);
    }

    @Transactional
    public BusinessResponse removePhoto(Long ownerId) {
        Business business = getOwned(ownerId);
        String previous = business.getPhotoKey();
        business.setPhotoKey(null);
        business.setPhotoContentType(null);
        if (previous != null) {
            storage.deleteQuietly(previous);
        }
        return view(business);
    }

    /**
     * The owner sends the tax certificate (image or PDF) for the "Onaylı işletme" badge. A new upload replaces the
     * old file and waits for review again, even if the business was already verified.
     */
    @Transactional
    public BusinessResponse setDocument(Long ownerId, byte[] bytes) {
        Business business = getOwned(ownerId);
        if (bytes.length > storageProperties.maxFileSizeBytes()) {
            throw new ApiException(ErrorCode.PHOTO_TOO_LARGE);
        }
        ImageType image = ImageType.detect(bytes);
        boolean pdf = image == null && isPdf(bytes);
        if (image == null && !pdf) {
            throw new ApiException(ErrorCode.DOCUMENT_INVALID);
        }
        String extension = pdf ? "pdf" : image.extension();
        String contentType = pdf ? "application/pdf" : image.contentType();
        String key = "businesses/%s/documents/%s.%s".formatted(business.getUuid(), UUID.randomUUID(), extension);
        storage.put(key, bytes, contentType);
        String previous = business.getDocumentKey();
        business.setDocumentKey(key);
        business.setDocumentContentType(contentType);
        business.setDocumentUploadedAt(java.time.Instant.now());
        business.setVerificationStatus(VerificationStatus.PENDING);
        business.setVerificationNote(null);
        business.setVerifiedAt(null);
        businessRepository.saveAndFlush(business);
        if (previous != null) {
            storage.deleteQuietly(previous);
        }
        return view(business);
    }

    /**
     * "Vergi numarasıyla başvur": the owner types the VKN (or TCKN) and tax office; the check digits are verified here and
     * OtoViser reviews the rest. A document sent earlier stays with the application.
     */
    @Transactional
    public BusinessResponse applyWithTaxNumber(Long ownerId, String taxNumber, String taxOffice) {
        Business business = getOwned(ownerId);
        String number = taxNumber.replaceAll("\\s", "");
        if (!TaxNumbers.isValid(number)) {
            throw new ApiException(ErrorCode.TAX_NUMBER_INVALID);
        }
        business.setTaxNumber(number);
        business.setTaxOffice(taxOffice.trim());
        business.setVerificationStatus(VerificationStatus.PENDING);
        business.setVerificationNote(null);
        business.setVerifiedAt(null);
        return view(business);
    }

    /** The uploaded tax certificate, for the admin panel. */
    public VehicleMarkService.StoredPhoto document(Business business) {
        if (business.getDocumentKey() == null) {
            throw new ResourceNotFoundException("document");
        }
        return new VehicleMarkService.StoredPhoto(storage.get(business.getDocumentKey()), business.getDocumentContentType());
    }

    /** The cover photo whether or not the listing is visible, for the admin panel. */
    public VehicleMarkService.StoredPhoto anyPhoto(Business business) {
        if (business.getPhotoKey() == null) {
            throw new ResourceNotFoundException("photo");
        }
        return new VehicleMarkService.StoredPhoto(storage.get(business.getPhotoKey()), business.getPhotoContentType());
    }

    private static boolean isPdf(byte[] b) {
        return b.length > 4 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F' && b[4] == '-';
    }

    public VehicleMarkService.StoredPhoto photo(Long id) {
        Business business = getActive(id);
        if (business.getPhotoKey() == null) {
            throw new ResourceNotFoundException("photo");
        }
        return new VehicleMarkService.StoredPhoto(storage.get(business.getPhotoKey()), business.getPhotoContentType());
    }

    public Business getOwned(Long ownerId) {
        return businessRepository.findByOwnerId(ownerId).orElseThrow(() -> new ResourceNotFoundException("business"));
    }

    /** A listed business: active, with a confirmed owner e-mail (a sign-up that never confirmed stays hidden). */
    public Business getActive(Long id) {
        return businessRepository.findById(id)
                .filter(b -> b.isActive() && b.getOwner().isEmailVerified())
                .orElseThrow(() -> new ResourceNotFoundException("business"));
    }

    /** The owner's own view, with the verification and suspension details. */
    private BusinessResponse view(Business business) {
        return toResponses(List.of(business), Set.of(), true).getFirst();
    }

    /** A platform admin's view: like the owner's. */
    public BusinessResponse adminView(Business business) {
        return view(business);
    }

    /** Adds review totals, the open-now flag and favourites; one query for all ratings. */
    private List<BusinessResponse> toResponses(List<Business> businesses, Set<Long> favorites, boolean ownerView) {
        Map<Long, BusinessResponse.Rating> ratings = ratings(businesses.stream().map(Business::getId).toList());
        LocalDateTime now = slotCalendar.now();
        return businesses.stream()
                .map(business -> BusinessResponse.from(business,
                        ratings.getOrDefault(business.getId(), BusinessResponse.Rating.NONE),
                        isOpen(business, now), favorites.contains(business.getId()), ownerView))
                .toList();
    }

    private Map<Long, BusinessResponse.Rating> ratings(Collection<Long> ids) {
        Map<Long, BusinessResponse.Rating> result = new HashMap<>();
        if (ids.isEmpty()) {
            return result;
        }
        for (Object[] row : reviewRepository.summarize(ids)) {
            result.put((Long) row[0], new BusinessResponse.Rating(((Number) row[1]).doubleValue(), ((Number) row[2]).longValue()));
        }
        return result;
    }

    private boolean isOpen(Business business, LocalDateTime now) {
        LocalTime time = now.toLocalTime();
        return !isClosed(business, now.toLocalDate())
                && !time.isBefore(business.getOpeningTime()) && time.isBefore(business.getClosingTime());
    }

    private Set<Long> favoritesOf(Long customerId) {
        return customerId == null ? Set.of() : favoriteRepository.businessIdsOf(customerId);
    }

    private void apply(Business business, BusinessRequest request) {
        business.setName(request.name().trim());
        business.setDescription(clean(request.description()));
        business.setPhone(request.phone().trim());
        business.setCity(request.city().trim());
        business.setDistrict(request.district().trim());
        business.setAddress(request.address().trim());
        business.getCategories().clear();
        business.getCategories().addAll(EnumSet.copyOf(request.categories()));
        if (request.slotCapacity() != null) {
            business.setSlotCapacity(request.slotCapacity());
        }
        LocalTime opening = request.openingTime() != null ? request.openingTime() : business.getOpeningTime();
        LocalTime closing = request.closingTime() != null ? request.closingTime() : business.getClosingTime();
        if (slotCalendar.slotTimes(opening, closing).isEmpty()) {
            throw new ApiException(ErrorCode.BUSINESS_HOURS_INVALID);
        }
        business.setOpeningTime(opening);
        business.setClosingTime(closing);
        if (request.closedDays() != null) {
            if (request.closedDays().size() >= 7) {
                throw new ApiException(ErrorCode.BUSINESS_HOURS_INVALID);
            }
            business.setClosedDaySet(request.closedDays());
        }
        if (request.prices() != null) {
            // A price only makes sense for a service the business offers.
            business.getPrices().clear();
            for (PriceDto price : request.prices()) {
                if (!business.getCategories().contains(price.category())) {
                    continue;
                }
                if (price.max() != null && price.max() < price.min()) {
                    throw new ApiException(ErrorCode.PRICE_RANGE_INVALID);
                }
                business.getPrices().put(price.category(), new PriceRange(price.min(), price.max()));
            }
        } else {
            business.getPrices().keySet().retainAll(business.getCategories());
        }
    }

    private static String key(String value) {
        return StringUtils.hasText(value) ? value.trim().toLowerCase(TURKISH) : null;
    }

    private static String clean(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}

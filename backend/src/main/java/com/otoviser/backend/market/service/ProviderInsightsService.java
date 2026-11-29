package com.otoviser.backend.market.service;

import com.otoviser.backend.common.exception.ResourceNotFoundException;
import com.otoviser.backend.common.schedule.SlotCalendar;
import com.otoviser.backend.market.dto.InsightDtos.Bucket;
import com.otoviser.backend.market.dto.InsightDtos.CampaignRow;
import com.otoviser.backend.market.dto.InsightDtos.Customers;
import com.otoviser.backend.market.dto.InsightDtos.DayLoad;
import com.otoviser.backend.market.dto.InsightDtos.Period;
import com.otoviser.backend.market.dto.InsightDtos.Ratings;
import com.otoviser.backend.market.dto.InsightDtos.Report;
import com.otoviser.backend.market.dto.InsightDtos.ServiceRow;
import com.otoviser.backend.market.dto.InsightDtos.StaffRow;
import com.otoviser.backend.market.dto.InsightDtos.Summary;
import com.otoviser.backend.market.dto.ReviewResponse;
import com.otoviser.backend.market.model.Booking;
import com.otoviser.backend.market.model.BookingStatus;
import com.otoviser.backend.market.model.Business;
import com.otoviser.backend.market.model.NotificationType;
import com.otoviser.backend.market.model.PriceRange;
import com.otoviser.backend.market.model.Review;
import com.otoviser.backend.market.model.ServiceCategory;
import com.otoviser.backend.market.repository.BookingRepository;
import com.otoviser.backend.market.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The owner's reports (bookings, estimated income, services, technicians, customers, ratings by period) and answers to reviews. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProviderInsightsService {

    private static final Set<BookingStatus> DROPPED = EnumSet.of(BookingStatus.REJECTED, BookingStatus.CANCELLED);

    private final BusinessService businessService;
    private final BookingRepository bookings;
    private final ReviewRepository reviews;
    private final NotificationService notifications;
    private final SlotCalendar slotCalendar;

    private static final Locale TURKISH = Locale.forLanguageTag("tr");
    private static final String[] DAYS = {"Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz"};

    /**
     * The owner's report for one period. {@code offset} 0 is the current period, 1 the one before, and so on.
     */
    public Report report(Long ownerId, Period period, int offset) {
        Business business = businessService.getOwned(ownerId);
        LocalDate today = slotCalendar.now().toLocalDate();
        LocalDate[] range = range(period, today, Math.max(0, offset));
        LocalDate[] before = range(period, today, Math.max(0, offset) + 1);
        LocalDate from = range[0];
        LocalDate to = range[1];

        // One query covers the previous period, this one and the upcoming open bookings.
        LocalDate loadTo = to.isAfter(today) ? to.plusYears(1) : today.plusYears(1);
        List<Booking> all = bookings.findAllByBusinessIdAndDateBetween(business.getId(), before[0], loadTo);
        List<Booking> inPeriod = within(all, from, to);

        List<Bucket> series = buckets(period, from, to).stream().map(b -> {
            List<Booking> list = within(inPeriod, b.from(), b.to());
            return new Bucket(b.label(), b.from(), b.to(), kept(list).size(), completed(list).size(),
                    completed(list).stream().mapToLong(x -> price(business, x.getCategory())).sum());
        }).toList();

        // Services.
        Map<ServiceCategory, List<Booking>> byCategory = new EnumMap<>(ServiceCategory.class);
        kept(inPeriod).forEach(b -> byCategory.computeIfAbsent(b.getCategory(), k -> new ArrayList<>()).add(b));
        int keptCount = kept(inPeriod).size();
        List<ServiceRow> services = byCategory.entrySet().stream()
                .map(e -> new ServiceRow(e.getKey(), e.getValue().size(), completed(e.getValue()).size(),
                        completed(e.getValue()).stream().mapToLong(b -> price(business, b.getCategory())).sum(),
                        (int) Math.round(e.getValue().size() * 100.0 / keptCount)))
                .sorted(Comparator.comparingInt(ServiceRow::bookings).reversed()).toList();

        // Technicians, including the ones with nothing this period, and the unassigned work.
        Map<Long, List<Booking>> byStaff = new LinkedHashMap<>();
        Map<Long, String> names = new LinkedHashMap<>();
        businessService.activeStaff(business.getId()).forEach(st -> {
            byStaff.put(st.getId(), new ArrayList<>());
            names.put(st.getId(), st.getName());
        });
        List<Booking> unassigned = new ArrayList<>();
        kept(inPeriod).forEach(b -> {
            if (b.getStaff() == null) {
                unassigned.add(b);
            } else {
                names.putIfAbsent(b.getStaff().getId(), b.getStaff().getName());
                byStaff.computeIfAbsent(b.getStaff().getId(), k -> new ArrayList<>()).add(b);
            }
        });
        List<StaffRow> staff = new ArrayList<>(byStaff.entrySet().stream()
                .map(e -> staffRow(business, e.getKey(), names.get(e.getKey()), e.getValue()))
                .sorted(Comparator.comparingInt(StaffRow::bookings).reversed()).toList());
        if (!staff.isEmpty() && !unassigned.isEmpty()) {
            staff.add(staffRow(business, null, "Atanmamış", unassigned));
        }

        // Customers: returning ones had a booking (not rejected or cancelled) before the period.
        Set<Long> customers = new java.util.HashSet<>();
        kept(inPeriod).forEach(b -> customers.add(b.getCustomer().getId()));
        Set<Long> earlier = customers.isEmpty() ? Set.of()
                : bookings.customersWithBookingBefore(business.getId(), from, customers, DROPPED);
        Customers customerStats = new Customers(customers.size(), earlier.size(), customers.size() - earlier.size());

        List<CampaignRow> campaigns = campaignRows(business, kept(inPeriod), earlier);

        Map<DayOfWeek, Integer> perDay = new EnumMap<>(DayOfWeek.class);
        kept(inPeriod).forEach(b -> perDay.merge(b.getDate().getDayOfWeek(), 1, Integer::sum));
        List<DayLoad> busiestDays = perDay.entrySet().stream()
                .sorted(Map.Entry.<DayOfWeek, Integer>comparingByValue().reversed())
                .map(e -> new DayLoad(e.getKey(), e.getValue())).toList();

        // Ratings: all time, and of the bookings dated in this period.
        List<Review> visible = reviews.findAllByBusinessIdAndHiddenFalse(business.getId());
        List<Integer> stars = new ArrayList<>(List.of(0, 0, 0, 0, 0));
        visible.forEach(r -> stars.set(r.getRating() - 1, stars.get(r.getRating() - 1) + 1));
        List<Review> ofPeriod = visible.stream()
                .filter(r -> !r.getBooking().getDate().isBefore(from) && !r.getBooking().getDate().isAfter(to)).toList();
        Ratings ratings = new Ratings(average(visible), visible.size(), stars, average(ofPeriod), ofPeriod.size(),
                visible.stream().filter(r -> r.getReply() == null).count());

        int upcoming = (int) all.stream().filter(b -> b.getStatus() == BookingStatus.CONFIRMED && !b.getDate().isBefore(today)).count();
        int pending = (int) all.stream().filter(b -> b.getStatus() == BookingStatus.REQUESTED && !b.getDate().isBefore(today)).count();

        return new Report(period, Math.max(0, offset), from, to, title(period, from, to),
                summary(business, inPeriod, today), summary(business, within(all, before[0], before[1]), today),
                series, services, staff, customerStats, busiestDays, ratings, pending, upcoming, campaigns);
    }

    private Summary summary(Business business, List<Booking> list, LocalDate today) {
        List<Booking> done = completed(list);
        long dropped = list.stream().filter(b -> DROPPED.contains(b.getStatus())).count();
        long finished = list.stream().filter(b -> !b.getDate().isAfter(today))
                .filter(b -> b.getStatus() == BookingStatus.COMPLETED || DROPPED.contains(b.getStatus())).count();
        long doneDue = done.stream().filter(b -> !b.getDate().isAfter(today)).count();
        return new Summary(kept(list).size(), done.size(), (int) dropped,
                done.stream().mapToLong(b -> price(business, b.getCategory())).sum(),
                (int) done.stream().filter(b -> price(business, b.getCategory()) == 0).count(),
                finished == 0 ? null : (int) Math.round(doneDue * 100.0 / finished));
    }

    private StaffRow staffRow(Business business, Long id, String name, List<Booking> list) {
        return new StaffRow(id, name, list.size(), completed(list).size(),
                completed(list).stream().mapToLong(b -> price(business, b.getCategory())).sum());
    }

    /** First and last day of the period {@code offset} periods back. */
    static LocalDate[] range(Period period, LocalDate today, int offset) {
        return switch (period) {
            case WEEK -> {
                LocalDate monday = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(offset);
                yield new LocalDate[]{monday, monday.plusDays(6)};
            }
            case MONTH -> {
                YearMonth month = YearMonth.from(today).minusMonths(offset);
                yield new LocalDate[]{month.atDay(1), month.atEndOfMonth()};
            }
            case QUARTER -> {
                YearMonth last = YearMonth.from(today).minusMonths(3L * offset);
                yield new LocalDate[]{last.minusMonths(2).atDay(1), last.atEndOfMonth()};
            }
            case YEAR -> {
                int year = today.getYear() - offset;
                yield new LocalDate[]{LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31)};
            }
        };
    }

    /** Days for a week, 7-day stretches for a month, months for a quarter or a year. */
    private static List<Bucket> buckets(Period period, LocalDate from, LocalDate to) {
        List<Bucket> list = new ArrayList<>();
        switch (period) {
            case WEEK -> {
                for (int i = 0; i < 7; i++) {
                    LocalDate day = from.plusDays(i);
                    list.add(new Bucket(DAYS[i], day, day, 0, 0, 0));
                }
            }
            case MONTH -> {
                for (LocalDate start = from; !start.isAfter(to); start = start.plusDays(7)) {
                    LocalDate end = start.plusDays(6).isAfter(to) ? to : start.plusDays(6);
                    list.add(new Bucket(start.getDayOfMonth() + "–" + end.getDayOfMonth(), start, end, 0, 0, 0));
                }
            }
            case QUARTER, YEAR -> {
                for (YearMonth m = YearMonth.from(from); !m.isAfter(YearMonth.from(to)); m = m.plusMonths(1)) {
                    list.add(new Bucket(m.getMonth().getDisplayName(TextStyle.SHORT, TURKISH), m.atDay(1), m.atEndOfMonth(), 0, 0, 0));
                }
            }
        }
        return list;
    }

    private static String title(Period period, LocalDate from, LocalDate to) {
        return switch (period) {
            case WEEK -> from.getMonth() == to.getMonth()
                    ? "%d–%d %s %d".formatted(from.getDayOfMonth(), to.getDayOfMonth(), monthName(to), to.getYear())
                    : "%d %s – %d %s %d".formatted(from.getDayOfMonth(), monthName(from), to.getDayOfMonth(), monthName(to), to.getYear());
            case MONTH -> monthName(from) + " " + from.getYear();
            case QUARTER -> monthName(from) + "–" + monthName(to) + " " + to.getYear();
            case YEAR -> String.valueOf(from.getYear());
        };
    }

    private static String monthName(LocalDate date) {
        String name = date.getMonth().getDisplayName(TextStyle.FULL_STANDALONE, TURKISH);
        return name.substring(0, 1).toUpperCase(TURKISH) + name.substring(1);
    }

    private static List<Booking> within(List<Booking> list, LocalDate from, LocalDate to) {
        return list.stream().filter(b -> !b.getDate().isBefore(from) && !b.getDate().isAfter(to)).toList();
    }

    private static List<Booking> kept(List<Booking> list) {
        return list.stream().filter(b -> !DROPPED.contains(b.getStatus())).toList();
    }

    private static List<Booking> completed(List<Booking> list) {
        return list.stream().filter(b -> b.getStatus() == BookingStatus.COMPLETED).toList();
    }

    private static Double average(List<Review> list) {
        return list.isEmpty() ? null : Math.round(list.stream().mapToInt(Review::getRating).average().orElse(0) * 10) / 10.0;
    }

    /** All visible reviews of the owner's business, newest first, with the answers. */
    public List<ReviewResponse> reviews(Long ownerId) {
        Business business = businessService.getOwned(ownerId);
        return businessService.withPhotos(reviews.findTop50ByBusinessIdAndHiddenFalseOrderByCreatedAtDesc(business.getId()));
    }

    /** Writes, changes or (blank) removes the business's public answer; the customer hears about a new answer. */
    @Transactional
    public ReviewResponse reply(Long ownerId, Long reviewId, String text) {
        Business business = businessService.getOwned(ownerId);
        Review review = reviews.findById(reviewId)
                .filter(r -> r.getBusiness().getId().equals(business.getId()) && !r.isHidden())
                .orElseThrow(() -> new ResourceNotFoundException("review"));
        boolean first = review.getReply() == null;
        if (StringUtils.hasText(text)) {
            review.setReply(text.trim());
            review.setRepliedAt(Instant.now());
            if (first) {
                notifications.notify(review.getCustomer().getId(), NotificationType.REVIEW_REPLY,
                        business.getName() + " değerlendirmenizi yanıtladı", truncate(text.trim(), 160), review.getBooking().getId());
            }
        } else {
            review.setReply(null);
            review.setRepliedAt(null);
        }
        return businessService.withPhotos(List.of(review)).getFirst();
    }

    /** Estimated price of one job: the single price, or the middle of the range; 0 when the service has no price. */
    /**
     * One row per campaign used in the period, most used first. A customer counts as new when they had no booking
     * before the period ({@code earlier}) and this is their first one in it.
     */
    private static List<CampaignRow> campaignRows(Business business, List<Booking> kept, Set<Long> earlier) {
        Map<Long, LocalDate> firstVisit = new java.util.HashMap<>();
        kept.forEach(b -> firstVisit.merge(b.getCustomer().getId(), b.getDate(), (a, c) -> a.isBefore(c) ? a : c));
        Map<String, List<Booking>> byCampaign = new LinkedHashMap<>();
        kept.stream().filter(b -> b.getCampaignTitle() != null).forEach(b -> byCampaign.computeIfAbsent(
                b.getCampaign() != null ? "id:" + b.getCampaign().getId() : "title:" + b.getCampaignTitle(),
                k -> new ArrayList<>()).add(b));
        return byCampaign.values().stream().map(list -> {
            Booking first = list.getFirst();
            Long id = first.getCampaign() == null ? null : first.getCampaign().getId();
            int newcomers = (int) list.stream().filter(b -> !earlier.contains(b.getCustomer().getId())
                    && firstVisit.get(b.getCustomer().getId()).equals(b.getDate()))
                    .map(b -> b.getCustomer().getId()).distinct().count();
            long revenue = completed(list).stream().mapToLong(b -> {
                long full = price(business, b.getCategory());
                int discount = b.getCampaignDiscount() == null ? 0 : b.getCampaignDiscount();
                return full * (100 - discount) / 100;
            }).sum();
            return new CampaignRow(id, first.getCampaignTitle(), first.getCampaignDiscount(), list.size(),
                    completed(list).size(), newcomers, revenue);
        }).sorted(Comparator.comparingInt(CampaignRow::bookings).reversed()).toList();
    }

    static long price(Business business, ServiceCategory category) {
        PriceRange range = business.getPrices().get(category);
        if (range == null) {
            return 0;
        }
        return range.max() == null ? range.min() : (range.min() + range.max()) / 2;
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max - 1) + "…";
    }
}

package com.otoviser.backend.market.dto;

import com.otoviser.backend.market.model.ServiceCategory;
import jakarta.validation.constraints.Size;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

/** The business owner's reports ("Raporlar" tab) and review replies. */
public final class InsightDtos {

    private InsightDtos() {
    }

    /** Report period; WEEK and MONTH are calendar weeks and months, QUARTER the last three calendar months. */
    public enum Period { WEEK, MONTH, QUARTER, YEAR }

    /**
     * Figures of one period. Bookings count by appointment date; rejected and cancelled ones are left out of
     * {@code bookings} and counted in {@code cancelled}.
     *
     * @param revenue           estimated income of completed bookings, from the business's prices (range midpoint)
     * @param unpricedCompleted completed bookings left out of the revenue because the service has no price
     * @param completionRate    completed / (completed + rejected + cancelled) among bookings already due, 0–100
     */
    public record Summary(int bookings, int completed, int cancelled, long revenue, int unpricedCompleted, Integer completionRate) {
    }

    /** One bar of the chart: a day (week report), a week (month report) or a month (quarter and year reports). */
    public record Bucket(String label, LocalDate from, LocalDate to, int bookings, int completed, long revenue) {
    }

    public record ServiceRow(ServiceCategory category, int bookings, int completed, long revenue, int percent) {
    }

    /** {@code staffId} null = bookings not assigned to a technician. */
    public record StaffRow(Long staffId, String name, int bookings, int completed, long revenue) {
    }

    /**
     * Bookings made with one campaign in the period.
     *
     * @param id           {@code null} once the campaign was deleted
     * @param newCustomers customers whose first booking at this business came through the campaign
     * @param revenue      estimated income of the completed ones, discount applied
     */
    public record CampaignRow(Long id, String title, Integer discountPercent, int bookings, int completed,
                              int newCustomers, long revenue) {
    }

    /** @param returning customers who had booked this business before the period */
    public record Customers(int total, int returning, int newcomers) {
    }

    public record DayLoad(DayOfWeek day, int count) {
    }

    /** @param stars count of 1..5 star reviews, index 0 = 1 star (all time) */
    public record Ratings(Double average, long count, List<Integer> stars, Double periodAverage, int periodCount, long unanswered) {
    }

    /**
     * @param title    "Kasım 2026", "3–9 Kasım 2026", "Eylül–Kasım 2026", "2026"
     * @param previous the same figures for the period before, for the change arrows
     * @param pending  requests waiting for an answer (today onwards)
     * @param upcoming confirmed bookings from today onwards
     */
    public record Report(Period period, int offset, LocalDate from, LocalDate to, String title, Summary summary, Summary previous,
                         List<Bucket> series, List<ServiceRow> services, List<StaffRow> staff, Customers customers,
                         List<DayLoad> busiestDays, Ratings ratings, int pending, int upcoming,
                         List<CampaignRow> campaigns) {
    }

    /** A blank reply removes the answer. */
    public record ReplyBody(@Size(max = 500, message = "{validation.reply.size}") String reply) {
    }
}

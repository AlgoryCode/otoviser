package com.otoviser.backend.market.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Sweep (every 15 minutes) for day-before and same-day booking reminders, upcoming inspections and maintenance; each is sent once. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReminderJob {

    private final BookingService bookingService;
    private final CustomerVehicleService vehicleService;
    private final com.otoviser.backend.common.schedule.SlotCalendar slotCalendar;

    @Scheduled(cron = "0 */15 * * * *", zone = "${app.time-zone:Europe/Istanbul}")
    public void run() {
        int bookings = bookingService.sendReminders() + bookingService.sendSameDayReminders();
        int inspections = vehicleService.sendInspectionReminders();
        int maintenance = vehicleService.sendMaintenanceReminders();
        // "Nasıldı?" only in the daytime; one completed in the evening is asked the next morning.
        int hour = slotCalendar.now().getHour();
        int reviews = hour >= 9 && hour < 21 ? bookingService.sendReviewReminders() : 0;
        if (reviews > 0) {
            log.info("Sent {} review reminders", reviews);
        }
        if (bookings + inspections + maintenance > 0) {
            log.info("Sent {} booking, {} inspection and {} maintenance reminders", bookings, inspections, maintenance);
        }
    }
}

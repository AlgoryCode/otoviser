package com.otoviser.backend.market.service;

import com.otoviser.backend.common.schedule.SlotCalendar;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Every quarter hour between 09:00 and 21:00, announces the campaigns that started (nobody is woken at night). */
@Slf4j
@Component
@RequiredArgsConstructor
public class CampaignNotificationJob {

    private final CampaignNotificationService service;
    private final SlotCalendar slotCalendar;

    @Scheduled(cron = "0 */15 * * * *", zone = "${app.time-zone:Europe/Istanbul}")
    public void run() {
        int hour = slotCalendar.now().getHour();
        if (hour < 9 || hour >= 21) {
            return;
        }
        int sent = service.sendDue();
        if (sent > 0) {
            log.info("Sent {} campaign notifications", sent);
        }
    }
}

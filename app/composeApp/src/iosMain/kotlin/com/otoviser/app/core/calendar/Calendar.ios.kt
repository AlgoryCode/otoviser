package com.otoviser.app.core.calendar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import platform.EventKit.EKAlarm
import platform.EventKit.EKEvent
import platform.EventKit.EKEventStore
import platform.EventKit.EKSpan
import platform.Foundation.NSDate
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/** EventKit with write-only access: saves the event with a reminder [CALENDAR_REMINDER_MINUTES] before it. */
@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
@Composable
actual fun rememberCalendarAdder(onResult: (message: String?) -> Unit): CalendarAdder {
    val currentOnResult by rememberUpdatedState(onResult)
    return remember {
        val store = EKEventStore()
        CalendarAdder { event ->
            store.requestWriteOnlyAccessToEventsWithCompletion { granted, _ ->
                dispatch_async(dispatch_get_main_queue()) {
                    if (!granted) {
                        currentOnResult("Takvim izni verilmedi. Ayarlar'dan açabilirsiniz.")
                        return@dispatch_async
                    }
                    val item = EKEvent.eventWithEventStore(store)
                    item.title = event.title
                    item.location = event.location
                    item.notes = event.notes
                    item.startDate = NSDate.dateWithTimeIntervalSince1970(event.startMillis / 1000.0)
                    item.endDate = NSDate.dateWithTimeIntervalSince1970(event.endMillis / 1000.0)
                    item.calendar = store.defaultCalendarForNewEvents
                    item.addAlarm(EKAlarm.alarmWithRelativeOffset(-CALENDAR_REMINDER_MINUTES * 60.0))
                    val saved = store.saveEvent(item, EKSpan.EKSpanThisEvent, null)
                    currentOnResult(if (saved) "Takvime eklendi · 2 saat önce hatırlatılacak" else "Takvime eklenemedi.")
                }
            }
        }
    }
}

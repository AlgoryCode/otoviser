package com.otoviser.app.core.calendar

import androidx.compose.runtime.Composable
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

/** An appointment for the phone's calendar. Times are the business's local time (Europe/Istanbul). */
data class CalendarEvent(
    val title: String,
    val start: LocalDateTime,
    val end: LocalDateTime,
    val location: String? = null,
    val notes: String? = null,
) {
    val startMillis: Long get() = start.toInstant(BusinessZone).toEpochMilliseconds()
    val endMillis: Long get() = end.toInstant(BusinessZone).toEpochMilliseconds()
}

/** Appointments are booked in Türkiye's time. */
val BusinessZone: TimeZone = TimeZone.of("Europe/Istanbul")

/** How long before the start the phone reminds, where the platform lets us set it. */
const val CALENDAR_REMINDER_MINUTES = 120

fun interface CalendarAdder {
    fun add(event: CalendarEvent)
}

/**
 * Puts an event into the phone's calendar. [onResult] gets a short Turkish note for the user ("Takvime eklendi"),
 * or an error ("Takvim izni verilmedi"); `null` when the platform shows its own screen and reports nothing.
 */
@Composable
expect fun rememberCalendarAdder(onResult: (message: String?) -> Unit): CalendarAdder

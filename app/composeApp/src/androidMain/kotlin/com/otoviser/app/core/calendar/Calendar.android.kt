package com.otoviser.app.core.calendar

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

/**
 * Opens the calendar app's "new event" screen filled in; no permission needed and the user saves it there. The
 * calendar app's own default reminder applies (Android does not let an insert intent set one).
 */
@Composable
actual fun rememberCalendarAdder(onResult: (message: String?) -> Unit): CalendarAdder {
    val context = LocalContext.current
    val currentOnResult by rememberUpdatedState(onResult)
    return remember(context) {
        CalendarAdder { event ->
            val intent = Intent(Intent.ACTION_INSERT)
                .setData(CalendarContract.Events.CONTENT_URI)
                .putExtra(CalendarContract.Events.TITLE, event.title)
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.startMillis)
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.endMillis)
                .putExtra(CalendarContract.Events.EVENT_LOCATION, event.location)
                .putExtra(CalendarContract.Events.DESCRIPTION, event.notes)
                .putExtra(CalendarContract.Events.EVENT_TIMEZONE, BusinessZone.id)
                .putExtra(CalendarContract.Events.HAS_ALARM, 1)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
                currentOnResult(null)
            } catch (_: ActivityNotFoundException) {
                currentOnResult("Telefonda takvim uygulaması bulunamadı.")
            }
        }
    }
}

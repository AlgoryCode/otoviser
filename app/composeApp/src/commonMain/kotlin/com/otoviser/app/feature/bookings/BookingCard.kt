package com.otoviser.app.feature.bookings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.otoviser.app.core.format.formatted
import com.otoviser.app.core.ui.AppCard
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.IconTile
import com.otoviser.app.core.ui.PlateLabel
import com.otoviser.app.core.ui.StatusChip
import com.otoviser.app.feature.market.BookingDto
import com.otoviser.app.feature.market.hhmm
import kotlinx.datetime.LocalDate

private val WeekdayNames = listOf("Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar")

/** "Cuma, 13 Kas 2026" */
fun LocalDate.withWeekday(): String = "${WeekdayNames[dayOfWeek.ordinal]}, ${formatted()}"

/**
 * One booking: date and time on the left, then who it is with (the business for a customer, the customer for a
 * business), the status and the service.
 */
@Composable
fun BookingCard(booking: BookingDto, forProvider: Boolean, onClick: () -> Unit) {
    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.widthIn(min = 56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(booking.startTime.hhmm(), style = MaterialTheme.typography.titleMedium)
                Text("${booking.date.day} ${ShortMonth[booking.date.month.ordinal]}", color = AppColors.Muted,
                    style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.width(10.dp))
            IconTile(booking.category.icon, booking.category.tone)
            Spacer(Modifier.width(12.dp))
            // The status sits on the name's row so the name and service keep the card's full width.
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (forProvider) booking.customer.fullName else booking.business.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusChip(booking.status.label, booking.status.tone)
                }
                Text(booking.category.label, color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PlateLabel(booking.plate)
                    booking.campaign?.let {
                        Spacer(Modifier.width(6.dp))
                        StatusChip(it.discountPercent?.let { d -> "%$d kampanya" } ?: "Kampanya", AppColors.Violet)
                    }
                }
            }
        }
    }
}

private val ShortMonth = listOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")

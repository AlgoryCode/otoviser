package com.otoviser.app.core.format

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.time.Clock
import kotlin.time.Instant

val MonthNames = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")
val MonthNamesShort = listOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")

/** Monday first, as on Turkish calendars. */
val WeekdayInitials = listOf("Pt", "Sa", "Ça", "Pe", "Cu", "Ct", "Pz")

fun today(): LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault())

/** "29 Eki 2026" */
fun LocalDate.formatted(): String = "$day ${MonthNamesShort[month.ordinal]} $year"

/** "29 Eki", or with the year when it is not the current one. */
fun LocalDate.formattedShort(): String =
    if (year == today().year) "$day ${MonthNamesShort[month.ordinal]}" else formatted()

/** "3 – 8 Kas" or "29 Eki – 2 Kas"; a single day collapses to one date. */
fun formatRange(start: LocalDate, end: LocalDate): String = when {
    start == end -> start.formattedShort()
    start.month == end.month && start.year == end.year -> "${start.day} – ${end.formattedShort()}"
    else -> "${start.formattedShort()} – ${end.formattedShort()}"
}

/** Day of a backend timestamp ("2026-11-03T09:12:00Z") in the phone's zone, e.g. "3 Kas". */
fun formatInstantDay(iso: String): String =
    runCatching { Instant.parse(iso).toLocalDateTime(TimeZone.currentSystemDefault()).date.formattedShort() }.getOrDefault("")

fun formatKm(km: Int): String = "${groupThousands(km.toLong())} km"

fun formatMoney(amount: Double): String {
    val sign = if (amount < 0) "-" else ""
    return "$sign₺${formatDecimal(abs(amount))}"
}

/** Whole lira for chart labels and tiles, e.g. `₺12.450`. */
fun formatMoneyShort(amount: Double): String {
    val sign = if (amount < 0) "-" else ""
    return "$sign₺${groupThousands(abs(amount).roundToLong())}"
}

/** Two fraction digits with Turkish separators, e.g. `1.750,50`. */
fun formatDecimal(value: Double): String {
    val hundredths = (value * 100).roundToLong()
    return "${groupThousands(hundredths / 100)},${(hundredths % 100).toInt().twoDigits()}"
}

/** Plain amount for editable fields: no grouping and no trailing ",00", e.g. `1750,5`. */
fun formatAmountInput(amount: Double): String {
    val hundredths = (amount * 100).roundToLong()
    val fraction = (hundredths % 100).toInt()
    return if (fraction == 0) "${hundredths / 100}" else "${hundredths / 100},${fraction.twoDigits().trimEnd('0')}"
}

/** Accepts both decimal separators so users can type either. */
fun parseAmount(input: String): Double? = input.trim().replace(',', '.').toDoubleOrNull()

/** Keeps only what can be part of an amount, at most 12 characters. */
fun amountInput(value: String): String = value.filter { it.isDigit() || it == ',' || it == '.' }.take(12)

val LocalDate.isSunday: Boolean get() = dayOfWeek == DayOfWeek.SUNDAY

private fun groupThousands(value: Long): String =
    value.toString().reversed().chunked(3).joinToString(".").reversed()

private fun Int.twoDigits(): String = toString().padStart(2, '0')

/** Lower-cases with Turkish rules ("İ"→"i", "I"→"ı"), so searches for "izmir" find "İzmir". */
fun String.turkishLowercase(): String = replace('İ', 'i').replace('I', 'ı').lowercase()

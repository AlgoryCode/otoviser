package com.otoviser.app.feature.market

import androidx.compose.ui.graphics.vector.ImageVector
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.core.ui.Tone
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.daysUntil
import com.otoviser.app.core.format.formattedShort
import kotlinx.serialization.Serializable

/** Service areas, in the same order and colours as the website. [phase] 1 is open now; later ones are coming. */
@Serializable
enum class ServiceCategory(val label: String, val icon: ImageVector, val tone: Tone, val phase: Int) {
    REPAIR("Oto tamir", AppIcons.Repair, AppColors.Violet, 1),
    INSPECTION("Muayene hazırlığı", AppIcons.Inspection, AppColors.Teal, 1),
    MAINTENANCE("Periyodik bakım", AppIcons.Maintenance, AppColors.Blue, 1),
    MOBILE_WASH("Seyyar oto yıkama", AppIcons.Wash, AppColors.Blue, 2),
    TYRE_BATTERY("Lastik ve akü", AppIcons.Tyre, AppColors.Amber, 2),
    ROADSIDE("Yol yardım ve çekici", AppIcons.Roadside, AppColors.Red, 1),
}

@Serializable
enum class BookingStatus(val label: String, val tone: Tone) {
    REQUESTED("Onay bekliyor", AppColors.Amber),
    CONFIRMED("Onaylandı", AppColors.Violet),
    REJECTED("Reddedildi", AppColors.Red),
    CANCELLED("İptal edildi", AppColors.Grey),
    COMPLETED("Tamamlandı", AppColors.Green);

    val isActive: Boolean get() = this == REQUESTED || this == CONFIRMED
}

@Serializable
data class BusinessDto(
    val id: Long,
    val name: String,
    val description: String? = null,
    val phone: String,
    val city: String,
    val district: String,
    val address: String,
    val categories: List<ServiceCategory> = emptyList(),
    val slotCapacity: Int = 1,
    val active: Boolean = true,
    /** Changes with every new cover photo; `null` when the business has none. */
    val photoVersion: String? = null,
    val prices: List<PriceDto> = emptyList(),
    val openingTime: LocalTime = LocalTime(9, 0),
    val closingTime: LocalTime = LocalTime(18, 0),
    val closedDays: List<DayOfWeek> = listOf(DayOfWeek.SUNDAY),
    /** `null` until the first review. */
    val ratingAverage: Double? = null,
    val ratingCount: Long = 0,
    val openNow: Boolean = false,
    val favorite: Boolean = false,
    /** Tax certificate approved by OtoViser: shows the "Onaylı işletme" badge. */
    val verified: Boolean = false,
    /** Only in the owner's own view. */
    val verification: VerificationStatus? = null,
    val verificationNote: String? = null,
    /** Set when OtoViser took the listing down; only in the owner's own view. */
    val suspendedReason: String? = null,
    /** Map position; `null` until the owner sets it. */
    val latitude: Double? = null,
    val longitude: Double? = null,
    /** From the customer, when the search sent their position. */
    val distanceKm: Double? = null,
    /** First bookable slot in the next two weeks ("Yarın 09:30 müsait"); `null` when none or not sent. */
    val nextFreeSlot: kotlinx.datetime.LocalDateTime? = null,
    /** Owner only: the tax number (VKN or TCKN) and office given for the badge. */
    val taxNumber: String? = null,
    val taxOffice: String? = null,
    val hasDocument: Boolean = false,
) {
    val location: String get() = "$district, $city"

    val hasPosition: Boolean get() = latitude != null && longitude != null

    /** "850 m", "2,3 km", "18 km". */
    val distanceLabel: String?
        get() = distanceKm?.let { km ->
            when {
                km < 1 -> "${(km * 1000).toInt() / 50 * 50} m"
                km < 10 -> km.toString().replace('.', ',') + " km"
                else -> "${kotlin.math.round(km).toInt()} km"
            }
        }

    /** Directions in the phone's maps app: by the pinned position, else by the address. */
    val mapsUrl: String
        get() = if (latitude != null && longitude != null) "https://www.google.com/maps/search/?api=1&query=$latitude,$longitude"
        else "https://www.google.com/maps/search/?api=1&query=" + "$name $address $district $city".replace(" ", "+")

    fun priceFor(category: ServiceCategory): PriceDto? = prices.firstOrNull { it.category == category }

    /** "Pzt–Cmt 09:00–18:00" style summary; days off are listed separately by [closedDaysLabel]. */
    val hoursLabel: String get() = "${openingTime.hhmm()}–${closingTime.hhmm()}"

    val closedDaysLabel: String?
        get() = closedDays.takeIf { it.isNotEmpty() }?.sortedBy { it.ordinal }?.joinToString(", ") { it.trName() }
}

@Serializable
data class PriceDto(val category: ServiceCategory, val min: Int, val max: Int? = null) {
    /** "1.500 ₺" or "1.500–3.000 ₺" */
    val label: String get() = if (max == null || max == min) "${groupDigits(min)} ₺" else "${groupDigits(min)}–${groupDigits(max)} ₺"
}

/** Thousands separated by dots, as written in Türkiye. */
fun groupDigits(value: Int): String = value.toString().reversed().chunked(3).joinToString(".").reversed()

fun DayOfWeek.trName(): String = listOf("Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar")[ordinal]

fun DayOfWeek.trShort(): String = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")[ordinal]

/** "4,8" */
fun Double.ratingLabel(): String {
    val tenths = kotlin.math.round(this * 10).toInt()
    return "${tenths / 10},${tenths % 10}"
}

/** Body of sign-up (business part) and of the owner's profile update. */
@Serializable
data class BusinessBody(
    val name: String,
    val description: String?,
    val phone: String,
    val city: String,
    val district: String,
    val address: String,
    val categories: List<ServiceCategory>,
    val slotCapacity: Int? = null,
    val prices: List<PriceDto>? = null,
    val openingTime: LocalTime? = null,
    val closingTime: LocalTime? = null,
    val closedDays: List<DayOfWeek>? = null,
)

@Serializable
data class SlotDto(val time: LocalTime, val booked: Int, val available: Boolean)

/** @param closed the business does not work that day (Sunday) */
@Serializable
data class SlotsDto(val date: LocalDate, val closed: Boolean, val capacity: Int, val slots: List<SlotDto>)

@Serializable
data class BookingBusinessRef(
    val id: Long,
    val name: String,
    val phone: String,
    val city: String,
    val district: String,
    val address: String,
)

@Serializable
data class BookingCustomerRef(val id: Long, val fullName: String, val phone: String? = null)

@Serializable
data class BookingDto(
    val id: Long,
    val business: BookingBusinessRef,
    val customer: BookingCustomerRef,
    val category: ServiceCategory,
    val date: LocalDate,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val plate: String,
    val vehicle: String? = null,
    val note: String? = null,
    val status: BookingStatus,
    val statusNote: String? = null,
    /** The customer's review score; `null` while not reviewed. */
    val rating: Int? = null,
    val photoIds: List<Long> = emptyList(),
    /** The technician doing the job; `null` while not assigned. */
    val staff: StaffRef? = null,
    val campaign: BookingCampaignRef? = null,
) {
    val canBeReviewed: Boolean get() = status == BookingStatus.COMPLETED && rating == null

    val timeRange: String get() = "${startTime.hhmm()} – ${endTime.hhmm()}"
}

@Serializable
data class BookingBody(
    val businessId: Long,
    val category: ServiceCategory,
    val date: LocalDate,
    val startTime: LocalTime,
    val plate: String,
    val vehicle: String?,
    val note: String?,
    val staffId: Long? = null,
    val campaignId: Long? = null,
)

@Serializable
data class BookingStatusBody(val status: BookingStatus, val note: String? = null)

@Serializable
data class NoteBody(val note: String? = null)

@Serializable
data class ReviewBody(val rating: Int, val comment: String?)

@Serializable
data class ReviewDto(
    val id: Long,
    val rating: Int,
    val comment: String? = null,
    val customerName: String,
    val category: ServiceCategory,
    val createdAt: String,
    /** The business's public answer. */
    val reply: String? = null,
    val repliedAt: String? = null,
    /** Photos the customer added; loaded from the business's review photo address. */
    val photoIds: List<Long> = emptyList(),
)

/** How a business's reviews are listed. */
enum class ReviewSort(val label: String) {
    NEWEST("En yeni"),
    HIGHEST("En yüksek puan"),
    LOWEST("En düşük puan"),
}

@Serializable
data class VehicleDto(
    val id: Long,
    val plate: String,
    val description: String? = null,
    val mileage: Int? = null,
    val inspectionDue: LocalDate? = null,
    val lastMaintenanceDate: LocalDate? = null,
    val lastMaintenanceKm: Int? = null,
    val maintenanceIntervalKm: Int = 15_000,
    val maintenanceIntervalMonths: Int = 12,
    val nextMaintenanceDate: LocalDate? = null,
    val nextMaintenanceKm: Int? = null,
)

@Serializable
data class VehicleBody(
    val plate: String,
    val description: String?,
    val mileage: Int?,
    val inspectionDue: LocalDate?,
    val lastMaintenanceDate: LocalDate? = null,
    val lastMaintenanceKm: Int? = null,
    val maintenanceIntervalKm: Int? = null,
    val maintenanceIntervalMonths: Int? = null,
)

@Serializable
data class MessageDto(val id: Long, val body: String, val mine: Boolean, val createdAt: String)

@Serializable
data class MessageBody(val body: String)

@Serializable
enum class NotificationType {
    BOOKING_REQUESTED, BOOKING_CONFIRMED, BOOKING_REJECTED, BOOKING_CANCELLED, BOOKING_COMPLETED,
    BOOKING_REMINDER, NEW_MESSAGE, NEW_REVIEW, INSPECTION_DUE,
    MAINTENANCE_DUE, NEW_QUOTE_REQUEST, NEW_OFFER, OFFER_ACCEPTED,
    VERIFICATION_APPROVED, VERIFICATION_REJECTED, ADMIN_NOTICE, REVIEW_REPLY, CAMPAIGN, REVIEW_REMINDER,
    /** A type this version does not know yet; shown with a neutral icon instead of failing the whole list. */
    UNKNOWN,
}

@Serializable
enum class VerificationStatus { NONE, PENDING, VERIFIED, REJECTED }

@Serializable
enum class ReportReason(val label: String, val forBusiness: Boolean, val forReview: Boolean) {
    FAKE_BUSINESS("Sahte işletme", true, false),
    WRONG_INFO("Yanlış bilgi (adres, telefon, fiyat)", true, false),
    FRAUD("Dolandırıcılık", true, false),
    INAPPROPRIATE("Uygunsuz ya da hakaret içeren", true, true),
    SPAM("Spam / gerçek olmayan değerlendirme", false, true),
    OTHER("Diğer", true, true),
}

@Serializable
data class ReportBody(val businessId: Long? = null, val reviewId: Long? = null, val reason: ReportReason, val description: String?)

@Serializable
data class NotificationDto(
    val id: Long,
    val type: NotificationType = NotificationType.UNKNOWN,
    val title: String,
    val body: String,
    val bookingId: Long? = null,
    val campaignId: Long? = null,
    val read: Boolean,
    val createdAt: String,
)

@Serializable
data class CountDto(val count: Long)

/** A row of the Messages tab; [counterpart] is the business for a customer and the customer for a business. */
@Serializable
data class ConversationDto(
    /** Set for a booking's chat; `null` for a "Soru sor" thread ([inquiryId]). */
    val bookingId: Long? = null,
    val counterpart: String,
    val businessId: Long,
    val businessPhotoVersion: String? = null,
    val category: ServiceCategory? = null,
    val date: LocalDate? = null,
    val startTime: LocalTime? = null,
    val status: BookingStatus? = null,
    val plate: String? = null,
    val lastMessage: String,
    val lastMine: Boolean,
    val lastAt: String,
    /** With a search: the matching message, shortened around the words. */
    val match: String? = null,
    val unread: Long,
    /** A question asked before booking ("Soru sor"), not tied to a booking. */
    val inquiryId: Long? = null,
) {
    /** Stable list key: bookings and questions have separate id ranges. */
    val key: String get() = inquiryId?.let { "q$it" } ?: "b$bookingId"
}

/** "Soru sor" opened: the thread to show. */
@Serializable
data class InquiryDto(val inquiryId: Long, val businessId: Long, val businessName: String)

private val WeekdayNames = listOf("Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar")

/** "Bugün 15:30", "Yarın 09:30", "Cuma 10:00" within a week, else "24 Kas 10:00". */
fun kotlinx.datetime.LocalDateTime.slotLabel(): String {
    val day = when (com.otoviser.app.core.format.today().daysUntil(date)) {
        0 -> "Bugün"
        1 -> "Yarın"
        in 2..6 -> WeekdayNames[date.dayOfWeek.ordinal]
        else -> date.formattedShort()
    }
    return "$day ${time.hhmm()}"
}

/** "09:30" */
fun LocalTime.hhmm(): String = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

/* ------------------------------------------------------------- Quotes */

@Serializable
enum class QuoteStatus(val label: String, val tone: Tone) {
    OPEN("Teklif bekleniyor", AppColors.Amber),
    ACCEPTED("Teklif kabul edildi", AppColors.Green),
    CANCELLED("İptal edildi", AppColors.Grey),
}

@Serializable
enum class OfferStatus(val label: String, val tone: Tone) {
    PENDING("Yanıt bekliyor", AppColors.Amber),
    ACCEPTED("Kabul edildi", AppColors.Green),
    DECLINED("Seçilmedi", AppColors.Grey),
}

@Serializable
data class OfferDto(
    val id: Long,
    val businessId: Long,
    val businessName: String,
    val businessLocation: String,
    val businessPhotoVersion: String? = null,
    val min: Int,
    val max: Int? = null,
    val note: String? = null,
    val status: OfferStatus,
) {
    val priceLabel: String get() = PriceDto(ServiceCategory.REPAIR, min, max).label
}

@Serializable
data class QuoteDto(
    val id: Long,
    val category: ServiceCategory,
    val city: String,
    val plate: String,
    val vehicle: String? = null,
    val description: String,
    val status: QuoteStatus,
    val createdAt: String,
    val photoIds: List<Long> = emptyList(),
    val offerCount: Int = 0,
    val acceptedOfferId: Long? = null,
    val offers: List<OfferDto> = emptyList(),
    val myOffer: OfferDto? = null,
    val customerName: String? = null,
) {
    val acceptedOffer: OfferDto? get() = offers.firstOrNull { it.id == acceptedOfferId }
}

@Serializable
data class QuoteBody(val category: ServiceCategory, val city: String, val plate: String, val vehicle: String?, val description: String)

@Serializable
data class OfferBody(val min: Int, val max: Int?, val note: String?)

/* ---------------------------------------------------------- Campaigns */

/** The campaign a booking was made with; [id] is `null` once the business deleted it. */
@Serializable
data class BookingCampaignRef(val id: Long? = null, val title: String, val discountPercent: Int? = null) {
    val label: String get() = discountPercent?.let { "%$it · $title" } ?: title
}

@Serializable
data class CampaignDto(
    val id: Long,
    val businessId: Long,
    val businessName: String,
    val businessLocation: String,
    val businessPhotoVersion: String? = null,
    val title: String,
    val description: String? = null,
    val category: ServiceCategory? = null,
    val discountPercent: Int? = null,
    val startsOn: LocalDate,
    val endsOn: LocalDate,
    val action: CampaignAction = CampaignAction.BOOK,
    val businessPhone: String? = null,
    /** The business's own list: how many customers were notified; `null` until it went out. */
    val notifiedCount: Int? = null,
    /** `null` = no image. */
    val photoVersion: String? = null,
)

/**
 * A campaign opened from a notification.
 * [notifications] is this business's switch, [consent] the general one (`null` = not asked yet).
 */
@Serializable
data class CampaignDetailDto(val campaign: CampaignDto, val running: Boolean, val notifications: Boolean, val consent: Boolean? = null)

@Serializable
data class ToggleBody(val enabled: Boolean)

@Serializable
data class ConsentDto(val enabled: Boolean? = null)

@Serializable
data class CampaignBody(
    val title: String,
    val description: String?,
    val category: ServiceCategory?,
    val discountPercent: Int?,
    val startsOn: LocalDate,
    val endsOn: LocalDate,
    val action: CampaignAction = CampaignAction.BOOK,
)

/** The button on a campaign card, chosen by the business. */
@Serializable
enum class CampaignAction(val label: String, val formLabel: String) {
    BOOK("Randevu al", "Randevu al"),
    CALL("Hemen ara", "İletişime geç (ara)"),
    NONE("", "Buton yok"),
}

// ---- Technicians (ustalar), calendar, panel ----

@Serializable
data class StaffRef(val id: Long, val name: String, val title: String? = null)

@Serializable
data class StaffDto(val id: Long, val name: String, val title: String? = null, val active: Boolean = true) {
    val label: String get() = if (title.isNullOrBlank()) name else "$name · $title"
}

@Serializable
data class StaffBody(val name: String, val title: String?)

@Serializable
data class AssignStaffBody(val staffId: Long?)

@Serializable
data class CalendarDto(
    val date: LocalDate,
    val closed: Boolean,
    val capacity: Int,
    val times: List<LocalTime>,
    val staff: List<StaffDto>,
    val bookings: List<BookingDto>,
)

@Serializable
enum class ReportPeriod(val label: String) { WEEK("Hafta"), MONTH("Ay"), QUARTER("3 Ay"), YEAR("Yıl") }

@Serializable
data class ReportSummaryDto(
    val bookings: Int = 0,
    val completed: Int = 0,
    val cancelled: Int = 0,
    val revenue: Long = 0,
    val unpricedCompleted: Int = 0,
    val completionRate: Int? = null,
)

@Serializable
data class ReportBucketDto(val label: String, val from: LocalDate, val to: LocalDate, val bookings: Int, val completed: Int, val revenue: Long)

@Serializable
data class ServiceRowDto(val category: ServiceCategory, val bookings: Int, val completed: Int, val revenue: Long, val percent: Int)

@Serializable
data class StaffRowDto(val staffId: Long? = null, val name: String, val bookings: Int, val completed: Int, val revenue: Long)

@Serializable
data class CustomersDto(val total: Int = 0, val returning: Int = 0, val newcomers: Int = 0)

@Serializable
data class DayLoadDto(val day: DayOfWeek, val count: Int)

@Serializable
data class RatingsDto(
    val average: Double? = null,
    val count: Long = 0,
    val stars: List<Int> = listOf(0, 0, 0, 0, 0),
    val periodAverage: Double? = null,
    val periodCount: Int = 0,
    val unanswered: Long = 0,
)

@Serializable
data class ReportDto(
    val period: ReportPeriod,
    val offset: Int = 0,
    val from: LocalDate,
    val to: LocalDate,
    val title: String,
    val summary: ReportSummaryDto,
    val previous: ReportSummaryDto,
    val series: List<ReportBucketDto> = emptyList(),
    val services: List<ServiceRowDto> = emptyList(),
    val staff: List<StaffRowDto> = emptyList(),
    val customers: CustomersDto = CustomersDto(),
    val busiestDays: List<DayLoadDto> = emptyList(),
    val ratings: RatingsDto = RatingsDto(),
    val pending: Int = 0,
    val upcoming: Int = 0,
    val campaigns: List<CampaignRowDto> = emptyList(),
)

/** [id] is `null` once the campaign was deleted. */
@Serializable
data class CampaignRowDto(
    val id: Long? = null,
    val title: String,
    val discountPercent: Int? = null,
    val bookings: Int,
    val completed: Int,
    val newCustomers: Int,
    val revenue: Long,
) {
    val label: String get() = discountPercent?.let { "%$it $title" } ?: title
}

@Serializable
data class ReplyBody(val reply: String?)

// ---- Müşterilerim ----

@Serializable
data class SavedCustomerDto(
    val id: Long,
    val fullName: String,
    val phone: String? = null,
    val plates: List<String> = emptyList(),
    val vehicle: String? = null,
    val note: String? = null,
    /** Saved from a booking, so tied to the customer's OtoViser account. */
    val linked: Boolean = false,
    val bookings: Int = 0,
    val lastVisit: LocalDate? = null,
)

@Serializable
data class SavedCustomerDetailDto(val customer: SavedCustomerDto, val history: List<BookingDto> = emptyList())

@Serializable
data class SavedCustomerBody(val fullName: String, val phone: String?, val plates: List<String>, val vehicle: String?, val note: String?)

/**
 * Plate as the server stores it: upper case, letters and digits only. Plate fields keep what was typed and use this
 * when checking and sending, because rewriting the text under the keyboard while typing drops letters.
 */
fun String.plateKey(): String = uppercase().filter(Char::isLetterOrDigit)

/** Plate fields open the keyboard in capitals. */
val PlateKeyboard = androidx.compose.foundation.text.KeyboardOptions(
    capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters,
    autoCorrectEnabled = false,
)

// ---- Keşfet search ----

enum class SortOption(val label: String) {
    NAME("Ada göre"), RATING("Puana göre"), PRICE("Fiyata göre"), DISTANCE("Yakınlığa göre"),
}

/** The orders offered in "Sırala": each field both ways; [group] heads the pair in the sheet, [short] is on the button. */
enum class SortChoice(val sort: SortOption, val descending: Boolean, val group: String, val label: String, val short: String) {
    NAME_ASC(SortOption.NAME, false, "Ada göre", "A'dan Z'ye", "A-Z"),
    NAME_DESC(SortOption.NAME, true, "Ada göre", "Z'den A'ya", "Z-A"),
    RATING_ASC(SortOption.RATING, false, "Puana göre", "Artan (en düşük puan önce)", "Puan ↑"),
    RATING_DESC(SortOption.RATING, true, "Puana göre", "Azalan (en yüksek puan önce)", "Puan ↓"),
    PRICE_ASC(SortOption.PRICE, false, "Fiyata göre", "Artan (en ucuz önce)", "Fiyat ↑"),
    PRICE_DESC(SortOption.PRICE, true, "Fiyata göre", "Azalan (en pahalı önce)", "Fiyat ↓"),
    DISTANCE_ASC(SortOption.DISTANCE, false, "Yakınlığa göre", "Artan (en yakın önce)", "Yakınlık ↑"),
    DISTANCE_DESC(SortOption.DISTANCE, true, "Yakınlığa göre", "Azalan (en uzak önce)", "Yakınlık ↓"),
}

/** Everything the filter sheet sets; the search box and position come separately. */
data class ExploreFilters(
    val categories: Set<ServiceCategory> = emptySet(),
    val city: String? = null,
    val openNow: Boolean = false,
    val verifiedOnly: Boolean = false,
    val minPrice: Int? = null,
    val maxPrice: Int? = null,
    val sort: SortOption = SortOption.NAME,
    /** The other way round: Z→A, highest rating, most expensive, farthest first. */
    val descending: Boolean = false,
) {
    val sortChoice: SortChoice get() = SortChoice.entries.first { it.sort == sort && it.descending == descending }

    /** Badges under the search bar (the sort order is not a filter). */
    val count: Int
        get() = categories.size + listOf(city != null, openNow, verifiedOnly, minPrice != null || maxPrice != null).count { it }

    val priceLabel: String?
        get() = when {
            minPrice != null && maxPrice != null -> "$minPrice–$maxPrice ₺"
            minPrice != null -> "$minPrice ₺ ve üzeri"
            maxPrice != null -> "$maxPrice ₺'ye kadar"
            else -> null
        }
}

@Serializable
data class LocationBody(val latitude: Double, val longitude: Double)

@Serializable
data class TaxNumberBody(val taxNumber: String, val taxOffice: String)

// ---- Help and "Sorun bildir" ----

/** What a problem report is about; [forCustomer] / [forProvider] decide who is offered it. */
@Serializable
enum class SupportTopic(val label: String, val forCustomer: Boolean, val forProvider: Boolean) {
    APP_BUG("Uygulama hatası", true, true),
    BOOKING("Randevu sorunu", true, true),
    PRICE("Fiyat ya da ödeme", true, true),
    ACCOUNT("Hesap ve giriş", true, true),
    BUSINESS_COMPLAINT("İşletme ile ilgili şikayet", true, false),
    CUSTOMER_COMPLAINT("Müşteri ile ilgili şikayet", false, true),
    VERIFICATION("Onaylı işletme rozeti", false, true),
    SUGGESTION("Öneri", true, true),
    OTHER("Diğer", true, true),
}

@Serializable
enum class SupportStatus { OPEN, RESOLVED }

@Serializable
data class SupportTicketDto(
    val id: Long,
    val topic: SupportTopic,
    val message: String,
    val status: SupportStatus,
    val answer: String? = null,
    val createdAt: String,
)

@Serializable
data class SupportBody(val topic: SupportTopic, val message: String, val platform: String, val appVersion: String)

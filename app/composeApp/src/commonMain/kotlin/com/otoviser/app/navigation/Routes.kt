package com.otoviser.app.navigation

import kotlinx.serialization.Serializable

// Customer tabs
@Serializable
data object ExploreRoute

/** Customer tab: every running campaign ("Fırsatlar"). */
@Serializable
data object DealsRoute

/** Araç QR'ı of one car: the code, its settings and the printable label. */
/** "Yol yardım": nearest tow trucks with a call button. */
@Serializable
data object RoadsideRoute

@Serializable
data class TagQrRoute(val vehicleId: Long)

/** A full-screen "OtoViser'ı Keşfet" story; [vehicleId] is the car whose QR the QR story's last page opens. */
@Serializable
data class StoryRoute(val storyId: String, val vehicleId: Long? = null)

@Serializable
data class TagScansRoute(val vehicleId: Long)

/** The QR messages of one car. */
@Serializable
data class TagVehicleInboxRoute(val vehicleId: Long, val plate: String)

/** One conversation a QR scanner started. */
@Serializable
data class TagConversationRoute(val messageId: Long)

/** "Servisleri keşfet": the business search, opened on a service or on the map from Keşfet. */
@Serializable
data class ServicesRoute(val category: String? = null, val map: Boolean = false)

@Serializable
data object MyBookingsRoute

// Business tabs
@Serializable
data object RequestsRoute

@Serializable
data object BusinessProfileRoute

/** One part of "İşletmem" on its own screen; [section] is a [com.otoviser.app.feature.provider.ProfileSection] name. */
@Serializable
data class BusinessSectionRoute(val section: String)

@Serializable
data object ReportsRoute

@Serializable
data object ProviderReviewsRoute

@Serializable
data object StaffRoute

@Serializable
data object CalendarRoute

@Serializable
data object CustomersRoute

@Serializable
data class CustomerDetailRoute(val customerId: Long)

@Serializable
data class CustomerFormRoute(val customerId: Long? = null)

// Shared
@Serializable
data object AccountRoute

@Serializable
data object ChangePasswordRoute

@Serializable
data object DeleteAccountRoute

@Serializable
data object AccountSecurityRoute

/** "Oturum açık cihazlar" with "diğer cihazlardan çıkış yap". */
@Serializable
data object DevicesRoute

@Serializable
data object HelpCenterRoute

@Serializable
data object ReportProblemRoute

@Serializable
data class BusinessDetailRoute(val businessId: Long, val preview: Boolean = false)

/** The quote fields come along when the booking follows an accepted offer. */
@Serializable
data class BookingFormRoute(
    val businessId: Long,
    val category: String? = null,
    val plate: String? = null,
    val vehicle: String? = null,
    val note: String? = null,
    /** Set when the customer tapped "Randevu al" on a campaign. */
    val campaignId: Long? = null,
)

@Serializable
data class BookingDetailRoute(val bookingId: Long)

@Serializable
data object NotificationsRoute

@Serializable
data class MessagesRoute(val bookingId: Long, val title: String, val search: String? = null, val inquiryId: Long? = null)

@Serializable
data object VehiclesRoute

@Serializable
data class VehicleFormRoute(val vehicleId: Long? = null)

@Serializable
data object FavoritesRoute

@Serializable
data object ConversationsRoute

@Serializable
data class VehicleHistoryRoute(val vehicleId: Long, val plate: String)

@Serializable
data object QuotesRoute

@Serializable
data class QuoteFormRoute(
    val category: String? = null,
    /** "CAMERA" or "GALLERY": the centre "Teklif al" button opens the form straight into taking or picking a photo. */
    val start: String? = null,
)

@Serializable
data class QuoteDetailRoute(val quoteId: Long)

@Serializable
data object CampaignsRoute

@Serializable
data class CampaignFormRoute(val campaignId: Long? = null)

/** A campaign opened from its notification. */
@Serializable
data class CampaignDetailRoute(val campaignId: Long)

package com.otoviser.app.feature.market

import com.otoviser.app.core.network.jsonBody
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import kotlinx.datetime.LocalDate

/** Customer side of OtoViser: browse businesses and manage one's own bookings. */
class MarketRepository(private val client: HttpClient) {

    /** [ExploreFilters.categories] empty = any service; otherwise businesses offering at least one of them. */
    suspend fun search(
        filters: ExploreFilters,
        query: String?,
        position: com.otoviser.app.core.location.GeoPoint? = null,
        favoritesOnly: Boolean = false,
    ): List<BusinessDto> =
        client.get("$PATH/businesses") {
            filters.categories.forEach { parameter("category", it.name) }
            filters.city?.let { parameter("city", it) }
            query?.takeIf { it.isNotBlank() }?.let { parameter("q", it.trim()) }
            if (favoritesOnly) parameter("favorites", true)
            if (filters.openNow) parameter("openNow", true)
            if (filters.verifiedOnly) parameter("verified", true)
            filters.minPrice?.let { parameter("minPrice", it) }
            filters.maxPrice?.let { parameter("maxPrice", it) }
            parameter("sort", filters.sort.name)
            if (filters.descending) parameter("desc", true)
            position?.let {
                parameter("lat", it.latitude)
                parameter("lng", it.longitude)
            }
        }.body()

    suspend fun reviews(businessId: Long, sort: ReviewSort = ReviewSort.NEWEST): List<ReviewDto> =
        client.get("$PATH/businesses/$businessId/reviews") { parameter("sort", sort.name) }.body()

    /** A photo on a review; open to every signed-in customer and business. */
    suspend fun reviewPhoto(businessId: Long, reviewId: Long, photoId: Long): ByteArray =
        client.get("$PATH/businesses/$businessId/reviews/$reviewId/photos/$photoId").body()

    /** Adds a photo to the customer's review of this booking (the review must exist). */
    suspend fun addReviewPhoto(bookingId: Long, jpeg: ByteArray): BookingDto =
        upload("$PATH/bookings/$bookingId/review/photos", jpeg).body()

    suspend fun setFavorite(businessId: Long, favorite: Boolean) {
        if (favorite) client.put("$PATH/favorites/$businessId") else client.delete("$PATH/favorites/$businessId")
    }

    suspend fun review(bookingId: Long, rating: Int, comment: String?): BookingDto =
        client.post("$PATH/bookings/$bookingId/review") { jsonBody(ReviewBody(rating, comment)) }.body()

    suspend fun vehicleHistory(id: Long): List<BookingDto> = client.get("$PATH/vehicles/$id/history").body()

    suspend fun addBookingPhoto(bookingId: Long, jpeg: ByteArray): BookingDto = upload("$PATH/bookings/$bookingId/photos", jpeg).body()

    suspend fun campaigns(city: String?): List<CampaignDto> =
        client.get("$PATH/campaigns") { city?.let { parameter("city", it) } }.body()

    suspend fun businessCampaigns(businessId: Long): List<CampaignDto> = client.get("$PATH/businesses/$businessId/campaigns").body()

    suspend fun campaign(id: Long): CampaignDetailDto = client.get("$PATH/campaigns/$id").body()

    /** `false` = "Bu işletmenin kampanya bildirimlerini alma". */
    suspend fun setCampaignNotifications(businessId: Long, enabled: Boolean) {
        client.put("$PATH/businesses/$businessId/campaign-notifications") { jsonBody(ToggleBody(enabled)) }
    }

    suspend fun campaignConsent(): ConsentDto = client.get("$PATH/campaign-consent").body()

    suspend fun setCampaignConsent(enabled: Boolean): ConsentDto =
        client.put("$PATH/campaign-consent") { jsonBody(ToggleBody(enabled)) }.body()

    suspend fun requestQuote(body: QuoteBody): QuoteDto = client.post("$PATH/quotes") { jsonBody(body) }.body()

    suspend fun addQuotePhoto(id: Long, jpeg: ByteArray): QuoteDto = upload("$PATH/quotes/$id/photos", jpeg).body()

    suspend fun quotes(): List<QuoteDto> = client.get("$PATH/quotes").body()

    suspend fun quote(id: Long): QuoteDto = client.get("$PATH/quotes/$id").body()

    suspend fun cancelQuote(id: Long): QuoteDto = client.put("$PATH/quotes/$id/cancel").body()

    suspend fun acceptOffer(id: Long, offerId: Long): QuoteDto = client.put("$PATH/quotes/$id/offers/$offerId/accept").body()

    private suspend fun upload(url: String, jpeg: ByteArray) = client.submitFormWithBinaryData(
        url = url,
        formData = formData {
            append("file", jpeg, Headers.build {
                append(HttpHeaders.ContentType, "image/jpeg")
                append(HttpHeaders.ContentDisposition, "filename=\"photo.jpg\"")
            })
        },
    )

    suspend fun vehicles(): List<VehicleDto> = client.get("$PATH/vehicles").body()

    suspend fun addVehicle(body: VehicleBody): VehicleDto = client.post("$PATH/vehicles") { jsonBody(body) }.body()

    suspend fun updateVehicle(id: Long, body: VehicleBody): VehicleDto = client.put("$PATH/vehicles/$id") { jsonBody(body) }.body()

    suspend fun deleteVehicle(id: Long) {
        client.delete("$PATH/vehicles/$id")
    }

    suspend fun business(id: Long): BusinessDto = client.get("$PATH/businesses/$id").body()

    /** Cover photo bytes; [version] makes each upload a new URL, so caches never serve an old one. */
    suspend fun photo(businessId: Long, version: String): ByteArray =
        client.get("$PATH/businesses/$businessId/photo") { parameter("v", version) }.body()

    /** A campaign's image; open to the business too, for its own list. */
    suspend fun campaignPhoto(businessId: Long, campaignId: Long, version: String): ByteArray =
        client.get("$PATH/businesses/$businessId/campaigns/$campaignId/photo") { parameter("v", version) }.body()

    suspend fun staff(businessId: Long): List<StaffDto> = client.get("$PATH/businesses/$businessId/staff").body()

    suspend fun slots(businessId: Long, date: LocalDate): SlotsDto = slots(businessId, date, null)

    suspend fun slots(businessId: Long, date: LocalDate, staffId: Long?): SlotsDto =
        client.get("$PATH/businesses/$businessId/slots") {
            parameter("date", date.toString())
            staffId?.let { parameter("staffId", it) }
        }.body()

    suspend fun book(body: BookingBody): BookingDto = client.post("$PATH/bookings") { jsonBody(body) }.body()

    suspend fun myBookings(): List<BookingDto> = client.get("$PATH/bookings").body()

    suspend fun cancel(id: Long, note: String?): BookingDto =
        client.put("$PATH/bookings/$id/cancel") { jsonBody(NoteBody(note)) }.body()

    private companion object {
        const val PATH = "api/v1/market"
    }
}

/** Business side: the owner's listing and the bookings it receives. */
class ProviderRepository(private val client: HttpClient) {

    suspend fun business(): BusinessDto = client.get("$PATH/business").body()

    suspend fun updateBusiness(body: BusinessBody): BusinessDto = client.put("$PATH/business") { jsonBody(body) }.body()

    /** [jpeg] is already shrunk on the device, so it stays well under the server's 5 MB limit. */
    suspend fun uploadPhoto(jpeg: ByteArray): BusinessDto =
        client.submitFormWithBinaryData(
            url = "$PATH/business/photo",
            formData = formData {
                append("file", jpeg, Headers.build {
                    append(HttpHeaders.ContentType, "image/jpeg")
                    append(HttpHeaders.ContentDisposition, "filename=\"kapak.jpg\"")
                })
            },
        ) { method = HttpMethod.Put }.body()

    /** The badge application by tax number (VKN, or TCKN for a sole trader) and tax office. */
    suspend fun applyWithTaxNumber(taxNumber: String, taxOffice: String): BusinessDto =
        client.put("$PATH/business/tax-number") { jsonBody(TaxNumberBody(taxNumber, taxOffice)) }.body()

    /** Tax certificate (vergi levhası) photo for the verified badge. */
    suspend fun uploadDocument(jpeg: ByteArray): BusinessDto =
        client.submitFormWithBinaryData(
            url = "$PATH/business/document",
            formData = formData {
                append("file", jpeg, Headers.build {
                    append(HttpHeaders.ContentType, "image/jpeg")
                    append(HttpHeaders.ContentDisposition, "filename=\"levha.jpg\"")
                })
            },
        ) { method = HttpMethod.Put }.body()

    suspend fun removePhoto(): BusinessDto = client.delete("$PATH/business/photo").body()

    /** Pins the listing on the map at the phone's position. */
    suspend fun setLocation(latitude: Double, longitude: Double): BusinessDto =
        client.put("$PATH/business/location") { jsonBody(LocationBody(latitude, longitude)) }.body()

    suspend fun removeLocation(): BusinessDto = client.delete("$PATH/business/location").body()

    suspend fun quotes(): List<QuoteDto> = client.get("$PATH/quotes").body()

    suspend fun quote(id: Long): QuoteDto = client.get("$PATH/quotes/$id").body()

    suspend fun offer(id: Long, body: OfferBody): QuoteDto = client.put("$PATH/quotes/$id/offer") { jsonBody(body) }.body()

    suspend fun campaigns(): List<CampaignDto> = client.get("$PATH/campaigns").body()

    suspend fun saveCampaign(id: Long?, body: CampaignBody): CampaignDto =
        if (id == null) client.post("$PATH/campaigns") { jsonBody(body) }.body() else client.put("$PATH/campaigns/$id") { jsonBody(body) }.body()

    suspend fun deleteCampaign(id: Long) {
        client.delete("$PATH/campaigns/$id")
    }

    suspend fun uploadCampaignPhoto(id: Long, jpeg: ByteArray): CampaignDto =
        client.submitFormWithBinaryData(
            url = "$PATH/campaigns/$id/photo",
            formData = formData {
                append("file", jpeg, Headers.build {
                    append(HttpHeaders.ContentType, "image/jpeg")
                    append(HttpHeaders.ContentDisposition, "filename=\"kampanya.jpg\"")
                })
            },
        ) { method = HttpMethod.Put }.body()

    suspend fun removeCampaignPhoto(id: Long): CampaignDto = client.delete("$PATH/campaigns/$id/photo").body()

    suspend fun report(period: ReportPeriod, offset: Int): ReportDto = client.get("$PATH/reports") {
        parameter("period", period.name)
        parameter("offset", offset)
    }.body()

    suspend fun reviews(): List<ReviewDto> = client.get("$PATH/reviews").body()

    /** A photo a customer put on a review of this business (served from the public review photo address). */
    suspend fun reviewPhoto(businessId: Long, reviewId: Long, photoId: Long): ByteArray =
        client.get("api/v1/market/businesses/$businessId/reviews/$reviewId/photos/$photoId").body()

    suspend fun reply(reviewId: Long, text: String?): ReviewDto =
        client.put("$PATH/reviews/$reviewId/reply") { jsonBody(ReplyBody(text)) }.body()

    suspend fun staff(): List<StaffDto> = client.get("$PATH/staff").body()

    suspend fun saveStaff(id: Long?, body: StaffBody): StaffDto =
        if (id == null) client.post("$PATH/staff") { jsonBody(body) }.body()
        else client.put("$PATH/staff/$id") { jsonBody(body) }.body()

    suspend fun removeStaff(id: Long): StaffDto = client.delete("$PATH/staff/$id").body()

    suspend fun restoreStaff(id: Long): StaffDto = client.put("$PATH/staff/$id/restore").body()

    suspend fun customers(query: String?): List<SavedCustomerDto> = client.get("$PATH/customers") {
        query?.let { parameter("q", it) }
    }.body()

    suspend fun customer(id: Long): SavedCustomerDetailDto = client.get("$PATH/customers/$id").body()

    suspend fun saveCustomer(id: Long?, body: SavedCustomerBody): SavedCustomerDto =
        if (id == null) client.post("$PATH/customers") { jsonBody(body) }.body()
        else client.put("$PATH/customers/$id") { jsonBody(body) }.body()

    suspend fun deleteCustomer(id: Long) {
        client.delete("$PATH/customers/$id")
    }

    /** Saves the booking's customer, or returns the record already kept for that account. */
    suspend fun saveCustomerFromBooking(bookingId: Long): SavedCustomerDto = client.post("$PATH/bookings/$bookingId/save-customer").body()

    suspend fun calendar(date: LocalDate): CalendarDto = client.get("$PATH/calendar") { parameter("date", date.toString()) }.body()

    suspend fun assignStaff(bookingId: Long, staffId: Long?): BookingDto =
        client.put("$PATH/bookings/$bookingId/staff") { jsonBody(AssignStaffBody(staffId)) }.body()

    suspend fun bookings(
        statuses: Set<BookingStatus>,
        query: String? = null,
        from: LocalDate? = null,
        to: LocalDate? = null,
    ): List<BookingDto> = client.get("$PATH/bookings") {
        statuses.forEach { parameter("status", it.name) }
        query?.let { parameter("q", it) }
        from?.let { parameter("from", it.toString()) }
        to?.let { parameter("to", it.toString()) }
    }.body()

    suspend fun changeStatus(id: Long, status: BookingStatus, note: String?): BookingDto =
        client.put("$PATH/bookings/$id/status") { jsonBody(BookingStatusBody(status, note)) }.body()

    private companion object {
        const val PATH = "api/v1/provider"
    }
}

/** Notifications and booking messages; the same for customers and businesses. */
class InboxRepository(private val client: HttpClient) {

    /** "Sorun bildir": a message to the OtoViser team. */
    suspend fun sendSupport(body: SupportBody): SupportTicketDto = client.post("api/v1/support") { jsonBody(body) }.body()

    suspend fun mySupportTickets(): List<SupportTicketDto> = client.get("api/v1/support").body()

    suspend fun notifications(): List<NotificationDto> = client.get("$PATH/notifications").body()

    suspend fun unreadCount(): Long = client.get("$PATH/notifications/unread-count").body<CountDto>().count

    suspend fun markAllRead() {
        client.put("$PATH/notifications/read-all")
    }

    /** [query] matches the other side, the plate, the service or any message. */
    suspend fun conversations(query: String? = null): List<ConversationDto> =
        client.get("$PATH/conversations") { query?.takeIf { it.isNotBlank() }?.let { parameter("q", it.trim()) } }.body()

    suspend fun unreadMessages(): Long = client.get("$PATH/conversations/unread-count").body<CountDto>().count

    suspend fun bookingPhoto(bookingId: Long, photoId: Long): ByteArray = client.get("$PATH/bookings/$bookingId/photos/$photoId").body()

    /** "Bildir": both customers and providers report a business or a review. */
    suspend fun report(body: ReportBody) {
        client.post("api/v1/reports") { jsonBody(body) }
    }

    suspend fun quotePhoto(quoteId: Long, photoId: Long): ByteArray = client.get("$PATH/quotes/$quoteId/photos/$photoId").body()

    suspend fun messages(bookingId: Long): List<MessageDto> = client.get("$PATH/bookings/$bookingId/messages").body()

    suspend fun send(bookingId: Long, body: String): MessageDto =
        client.post("$PATH/bookings/$bookingId/messages") { jsonBody(MessageBody(body)) }.body()

    /** "Soru sor": the customer's thread with this business, created the first time. */
    suspend fun openInquiry(businessId: Long): InquiryDto = client.post("$PATH/businesses/$businessId/inquiry").body()

    suspend fun inquiryMessages(inquiryId: Long): List<MessageDto> = client.get("$PATH/inquiries/$inquiryId/messages").body()

    suspend fun sendInquiry(inquiryId: Long, body: String): MessageDto =
        client.post("$PATH/inquiries/$inquiryId/messages") { jsonBody(MessageBody(body)) }.body()

    private companion object {
        const val PATH = "api/v1/inbox"
    }
}

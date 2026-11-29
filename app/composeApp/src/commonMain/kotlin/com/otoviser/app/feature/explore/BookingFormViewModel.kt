package com.otoviser.app.feature.explore

import com.otoviser.app.feature.market.plateKey
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.format.isSunday
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.network.userMessage
import com.otoviser.app.feature.market.BookingBody
import com.otoviser.app.feature.market.BusinessDto
import com.otoviser.app.feature.market.MarketRepository
import com.otoviser.app.feature.market.ServiceCategory
import com.otoviser.app.feature.market.SlotsDto
import com.otoviser.app.feature.market.VehicleDto
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import com.otoviser.app.core.format.formattedShort

data class BookingFormUiState(
    val business: BusinessDto? = null,
    val category: ServiceCategory? = null,
    val date: LocalDate = firstBookableDay(),
    val slots: SlotsDto? = null,
    val time: LocalTime? = null,
    val plate: String = "",
    val vehicle: String = "",
    val note: String = "",
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val createdBookingId: Long? = null,
    val vehicles: List<VehicleDto> = emptyList(),
    val photos: List<ByteArray> = emptyList(),
    /** Technicians the customer may pick; empty when the business lists none. */
    val staff: List<com.otoviser.app.feature.market.StaffDto> = emptyList(),
    /** `null` = any technician. */
    val staffId: Long? = null,
    /** The business's running campaigns. */
    val campaigns: List<com.otoviser.app.feature.market.CampaignDto> = emptyList(),
    val campaignId: Long? = null,
) {
    val campaign: com.otoviser.app.feature.market.CampaignDto? get() = campaigns.firstOrNull { it.id == campaignId }

    /** Campaigns for the chosen service (or any service). */
    val campaignOptions: List<com.otoviser.app.feature.market.CampaignDto>
        get() = campaigns.filter { it.category == null || category == null || it.category == category }

    /** Why the chosen campaign cannot be used with the chosen day, or `null`. */
    val campaignProblem: String?
        get() = campaign?.let { c ->
            if (date < c.startsOn || date > c.endsOn) "Bu kampanya ${c.startsOn.formattedShort()} – ${c.endsOn.formattedShort()} arasındaki randevular için geçerli" else null
        }

    val canSubmit: Boolean
        get() = business != null && category != null && time != null && plate.plateKey().length >= 5 && !isSubmitting &&
            campaignProblem == null
}

/** Start of the last slot of the day (18:00 closing, 30-minute slots). */
private val LastSlot = LocalTime(17, 30)

/** First day that can still be booked: today until its last slot has started, otherwise tomorrow; never a Sunday. */
fun firstBookableDay(): LocalDate {
    val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
    val day = if (now.time >= LastSlot) now.date.plus(DatePeriod(days = 1)) else now.date
    return if (day.isSunday) day.plus(DatePeriod(days = 1)) else day
}

/** Values carried over from an accepted quote, so the customer only picks the time. */
data class BookingPrefill(val category: ServiceCategory?, val plate: String?, val vehicle: String?, val note: String?)

class BookingFormViewModel(
    private val repository: MarketRepository,
    private val businessId: Long,
    private val prefill: BookingPrefill? = null,
    /** Set when the customer tapped "Randevu al" on a campaign. */
    private val campaignId: Long? = null,
) : ViewModel() {

    private val _state = MutableStateFlow(
        BookingFormUiState(
            plate = prefill?.plate.orEmpty(),
            vehicle = prefill?.vehicle.orEmpty(),
            note = prefill?.note.orEmpty(),
            campaignId = campaignId,
        ),
    )
    val state: StateFlow<BookingFormUiState> = _state.asStateFlow()
    private var slotsJob: Job? = null

    init {
        viewModelScope.launch {
            safeCall { repository.business(businessId) }
                .onSuccess { business ->
                    // A business offering one service needs no choice.
                    // A campaign that loaded first may already have picked the service.
                    _state.update {
                        val category = it.category?.takeIf { c -> c in business.categories }
                            ?: prefill?.category?.takeIf { c -> c in business.categories } ?: business.categories.singleOrNull()
                        it.copy(business = business, category = category)
                    }
                }
                .onFailure { error -> _state.update { it.copy(error = error.userMessage()) } }
        }
        loadSlots()
        viewModelScope.launch {
            safeCall { repository.businessCampaigns(businessId) }.onSuccess { list ->
                _state.update { it.copy(campaigns = list) }
                list.firstOrNull { it.id == campaignId }?.let(::selectCampaign)
            }
        }
        viewModelScope.launch {
            safeCall { repository.staff(businessId) }.onSuccess { list -> _state.update { it.copy(staff = list) } }
        }
        viewModelScope.launch {
            safeCall { repository.vehicles() }.onSuccess { list ->
                // With exactly one car on file there is nothing to choose.
                _state.update { it.copy(vehicles = list) }
                if (prefill?.plate == null) list.singleOrNull()?.let(::useVehicle)
            }
        }
    }

    fun useVehicle(vehicle: VehicleDto) = _state.update {
        it.copy(plate = vehicle.plate, vehicle = vehicle.description.orEmpty(), error = null)
    }

    /** A campaign for one service picks that service, and a day it covers. */
    fun selectCampaign(campaign: com.otoviser.app.feature.market.CampaignDto?) {
        val current = _state.value
        val category = campaign?.category?.takeIf { current.business == null || it in current.business.categories } ?: current.category
        _state.update { it.copy(campaignId = campaign?.id, category = category, error = null) }
        if (campaign != null && current.date < campaign.startsOn) selectDate(campaign.startsOn)
    }

    /** Switching to a service the campaign does not cover drops the campaign. */
    fun selectCategory(category: ServiceCategory?) = _state.update {
        val keep = it.campaign?.category.let { c -> c == null || c == category }
        it.copy(category = category, campaignId = if (keep) it.campaignId else null, error = null)
    }

    fun selectDate(date: LocalDate) {
        _state.update { it.copy(date = date, time = null, error = null) }
        loadSlots()
    }

    fun selectTime(time: LocalTime) = _state.update { it.copy(time = time, error = null) }

    /** A chosen technician narrows the free times to theirs. */
    fun selectStaff(staffId: Long?) {
        _state.update { it.copy(staffId = staffId, time = null, error = null) }
        loadSlots()
    }

    /** Plates are written without spaces in capitals, as the backend stores them. */
    fun onPlateChange(value: String) = _state.update {
        it.copy(plate = value.take(12), error = null)
    }

    fun onVehicleChange(value: String) = _state.update { it.copy(vehicle = value.take(100)) }
    fun onNoteChange(value: String) = _state.update { it.copy(note = value.take(500)) }
    fun addPhoto(bytes: ByteArray) = _state.update { it.copy(photos = (it.photos + bytes).take(4), error = null) }
    fun removePhoto(index: Int) = _state.update { it.copy(photos = it.photos.filterIndexed { i, _ -> i != index }) }
    fun onPhotoError(message: String) = _state.update { it.copy(error = message) }

    fun submit() {
        val current = _state.value
        if (!current.canSubmit) return
        _state.update { it.copy(isSubmitting = true, error = null) }
        viewModelScope.launch {
            safeCall {
                repository.book(
                    BookingBody(
                        businessId = businessId,
                        category = current.category!!,
                        date = current.date,
                        startTime = current.time!!,
                        plate = current.plate.plateKey(),
                        vehicle = current.vehicle.trim().ifBlank { null },
                        note = current.note.trim().ifBlank { null },
                        staffId = current.staffId,
                        campaignId = current.campaignId,
                    ),
                )
            }.onSuccess { booking ->
                // The booking stands even if a photo fails; the detail screen shows what arrived.
                current.photos.forEach { photo -> safeCall { repository.addBookingPhoto(booking.id, photo) } }
                _state.update { it.copy(isSubmitting = false, createdBookingId = booking.id) }
            }
                .onFailure { error ->
                    _state.update { it.copy(isSubmitting = false, error = error.userMessage()) }
                    loadSlots() // the slot may have just been taken
                }
        }
    }

    private fun loadSlots() {
        slotsJob?.cancel()
        val date = _state.value.date
        val staffId = _state.value.staffId
        slotsJob = viewModelScope.launch {
            safeCall { repository.slots(businessId, date, staffId) }
                .onSuccess { slots -> _state.update { if (it.date == date) it.copy(slots = slots) else it } }
                .onFailure { error -> _state.update { it.copy(error = error.userMessage()) } }
        }
    }
}

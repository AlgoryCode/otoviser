package com.otoviser.app.feature.bookings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.network.userMessage
import com.otoviser.app.core.ui.AppCard
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.core.ui.AppScreen
import com.otoviser.app.core.ui.AppTextField
import com.otoviser.app.core.ui.CardDivider
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.IconListRow
import com.otoviser.app.core.ui.IconTile
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.KeyValueRow
import com.otoviser.app.core.ui.LoadingContent
import com.otoviser.app.core.ui.PlateLabel
import com.otoviser.app.core.ui.PrimaryButton
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.core.ui.SecondaryButton
import com.otoviser.app.core.ui.SectionLabel
import com.otoviser.app.core.ui.StatusChip
import com.otoviser.app.feature.market.BookingDto
import com.otoviser.app.feature.market.BookingStatus
import com.otoviser.app.feature.market.Stars
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BookingDetailUiState(
    val booking: BookingDto? = null,
    /** The business's active technicians, for assigning; empty for the customer. */
    val staff: List<com.otoviser.app.feature.market.StaffDto> = emptyList(),
    val isWorking: Boolean = false,
    val error: String? = null,
)

/**
 * One booking, seen by the customer or by the business. [load] finds it in the caller's own list and [act] moves it
 * to a new status, so the same screen serves both sides.
 */
class BookingDetailViewModel(
    private val load: suspend () -> BookingDto?,
    private val act: suspend (BookingStatus, String?) -> BookingDto,
    private val rate: (suspend (Int, String?) -> BookingDto)? = null,
    private val upload: (suspend (ByteArray) -> BookingDto)? = null,
    private val uploadReviewPhoto: (suspend (ByteArray) -> BookingDto)? = null,
    private val loadStaff: (suspend () -> List<com.otoviser.app.feature.market.StaffDto>)? = null,
    private val assign: (suspend (Long?) -> BookingDto)? = null,
    private val saveCustomer: (suspend () -> Long)? = null,
) : ViewModel() {

    val canSaveCustomer: Boolean get() = saveCustomer != null

    /** Saves the booking's customer to "Müşterilerim" (or finds the existing record) and hands back its id. */
    fun openCustomer(onOpened: (Long) -> Unit) {
        val call = saveCustomer ?: return
        if (_state.value.isWorking) return
        _state.update { it.copy(isWorking = true, error = null) }
        viewModelScope.launch {
            safeCall { call() }
                .onSuccess { id ->
                    _state.update { it.copy(isWorking = false) }
                    onOpened(id)
                }
                .onFailure { error -> _state.update { it.copy(isWorking = false, error = error.userMessage()) } }
        }
    }

    val canAddPhotos: Boolean get() = upload != null

    private val _state = MutableStateFlow(BookingDetailUiState())
    val state: StateFlow<BookingDetailUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            safeCall { load() }
                .onSuccess { booking ->
                    _state.update { it.copy(booking = booking, error = if (booking == null) "Randevu bulunamadı" else null) }
                }
                .onFailure { error -> _state.update { it.copy(error = error.userMessage()) } }
            loadStaff?.let { call ->
                safeCall { call() }.onSuccess { list -> _state.update { it.copy(staff = list.filter { s -> s.active }) } }
            }
        }
    }

    /** The business gives the job to a technician, or takes it off ({@code null}). */
    fun assignStaff(staffId: Long?) {
        val call = assign ?: return
        if (_state.value.isWorking) return
        _state.update { it.copy(isWorking = true, error = null) }
        viewModelScope.launch {
            safeCall { call(staffId) }
                .onSuccess { booking -> _state.update { it.copy(booking = booking, isWorking = false) } }
                .onFailure { error -> _state.update { it.copy(isWorking = false, error = error.userMessage()) } }
        }
    }

    /** Posts the review, then its photos one by one; a failed photo leaves the review in place and says so. */
    fun review(rating: Int, comment: String?, photos: List<ByteArray> = emptyList()) {
        val call = rate ?: return
        if (_state.value.isWorking) return
        _state.update { it.copy(isWorking = true, error = null) }
        viewModelScope.launch {
            safeCall {
                var booking = call(rating, comment?.trim()?.ifBlank { null })
                val addPhoto = uploadReviewPhoto
                if (addPhoto != null) photos.forEach { booking = addPhoto(it) }
                booking
            }
                .onSuccess { booking -> _state.update { it.copy(booking = booking, isWorking = false) } }
                .onFailure { error -> _state.update { it.copy(isWorking = false, error = error.userMessage()) } }
        }
    }

    fun addPhoto(bytes: ByteArray) {
        val call = upload ?: return
        if (_state.value.isWorking) return
        _state.update { it.copy(isWorking = true, error = null) }
        viewModelScope.launch {
            safeCall { call(bytes) }
                .onSuccess { booking -> _state.update { it.copy(booking = booking, isWorking = false) } }
                .onFailure { error -> _state.update { it.copy(isWorking = false, error = error.userMessage()) } }
        }
    }

    fun onPhotoError(message: String) = _state.update { it.copy(error = message) }

    fun change(status: BookingStatus, note: String?) {
        if (_state.value.isWorking) return
        _state.update { it.copy(isWorking = true, error = null) }
        viewModelScope.launch {
            safeCall { act(status, note?.trim()?.ifBlank { null }) }
                .onSuccess { booking -> _state.update { it.copy(booking = booking, isWorking = false) } }
                .onFailure { error -> _state.update { it.copy(isWorking = false, error = error.userMessage()) } }
        }
    }
}

/** A status change that asks for a reason first. */
private data class NotePrompt(val status: BookingStatus, val title: String, val confirm: String)

@Composable
fun BookingDetailScreen(
    viewModel: BookingDetailViewModel,
    forProvider: Boolean,
    onBack: () -> Unit,
    onOpenMessages: (String) -> Unit,
    loadPhoto: suspend (bookingId: Long, photoId: Long) -> ByteArray,
    onOpenCustomer: (Long) -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    var prompt by remember { mutableStateOf<NotePrompt?>(null) }
    var calendarNote by remember { mutableStateOf<String?>(null) }
    val calendar = com.otoviser.app.core.calendar.rememberCalendarAdder { calendarNote = it }
    var reviewing by remember { mutableStateOf(false) }
    val booking = state.booking
    val picker = com.otoviser.app.core.photo.rememberPhotoPicker(onPicked = viewModel::addPhoto, onError = viewModel::onPhotoError)

    AppScreen(title = "Randevu", onBack = onBack) {
        when {
            booking == null && state.error != null -> ErrorText(state.error, Modifier.padding(20.dp))
            booking == null -> LoadingContent()
            else -> LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
                item {
                    AppCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconTile(booking.category.icon, booking.category.tone, size = 48.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(booking.category.label, style = MaterialTheme.typography.titleMedium)
                                Text("${booking.date.withWeekday()} · ${booking.timeRange}", color = AppColors.Muted,
                                    style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Spacer(Modifier.padding(top = 12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Durum", color = AppColors.Muted, modifier = Modifier.weight(1f))
                            StatusChip(booking.status.label, booking.status.tone)
                        }
                        booking.statusNote?.let { KeyValueRow("Not", it) }
                        booking.campaign?.let { KeyValueRow("Kampanya", it.label) }
                    }
                }
                if (forProvider && state.staff.isNotEmpty() && booking.status.isActive) {
                    item { SectionLabel("Usta") }
                    item {
                        AppCard {
                            val current = state.staff.firstOrNull { it.id == booking.staff?.id }
                            com.otoviser.app.core.ui.SelectField(
                                label = "Bu işi yapacak usta",
                                selected = current,
                                options = state.staff,
                                optionLabel = { it.label },
                                onSelect = { viewModel.assignStaff(it?.id) },
                                noneLabel = "Atanmamış",
                            )
                        }
                    }
                } else if (booking.staff != null) {
                    item {
                        AppCard {
                            KeyValueRow("Usta", booking.staff.title?.let { "${booking.staff.name} · $it" } ?: booking.staff.name)
                        }
                    }
                }
                item { SectionLabel("Araç") }
                item {
                    AppCard {
                        PlateLabel(booking.plate)
                        booking.vehicle?.let { KeyValueRow("Araç", it) }
                        booking.note?.let { KeyValueRow("Şikayet / not", it) }
                    }
                }
                val canAdd = viewModel.canAddPhotos && booking.status.isActive && booking.photoIds.size < 4
                if (booking.photoIds.isNotEmpty() || canAdd) {
                    item { SectionLabel("Fotoğraflar") }
                    item {
                        AppCard {
                            if (booking.photoIds.isNotEmpty()) {
                                com.otoviser.app.feature.market.RemotePhotoRow(booking.photoIds) { loadPhoto(booking.id, it) }
                            }
                            if (canAdd) {
                                if (booking.photoIds.isNotEmpty()) Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    SecondaryButton(if (state.isWorking) "Yükleniyor…" else "Fotoğraf ekle", onClick = picker::pickFromGallery,
                                        icon = AppIcons.Photo, enabled = !state.isWorking, modifier = Modifier.weight(1f))
                                    if (picker.canTakePhoto) {
                                        SecondaryButton("Çek", onClick = picker::takePhoto, icon = AppIcons.Camera, tone = AppColors.Teal,
                                            enabled = !state.isWorking, modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
                item { SectionLabel(if (forProvider) "Müşteri" else "İşletme") }
                item {
                    AppCard {
                        if (forProvider) {
                            IconListRow(AppIcons.Customer, AppColors.Violet, booking.customer.fullName, onClick = null)
                            booking.customer.phone?.let { phone ->
                                CardDivider()
                                IconListRow(AppIcons.Phone, AppColors.Green, phone, onClick = { uriHandler.openUri("tel:$phone") },
                                    subtitle = "Aramak için dokunun")
                            }
                            if (viewModel.canSaveCustomer) {
                                CardDivider()
                                IconListRow(AppIcons.AddStaff, AppColors.Teal, "Müşteri kartı",
                                    onClick = { viewModel.openCustomer(onOpenCustomer) },
                                    subtitle = "Müşterilerim'e kaydet, geçmişini gör")
                            }
                        } else {
                            IconListRow(AppIcons.Business, AppColors.Violet, booking.business.name, onClick = null,
                                subtitle = "${booking.business.district}, ${booking.business.city}")
                            CardDivider()
                            IconListRow(AppIcons.Location, AppColors.Teal, booking.business.address, onClick = null)
                            CardDivider()
                            IconListRow(AppIcons.Phone, AppColors.Green, booking.business.phone,
                                onClick = { uriHandler.openUri("tel:${booking.business.phone}") }, subtitle = "Aramak için dokunun")
                        }
                    }
                }
                booking.rating?.let { rating ->
                    item {
                        AppCard {
                            Text("Değerlendirmeniz", color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(6.dp))
                            Stars(rating, size = 22.dp)
                        }
                    }
                }
                item {
                    SecondaryButton(
                        text = "Mesajlar",
                        onClick = { onOpenMessages(if (forProvider) booking.customer.fullName else booking.business.name) },
                        icon = AppIcons.Messages,
                        tone = AppColors.Blue,
                    )
                }
                if (!forProvider && booking.status.isActive) {
                    item {
                        SecondaryButton(
                            text = "Takvime ekle",
                            onClick = { calendar.add(booking.toCalendarEvent()) },
                            icon = AppIcons.Appointment,
                            tone = AppColors.Violet,
                        )
                    }
                    item {
                        Text(
                            "Randevudan bir gün önce ve randevu günü size ayrıca bildirim göndeririz.",
                            color = AppColors.Muted,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                calendarNote?.let { note -> item { Text(note, color = AppColors.Teal.content, style = MaterialTheme.typography.bodyMedium) } }
                if (!forProvider && booking.canBeReviewed) {
                    item { PrimaryButton("Hizmeti değerlendir", onClick = { reviewing = true }) }
                }
                item { ErrorText(state.error) }
                item {
                    Actions(
                        booking = booking,
                        forProvider = forProvider,
                        working = state.isWorking,
                        onConfirm = { viewModel.change(BookingStatus.CONFIRMED, null) },
                        onComplete = { viewModel.change(BookingStatus.COMPLETED, null) },
                        onAsk = { prompt = it },
                    )
                }
            }
        }
    }

    if (reviewing) {
        ReviewDialog(
            onSubmit = { rating, comment, photos ->
                viewModel.review(rating, comment, photos)
                reviewing = false
            },
            onDismiss = { reviewing = false },
        )
    }

    prompt?.let { current ->
        var note by remember(current) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { prompt = null },
            title = { Text(current.title) },
            text = { AppTextField(note, { note = it.take(300) }, "Açıklama (isteğe bağlı)", singleLine = false, minLines = 2) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.change(current.status, note)
                    prompt = null
                }) { Text(current.confirm, color = AppColors.Danger) }
            },
            dismissButton = { TextButton(onClick = { prompt = null }) { Text("Vazgeç", color = AppColors.Ink) } },
            containerColor = AppColors.Surface,
        )
    }
}

@Composable
private fun Actions(
    booking: BookingDto,
    forProvider: Boolean,
    working: Boolean,
    onConfirm: () -> Unit,
    onComplete: () -> Unit,
    onAsk: (NotePrompt) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when {
            forProvider && booking.status == BookingStatus.REQUESTED -> {
                PrimaryButton("Onayla", onClick = onConfirm, loading = working)
                SecondaryButton("Reddet", onClick = { onAsk(NotePrompt(BookingStatus.REJECTED, "Talep reddedilsin mi?", "Reddet")) },
                    tone = AppColors.Red, icon = AppIcons.Reject, enabled = !working)
            }
            forProvider && booking.status == BookingStatus.CONFIRMED -> {
                PrimaryButton("Hizmet tamamlandı", onClick = onComplete, loading = working)
                SecondaryButton("Randevuyu iptal et", onClick = {
                    onAsk(NotePrompt(BookingStatus.CANCELLED, "Randevu iptal edilsin mi?", "İptal et"))
                }, tone = AppColors.Red, icon = AppIcons.Close, enabled = !working)
            }
            !forProvider && booking.status.isActive -> {
                SecondaryButton("Randevuyu iptal et", onClick = {
                    onAsk(NotePrompt(BookingStatus.CANCELLED, "Randevu iptal edilsin mi?", "İptal et"))
                }, tone = AppColors.Red, icon = AppIcons.Close, enabled = !working)
            }
        }
    }
}

@Composable
private fun ReviewDialog(onSubmit: (Int, String, List<ByteArray>) -> Unit, onDismiss: () -> Unit) {
    var rating by remember { mutableStateOf(0) }
    var comment by remember { mutableStateOf("") }
    var photos by remember { mutableStateOf<List<ByteArray>>(emptyList()) }
    var photoError by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hizmeti değerlendirin") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Stars(rating, size = 36.dp, onRate = { rating = it })
                AppTextField(comment, { comment = it.take(1000) }, "Yorumunuz (isteğe bağlı)", singleLine = false, minLines = 3)
                Text("Fotoğraf ekleyin (isteğe bağlı, en fazla 4)", color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
                com.otoviser.app.feature.market.LocalPhotoPicker(
                    photos = photos,
                    onAdd = { photos = (photos + it).take(4); photoError = null },
                    onRemove = { index -> photos = photos.filterIndexed { i, _ -> i != index } },
                    onError = { photoError = it },
                )
                ErrorText(photoError)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(rating, comment, photos) }, enabled = rating > 0) {
                Text("Gönder", color = if (rating > 0) AppColors.AccentText else AppColors.Muted)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç", color = AppColors.Ink) } },
        containerColor = AppColors.Surface,
    )
}


/** The booking as a calendar entry: "Periyodik bakım · Yıldız Oto" at the business's address. */
private fun com.otoviser.app.feature.market.BookingDto.toCalendarEvent() = com.otoviser.app.core.calendar.CalendarEvent(
    title = "${category.label} · ${business.name}",
    start = kotlinx.datetime.LocalDateTime(date, startTime),
    end = kotlinx.datetime.LocalDateTime(date, endTime),
    location = "${business.address}, ${business.district}/${business.city}",
    notes = listOfNotNull("Araç: $plate" + (vehicle?.let { " ($it)" } ?: ""), "İşletme: ${business.phone}", note?.let { "Not: $it" })
        .joinToString("\n"),
)

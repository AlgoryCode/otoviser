package com.otoviser.app.feature.provider

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.format.formatted
import com.otoviser.app.core.format.today
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.network.userMessage
import com.otoviser.app.core.ui.AppCard
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.core.ui.AppScreen
import com.otoviser.app.core.ui.AppTextField
import com.otoviser.app.core.ui.EmptyState
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.HeaderIconButton
import com.otoviser.app.core.ui.IconTile
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.LoadingContent
import com.otoviser.app.core.ui.PeriodSwitcher
import com.otoviser.app.core.ui.PlateLabel
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.core.ui.SectionLabel
import com.otoviser.app.core.ui.StatusChip
import com.otoviser.app.feature.market.BookingDto
import com.otoviser.app.feature.market.CalendarDto
import com.otoviser.app.feature.market.ProviderRepository
import com.otoviser.app.feature.market.StaffBody
import com.otoviser.app.feature.market.StaffDto
import com.otoviser.app.feature.market.hhmm
import com.otoviser.app.feature.market.trName
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

// ---- Ustalar ----

data class StaffUiState(val staff: List<StaffDto>? = null, val error: String? = null)

class StaffViewModel(private val repository: ProviderRepository) : ViewModel() {

    private val _state = MutableStateFlow(StaffUiState())
    val state: StateFlow<StaffUiState> = _state.asStateFlow()

    init {
        reload()
    }

    private fun reload() {
        viewModelScope.launch {
            safeCall { repository.staff() }
                .onSuccess { list -> _state.update { it.copy(staff = list, error = null) } }
                .onFailure { error -> _state.update { it.copy(error = error.userMessage()) } }
        }
    }

    /** Returns the error text, or `null` on success. */
    suspend fun save(id: Long?, name: String, title: String): String? =
        safeCall { repository.saveStaff(id, StaffBody(name.trim(), title.trim().ifEmpty { null })) }
            .map { reload(); null }
            .getOrElse { it.userMessage() }

    fun setActive(staff: StaffDto, active: Boolean) {
        viewModelScope.launch {
            safeCall { if (active) repository.restoreStaff(staff.id) else repository.removeStaff(staff.id) }
                .onSuccess { reload() }
                .onFailure { error -> _state.update { it.copy(error = error.userMessage()) } }
        }
    }
}

@Composable
fun StaffScreen(viewModel: StaffViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<StaffDto?>(null) }
    var adding by remember { mutableStateOf(false) }

    AppScreen(title = "Ustalar", onBack = onBack, actions = { HeaderIconButton(AppIcons.AddStaff, "Usta ekle", { adding = true }) }) {
        val staff = state.staff
        when {
            staff == null && state.error != null -> ErrorText(state.error, Modifier.padding(20.dp))
            staff == null -> LoadingContent()
            else -> LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
                item {
                    Text(
                        "Her aktif usta bir saatte bir araç alır: saat kapasitesi aktif usta sayısı kadardır. " +
                            "Müşteri randevu alırken usta seçebilir; siz de randevuyu bir ustaya atayabilirsiniz.",
                        color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium,
                    )
                }
                state.error?.let { message -> item { ErrorText(message) } }
                if (staff.isEmpty()) {
                    item { EmptyState("Usta yok", "Sağ üstteki düğmeyle ilk ustanızı ekleyin.", icon = AppIcons.Staff) }
                }
                items(staff, key = { it.id }) { person ->
                    AppCard(onClick = { editing = person }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconTile(AppIcons.Technician, if (person.active) AppColors.Teal else AppColors.Grey, size = 40.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(person.name, style = MaterialTheme.typography.titleMedium,
                                    color = if (person.active) AppColors.Ink else AppColors.Muted)
                                person.title?.let { Text(it, color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium) }
                            }
                            if (person.active) {
                                TextButton(onClick = { viewModel.setActive(person, false) }) { Text("Çıkar", color = AppColors.Danger) }
                            } else {
                                TextButton(onClick = { viewModel.setActive(person, true) }) { Text("Geri al", color = AppColors.AccentText) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (adding || editing != null) {
        StaffDialog(editing, onDismiss = { adding = false; editing = null }, onSave = { name, title ->
            viewModel.save(editing?.id, name, title).also { if (it == null) { adding = false; editing = null } }
        })
    }
}

@Composable
private fun StaffDialog(staff: StaffDto?, onDismiss: () -> Unit, onSave: suspend (String, String) -> String?) {
    var name by remember { mutableStateOf(staff?.name.orEmpty()) }
    var title by remember { mutableStateOf(staff?.title.orEmpty()) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        containerColor = AppColors.Surface,
        title = { Text(if (staff == null) "Usta ekle" else "Ustayı düzenle", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTextField(name, { name = it.take(80) }, "Ad soyad")
                AppTextField(title, { title = it.take(60) }, "Uzmanlık (isteğe bağlı, ör. Motor)")
                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && !saving, onClick = {
                saving = true
                scope.launch {
                    error = onSave(name, title)
                    saving = false
                }
            }) { Text("Kaydet", color = AppColors.AccentText) }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Vazgeç", color = AppColors.Ink) } },
    )
}

// ---- Usta takvimi ----

data class CalendarUiState(val date: LocalDate = today(), val calendar: CalendarDto? = null, val error: String? = null)

class CalendarViewModel(private val repository: ProviderRepository) : ViewModel() {

    private val _state = MutableStateFlow(CalendarUiState())
    val state: StateFlow<CalendarUiState> = _state.asStateFlow()

    fun load() {
        val date = _state.value.date
        viewModelScope.launch {
            safeCall { repository.calendar(date) }
                .onSuccess { calendar -> _state.update { if (it.date == date) it.copy(calendar = calendar, error = null) else it } }
                .onFailure { error -> _state.update { it.copy(error = error.userMessage()) } }
        }
    }

    fun shift(days: Int) {
        _state.update { it.copy(date = it.date.plus(DatePeriod(days = days)), calendar = null) }
        load()
    }
}

/** One day: a row per slot time, one column per technician plus "Atanmamış". */
@Composable
fun CalendarScreen(viewModel: CalendarViewModel, onBack: () -> Unit, onOpenBooking: (Long) -> Unit, onOpenStaff: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }

    AppScreen(title = "Usta takvimi", onBack = onBack, actions = { HeaderIconButton(AppIcons.Staff, "Ustalar", onOpenStaff) }) {
        Column(Modifier.padding(horizontal = 12.dp)) {
            PeriodSwitcher("${state.date.formatted()} · ${state.date.dayOfWeek.trName()}", { viewModel.shift(-1) }, { viewModel.shift(1) })
        }
        val calendar = state.calendar
        when {
            state.error != null -> ErrorText(state.error, Modifier.padding(20.dp))
            calendar == null -> LoadingContent()
            calendar.closed && calendar.bookings.isEmpty() ->
                EmptyState("Kapalı gün", "Bu gün işletme çalışmıyor.", Modifier.padding(20.dp), icon = AppIcons.Leave)
            else -> CalendarGrid(calendar, onOpenBooking)
        }
    }
}

@Composable
private fun CalendarGrid(calendar: CalendarDto, onOpenBooking: (Long) -> Unit) {
    val busyTimes = calendar.bookings.map { it.startTime }.toSet()
    LazyColumn(contentPadding = ScreenPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("${calendar.bookings.size} randevu · saat başına ${calendar.capacity} araç", color = AppColors.Muted,
                style = MaterialTheme.typography.bodyMedium)
        }
        if (calendar.staff.isEmpty()) {
            item {
                Text("Henüz usta eklemediniz; tüm randevular \"Atanmamış\" sütununda görünür.", color = AppColors.Muted,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        // Only the times that have a booking, so a quiet day stays short.
        val times = (calendar.times.filter { it in busyTimes } + busyTimes.filter { it !in calendar.times }).sorted()
        if (times.isEmpty()) {
            item { EmptyState("Randevu yok", "Bu gün için randevu bulunmuyor.", icon = AppIcons.Appointment) }
        }
        items(times, key = { it.toString() }) { time ->
            val inSlot = calendar.bookings.filter { it.startTime == time }
            AppCard {
                Text(time.hhmm(), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    // Unassigned work comes first so it is never hidden off-screen to the right.
                    val unassigned = inSlot.filter { it.staff == null }
                    if (unassigned.isNotEmpty()) StaffCell(null, unassigned, onOpenBooking)
                    calendar.staff.forEach { staff ->
                        StaffCell(staff, inSlot.filter { it.staff?.id == staff.id }, onOpenBooking)
                    }
                }
            }
        }
        item { SectionLabel("Ustalar") }
        item {
            AppCard {
                calendar.staff.forEach { staff ->
                    val count = calendar.bookings.count { it.staff?.id == staff.id }
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(staff.label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text("$count randevu", color = AppColors.Muted, style = MaterialTheme.typography.labelLarge)
                    }
                }
                val unassigned = calendar.bookings.count { it.staff == null }
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text("Atanmamış", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text("$unassigned randevu", color = if (unassigned > 0) AppColors.Amber.content else AppColors.Muted,
                        style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun StaffCell(staff: StaffDto?, bookings: List<BookingDto>, onOpenBooking: (Long) -> Unit) {
    Column(Modifier.widthIn(min = 130.dp, max = 170.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(staff?.name ?: "Atanmamış", style = MaterialTheme.typography.labelMedium,
            color = if (staff == null) AppColors.Amber.content else AppColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (bookings.isEmpty()) {
            AppCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp)) {
                Text("Boş", color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        bookings.forEach { booking ->
            AppCard(onClick = { onOpenBooking(booking.id) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp)) {
                PlateLabel(booking.plate)
                Spacer(Modifier.height(4.dp))
                Text(booking.category.label, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                StatusChip(booking.status.label, booking.status.tone)
            }
        }
    }
}

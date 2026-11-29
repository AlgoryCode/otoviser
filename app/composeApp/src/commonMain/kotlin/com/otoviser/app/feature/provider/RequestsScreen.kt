package com.otoviser.app.feature.provider

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import com.otoviser.app.core.format.today
import com.otoviser.app.core.ui.AppTextField
import com.otoviser.app.core.ui.DateField
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.network.userMessage
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.core.ui.AppScreen
import com.otoviser.app.core.ui.ChoiceChip
import com.otoviser.app.core.ui.EmptyState
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.feature.bookings.BookingCard
import com.otoviser.app.feature.market.BookingDto
import com.otoviser.app.feature.market.BookingStatus
import com.otoviser.app.feature.market.ProviderRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Filters of the business's booking list. */
enum class RequestFilter(val label: String, val statuses: Set<BookingStatus>, val emptyText: String) {
    PENDING("Bekleyen", setOf(BookingStatus.REQUESTED), "Yanıt bekleyen talep yok."),
    CONFIRMED("Onaylı", setOf(BookingStatus.CONFIRMED), "Onaylanmış randevu yok."),
    CLOSED("Geçmiş", setOf(BookingStatus.COMPLETED, BookingStatus.REJECTED, BookingStatus.CANCELLED), "Geçmiş kayıt yok."),
}

/** Quick day filters of the booking list. */
enum class DayFilter(val label: String) { ALL("Tüm günler"), TODAY("Bugün"), TOMORROW("Yarın"), WEEK("Bu hafta"), CUSTOM("Tarih seç") }

data class RequestsUiState(
    val filter: RequestFilter = RequestFilter.PENDING,
    val bookings: List<BookingDto>? = null,
    val error: String? = null,
    /** Customer name or plate. */
    val query: String = "",
    val day: DayFilter = DayFilter.ALL,
    val from: LocalDate? = null,
    val to: LocalDate? = null,
) {
    val isFiltered: Boolean get() = query.isNotBlank() || day != DayFilter.ALL

    /** The day range sent to the server. */
    val range: Pair<LocalDate?, LocalDate?> get() {
        val today = today()
        return when (day) {
            DayFilter.ALL -> null to null
            DayFilter.TODAY -> today to today
            DayFilter.TOMORROW -> today.plus(DatePeriod(days = 1)).let { it to it }
            DayFilter.WEEK -> {
                val monday = today.minus(DatePeriod(days = today.dayOfWeek.ordinal))
                monday to monday.plus(DatePeriod(days = 6))
            }
            DayFilter.CUSTOM -> from to to
        }
    }
}

class RequestsViewModel(private val repository: ProviderRepository) : ViewModel() {

    private val _state = MutableStateFlow(RequestsUiState())
    val state: StateFlow<RequestsUiState> = _state.asStateFlow()
    private var job: Job? = null

    fun load(debounce: Boolean = false) {
        val current = _state.value
        val filter = current.filter
        job?.cancel()
        job = viewModelScope.launch {
            if (debounce) delay(300)
            val (from, to) = current.range
            safeCall { repository.bookings(filter.statuses, current.query.trim().ifEmpty { null }, from, to) }
                .onSuccess { list ->
                    // Past bookings read best newest first; open ones soonest first, as the server sends them.
                    val ordered = if (filter == RequestFilter.CLOSED) list.reversed() else list
                    _state.update { if (it.filter == filter) it.copy(bookings = ordered, error = null) else it }
                }
                .onFailure { error -> _state.update { it.copy(error = error.userMessage()) } }
        }
    }

    fun select(filter: RequestFilter) {
        _state.update { it.copy(filter = filter, bookings = null) }
        load()
    }

    fun onQueryChange(value: String) {
        _state.update { it.copy(query = value.take(40)) }
        load(debounce = true)
    }

    fun selectDay(day: DayFilter) {
        _state.update { it.copy(day = day, from = if (day == DayFilter.CUSTOM) it.from ?: today() else it.from,
            to = if (day == DayFilter.CUSTOM) it.to ?: today() else it.to) }
        load()
    }

    fun setFrom(date: LocalDate) {
        _state.update { it.copy(from = date, to = it.to?.takeIf { to -> to >= date } ?: date) }
        load()
    }

    fun setTo(date: LocalDate) {
        _state.update { it.copy(to = date, from = it.from?.takeIf { from -> from <= date } ?: date) }
        load()
    }

    fun clearFilters() {
        _state.update { it.copy(query = "", day = DayFilter.ALL) }
        load()
    }
}

@Composable
fun RequestsScreen(
    viewModel: RequestsViewModel,
    onOpenBooking: (Long) -> Unit,
    onOpenQuotes: () -> Unit,
    onOpenCalendar: () -> Unit = {},
    bell: @Composable () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }

    AppScreen(title = "Talepler", actions = {
        com.otoviser.app.core.ui.HeaderIconButton(AppIcons.Ready, "Usta takvimi", onOpenCalendar)
        com.otoviser.app.core.ui.HeaderIconButton(AppIcons.Receipt, "Teklif istekleri", onOpenQuotes)
        bell()
    }) {
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RequestFilter.entries.forEach { filter ->
                        ChoiceChip(filter.label, selected = filter == state.filter, onClick = { viewModel.select(filter) })
                    }
                }
            }
            item {
                AppTextField(state.query, viewModel::onQueryChange, "Ad soyad ya da plaka ara", leadingIcon = AppIcons.Search)
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    DayFilter.entries.forEach { day ->
                        ChoiceChip(day.label, selected = day == state.day, onClick = { viewModel.selectDay(day) })
                    }
                }
            }
            if (state.day == DayFilter.CUSTOM) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(1f)) { DateField("Başlangıç", state.from, viewModel::setFrom) }
                        Box(Modifier.weight(1f)) { DateField("Bitiş", state.to, viewModel::setTo) }
                    }
                }
            }
            val bookings = state.bookings
            when {
                state.error != null -> item { ErrorText(state.error) }
                bookings == null -> item { Text("Yükleniyor…", color = AppColors.Muted) }
                bookings.isEmpty() -> item {
                    if (state.isFiltered) {
                        Column {
                            EmptyState("Sonuç yok", "Aramanıza ya da seçtiğiniz tarihe uyan kayıt bulunamadı.", icon = AppIcons.Search)
                            TextButton(onClick = viewModel::clearFilters) { Text("Filtreleri temizle", color = AppColors.AccentText) }
                        }
                    } else {
                        EmptyState("Kayıt yok", state.filter.emptyText, icon = AppIcons.Requests)
                    }
                }
                else -> {
                    if (state.isFiltered) item {
                        Text("${bookings.size} kayıt", color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    items(bookings, key = { it.id }) { booking ->
                        BookingCard(booking, forProvider = true, onClick = { onOpenBooking(booking.id) })
                    }
                }
            }
        }
    }
}

package com.otoviser.app.feature.bookings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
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
import com.otoviser.app.feature.market.BookingDto
import com.otoviser.app.feature.market.MarketRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MyBookingsUiState(
    val bookings: List<BookingDto>? = null,
    val showActive: Boolean = true,
    val error: String? = null,
) {
    /** Open bookings soonest first; finished ones newest first, as the server sends them. */
    val visible: List<BookingDto>?
        get() = bookings?.let { all ->
            if (showActive) all.filter { it.status.isActive }.sortedWith(compareBy({ it.date }, { it.startTime }))
            else all.filterNot { it.status.isActive }
        }
}

class MyBookingsViewModel(private val repository: MarketRepository) : ViewModel() {

    private val _state = MutableStateFlow(MyBookingsUiState())
    val state: StateFlow<MyBookingsUiState> = _state.asStateFlow()

    fun load() {
        viewModelScope.launch {
            safeCall { repository.myBookings() }
                .onSuccess { list -> _state.update { it.copy(bookings = list, error = null) } }
                .onFailure { error -> _state.update { it.copy(error = error.userMessage()) } }
        }
    }

    fun showActive(active: Boolean) = _state.update { it.copy(showActive = active) }
}

@Composable
fun MyBookingsScreen(viewModel: MyBookingsViewModel, onOpenBooking: (Long) -> Unit, bell: @Composable () -> Unit = {}) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Reload whenever the tab is shown again, e.g. after cancelling one.
    LaunchedEffect(Unit) { viewModel.load() }

    AppScreen(title = "Randevularım", actions = { bell() }) {
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip("Aktif", selected = state.showActive, onClick = { viewModel.showActive(true) })
                    ChoiceChip("Geçmiş", selected = !state.showActive, onClick = { viewModel.showActive(false) })
                }
            }
            val visible = state.visible
            when {
                state.error != null -> item { ErrorText(state.error) }
                visible == null -> item { Text("Yükleniyor…", color = AppColors.Muted) }
                visible.isEmpty() -> item {
                    EmptyState(
                        title = if (state.showActive) "Aktif randevunuz yok" else "Geçmiş randevu yok",
                        description = "Keşfet sekmesinden bir işletme seçerek randevu talebi oluşturabilirsiniz.",
                        icon = AppIcons.Appointment,
                    )
                }
                else -> items(visible, key = { it.id }) { booking ->
                    BookingCard(booking, forProvider = false, onClick = { onOpenBooking(booking.id) })
                }
            }
        }
    }
}

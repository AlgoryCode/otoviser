package com.otoviser.app.feature.campaigns

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.format.today
import com.otoviser.app.core.location.GeoPoint
import com.otoviser.app.core.location.rememberLocationRequester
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
import com.otoviser.app.feature.market.BusinessDto
import com.otoviser.app.feature.market.BusinessPhotoCache
import com.otoviser.app.feature.market.CampaignDto
import com.otoviser.app.feature.market.ExploreFilters
import com.otoviser.app.feature.market.MarketRepository
import com.otoviser.app.feature.market.SortOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.daysUntil

/** The "Fırsatlar" tab's filters. */
enum class DealsFilter(val label: String) {
    ALL("Tümü"), FAVORITES("Favorilerimden"), NEARBY("Yakınımda"), ENDING("Yakında bitiyor"),
}

data class DealsUiState(
    val campaigns: List<CampaignDto>? = null,
    val filter: DealsFilter = DealsFilter.ALL,
    val favoriteIds: Set<Long> = emptySet(),
    /** Business id → km, once the phone's position is known. */
    val distances: Map<Long, Double> = emptyMap(),
    val position: GeoPoint? = null,
    val locationError: String? = null,
    val error: String? = null,
) {
    val needsPosition: Boolean get() = filter == DealsFilter.NEARBY && position == null

    /** The list for the chosen filter; the server already sends them ending soonest first. */
    val shown: List<CampaignDto>?
        get() = campaigns?.let { list ->
            when (filter) {
                DealsFilter.ALL -> list
                DealsFilter.FAVORITES -> list.filter { it.businessId in favoriteIds }
                DealsFilter.NEARBY -> list.filter { it.businessId in distances }.sortedBy { distances[it.businessId] }
                DealsFilter.ENDING -> list.filter { today().daysUntil(it.endsOn) <= 7 }
            }
        }
}

/** Every running campaign in one place, with the ones from favourite and nearby businesses a tap away. */
class DealsViewModel(private val repository: MarketRepository) : ViewModel() {
    private val _state = MutableStateFlow(DealsUiState())
    val state: StateFlow<DealsUiState> = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            safeCall { repository.campaigns(null) }
                .onSuccess { list -> _state.update { it.copy(campaigns = list, error = null) } }
                .onFailure { e -> _state.update { it.copy(error = e.userMessage()) } }
        }
        viewModelScope.launch {
            safeCall { repository.search(ExploreFilters(), null, favoritesOnly = true) }
                .onSuccess { list -> _state.update { it.copy(favoriteIds = list.map(BusinessDto::id).toSet()) } }
        }
        _state.value.position?.let(::loadDistances)
    }

    fun select(filter: DealsFilter) = _state.update { it.copy(filter = filter, locationError = null) }

    fun onPosition(point: GeoPoint?, error: String?) {
        _state.update { it.copy(position = point ?: it.position, locationError = error) }
        point?.let(::loadDistances)
    }

    private fun loadDistances(point: GeoPoint) {
        viewModelScope.launch {
            safeCall { repository.search(ExploreFilters(sort = SortOption.DISTANCE), null, point) }.onSuccess { list ->
                _state.update { it.copy(distances = list.mapNotNull { b -> b.distanceKm?.let { km -> b.id to km } }.toMap()) }
            }
        }
    }
}

/** "3 gün kaldı", "Bugün son gün". */
private fun CampaignDto.daysLeftLabel(): String = when (val days = today().daysUntil(endsOn)) {
    0 -> "Bugün son gün"
    1 -> "Yarın bitiyor"
    else -> "$days gün kaldı"
}

private fun kmLabel(km: Double): String = if (km < 1) "${(km * 1000).toInt() / 50 * 50} m"
else if (km < 10) km.toString().replace('.', ',') + " km" else "${kotlin.math.round(km).toInt()} km"

@Composable
fun DealsScreen(
    viewModel: DealsViewModel,
    photos: BusinessPhotoCache,
    onOpenCampaign: (Long) -> Unit,
    /** businessId, campaignId */
    onBook: (Long, Long) -> Unit,
    actions: @Composable () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refresh() }
    val locator = rememberLocationRequester(viewModel::onPosition)
    LaunchedEffect(state.needsPosition) { if (state.needsPosition) locator.request() }

    AppScreen(title = "Fırsatlar", actions = { actions() }) {
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            item {
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DealsFilter.entries.size) { i ->
                        val filter = DealsFilter.entries[i]
                        ChoiceChip(filter.label, selected = state.filter == filter, onClick = { viewModel.select(filter) })
                    }
                }
                state.locationError?.takeIf { state.filter == DealsFilter.NEARBY }?.let {
                    Text(it, color = AppColors.Danger, style = MaterialTheme.typography.bodySmall, modifier = Modifier)
                }
            }
            val shown = state.shown
            when {
                state.error != null && shown == null -> item { ErrorText(state.error) }
                shown == null -> item { Text("Yükleniyor…", color = AppColors.Muted) }
                shown.isEmpty() -> item {
                    EmptyState(
                        title = when (state.filter) {
                            DealsFilter.FAVORITES -> "Favorilerinizden kampanya yok"
                            DealsFilter.NEARBY -> if (state.position == null) "Konumunuz bekleniyor" else "Yakınınızda kampanya yok"
                            DealsFilter.ENDING -> "Bu hafta biten kampanya yok"
                            DealsFilter.ALL -> "Şu an kampanya yok"
                        },
                        description = when (state.filter) {
                            DealsFilter.FAVORITES -> "Favorilerinize eklediğiniz işletmelerin kampanyaları burada görünür."
                            else -> "Yeni kampanyalar başladığında burada görünür."
                        },
                        icon = AppIcons.Campaign,
                    )
                }
                else -> items(shown, key = { it.id }) { campaign ->
                    val km = state.distances[campaign.businessId]
                    CampaignCard(
                        campaign, photos,
                        onClick = { onOpenCampaign(campaign.id) },
                        onBook = { onBook(campaign.businessId, campaign.id) },
                        meta = listOfNotNull(campaign.daysLeftLabel(), km?.let(::kmLabel)).joinToString(" · "),
                    )
                }
            }
        }
    }
}

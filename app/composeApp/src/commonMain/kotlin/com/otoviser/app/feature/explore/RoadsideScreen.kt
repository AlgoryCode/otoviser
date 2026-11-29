package com.otoviser.app.feature.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.location.GeoPoint
import com.otoviser.app.core.location.rememberLocationRequester
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.network.userMessage
import com.otoviser.app.core.ui.AppCard
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.core.ui.AppScreen
import com.otoviser.app.core.ui.EmptyState
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.LoadingContent
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.feature.market.BusinessDto
import com.otoviser.app.feature.market.ExploreFilters
import com.otoviser.app.feature.market.MarketRepository
import com.otoviser.app.feature.market.ServiceCategory
import com.otoviser.app.feature.market.SortOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RoadsideUiState(
    val businesses: List<BusinessDto>? = null,
    val located: Boolean = false,
    val locating: Boolean = true,
    val locationNote: String? = null,
    val error: String? = null,
)

/**
 * "Yol yardım": tow trucks and roadside help, nearest first across every city. Without a position the list still
 * comes (by name), with a note on why there are no distances.
 */
class RoadsideViewModel(private val repository: MarketRepository) : ViewModel() {

    private val _state = MutableStateFlow(RoadsideUiState())
    val state: StateFlow<RoadsideUiState> = _state.asStateFlow()

    fun onPosition(point: GeoPoint?, error: String?) {
        _state.update { it.copy(locating = false, located = point != null, locationNote = error?.let { e -> "$e Uzaklıklar gösterilemiyor." }) }
        load(point)
    }

    private fun load(point: GeoPoint?) {
        viewModelScope.launch {
            val filters = ExploreFilters(
                categories = setOf(ServiceCategory.ROADSIDE),
                sort = if (point != null) SortOption.DISTANCE else SortOption.NAME,
            )
            safeCall { repository.search(filters, null, point) }
                .onSuccess { list -> _state.update { it.copy(businesses = list, error = null) } }
                .onFailure { error -> _state.update { it.copy(businesses = it.businesses ?: emptyList(), error = error.userMessage()) } }
        }
    }
}

@Composable
fun RoadsideScreen(viewModel: RoadsideViewModel, onBack: () -> Unit, onOpenBusiness: (Long) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val locator = rememberLocationRequester(viewModel::onPosition)
    LaunchedEffect(Unit) { if (state.businesses == null) locator.request() }

    AppScreen(title = "Yol yardım", onBack = onBack) {
        val list = state.businesses
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            item { EmergencyNote(onCall112 = { uriHandler.openUri("tel:112") }) }
            item {
                Text(
                    if (state.located) "Size en yakın çekici ve yol yardım işletmeleri" else "Çekici ve yol yardım işletmeleri",
                    style = MaterialTheme.typography.titleMedium,
                )
                state.locationNote?.let { Text(it, color = AppColors.Muted, style = MaterialTheme.typography.bodySmall) }
            }
            when {
                list == null -> item { Box(Modifier.fillMaxWidth().height(160.dp)) { LoadingContent() } }
                list.isEmpty() -> item {
                    EmptyState(
                        "Yakında işletme yok",
                        "Henüz yol yardım hizmeti veren bir işletme listelenmedi.",
                        icon = AppIcons.Roadside,
                    )
                }
                else -> items(list, key = { it.id }) { business ->
                    RoadsideCard(
                        business,
                        onCall = { uriHandler.openUri("tel:${business.phone}") },
                        onOpen = { onOpenBusiness(business.id) },
                    )
                }
            }
            state.error?.let { item { ErrorText(it) } }
        }
    }
}

/** Top of the screen: an accident with injuries is a 112 call, not a tow truck. */
@Composable
private fun EmergencyNote(onCall112: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(AppColors.Red.container)
            .clickable(onClick = onCall112).padding(14.dp),
    ) {
        Icon(AppIcons.Damage, contentDescription = null, tint = AppColors.Red.content, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Yaralı varsa ya da tehlikedeyseniz", style = MaterialTheme.typography.titleSmall, color = AppColors.Ink)
            Text("Önce 112 Acil Çağrı'yı arayın", color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
        }
        Text("112", color = AppColors.Red.content, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
    }
}

@Composable
private fun RoadsideCard(business: BusinessDto, onCall: () -> Unit, onOpen: () -> Unit) {
    AppCard(onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(business.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false))
                    if (business.verified) {
                        Spacer(Modifier.width(4.dp))
                        VerifiedMark()
                    }
                }
                Text(
                    listOfNotNull(business.distanceLabel, business.location).joinToString(" · "),
                    color = AppColors.Muted, style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    if (business.openNow) "Şu an açık" else "Şu an kapalı · yine de arayabilirsiniz",
                    color = if (business.openNow) AppColors.Green.content else AppColors.Muted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(Modifier.width(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(AppColors.Green.content).clickable(onClick = onCall)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Icon(AppIcons.Phone, contentDescription = null, tint = AppColors.Surface, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Ara", color = AppColors.Surface, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

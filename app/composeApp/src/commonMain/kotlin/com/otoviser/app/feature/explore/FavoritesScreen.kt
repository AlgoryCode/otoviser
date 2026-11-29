package com.otoviser.app.feature.explore

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.network.userMessage
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.core.ui.AppScreen
import com.otoviser.app.core.ui.EmptyState
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.feature.market.BusinessDto
import com.otoviser.app.feature.market.BusinessPhotoCache
import com.otoviser.app.feature.market.MarketRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class FavoritesUiState(val businesses: List<BusinessDto>? = null, val error: String? = null)

class FavoritesViewModel(private val repository: MarketRepository) : ViewModel() {
    private val _state = MutableStateFlow(FavoritesUiState())
    val state: StateFlow<FavoritesUiState> = _state.asStateFlow()

    fun load() {
        viewModelScope.launch {
            safeCall { repository.search(com.otoviser.app.feature.market.ExploreFilters(), null, favoritesOnly = true) }
                .onSuccess { _state.value = FavoritesUiState(businesses = it) }
                .onFailure { _state.value = FavoritesUiState(error = it.userMessage()) }
        }
    }

    /** Removing the heart here takes the business off the list straight away. */
    fun remove(business: BusinessDto) {
        _state.value = _state.value.copy(businesses = _state.value.businesses?.filterNot { it.id == business.id })
        viewModelScope.launch { safeCall { repository.setFavorite(business.id, false) } }
    }
}

@Composable
fun FavoritesScreen(viewModel: FavoritesViewModel, photos: BusinessPhotoCache, onBack: () -> Unit, onOpenBusiness: (Long) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }
    AppScreen(title = "Favorilerim", onBack = onBack) {
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            val list = state.businesses
            when {
                state.error != null -> item { ErrorText(state.error) }
                list == null -> item { Text("Yükleniyor…", color = AppColors.Muted) }
                list.isEmpty() -> item {
                    EmptyState("Favori işletme yok", "İşletme kartlarındaki kalbe dokunarak favorilerinize ekleyebilirsiniz.",
                        icon = AppIcons.Favorite)
                }
                else -> items(list, key = { it.id }) { business ->
                    BusinessCard(business, photos, onClick = { onOpenBusiness(business.id) }, onToggleFavorite = { viewModel.remove(business) })
                }
            }
        }
    }
}

package com.otoviser.app.feature.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.location.GeoPoint
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.network.userMessage
import com.otoviser.app.feature.market.BusinessDto
import com.otoviser.app.feature.market.ExploreFilters
import com.otoviser.app.feature.market.MarketRepository
import com.otoviser.app.feature.market.ServiceCategory
import com.otoviser.app.feature.market.SortOption
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ServicesUiState(
    val filters: ExploreFilters = ExploreFilters(),
    /** The phone's position, once asked for ("Yakınımdakiler" / distance order). */
    val position: GeoPoint? = null,
    val locationError: String? = null,
    /** The city was picked from the phone's position, not by the customer. */
    val cityFromLocation: Boolean = false,
    val query: String = "",
    val businesses: List<BusinessDto>? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
) {
    val categories: Set<ServiceCategory> get() = filters.categories
    val city: String? get() = filters.city

    /** Distance order needs the position first. */
    val needsPosition: Boolean get() = filters.sort == SortOption.DISTANCE && position == null
}

/**
 * Business search for "Servisler"; every filter change reloads, typing waits a moment so each keystroke is not a
 * request. [category] / [nearby] are where the screen was opened from (a Keşfet shortcut, "Haritada gör").
 */
class ServicesViewModel(
    private val repository: MarketRepository,
    category: ServiceCategory? = null,
    nearby: Boolean = false,
) : ViewModel() {

    private val _state = MutableStateFlow(
        ServicesUiState(
            filters = ExploreFilters(
                categories = setOfNotNull(category),
                sort = if (nearby) SortOption.DISTANCE else SortOption.NAME,
            ),
        ),
    )
    val state: StateFlow<ServicesUiState> = _state.asStateFlow()
    private var searchJob: Job? = null

    init {
        search(debounce = false)
    }

    /** Applies the filter sheet's choices at once, so the list reloads a single time. */
    fun applyFilters(filters: ExploreFilters) {
        _state.update {
            it.copy(filters = filters, locationError = null, cityFromLocation = it.cityFromLocation && filters.city == it.filters.city)
        }
        search(debounce = false)
    }

    fun toggleCategory(category: ServiceCategory) = update {
        it.copy(categories = if (category in it.categories) it.categories - category else it.categories + category)
    }

    fun removeCategory(category: ServiceCategory) = update { it.copy(categories = it.categories - category) }

    fun toggleOpenNow() = update { it.copy(openNow = !it.openNow) }

    fun clearVerified() = update { it.copy(verifiedOnly = false) }

    fun clearPrice() = update { it.copy(minPrice = null, maxPrice = null) }

    /** "Yakınımdakiler": nearest first; off again goes back to the name order. */
    fun toggleNearby() = update {
        it.copy(sort = if (it.sort == SortOption.DISTANCE) SortOption.NAME else SortOption.DISTANCE, descending = false)
    }

    /** The phone's position arrived (or could not be read): search again with distances. */
    fun onPosition(point: GeoPoint?, error: String?) {
        _state.update { it.copy(position = point ?: it.position, locationError = error) }
        if (point != null) search(debounce = false)
    }

    /**
     * The silent position check when the screen opens: the province becomes the city filter unless the customer has
     * picked one, and the list goes nearest-first unless they chose another order. A failure stays silent.
     */
    fun onAutoPosition(point: GeoPoint?, province: String?) {
        if (point == null) return
        val current = _state.value
        val city = current.filters.city ?: province
        val sort = if (current.filters.sort == SortOption.NAME && !current.filters.descending) SortOption.DISTANCE else current.filters.sort
        _state.update {
            it.copy(
                position = point,
                filters = it.filters.copy(city = city, sort = sort),
                cityFromLocation = current.filters.city == null && province != null,
            )
        }
        search(debounce = false)
    }

    private fun update(change: (ExploreFilters) -> ExploreFilters) = applyFilters(change(_state.value.filters))

    /** Clears everything but the city, which is where the customer is, not a filter. */
    fun clearAll() {
        _state.update { it.copy(filters = ExploreFilters(city = it.city), query = "", locationError = null) }
        search(debounce = false)
    }

    fun onQueryChange(value: String) {
        _state.update { it.copy(query = value.take(60)) }
        search(debounce = true)
    }

    fun setSort(choice: com.otoviser.app.feature.market.SortChoice) = update { it.copy(sort = choice.sort, descending = choice.descending) }

    /** Flips the heart at once and puts it back if the server refuses. */
    fun toggleFavorite(business: BusinessDto) {
        val target = !business.favorite
        setFavoriteFlag(business.id, target)
        viewModelScope.launch {
            safeCall { repository.setFavorite(business.id, target) }
                .onFailure { error ->
                    setFavoriteFlag(business.id, !target)
                    _state.update { it.copy(error = error.userMessage()) }
                }
        }
    }

    private fun setFavoriteFlag(id: Long, favorite: Boolean) = _state.update { state ->
        state.copy(businesses = state.businesses?.map { if (it.id == id) it.copy(favorite = favorite) else it })
    }

    private fun search(debounce: Boolean) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (debounce) delay(300)
            _state.update { it.copy(isLoading = true, error = null) }
            val current = _state.value
            safeCall { repository.search(current.filters, current.query, current.position) }
                .onSuccess { list -> _state.update { it.copy(businesses = list, isLoading = false) } }
                .onFailure { error -> _state.update { it.copy(isLoading = false, error = error.userMessage()) } }
        }
    }
}

package com.otoviser.app.feature.quotes

import com.otoviser.app.feature.market.plateKey
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.format.Cities
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.network.userMessage
import com.otoviser.app.core.ui.AppCard
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppScreen
import com.otoviser.app.core.ui.AppTextField
import com.otoviser.app.core.ui.ChoiceChip
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.PrimaryButton
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.core.ui.SectionLabel
import com.otoviser.app.core.ui.SelectField
import com.otoviser.app.feature.market.LocalPhotoPicker
import com.otoviser.app.feature.market.MarketRepository
import com.otoviser.app.feature.market.QuoteBody
import com.otoviser.app.feature.market.ServiceCategory
import com.otoviser.app.feature.market.VehicleDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class QuoteFormUiState(
    val category: ServiceCategory? = null,
    val city: String? = null,
    val plate: String = "",
    val vehicle: String = "",
    val description: String = "",
    val photos: List<ByteArray> = emptyList(),
    val vehicles: List<VehicleDto> = emptyList(),
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val createdId: Long? = null,
) {
    val canSubmit: Boolean
        get() = category != null && city != null && plate.plateKey().length >= 5 && description.trim().length >= 10 && !isSubmitting
}

/** "Teklif iste": one request goes to every business in the city that offers the service. */
class QuoteFormViewModel(private val repository: MarketRepository, category: ServiceCategory?) : ViewModel() {

    private val _state = MutableStateFlow(QuoteFormUiState(category = category))
    val state: StateFlow<QuoteFormUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            safeCall { repository.vehicles() }.onSuccess { list ->
                _state.update { it.copy(vehicles = list) }
                list.singleOrNull()?.let(::useVehicle)
            }
        }
    }

    fun useVehicle(vehicle: VehicleDto) = _state.update { it.copy(plate = vehicle.plate, vehicle = vehicle.description.orEmpty()) }
    fun onCategory(value: ServiceCategory?) = _state.update { it.copy(category = value, error = null) }
    fun onCity(value: String?) = _state.update { it.copy(city = value, error = null) }
    fun onPlate(value: String) = _state.update { it.copy(plate = value.take(12), error = null) }
    fun onVehicle(value: String) = _state.update { it.copy(vehicle = value.take(100)) }
    fun onDescription(value: String) = _state.update { it.copy(description = value.take(1000), error = null) }
    fun addPhoto(bytes: ByteArray) = _state.update { it.copy(photos = (it.photos + bytes).take(4)) }
    fun removePhoto(index: Int) = _state.update { it.copy(photos = it.photos.filterIndexed { i, _ -> i != index }) }
    fun onError(message: String) = _state.update { it.copy(error = message) }

    fun submit() {
        val s = _state.value
        if (!s.canSubmit) return
        _state.update { it.copy(isSubmitting = true, error = null) }
        viewModelScope.launch {
            safeCall {
                val quote = repository.requestQuote(
                    QuoteBody(s.category!!, s.city!!, s.plate.plateKey(), s.vehicle.trim().ifBlank { null }, s.description.trim()),
                )
                // The request stands even if a photo fails; the detail screen shows what arrived.
                s.photos.forEach { photo -> safeCall { repository.addQuotePhoto(quote.id, photo) } }
                quote
            }.onSuccess { quote -> _state.update { it.copy(isSubmitting = false, createdId = quote.id) } }
                .onFailure { error -> _state.update { it.copy(isSubmitting = false, error = error.userMessage()) } }
        }
    }
}

@Composable
fun QuoteFormScreen(viewModel: QuoteFormViewModel, onBack: () -> Unit, onCreated: (Long) -> Unit, start: String? = null) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.createdId) { state.createdId?.let(onCreated) }
    // From the centre "Teklif al" button: open the camera or the gallery right away, once.
    val starter = com.otoviser.app.core.photo.rememberPhotoPicker(onPicked = viewModel::addPhoto, onError = viewModel::onError)
    var started by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    LaunchedEffect(start) {
        if (!started && start != null) {
            started = true
            if (start == "CAMERA" && starter.canTakePhoto) starter.takePhoto() else starter.pickFromGallery()
        }
    }

    AppScreen(title = "Teklif iste", onBack = onBack) {
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            item {
                Text(
                    "Sorunu anlatın, fotoğraf ekleyin. Şehrinizde bu hizmeti veren işletmeler fiyat teklifi gönderir; " +
                        "uygun olanı seçip randevu alırsınız.",
                    color = AppColors.Muted,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            item {
                AppCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SelectField("Hizmet", state.category, ServiceCategory.entries.filter { it.phase == 1 && it != ServiceCategory.ROADSIDE }, { it.label },
                            viewModel::onCategory)
                        SelectField("İl", state.city, Cities, { it }, viewModel::onCity)
                    }
                }
            }
            item { SectionLabel("Araç") }
            if (state.vehicles.isNotEmpty()) {
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.vehicles.forEach { vehicle ->
                            ChoiceChip(listOfNotNull(vehicle.plate, vehicle.description).joinToString(" · "),
                                selected = vehicle.plate == state.plate.plateKey(), onClick = { viewModel.useVehicle(vehicle) })
                        }
                    }
                }
            }
            item {
                AppCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppTextField(state.plate, viewModel::onPlate, "Plaka", keyboardOptions = com.otoviser.app.feature.market.PlateKeyboard)
                        AppTextField(state.vehicle, viewModel::onVehicle, "Marka, model, yıl (isteğe bağlı)")
                        AppTextField(state.description, viewModel::onDescription, "Sorun ne? (en az 10 karakter)",
                            singleLine = false, minLines = 4)
                    }
                }
            }
            item { SectionLabel("Fotoğraflar (en fazla 4)") }
            item { LocalPhotoPicker(state.photos, viewModel::addPhoto, viewModel::removePhoto, viewModel::onError) }
            item { ErrorText(state.error) }
            item { PrimaryButton("Teklif iste", onClick = viewModel::submit, enabled = state.canSubmit, loading = state.isSubmitting) }
        }
    }
}

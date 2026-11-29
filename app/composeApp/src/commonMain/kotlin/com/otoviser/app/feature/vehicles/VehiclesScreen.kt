package com.otoviser.app.feature.vehicles

import com.otoviser.app.feature.market.plateKey
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.format.formatKm
import com.otoviser.app.core.format.formatted
import com.otoviser.app.core.format.today
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.network.userMessage
import com.otoviser.app.core.ui.AppCard
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.core.ui.AppScreen
import com.otoviser.app.core.ui.AppTextField
import com.otoviser.app.core.ui.ConfirmDialog
import com.otoviser.app.core.ui.DateField
import com.otoviser.app.core.ui.EmptyState
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.HeaderIconButton
import com.otoviser.app.core.ui.IconTile
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.PlateLabel
import com.otoviser.app.core.ui.PrimaryButton
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.core.ui.SecondaryButton
import com.otoviser.app.core.ui.StatusChip
import com.otoviser.app.feature.market.MarketRepository
import com.otoviser.app.feature.market.VehicleBody
import com.otoviser.app.feature.market.VehicleDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/* ------------------------------------------------------------------ List */

data class VehiclesUiState(val vehicles: List<VehicleDto>? = null, val error: String? = null)

class VehiclesViewModel(private val repository: MarketRepository) : ViewModel() {
    private val _state = MutableStateFlow(VehiclesUiState())
    val state: StateFlow<VehiclesUiState> = _state.asStateFlow()

    fun load() {
        viewModelScope.launch {
            safeCall { repository.vehicles() }
                .onSuccess { list -> _state.value = VehiclesUiState(vehicles = list) }
                .onFailure { _state.update { s -> s.copy(error = it.userMessage()) } }
        }
    }
}

/** Days until the inspection, as a chip: amber within 30 days, red when overdue. */
@Composable
fun InspectionChip(due: LocalDate) {
    val days = today().daysUntil(due)
    when {
        days < 0 -> StatusChip("Muayene gecikti", AppColors.Red)
        days <= 30 -> StatusChip("Muayeneye $days gün", AppColors.Amber)
        else -> StatusChip("Muayene ${due.formatted()}")
    }
}

/** Next maintenance: by date or by km, whichever comes first; nothing until the last maintenance is known. */
@Composable
fun MaintenanceChip(vehicle: VehicleDto) {
    val date = vehicle.nextMaintenanceDate
    val km = vehicle.nextMaintenanceKm
    if (date == null && km == null) return
    val days = date?.let { today().daysUntil(it) }
    val kmLeft = if (km != null && vehicle.mileage != null) km - vehicle.mileage else null
    when {
        (days != null && days < 0) || (kmLeft != null && kmLeft <= 0) -> StatusChip("Bakım zamanı geçti", AppColors.Red)
        (days != null && days <= 30) || (kmLeft != null && kmLeft <= 1000) -> StatusChip(
            if (kmLeft != null && kmLeft <= 1000) "Bakıma ${formatKm(kmLeft)}" else "Bakıma $days gün", AppColors.Amber)
        date != null -> StatusChip("Bakım ${date.formatted()}")
        else -> StatusChip("Bakım ${formatKm(km!!)}")
    }
}

@Composable
fun VehiclesScreen(
    viewModel: VehiclesViewModel,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    onHistory: (VehicleDto) -> Unit,
    onQr: (VehicleDto) -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }
    AppScreen(title = "Araçlarım", onBack = onBack, actions = { HeaderIconButton(AppIcons.Add, "Araç ekle", onAdd) }) {
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            val vehicles = state.vehicles
            when {
                state.error != null -> item { ErrorText(state.error) }
                vehicles == null -> item { Text("Yükleniyor…", color = AppColors.Muted) }
                vehicles.isEmpty() -> item {
                    EmptyState("Kayıtlı araç yok", "Aracınızı ekleyin; randevu alırken plakayı yeniden yazmanız gerekmez, muayene tarihini de hatırlatalım.",
                        icon = AppIcons.Vehicle)
                }
                else -> items(vehicles, key = { it.id }) { vehicle ->
                    AppCard(onClick = { onEdit(vehicle.id) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconTile(AppIcons.Vehicle, AppColors.Violet, size = 44.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                PlateLabel(vehicle.plate)
                                listOfNotNull(vehicle.description, vehicle.mileage?.let(::formatKm)).takeIf { it.isNotEmpty() }?.let {
                                    Text(it.joinToString(" · "), color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    vehicle.inspectionDue?.let { InspectionChip(it) }
                                    MaintenanceChip(vehicle)
                                }
                            }
                        }
                        Row {
                            androidx.compose.material3.TextButton(onClick = { onHistory(vehicle) }) {
                                androidx.compose.material3.Icon(AppIcons.History, contentDescription = null, tint = AppColors.AccentText,
                                    modifier = Modifier.padding(end = 6.dp))
                                Text("Servis geçmişi", color = AppColors.AccentText)
                            }
                            androidx.compose.material3.TextButton(onClick = { onQr(vehicle) }) {
                                androidx.compose.material3.Icon(AppIcons.QrCode, contentDescription = null, tint = AppColors.AccentText,
                                    modifier = Modifier.padding(end = 6.dp))
                                Text("Araç QR'ı", color = AppColors.AccentText)
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ------------------------------------------------------------------ Form */

data class VehicleFormUiState(
    val plate: String = "",
    val description: String = "",
    val mileage: String = "",
    val inspectionDue: LocalDate? = null,
    val lastMaintenanceDate: LocalDate? = null,
    val lastMaintenanceKm: String = "",
    val intervalKm: String = "15000",
    val intervalMonths: String = "12",
    val isEditing: Boolean = false,
    val isSaving: Boolean = false,
    val done: Boolean = false,
    val error: String? = null,
) {
    val canSave: Boolean get() = plate.plateKey().length >= 5 && !isSaving
}

class VehicleFormViewModel(private val repository: MarketRepository, private val vehicleId: Long?) : ViewModel() {
    private val _state = MutableStateFlow(VehicleFormUiState(isEditing = vehicleId != null))
    val state: StateFlow<VehicleFormUiState> = _state.asStateFlow()

    init {
        if (vehicleId != null) {
            viewModelScope.launch {
                safeCall { repository.vehicles().first { it.id == vehicleId } }.onSuccess { v ->
                    _state.update {
                        it.copy(plate = v.plate, description = v.description.orEmpty(), mileage = v.mileage?.toString().orEmpty(),
                            inspectionDue = v.inspectionDue, lastMaintenanceDate = v.lastMaintenanceDate,
                            lastMaintenanceKm = v.lastMaintenanceKm?.toString().orEmpty(),
                            intervalKm = v.maintenanceIntervalKm.toString(), intervalMonths = v.maintenanceIntervalMonths.toString())
                    }
                }
            }
        }
    }

    fun onPlate(value: String) = _state.update { it.copy(plate = value.take(12), error = null) }
    fun onDescription(value: String) = _state.update { it.copy(description = value.take(100)) }
    fun onMileage(value: String) = _state.update { it.copy(mileage = value.filter(Char::isDigit).take(7)) }
    fun onInspection(value: LocalDate?) = _state.update { it.copy(inspectionDue = value) }
    fun onLastMaintenance(value: LocalDate?) = _state.update { it.copy(lastMaintenanceDate = value) }
    fun onLastMaintenanceKm(value: String) = _state.update { it.copy(lastMaintenanceKm = value.filter(Char::isDigit).take(7)) }
    fun onIntervalKm(value: String) = _state.update { it.copy(intervalKm = value.filter(Char::isDigit).take(6), error = null) }
    fun onIntervalMonths(value: String) = _state.update { it.copy(intervalMonths = value.filter(Char::isDigit).take(2), error = null) }

    fun save() {
        val s = _state.value
        if (!s.canSave) return
        _state.update { it.copy(isSaving = true, error = null) }
        val body = VehicleBody(
            s.plate.plateKey(), s.description.trim().ifBlank { null }, s.mileage.toIntOrNull(), s.inspectionDue,
            lastMaintenanceDate = s.lastMaintenanceDate,
            lastMaintenanceKm = s.lastMaintenanceKm.toIntOrNull(),
            maintenanceIntervalKm = s.intervalKm.toIntOrNull(),
            maintenanceIntervalMonths = s.intervalMonths.toIntOrNull(),
        )
        viewModelScope.launch {
            safeCall { if (vehicleId == null) repository.addVehicle(body) else repository.updateVehicle(vehicleId, body) }
                .onSuccess { _state.update { it.copy(isSaving = false, done = true) } }
                .onFailure { error -> _state.update { it.copy(isSaving = false, error = error.userMessage()) } }
        }
    }

    fun delete() {
        val id = vehicleId ?: return
        viewModelScope.launch {
            safeCall { repository.deleteVehicle(id) }
                .onSuccess { _state.update { it.copy(done = true) } }
                .onFailure { error -> _state.update { it.copy(error = error.userMessage()) } }
        }
    }
}

@Composable
fun VehicleFormScreen(viewModel: VehicleFormViewModel, onDone: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(state.done) { if (state.done) onDone() }

    AppScreen(title = if (state.isEditing) "Aracı düzenle" else "Araç ekle", onBack = onDone) {
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            item {
                AppCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppTextField(state.plate, viewModel::onPlate, "Plaka", keyboardOptions = com.otoviser.app.feature.market.PlateKeyboard)
                        AppTextField(state.description, viewModel::onDescription, "Marka, model, yıl (isteğe bağlı)")
                        AppTextField(state.mileage, viewModel::onMileage, "Kilometre (isteğe bağlı)",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), suffix = "km")
                        DateField("Sonraki muayene tarihi (isteğe bağlı)", state.inspectionDue, viewModel::onInspection,
                            onClear = { viewModel.onInspection(null) })
                        Text("Muayene tarihinden 30 gün önce size hatırlatma gönderilir.", color = AppColors.Muted,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item { com.otoviser.app.core.ui.SectionLabel("Periyodik bakım") }
            item {
                AppCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        DateField("Son bakım tarihi (isteğe bağlı)", state.lastMaintenanceDate, viewModel::onLastMaintenance,
                            onClear = { viewModel.onLastMaintenance(null) })
                        AppTextField(state.lastMaintenanceKm, viewModel::onLastMaintenanceKm, "Son bakım kilometresi (isteğe bağlı)",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), suffix = "km")
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AppTextField(state.intervalKm, viewModel::onIntervalKm, "Her", Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), suffix = "km")
                            AppTextField(state.intervalMonths, viewModel::onIntervalMonths, "ya da her", Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), suffix = "ay")
                        }
                        Text("Hangisi önce gelirse bakım zamanı yaklaşınca hatırlatırız. OtoViser'da tamamlanan bakım randevuları " +
                            "bu bilgileri kendiliğinden günceller.", color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item { ErrorText(state.error) }
            item { PrimaryButton("Kaydet", onClick = viewModel::save, enabled = state.canSave, loading = state.isSaving) }
            if (state.isEditing) {
                item { SecondaryButton("Aracı sil", onClick = { confirmDelete = true }, tone = AppColors.Red, icon = AppIcons.Delete) }
            }
        }
    }
    if (confirmDelete) {
        ConfirmDialog("Araç silinsin mi?", "${state.plate} araçlarınızdan kaldırılacak.", "Sil",
            onConfirm = { confirmDelete = false; viewModel.delete() }, onDismiss = { confirmDelete = false })
    }
}

/* ------------------------------------------------------------------ Service history */

data class VehicleHistoryUiState(val bookings: List<com.otoviser.app.feature.market.BookingDto>? = null, val error: String? = null)

class VehicleHistoryViewModel(private val repository: MarketRepository, private val vehicleId: Long) : ViewModel() {
    private val _state = MutableStateFlow(VehicleHistoryUiState())
    val state: StateFlow<VehicleHistoryUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            safeCall { repository.vehicleHistory(vehicleId) }
                .onSuccess { _state.value = VehicleHistoryUiState(bookings = it) }
                .onFailure { e -> _state.value = VehicleHistoryUiState(error = e.userMessage()) }
        }
    }
}

/** Completed services of one car, newest first, from every business on OtoViser. */
@Composable
fun VehicleHistoryScreen(viewModel: VehicleHistoryViewModel, plate: String, onBack: () -> Unit, onOpenBooking: (Long) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AppScreen(title = "Servis geçmişi", onBack = onBack) {
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            item { PlateLabel(plate) }
            val list = state.bookings
            when {
                state.error != null -> item { ErrorText(state.error) }
                list == null -> item { Text("Yükleniyor…", color = AppColors.Muted) }
                list.isEmpty() -> item {
                    EmptyState("Kayıt yok", "Bu araç için OtoViser'da tamamlanan servisler burada listelenir.", icon = AppIcons.History)
                }
                else -> items(list, key = { it.id }) { booking ->
                    com.otoviser.app.feature.bookings.BookingCard(booking, forProvider = false, onClick = { onOpenBooking(booking.id) })
                }
            }
        }
    }
}

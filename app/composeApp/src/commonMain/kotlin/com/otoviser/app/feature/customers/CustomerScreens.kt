package com.otoviser.app.feature.customers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.format.formattedShort
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.network.userMessage
import com.otoviser.app.core.ui.AppCard
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.core.ui.AppScreen
import com.otoviser.app.core.ui.AppTextField
import com.otoviser.app.core.ui.CardDivider
import com.otoviser.app.core.ui.ConfirmDialog
import com.otoviser.app.core.ui.EmptyState
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.HeaderIconButton
import com.otoviser.app.core.ui.IconListRow
import com.otoviser.app.core.ui.IconTile
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.LoadingContent
import com.otoviser.app.core.ui.PlateLabel
import com.otoviser.app.core.ui.PrimaryButton
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.core.ui.SectionLabel
import com.otoviser.app.core.ui.StatusChip
import com.otoviser.app.feature.bookings.BookingCard
import com.otoviser.app.feature.market.ProviderRepository
import com.otoviser.app.feature.market.SavedCustomerBody
import com.otoviser.app.feature.market.SavedCustomerDetailDto
import com.otoviser.app.feature.market.SavedCustomerDto
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// ---- List ----

data class CustomersUiState(val query: String = "", val customers: List<SavedCustomerDto>? = null, val error: String? = null)

class CustomersViewModel(private val repository: ProviderRepository) : ViewModel() {

    private val _state = MutableStateFlow(CustomersUiState())
    val state: StateFlow<CustomersUiState> = _state.asStateFlow()
    private var job: Job? = null

    fun load(debounce: Boolean = false) {
        val query = _state.value.query.trim().ifEmpty { null }
        job?.cancel()
        job = viewModelScope.launch {
            if (debounce) delay(300)
            safeCall { repository.customers(query) }
                .onSuccess { list -> _state.update { it.copy(customers = list, error = null) } }
                .onFailure { error -> _state.update { it.copy(error = error.userMessage()) } }
        }
    }

    fun onQueryChange(value: String) {
        _state.update { it.copy(query = value.take(40)) }
        load(debounce = true)
    }
}

/** "Müşterilerim": customers the business saved from bookings or typed in. */
@Composable
fun CustomersScreen(viewModel: CustomersViewModel, onBack: () -> Unit, onOpen: (Long) -> Unit, onAdd: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }

    AppScreen(title = "Müşterilerim", onBack = onBack, actions = { HeaderIconButton(AppIcons.AddStaff, "Müşteri ekle", onAdd) }) {
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            item { AppTextField(state.query, viewModel::onQueryChange, "Ad, telefon ya da plaka ara", leadingIcon = AppIcons.Search) }
            val customers = state.customers
            when {
                state.error != null -> item { ErrorText(state.error) }
                customers == null -> item { Text("Yükleniyor…", color = AppColors.Muted) }
                customers.isEmpty() && state.query.isNotBlank() -> item {
                    EmptyState("Sonuç yok", "Aramanıza uyan müşteri bulunamadı.", icon = AppIcons.Search)
                }
                customers.isEmpty() -> item {
                    EmptyState("Henüz müşteri yok",
                        "Randevu detayındaki \"Müşteriyi kaydet\" ile ya da sağ üstteki düğmeyle müşteri ekleyin.", icon = AppIcons.Customer)
                }
                else -> items(customers, key = { it.id }) { customer -> CustomerRow(customer, onClick = { onOpen(customer.id) }) }
            }
        }
    }
}

@Composable
private fun CustomerRow(customer: SavedCustomerDto, onClick: () -> Unit) {
    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(AppIcons.Customer, if (customer.linked) AppColors.Violet else AppColors.Teal, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(customer.fullName, style = MaterialTheme.typography.titleMedium)
                val details = listOfNotNull(customer.phone, customer.plates.takeIf { it.isNotEmpty() }?.joinToString(", "))
                if (details.isNotEmpty()) Text(details.joinToString(" · "), color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium)
                Text(
                    buildString {
                        append("${customer.bookings} randevu")
                        customer.lastVisit?.let { append(" · son gelişi ${it.formattedShort()}") }
                    },
                    color = AppColors.Muted, style = MaterialTheme.typography.bodySmall,
                )
            }
            if (!customer.linked) StatusChip("Elle eklendi")
        }
    }
}

// ---- Detail ----

data class CustomerDetailUiState(val detail: SavedCustomerDetailDto? = null, val error: String? = null, val deleted: Boolean = false)

class CustomerDetailViewModel(private val repository: ProviderRepository, private val id: Long) : ViewModel() {

    private val _state = MutableStateFlow(CustomerDetailUiState())
    val state: StateFlow<CustomerDetailUiState> = _state.asStateFlow()

    fun load() {
        viewModelScope.launch {
            safeCall { repository.customer(id) }
                .onSuccess { detail -> _state.update { it.copy(detail = detail, error = null) } }
                .onFailure { error -> _state.update { it.copy(error = error.userMessage()) } }
        }
    }

    fun delete() {
        viewModelScope.launch {
            safeCall { repository.deleteCustomer(id) }
                .onSuccess { _state.update { it.copy(deleted = true) } }
                .onFailure { error -> _state.update { it.copy(error = error.userMessage()) } }
        }
    }
}

@Composable
fun CustomerDetailScreen(
    viewModel: CustomerDetailViewModel,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onOpenBooking: (Long) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }
    LaunchedEffect(state.deleted) { if (state.deleted) onBack() }
    var confirmDelete by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val detail = state.detail

    AppScreen(title = detail?.customer?.fullName ?: "Müşteri", onBack = onBack,
        actions = { if (detail != null) HeaderIconButton(AppIcons.Edit, "Düzenle", onEdit) }) {
        when {
            detail == null && state.error != null -> ErrorText(state.error, Modifier.padding(20.dp))
            detail == null -> LoadingContent()
            else -> LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
                val c = detail.customer
                item {
                    AppCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconTile(AppIcons.Customer, if (c.linked) AppColors.Violet else AppColors.Teal, size = 52.dp)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c.fullName, style = MaterialTheme.typography.titleLarge)
                                Text(if (c.linked) "OtoViser müşterisi" else "Elle eklendi", color = AppColors.Muted,
                                    style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        c.phone?.let { phone ->
                            Spacer(Modifier.padding(top = 8.dp))
                            CardDivider()
                            IconListRow(AppIcons.Phone, AppColors.Green, phone, onClick = { uriHandler.openUri("tel:$phone") },
                                subtitle = "Aramak için dokunun")
                        }
                    }
                }
                item {
                    AppCard {
                        Row {
                            Fact("${c.bookings}", "Randevu", Modifier.weight(1f))
                            Fact(c.lastVisit?.formattedShort() ?: "—", "Son geliş", Modifier.weight(1f))
                        }
                    }
                }
                if (c.plates.isNotEmpty() || c.vehicle != null) {
                    item { SectionLabel("Araç") }
                    item {
                        AppCard {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { c.plates.forEach { PlateLabel(it) } }
                            c.vehicle?.let {
                                Spacer(Modifier.padding(top = 6.dp))
                                Text(it, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                c.note?.let { note ->
                    item { SectionLabel("Not") }
                    item { AppCard { Text(note, style = MaterialTheme.typography.bodyMedium) } }
                }
                item { SectionLabel("Geçmiş (${detail.history.size})") }
                if (detail.history.isEmpty()) {
                    item { Text("Bu müşterinin işletmenizde randevusu yok.", color = AppColors.Muted) }
                }
                items(detail.history, key = { it.id }) { booking ->
                    BookingCard(booking, forProvider = true, onClick = { onOpenBooking(booking.id) })
                }
                item {
                    TextButton(onClick = { confirmDelete = true }) { Text("Müşteriyi listeden sil", color = AppColors.Danger) }
                }
            }
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Müşteri silinsin mi?",
            message = "Kayıt listenizden kalkar; randevu geçmişi silinmez.",
            confirmLabel = "Sil",
            onConfirm = { confirmDelete = false; viewModel.delete() },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun Fact(value: String, label: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.headlineSmall)
        Text(label, color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
    }
}

// ---- Form ----

data class CustomerFormUiState(
    val fullName: String = "",
    val phone: String = "",
    /** Plates separated by commas. */
    val plates: String = "",
    val vehicle: String = "",
    val note: String = "",
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val savedId: Long? = null,
) {
    val canSave: Boolean get() = fullName.isNotBlank() && !isSaving && !isLoading
}

class CustomerFormViewModel(private val repository: ProviderRepository, private val id: Long?) : ViewModel() {

    private val _state = MutableStateFlow(CustomerFormUiState(isLoading = id != null))
    val state: StateFlow<CustomerFormUiState> = _state.asStateFlow()

    init {
        if (id != null) {
            viewModelScope.launch {
                safeCall { repository.customer(id) }
                    .onSuccess { d ->
                        val c = d.customer
                        _state.update {
                            it.copy(fullName = c.fullName, phone = c.phone.orEmpty(), plates = c.plates.joinToString(", "),
                                vehicle = c.vehicle.orEmpty(), note = c.note.orEmpty(), isLoading = false)
                        }
                    }
                    .onFailure { error -> _state.update { it.copy(isLoading = false, error = error.userMessage()) } }
            }
        }
    }

    fun update(change: (CustomerFormUiState) -> CustomerFormUiState) = _state.update { change(it).copy(error = null) }

    fun save() {
        val s = _state.value
        if (!s.canSave) return
        _state.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            val body = SavedCustomerBody(
                fullName = s.fullName.trim(),
                phone = s.phone.trim().ifEmpty { null },
                plates = s.plates.split(',').map { it.trim() }.filter { it.isNotEmpty() },
                vehicle = s.vehicle.trim().ifEmpty { null },
                note = s.note.trim().ifEmpty { null },
            )
            safeCall { repository.saveCustomer(id, body) }
                .onSuccess { saved -> _state.update { it.copy(isSaving = false, savedId = saved.id) } }
                .onFailure { error -> _state.update { it.copy(isSaving = false, error = error.userMessage()) } }
        }
    }
}

@Composable
fun CustomerFormScreen(viewModel: CustomerFormViewModel, isNew: Boolean, onBack: () -> Unit, onSaved: (Long) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.savedId) { state.savedId?.let(onSaved) }

    AppScreen(title = if (isNew) "Müşteri ekle" else "Müşteriyi düzenle", onBack = onBack) {
        if (state.isLoading) {
            LoadingContent()
            return@AppScreen
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
        ) {
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppTextField(state.fullName, { v -> viewModel.update { it.copy(fullName = v.take(100)) } }, "Ad soyad")
                    AppTextField(state.phone, { v -> viewModel.update { it.copy(phone = v.filter { c -> c.isDigit() || c == ' ' || c == '+' }.take(20)) } },
                        "Telefon", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                    // Not upper-cased while typing: rewriting the text under the keyboard drops letters; the server normalises plates.
                    AppTextField(state.plates, { v -> viewModel.update { it.copy(plates = v.take(120)) } },
                        "Plaka(lar) · virgülle ayırın", keyboardOptions = com.otoviser.app.feature.market.PlateKeyboard)
                    AppTextField(state.vehicle, { v -> viewModel.update { it.copy(vehicle = v.take(100)) } }, "Araç (ör. Fiat Egea 2021)")
                    AppTextField(state.note, { v -> viewModel.update { it.copy(note = v.take(500)) } }, "Not (yalnızca siz görürsünüz)",
                        singleLine = false, minLines = 3)
                }
            }
            ErrorText(state.error)
            PrimaryButton("Kaydet", onClick = viewModel::save, enabled = state.canSave, loading = state.isSaving)
        }
    }
}

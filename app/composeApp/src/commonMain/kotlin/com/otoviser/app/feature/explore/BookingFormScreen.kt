package com.otoviser.app.feature.explore

import com.otoviser.app.feature.market.plateKey
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.otoviser.app.core.format.today
import com.otoviser.app.core.format.formattedShort
import com.otoviser.app.core.ui.AppCard
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppScreen
import com.otoviser.app.core.ui.AppTextField
import com.otoviser.app.core.ui.ChoiceChip
import com.otoviser.app.core.ui.DateField
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.PrimaryButton
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.core.ui.SectionLabel
import com.otoviser.app.core.ui.SelectField
import com.otoviser.app.feature.market.hhmm
import kotlinx.datetime.LocalTime

@Composable
fun BookingFormScreen(viewModel: BookingFormViewModel, onBack: () -> Unit, onCreated: (Long) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.createdBookingId) { state.createdBookingId?.let(onCreated) }

    AppScreen(title = "Randevu talebi", onBack = onBack) {
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            state.business?.let { business ->
                item {
                    Text(business.name, style = MaterialTheme.typography.titleMedium)
                    Text(business.location, color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium)
                }
                item {
                    SelectField(
                        label = "Hizmet",
                        selected = state.category,
                        options = business.categories,
                        optionLabel = { it.label },
                        onSelect = viewModel::selectCategory,
                    )
                }
            }
            if (state.campaigns.isNotEmpty()) {
                item {
                    SelectField(
                        label = "Kampanya (isteğe bağlı)",
                        selected = state.campaign,
                        options = state.campaignOptions,
                        optionLabel = { c -> c.discountPercent?.let { "%$it · ${c.title}" } ?: c.title },
                        onSelect = viewModel::selectCampaign,
                        noneLabel = "Kampanya kullanma",
                    )
                    state.campaign?.let { c ->
                        Text(
                            state.campaignProblem ?: "${c.endsOn.formattedShort()} tarihine kadar geçerli · indirim işletmede uygulanır",
                            color = if (state.campaignProblem != null) AppColors.Red.content else AppColors.Muted,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                        )
                    }
                }
            }
            item {
                DateField(label = "Tarih", date = state.date, onDateChange = { date ->
                    if (date >= today()) viewModel.selectDate(date)
                })
            }
            if (state.staff.isNotEmpty()) {
                item {
                    SelectField(
                        label = "Usta (isteğe bağlı)",
                        selected = state.staff.firstOrNull { it.id == state.staffId },
                        options = state.staff,
                        optionLabel = { it.label },
                        onSelect = { viewModel.selectStaff(it?.id) },
                        noneLabel = "Fark etmez",
                    )
                }
            }
            item { SectionLabel("Saat") }
            item { SlotPicker(state, onSelect = viewModel::selectTime) }
            item { SectionLabel("Araç") }
            if (state.vehicles.isNotEmpty()) {
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.vehicles.forEach { vehicle ->
                            ChoiceChip(
                                label = listOfNotNull(vehicle.plate, vehicle.description).joinToString(" · "),
                                selected = vehicle.plate == state.plate.plateKey(),
                                onClick = { viewModel.useVehicle(vehicle) },
                            )
                        }
                    }
                }
            }
            item {
                AppCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppTextField(state.plate, viewModel::onPlateChange, "Plaka", keyboardOptions = com.otoviser.app.feature.market.PlateKeyboard)
                        AppTextField(state.vehicle, viewModel::onVehicleChange, "Marka, model, yıl (isteğe bağlı)")
                        AppTextField(
                            value = state.note,
                            onValueChange = viewModel::onNoteChange,
                            label = "Şikayet ya da not (isteğe bağlı)",
                            singleLine = false,
                            minLines = 3,
                        )
                    }
                }
            }
            item { SectionLabel("Fotoğraflar (isteğe bağlı, en fazla 4)") }
            item {
                com.otoviser.app.feature.market.LocalPhotoPicker(state.photos, viewModel::addPhoto, viewModel::removePhoto,
                    viewModel::onPhotoError)
            }
            item { ErrorText(state.error) }
            item {
                PrimaryButton("Talebi gönder", onClick = viewModel::submit, enabled = state.canSubmit, loading = state.isSubmitting)
            }
            item {
                Text(
                    "Talebiniz işletmeye iletilir; onaylandığında randevunuz kesinleşir.",
                    color = AppColors.Muted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun SlotPicker(state: BookingFormUiState, onSelect: (LocalTime) -> Unit) {
    val slots = state.slots
    AppCard {
        when {
            slots == null || slots.date != state.date ->
                Text("Saatler yükleniyor…", color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium)
            slots.closed -> Text("Pazar günleri randevu verilmiyor. Başka bir gün seçin.", color = AppColors.Muted,
                style = MaterialTheme.typography.bodyMedium)
            else -> {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    slots.slots.forEach { slot ->
                        FilterChip(
                            selected = slot.time == state.time,
                            onClick = { onSelect(slot.time) },
                            enabled = slot.available,
                            label = { Text(slot.time.hhmm()) },
                            shape = RoundedCornerShape(10.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AppColors.Violet.container,
                                selectedLabelColor = AppColors.AccentText,
                                containerColor = AppColors.Surface,
                                labelColor = AppColors.Ink,
                                disabledContainerColor = AppColors.Subtle,
                                disabledLabelColor = AppColors.Line,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = slot.available,
                                selected = slot.time == state.time,
                                borderColor = AppColors.Line,
                                selectedBorderColor = AppColors.Accent,
                                disabledBorderColor = AppColors.Line,
                            ),
                        )
                    }
                }
                if (slots.slots.none { it.available }) {
                    Text("Bu gün için boş saat kalmadı.", color = AppColors.Danger, style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

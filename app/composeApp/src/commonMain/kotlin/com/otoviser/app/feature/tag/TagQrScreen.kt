package com.otoviser.app.feature.tag

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.network.userMessage
import com.otoviser.app.core.platform.rememberFileSharer
import com.otoviser.app.core.ui.AppCard
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.core.ui.AppScreen
import com.otoviser.app.core.ui.AppTextField
import com.otoviser.app.core.ui.CardDivider
import com.otoviser.app.core.ui.ChoiceChip
import com.otoviser.app.core.ui.ConfirmDialog
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.IconListRow
import com.otoviser.app.core.ui.LoadingContent
import com.otoviser.app.core.ui.MenuCardPadding
import com.otoviser.app.core.ui.PlateLabel
import com.otoviser.app.core.ui.PrimaryButton
import com.otoviser.app.core.ui.SectionLabel
import com.otoviser.app.core.ui.StatusChip
import com.otoviser.app.feature.campaigns.SwitchRow
import io.github.alexzhirkevich.qrose.rememberQrCodePainter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

data class TagQrUiState(
    val settings: TagSettingsDto? = null,
    val note: String = "",
    val error: String? = null,
    val saving: Boolean = false,
    val labelSize: LabelSize = LabelSize.LARGE,
    val labelTheme: LabelTheme = LabelTheme.LIGHT,
    val preparingLabel: Boolean = false,
    /** Printable A4 sheet waiting for the share sheet. */
    val labelPdf: ByteArray? = null,
)

class TagQrViewModel(private val vehicleId: Long, private val repository: TagRepository) : ViewModel() {
    private val _state = MutableStateFlow(TagQrUiState())
    val state: StateFlow<TagQrUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            safeCall { repository.settings(vehicleId) }
                .onSuccess { s -> _state.update { it.copy(settings = s, note = s.ownerNote.orEmpty(), error = null) } }
                .onFailure { e -> _state.update { it.copy(error = e.userMessage()) } }
        }
    }

    fun onNoteChange(value: String) = _state.update { it.copy(note = value.take(160)) }

    /** One switch or the note changed: saved at once, the screen shows what the server kept. */
    fun save(change: (TagSettingsBody) -> TagSettingsBody = { it }) {
        val s = _state.value.settings ?: return
        val body = change(TagSettingsBody(s.acceptsCalls, s.showPlate, s.showVehicleInfo, s.showOwnerPhone, _state.value.note.ifBlank { null },
            s.readReceipts))
        _state.update { it.copy(saving = true, settings = s.copy(acceptsCalls = body.acceptsCalls, showPlate = body.showPlate,
            showVehicleInfo = body.showVehicleInfo, showOwnerPhone = body.showOwnerPhone, readReceipts = body.readReceipts ?: s.readReceipts)) }
        viewModelScope.launch {
            safeCall { repository.updateSettings(vehicleId, body) }
                .onSuccess { saved -> _state.update { it.copy(settings = saved, saving = false) } }
                .onFailure { e -> _state.update { it.copy(saving = false, error = e.userMessage(), settings = s) } }
        }
    }

    /** Pauses the QR page for [duration], or until resumed when `null`. */
    fun pause(duration: Duration?) =
        availability(AvailabilityBody(paused = true, pausedUntil = duration?.let { (Clock.System.now() + it).toString() }))

    fun resume() = availability(AvailabilityBody(paused = false))

    private fun availability(body: AvailabilityBody) {
        viewModelScope.launch {
            safeCall { repository.setAvailability(vehicleId, body) }
                .onSuccess { s -> _state.update { it.copy(settings = s) } }
                .onFailure { e -> _state.update { it.copy(error = e.userMessage()) } }
        }
    }

    fun rotate() {
        viewModelScope.launch {
            safeCall { repository.rotate(vehicleId) }
                .onSuccess { s -> _state.update { it.copy(settings = s) } }
                .onFailure { e -> _state.update { it.copy(error = e.userMessage()) } }
        }
    }

    fun onLabelSize(size: LabelSize) = _state.update { it.copy(labelSize = size) }

    fun onLabelTheme(theme: LabelTheme) = _state.update { it.copy(labelTheme = theme) }

    fun prepareLabel() {
        val current = _state.value
        if (current.preparingLabel) return
        _state.update { it.copy(preparingLabel = true, error = null) }
        viewModelScope.launch {
            safeCall { repository.labelPdf(vehicleId, current.labelSize, current.labelTheme, current.settings?.showPlate ?: true) }
                .onSuccess { pdf -> _state.update { it.copy(preparingLabel = false, labelPdf = pdf) } }
                .onFailure { e -> _state.update { it.copy(preparingLabel = false, error = e.userMessage()) } }
        }
    }

    fun onLabelShared() = _state.update { it.copy(labelPdf = null) }
}

/**
 * A car's QR: the code to stick on the windshield, whether people can reach the owner right now, what the page
 * shows them, the printable label, and the way to the scan history and the car's messages.
 */
@Composable
fun TagQrScreen(
    viewModel: TagQrViewModel,
    onBack: () -> Unit,
    onOpenScans: () -> Unit,
    onOpenMessages: (plate: String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sharer = rememberFileSharer()
    var pauseMenu by remember { mutableStateOf(false) }
    var confirmRotate by remember { mutableStateOf(false) }
    LaunchedEffect(state.labelPdf) {
        state.labelPdf?.let { pdf ->
            sharer.share(pdf, "otoviser-qr-${state.settings?.plate ?: "etiket"}.pdf", "application/pdf")
            viewModel.onLabelShared()
        }
    }

    AppScreen(title = "Araç QR'ı", onBack = onBack) {
        val s = state.settings
        if (s == null) {
            if (state.error != null) ErrorText(state.error, Modifier.padding(20.dp)) else LoadingContent()
            return@AppScreen
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // The code itself, black on white so every camera reads it.
            AppCard {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Box(Modifier.clip(RoundedCornerShape(16.dp)).background(Color.White).padding(14.dp)) {
                        Image(rememberQrCodePainter(s.qrLink), contentDescription = "QR kod", modifier = Modifier.size(200.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    PlateLabel(s.plate)
                    s.description?.let {
                        Text(it, color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (s.scanCount == 0L) "Henüz okutulmadı" else "${s.scanCount} kez okutuldu" +
                            (s.lastScannedAt?.let { " · son ${formatDayTime(it)}" } ?: ""),
                        color = AppColors.Muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                    )
                }
            }

            // Reachable or paused.
            AppCard(contentPadding = MenuCardPadding) {
                if (s.available) {
                    IconListRow(AppIcons.Resume, AppColors.Green, "Size ulaşılabilir", onClick = { pauseMenu = true },
                        subtitle = "QR'ı okutan kişi mesaj gönderebilir",
                        trailing = { StatusChip("Açık", AppColors.Green) })
                } else {
                    IconListRow(AppIcons.Pause, AppColors.Amber, "Duraklatıldı", onClick = viewModel::resume,
                        subtitle = s.pausedUntil?.let { "${formatDayTime(it)} saatine kadar · açmak için dokunun" } ?: "Siz açana kadar · açmak için dokunun",
                        trailing = { StatusChip("Kapalı", AppColors.Amber) })
                }
            }
            if (pauseMenu) {
                AppCard(contentPadding = MenuCardPadding) {
                    Text("Ne kadar süre ulaşılamayacaksınız?", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(vertical = 10.dp))
                    listOf("1 saat" to 1.hours, "8 saat" to 8.hours, "1 gün" to 1.days, "Ben açana kadar" to null).forEachIndexed { i, (label, d) ->
                        if (i > 0) CardDivider()
                        IconListRow(AppIcons.Pause, AppColors.Amber, label, onClick = { pauseMenu = false; viewModel.pause(d) })
                    }
                }
            }

            ErrorText(state.error)

            SectionLabel("QR sayfasında görünenler")
            AppCard(contentPadding = MenuCardPadding) {
                SwitchRow(AppIcons.Visible, AppColors.Blue, "Plakayı göster", null, s.showPlate,
                    onChange = { v -> viewModel.save { it.copy(showPlate = v) } })
                CardDivider()
                SwitchRow(AppIcons.Vehicle, AppColors.Blue, "Araç bilgisini göster", s.description ?: "Marka ve model", s.showVehicleInfo,
                    onChange = { v -> viewModel.save { it.copy(showVehicleInfo = v) } })
                CardDivider()
                SwitchRow(AppIcons.Phone, AppColors.Green, "Telefonumu göster", "Kapalıyken numaranız kimseyle paylaşılmaz",
                    s.showOwnerPhone, onChange = { v -> viewModel.save { it.copy(showOwnerPhone = v) } })
            }
            AppCard {
                AppTextField(state.note, viewModel::onNoteChange, "Sayfadaki notunuz (isteğe bağlı)", singleLine = false, minLines = 2)
                Text("Örn. \"Hemen çıkarırım, mesaj atın.\"", color = AppColors.Muted, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 6.dp))
                if (state.note.trim() != s.ownerNote.orEmpty()) {
                    TextButton(onClick = { viewModel.save() }, modifier = Modifier.align(Alignment.End)) {
                        Text("Notu kaydet", color = AppColors.AccentText)
                    }
                }
            }

            SectionLabel("Sohbet")
            AppCard(contentPadding = MenuCardPadding) {
                SwitchRow(AppIcons.ReadReceipt, AppColors.Blue, "Okundu bilgisi",
                    if (s.readReceipts) "Mesajı okuduğunuzda karşı taraf mavi tik görür" else "Kapalı: siz de karşı tarafın okuduğunu görmezsiniz",
                    s.readReceipts, onChange = { v -> viewModel.save { it.copy(readReceipts = v) } })
            }

            SectionLabel("Etiket")
            AppCard {
                Text("Yazdırıp ön camın iç yüzüne yapıştırın.", color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LabelSize.entries.forEach { ChoiceChip(it.label, state.labelSize == it, onClick = { viewModel.onLabelSize(it) }) }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LabelTheme.entries.forEach { ChoiceChip(it.label, state.labelTheme == it, onClick = { viewModel.onLabelTheme(it) }) }
                }
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Etiketi paylaş / yazdır", onClick = viewModel::prepareLabel, loading = state.preparingLabel,
                    modifier = Modifier.fillMaxWidth())
            }

            SectionLabel("Geçmiş")
            AppCard(contentPadding = MenuCardPadding) {
                IconListRow(AppIcons.Message, AppColors.Green, "Bu aracın mesajları", onClick = { onOpenMessages(s.plate) },
                    subtitle = if (s.unreadMessages > 0) "${s.unreadMessages} okunmamış" else "QR'dan gelen mesajlar")
                CardDivider()
                IconListRow(AppIcons.History, AppColors.Amber, "Okutma geçmişi", onClick = onOpenScans,
                    subtitle = "Ne zaman okutuldu, ardından yazıldı mı")
                CardDivider()
                IconListRow(AppIcons.Rotate, AppColors.Red, "QR kodu yenile", onClick = { confirmRotate = true },
                    subtitle = "Etiket kaybolduysa ya da kopyalandıysa")
            }
        }
    }

    if (confirmRotate) {
        ConfirmDialog(
            title = "QR kod yenilensin mi?",
            message = "Yapıştırdığınız etiket hemen çalışmaz hale gelir; yeni etiketi yazdırmanız gerekir.",
            confirmLabel = "Yenile",
            onConfirm = { confirmRotate = false; viewModel.rotate() },
            onDismiss = { confirmRotate = false },
        )
    }
}

/** "9 Kas 14:05" in the device's time zone. */
fun formatDayTime(iso: String): String = runCatching {
    val local = kotlin.time.Instant.parse(iso).toLocalDateTime(kotlinx.datetime.TimeZone.currentSystemDefault())
    "${local.day} ${com.otoviser.app.core.format.MonthNamesShort[local.month.ordinal]} " +
        "${local.hour.toString().padStart(2, '0')}:${local.minute.toString().padStart(2, '0')}"
}.getOrDefault("")

/** "14:05" today, "9 Kas" otherwise: for list rows. */
fun formatShortTime(iso: String): String = runCatching {
    val local = kotlin.time.Instant.parse(iso).toLocalDateTime(kotlinx.datetime.TimeZone.currentSystemDefault())
    if (local.date == com.otoviser.app.core.format.today()) {
        "${local.hour.toString().padStart(2, '0')}:${local.minute.toString().padStart(2, '0')}"
    } else {
        "${local.day} ${com.otoviser.app.core.format.MonthNamesShort[local.month.ordinal]}"
    }
}.getOrDefault("")

package com.otoviser.app.feature.help

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.format.formatInstantDay
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.network.userMessage
import com.otoviser.app.core.platform.APP_VERSION
import com.otoviser.app.core.platform.platformName
import com.otoviser.app.core.ui.AppCard
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.core.ui.AppScreen
import com.otoviser.app.core.ui.AppTextField
import com.otoviser.app.core.ui.CardDivider
import com.otoviser.app.core.ui.ChoiceChip
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.IconListRow
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.MenuCardPadding
import com.otoviser.app.core.ui.PrimaryButton
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.core.ui.SectionLabel
import com.otoviser.app.core.ui.StatusChip
import com.otoviser.app.feature.market.InboxRepository
import com.otoviser.app.feature.market.SupportBody
import com.otoviser.app.feature.market.SupportStatus
import com.otoviser.app.feature.market.SupportTicketDto
import com.otoviser.app.feature.market.SupportTopic
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/* ------------------------------------------------------------------ Help centre */

private data class Faq(val question: String, val answer: String)

private val CustomerFaq = listOf(
    Faq("Randevu talebim ne zaman onaylanır?",
        "İşletme talebinizi gördüğünde onaylar ya da reddeder; sonucu bildirim olarak alırsınız. Onaylanana kadar randevu \"Onay bekliyor\" görünür."),
    Faq("Randevumu nasıl iptal ederim?",
        "Randevularım'dan randevuyu açıp \"İptal et\"e basın. Başlamış ya da tamamlanmış bir randevu iptal edilemez."),
    Faq("Fiyatlar kesin mi?",
        "İşletmelerin yazdığı fiyatlar tahminidir; kesin tutar aracınız incelendikten sonra belli olur. Teklif iste ile birden çok işletmeden fiyat alabilirsiniz."),
    Faq("Kampanyadan nasıl yararlanırım?",
        "Kampanya kartındaki \"Randevu al\" ile randevu formu kampanya seçili açılır. İndirim işletmede uygulanır."),
    Faq("Kampanya bildirimlerini nasıl kapatırım?",
        "Hesabım'daki \"Kampanya bildirimleri\" anahtarıyla hepsini, bir kampanya ekranındaki anahtarla yalnızca o işletmeninkileri kapatabilirsiniz."),
    Faq("\"Onaylı işletme\" rozeti ne demek?",
        "İşletmenin vergi bilgileri OtoViser ekibi tarafından kontrol edildi demektir."),
    Faq("Hesabımı nasıl silerim?",
        "Hesabım → Hesabımı sil. Kişisel bilgileriniz kalıcı olarak silinir; açık randevularınız iptal edilir."),
)

private val ProviderFaq = listOf(
    Faq("Randevu taleplerini nereden yönetirim?",
        "Talepler sekmesinde bekleyen talepleri onaylayabilir ya da reddedebilirsiniz; onaylı ve geçmiş randevular da orada."),
    Faq("Aynı saate kaç araç alabilirim?",
        "Usta eklediyseniz her usta bir saatte bir araç alır. Usta yoksa İşletmem → Çalışma düzeni'nden sayıyı seçersiniz."),
    Faq("\"Onaylı işletme\" rozetini nasıl alırım?",
        "İşletmem → Onaylı işletme rozeti'nden vergi numaranızla ya da vergi levhanızın fotoğrafıyla başvurun. Sonucu bildirim olarak alırsınız."),
    Faq("Kampanyam kimlere bildirilir?",
        "Kampanya başladığında işletmenizi favorilere ekleyen, sizden hizmet almış ya da Müşterilerim listenizde olan ve bildirime izin vermiş araç sahiplerine gider."),
    Faq("Neden \"Yakınımdakiler\"de görünmüyorum?",
        "İşletmem → İşletme bilgileri'nden dükkândayken konumunuzu işaretleyin."),
    Faq("Değerlendirmelere nasıl cevap veririm?",
        "İşletmem → Değerlendirmeler'den yoruma cevap yazın; cevabınız işletme sayfanızda yorumun altında görünür."),
)

/** Common questions for the user's role, then a way to write to the team. */
@Composable
fun HelpCenterScreen(isProvider: Boolean, onBack: () -> Unit, onReportProblem: () -> Unit) {
    val faq = if (isProvider) ProviderFaq else CustomerFaq
    var open by remember { mutableStateOf<Int?>(null) }
    AppScreen(title = "Yardım merkezi", onBack = onBack) {
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            item { SectionLabel("Sık sorulanlar") }
            item {
                AppCard(contentPadding = MenuCardPadding) {
                    faq.forEachIndexed { index, item ->
                        if (index > 0) CardDivider()
                        Column(
                            Modifier.fillMaxWidth().clickable { open = if (open == index) null else index }.padding(vertical = 14.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(item.question, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                Icon(if (open == index) AppIcons.Up else AppIcons.Expand, contentDescription = null,
                                    tint = AppColors.Muted, modifier = Modifier.size(18.dp))
                            }
                            AnimatedVisibility(open == index) {
                                Text(item.answer, color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(top = 8.dp))
                            }
                        }
                    }
                }
            }
            item { SectionLabel("Bize ulaşın") }
            item {
                AppCard(contentPadding = MenuCardPadding) {
                    IconListRow(AppIcons.Bug, AppColors.Red, "Sorun bildir", onClick = onReportProblem,
                        subtitle = "Ekibimiz inceleyip size bildirimle döner")
                }
            }
        }
    }
}

/* ------------------------------------------------------------------ Sorun bildir */

data class ReportProblemUiState(
    val topic: SupportTopic? = null,
    val message: String = "",
    val isSending: Boolean = false,
    val sent: Boolean = false,
    val history: List<SupportTicketDto> = emptyList(),
    val error: String? = null,
) {
    val canSend: Boolean get() = topic != null && message.trim().length >= 10 && !isSending
}

class ReportProblemViewModel(private val repository: InboxRepository) : ViewModel() {
    private val _state = MutableStateFlow(ReportProblemUiState())
    val state: StateFlow<ReportProblemUiState> = _state.asStateFlow()

    init {
        loadHistory()
    }

    private fun loadHistory() {
        viewModelScope.launch {
            safeCall { repository.mySupportTickets() }.onSuccess { list -> _state.update { it.copy(history = list) } }
        }
    }

    fun selectTopic(topic: SupportTopic) = _state.update { it.copy(topic = topic, error = null, sent = false) }
    fun onMessage(value: String) = _state.update { it.copy(message = value.take(2000), error = null, sent = false) }

    fun send() {
        val s = _state.value
        val topic = s.topic ?: return
        if (!s.canSend) return
        _state.update { it.copy(isSending = true, error = null) }
        viewModelScope.launch {
            safeCall { repository.sendSupport(SupportBody(topic, s.message.trim(), platformName, APP_VERSION)) }
                .onSuccess { ticket ->
                    _state.update { it.copy(isSending = false, sent = true, topic = null, message = "", history = listOf(ticket) + it.history) }
                }
                .onFailure { e -> _state.update { it.copy(isSending = false, error = e.userMessage()) } }
        }
    }
}

@Composable
fun ReportProblemScreen(viewModel: ReportProblemViewModel, isProvider: Boolean, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val topics = SupportTopic.entries.filter { if (isProvider) it.forProvider else it.forCustomer }
    AppScreen(title = "Sorun bildir", onBack = onBack) {
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing, modifier = Modifier.weight(1f)) {
            item { SectionLabel("Sorun türü") }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    topics.forEach { topic -> ChoiceChip(topic.label, selected = state.topic == topic, onClick = { viewModel.selectTopic(topic) }) }
                }
            }
            item { SectionLabel("Ne oldu?") }
            item {
                AppTextField(state.message, viewModel::onMessage, "Sorunu birkaç cümleyle anlatın", singleLine = false, minLines = 5)
                Text("Hangi ekranda, ne yaparken oldu? Uygulama sürümü ve cihaz türü otomatik eklenir.",
                    color = AppColors.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
            }
            state.error?.let { item { ErrorText(it) } }
            if (state.sent) {
                item {
                    Text("Bildiriminiz alındı. Ekibimiz inceleyip size bildirimle dönecek.", color = AppColors.Green.content,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
            item { PrimaryButton("Gönder", onClick = viewModel::send, enabled = state.canSend, loading = state.isSending) }
            if (state.history.isNotEmpty()) {
                item { Spacer(Modifier.height(8.dp)); SectionLabel("Önceki bildirimleriniz") }
                item {
                    AppCard(contentPadding = MenuCardPadding) {
                        state.history.forEachIndexed { index, ticket ->
                            if (index > 0) CardDivider()
                            Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(ticket.topic.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    if (ticket.status == SupportStatus.RESOLVED) StatusChip("Yanıtlandı", AppColors.Green)
                                    else StatusChip("İnceleniyor", AppColors.Amber)
                                }
                                Text(ticket.message, color = AppColors.Muted, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                ticket.answer?.let {
                                    Text("OtoViser: $it", style = MaterialTheme.typography.bodyMedium)
                                }
                                Text(formatInstantDay(ticket.createdAt), color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

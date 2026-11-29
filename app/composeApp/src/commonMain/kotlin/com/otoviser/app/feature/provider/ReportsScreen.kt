package com.otoviser.app.feature.provider

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.format.formatMoneyShort
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.network.userMessage
import com.otoviser.app.core.ui.AppCard
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.core.ui.AppScreen
import com.otoviser.app.core.ui.CardDivider
import com.otoviser.app.core.ui.ChoiceChip
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.HeaderIconButton
import com.otoviser.app.core.ui.IconListRow
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.LoadingContent
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.feature.market.ProviderRepository
import com.otoviser.app.feature.market.ReportBucketDto
import com.otoviser.app.feature.market.ReportDto
import com.otoviser.app.feature.market.ReportPeriod
import com.otoviser.app.feature.market.ratingLabel
import com.otoviser.app.feature.market.trName
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The report cards; each picks its own period. */
enum class ReportSection { SUMMARY, CHART, SERVICES, STAFF, CUSTOMERS, CAMPAIGNS, DAYS, RATINGS }

/** Short labels for the per-card period switch. */
val ReportPeriod.short: String get() = when (this) {
    ReportPeriod.WEEK -> "1H"
    ReportPeriod.MONTH -> "1A"
    ReportPeriod.QUARTER -> "3A"
    ReportPeriod.YEAR -> "1Y"
}

data class ReportsUiState(
    /** Reports already loaded, by period (the current one of each kind). */
    val reports: Map<ReportPeriod, ReportDto> = emptyMap(),
    val periods: Map<ReportSection, ReportPeriod> = ReportSection.entries.associateWith { ReportPeriod.MONTH },
    val error: String? = null,
) {
    fun periodOf(section: ReportSection): ReportPeriod = periods[section] ?: ReportPeriod.MONTH
    fun reportOf(section: ReportSection): ReportDto? = reports[periodOf(section)]
}

class ReportsViewModel(private val repository: ProviderRepository) : ViewModel() {

    private val _state = MutableStateFlow(ReportsUiState())
    val state: StateFlow<ReportsUiState> = _state.asStateFlow()
    private val loading = mutableSetOf<ReportPeriod>()

    /** Reloads every period in use, e.g. when the tab opens again. */
    fun refresh() {
        _state.value.periods.values.toSet().forEach { fetch(it) }
    }

    fun setPeriod(section: ReportSection, period: ReportPeriod) {
        _state.update { it.copy(periods = it.periods + (section to period)) }
        if (period !in _state.value.reports) fetch(period)
    }

    private fun fetch(period: ReportPeriod) {
        if (!loading.add(period)) return
        viewModelScope.launch {
            safeCall { repository.report(period, 0) }
                .onSuccess { report -> _state.update { it.copy(reports = it.reports + (period to report), error = null) } }
                .onFailure { error -> _state.update { it.copy(error = error.userMessage()) } }
            loading.remove(period)
        }
    }
}

private enum class ChartMode(val label: String) { BOOKINGS("Randevu"), REVENUE("Ciro") }

/**
 * "Raporlar": summary, chart, services, technicians, customers, busy days and ratings. Each card has its own period
 * switch (1H · 1A · 3A · 1Y) in its top-right corner.
 */
@Composable
fun ReportsScreen(
    viewModel: ReportsViewModel,
    onOpenReviews: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenStaff: () -> Unit,
    onOpenCampaigns: () -> Unit,
    bell: @Composable () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refresh() }

    AppScreen(title = "Raporlar", actions = {
        HeaderIconButton(AppIcons.Ready, "Usta takvimi", onOpenCalendar)
        bell()
    }) {
        if (state.reports.isEmpty()) {
            if (state.error != null) ErrorText(state.error, Modifier.padding(20.dp)) else LoadingContent()
            return@AppScreen
        }
        val current = state.reports.values.first()
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            if (current.pending > 0 || current.upcoming > 0) {
                item {
                    AppCard {
                        IconListRow(AppIcons.Pending, AppColors.Amber, "${current.pending} talep onay bekliyor", onClick = null,
                            subtitle = "${current.upcoming} onaylı randevu yaklaşıyor")
                    }
                }
            }
            item { SummaryCard(state, viewModel) }
            item { ChartCard(state, viewModel) }
            item { ServicesCard(state, viewModel) }
            item { StaffCard(state, viewModel, onOpenStaff) }
            item { CustomersCard(state, viewModel) }
            item { CampaignsCard(state, viewModel, onOpenCampaigns) }
            item { DaysCard(state, viewModel) }
            item { RatingsCard(state, viewModel, onOpenReviews) }
            item {
                Text("Ciro, tamamlanan işlerin hizmet fiyatlarından tahmin edilir (aralıksa ortası). " +
                    "1H bu hafta, 1A bu ay, 3A son üç ay, 1Y bu yıl.", color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** A report card: title and the period's name on the left, the period switch on the right. */
@Composable
private fun ReportCard(
    title: String,
    section: ReportSection,
    state: ReportsUiState,
    viewModel: ReportsViewModel,
    onClick: (() -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.(ReportDto) -> Unit,
) {
    val report = state.reportOf(section)
    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(report?.title ?: "…", color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
            }
            PeriodSwitch(state.periodOf(section)) { viewModel.setPeriod(section, it) }
        }
        Spacer(Modifier.height(12.dp))
        if (report == null) {
            Text("Yükleniyor…", color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
        } else {
            content(report)
        }
    }
}

@Composable
private fun PeriodSwitch(selected: ReportPeriod, onSelect: (ReportPeriod) -> Unit) {
    Row(Modifier.background(AppColors.Subtle, RoundedCornerShape(8.dp)).padding(2.dp)) {
        ReportPeriod.entries.forEach { period ->
            val on = period == selected
            Text(
                period.short,
                style = MaterialTheme.typography.labelMedium,
                color = if (on) AppColors.AccentText else AppColors.Muted,
                modifier = Modifier
                    .background(if (on) AppColors.Surface else Color.Transparent, RoundedCornerShape(6.dp))
                    .clickable { onSelect(period) }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun SummaryCard(state: ReportsUiState, viewModel: ReportsViewModel) =
    ReportCard("Özet", ReportSection.SUMMARY, state, viewModel) { report ->
        val now = report.summary
        val before = report.previous
        Row {
            Figure(now.bookings.toString(), "Randevu" , Modifier.weight(1f), change(now.bookings.toLong(), before.bookings.toLong()))
            Figure(formatMoneyShort(now.revenue.toDouble()), "Tahmini ciro", Modifier.weight(1f), change(now.revenue, before.revenue))
        }
        Spacer(Modifier.height(12.dp))
        Row {
            Figure(now.completionRate?.let { "%$it" } ?: "—", "Tamamlanma", Modifier.weight(1f), "${now.completed} iş")
            Figure(now.cancelled.toString(), "İptal / ret", Modifier.weight(1f), null)
        }
        if (now.unpricedCompleted > 0) {
            Spacer(Modifier.height(10.dp))
            Text("Fiyatı girilmemiş hizmetlerden ${now.unpricedCompleted} iş ciroya katılmadı.",
                color = AppColors.Amber.content, style = MaterialTheme.typography.bodySmall)
        }
    }

@Composable
private fun ChartCard(state: ReportsUiState, viewModel: ReportsViewModel) {
    var mode by remember { mutableStateOf(ChartMode.BOOKINGS) }
    ReportCard("Dağılım", ReportSection.CHART, state, viewModel) { report ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChartMode.entries.forEach { ChoiceChip(it.label, selected = it == mode, onClick = { mode = it }) }
        }
        Spacer(Modifier.height(16.dp))
        Bars(report.series, mode)
    }
}

@Composable
private fun ServicesCard(state: ReportsUiState, viewModel: ReportsViewModel) =
    ReportCard("Hizmetler", ReportSection.SERVICES, state, viewModel) { report ->
        if (report.services.isEmpty()) Text("Bu dönemde randevu yok.", color = AppColors.Muted)
        report.services.forEachIndexed { index, row ->
            if (index > 0) CardDivider()
            Column(Modifier.padding(vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(row.category.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Text(formatMoneyShort(row.revenue.toDouble()), style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(4.dp))
                Bar(row.percent / 100f, row.category.tone.content, Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                Text("${row.bookings} randevu · %${row.percent} · ${row.completed} tamamlandı", color = AppColors.Muted,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }

@Composable
private fun StaffCard(state: ReportsUiState, viewModel: ReportsViewModel, onOpenStaff: () -> Unit) =
    ReportCard("Ustalar", ReportSection.STAFF, state, viewModel) { report ->
        if (report.staff.isEmpty()) {
            Text("Usta eklediğinizde her ustanın iş sayısı ve cirosu burada görünür.", color = AppColors.Muted,
                style = MaterialTheme.typography.bodyMedium)
        } else {
            TableHeader("Usta", "Randevu", "Biten", "Ciro")
            report.staff.forEach { row ->
                CardDivider()
                TableRow(row.name, row.bookings.toString(), row.completed.toString(), formatMoneyShort(row.revenue.toDouble()),
                    muted = row.staffId == null)
            }
        }
        Spacer(Modifier.height(4.dp))
        CardDivider()
        IconListRow(AppIcons.Staff, AppColors.Teal, "Ustaları yönet", onClick = onOpenStaff)
    }

@Composable
private fun CustomersCard(state: ReportsUiState, viewModel: ReportsViewModel) =
    ReportCard("Müşteriler", ReportSection.CUSTOMERS, state, viewModel) { report ->
        val c = report.customers
        Row {
            Figure(c.total.toString(), "Müşteri", Modifier.weight(1f), null)
            Figure(c.newcomers.toString(), "Yeni", Modifier.weight(1f), null)
            Figure(c.returning.toString(), "Tekrar gelen", Modifier.weight(1f), null)
        }
        if (c.total > 0) {
            Spacer(Modifier.height(10.dp))
            Bar(c.returning.toFloat() / c.total, AppColors.Violet.content, Modifier.fillMaxWidth())
            Spacer(Modifier.height(4.dp))
            Text("Tekrar gelen müşteri oranı: %${c.returning * 100 / c.total}", color = AppColors.Muted,
                style = MaterialTheme.typography.bodySmall)
        }
    }

/** How many bookings each campaign brought, and how many of them were first-time customers. */
@Composable
private fun CampaignsCard(state: ReportsUiState, viewModel: ReportsViewModel, onOpenCampaigns: () -> Unit) =
    ReportCard("Kampanyalar", ReportSection.CAMPAIGNS, state, viewModel) { report ->
        if (report.campaigns.isEmpty()) {
            Text("Bu dönemde kampanyayla alınan randevu yok. Müşteriler kampanya kartındaki \"Randevu al\" ile geldiğinde burada görünür.",
                color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium)
        } else {
            TableHeader("Kampanya", "Randevu", "Yeni", "Ciro")
            report.campaigns.forEach { row ->
                CardDivider()
                TableRow(row.label, row.bookings.toString(), row.newCustomers.toString(), formatMoneyShort(row.revenue.toDouble()),
                    muted = row.id == null)
            }
            Spacer(Modifier.height(4.dp))
            Text("Yeni: işletmenize ilk kez kampanyayla gelen müşteri. Ciro indirim düşülerek tahmin edilir.",
                color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(4.dp))
        CardDivider()
        IconListRow(AppIcons.Campaign, AppColors.Violet, "Kampanyalarım", onClick = onOpenCampaigns)
    }

@Composable
private fun DaysCard(state: ReportsUiState, viewModel: ReportsViewModel) =
    ReportCard("Yoğun günler", ReportSection.DAYS, state, viewModel) { report ->
        if (report.busiestDays.isEmpty()) Text("Bu dönemde randevu yok.", color = AppColors.Muted)
        val max = (report.busiestDays.maxOfOrNull { it.count } ?: 0).coerceAtLeast(1)
        report.busiestDays.take(3).forEachIndexed { index, day ->
            if (index > 0) Spacer(Modifier.height(10.dp))
            Row {
                Text(day.day.trName(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text("${day.count} randevu", color = AppColors.Muted, style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(4.dp))
            Bar(day.count.toFloat() / max, AppColors.Violet.content, Modifier.fillMaxWidth())
        }
    }

@Composable
private fun RatingsCard(state: ReportsUiState, viewModel: ReportsViewModel, onOpenReviews: () -> Unit) =
    ReportCard("Değerlendirmeler", ReportSection.RATINGS, state, viewModel, onClick = onOpenReviews) { report ->
        val r = report.ratings
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(92.dp)) {
                Text(r.periodAverage?.ratingLabel() ?: "—", style = MaterialTheme.typography.headlineMedium)
                Text("${r.periodCount} yorum", color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val max = (r.stars.maxOrNull() ?: 0).coerceAtLeast(1)
                for (star in 5 downTo 1) {
                    val count = r.stars.getOrElse(star - 1) { 0 }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("$star", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(14.dp))
                        Bar(count.toFloat() / max, AppColors.Amber.content, Modifier.weight(1f))
                        Text("$count", style = MaterialTheme.typography.labelMedium, color = AppColors.Muted,
                            textAlign = TextAlign.End, modifier = Modifier.width(26.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("Soldaki puan bu dönemin işlerine gelen yorumlardan; yıldız dağılımı tüm zamanlar " +
            "(${r.count} yorum, ortalama ${r.average?.ratingLabel() ?: "—"}).",
            color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
        if (r.unanswered > 0) {
            Spacer(Modifier.height(6.dp))
            Text("${r.unanswered} değerlendirme cevap bekliyor →", color = AppColors.AccentText, style = MaterialTheme.typography.labelLarge)
        }
    }

@Composable
private fun Bars(series: List<ReportBucketDto>, mode: ChartMode) {
    val values = series.map { if (mode == ChartMode.BOOKINGS) it.bookings.toLong() else it.revenue }
    val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val dense = series.size > 7
    Row(horizontalArrangement = Arrangement.spacedBy(if (dense) 4.dp else 8.dp), verticalAlignment = Alignment.Bottom,
        modifier = Modifier.fillMaxWidth()) {
        series.forEachIndexed { index, bucket ->
            val value = values[index]
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                if (!dense || value > 0) {
                    Text(if (mode == ChartMode.BOOKINGS) value.toString() else compactMoney(value),
                        style = MaterialTheme.typography.labelSmall, color = if (value > 0) AppColors.Ink else AppColors.Muted, maxLines = 1)
                } else {
                    Text("", style = MaterialTheme.typography.labelSmall)
                }
                Spacer(Modifier.height(4.dp))
                Box(Modifier.height(110.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    Box(
                        Modifier.fillMaxWidth(0.72f).fillMaxHeight((value.toFloat() / max).coerceAtLeast(0.02f))
                            .background(if (value > 0) AppColors.AccentText else AppColors.Violet.container, RoundedCornerShape(5.dp)),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(bucket.label, style = MaterialTheme.typography.labelSmall, color = AppColors.Muted, maxLines = 1,
                    overflow = TextOverflow.Clip)
            }
        }
    }
}

@Composable
private fun TableHeader(vararg titles: String) {
    Row(Modifier.padding(bottom = 6.dp)) {
        titles.forEachIndexed { i, t ->
            Text(t, style = MaterialTheme.typography.labelMedium, color = AppColors.Muted,
                textAlign = if (i == 0) TextAlign.Start else TextAlign.End, modifier = Modifier.weight(if (i == 0) 2f else 1f))
        }
    }
}

@Composable
private fun TableRow(name: String, a: String, b: String, c: String, muted: Boolean) {
    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = MaterialTheme.typography.bodyMedium, color = if (muted) AppColors.Amber.content else AppColors.Ink,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(2f))
        listOf(a, b, c).forEach {
            Text(it, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun Figure(value: String, label: String, modifier: Modifier, note: String?) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
        Text(label, color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
        if (!note.isNullOrEmpty()) {
            Text(note, style = MaterialTheme.typography.labelMedium,
                color = when {
                    note.startsWith("↑") -> AppColors.Green.content
                    note.startsWith("↓") -> AppColors.Red.content
                    else -> AppColors.Muted
                })
        }
    }
}

@Composable
private fun Bar(fraction: Float, color: Color, modifier: Modifier) {
    Box(modifier.height(8.dp).background(AppColors.Subtle, RoundedCornerShape(4.dp))) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(8.dp).background(color, RoundedCornerShape(4.dp)))
    }
}

/** "↑%12 önceki döneme göre"; `null` when there is nothing to compare with. */
private fun change(now: Long, before: Long): String? = when {
    before == 0L -> null
    now == before -> "= önceki dönem"
    now > before -> "↑%${(now - before) * 100 / before} önceki döneme göre"
    else -> "↓%${(before - now) * 100 / before} önceki döneme göre"
}

/** "₺12,4B" style label that fits under a narrow bar. */
private fun compactMoney(value: Long): String = when {
    value >= 1_000_000 -> "₺${value / 100_000 / 10.0}M".replace('.', ',')
    value >= 1_000 -> "₺${value / 100 / 10.0}B".replace('.', ',')
    else -> "₺$value"
}

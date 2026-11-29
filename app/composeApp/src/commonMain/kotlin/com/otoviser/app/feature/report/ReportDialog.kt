package com.otoviser.app.feature.report

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.network.userMessage
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppTextField
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.feature.market.InboxRepository
import com.otoviser.app.feature.market.ReportBody
import com.otoviser.app.feature.market.ReportReason
import kotlinx.coroutines.launch

/** What is being reported; exactly one id is set. */
data class ReportTarget(val businessId: Long? = null, val reviewId: Long? = null, val name: String)

/**
 * "Bildir": pick a reason, optionally explain. The report goes to the OtoViser team; [onSent] gets the thank-you
 * text to show once the dialog closes.
 */
@Composable
fun ReportDialog(target: ReportTarget, repository: InboxRepository, onDismiss: () -> Unit, onSent: (String) -> Unit) {
    val reasons = ReportReason.entries.filter { if (target.reviewId != null) it.forReview else it.forBusiness }
    var reason by remember { mutableStateOf<ReportReason?>(null) }
    var description by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!sending) onDismiss() },
        containerColor = AppColors.Surface,
        title = { Text(if (target.reviewId != null) "Değerlendirmeyi bildir" else "İşletmeyi bildir", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(target.name, color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium)
                reasons.forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { reason = option },
                    ) {
                        RadioButton(selected = reason == option, onClick = { reason = option },
                            colors = RadioButtonDefaults.colors(selectedColor = AppColors.AccentText))
                        Text(option.label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                AppTextField(description, { description = it.take(500) }, "Açıklama (isteğe bağlı)", singleLine = false,
                    minLines = 3, modifier = Modifier.padding(top = 4.dp))
                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(
                enabled = reason != null && !sending,
                onClick = {
                    val chosen = reason ?: return@TextButton
                    sending = true
                    error = null
                    scope.launch {
                        safeCall {
                            repository.report(ReportBody(target.businessId, target.reviewId, chosen, description.trim().ifEmpty { null }))
                        }.onSuccess {
                            onSent("Bildiriminiz OtoViser ekibine iletildi; en kısa sürede incelenecek.")
                        }.onFailure {
                            error = it.userMessage()
                            sending = false
                        }
                    }
                },
            ) { Text(if (sending) "Gönderiliyor…" else "Gönder", color = if (reason != null) AppColors.Danger else AppColors.Muted) }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !sending) { Text("Vazgeç", color = AppColors.Ink) } },
    )
}

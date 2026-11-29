package com.otoviser.app.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.otoviser.app.core.format.turkishLowercase

/**
 * Full-screen list to pick one of many options, e.g. one of the 81 provinces: a title bar with a close button,
 * a search box that filters as you type (Turkish case rules) and a plain list with the current choice ticked.
 * [noneLabel] adds a first row that clears the choice.
 */
@Composable
fun <T> PickerScreen(
    title: String,
    options: List<T>,
    selected: T?,
    optionLabel: (T) -> String,
    onSelect: (T?) -> Unit,
    onDismiss: () -> Unit,
    noneLabel: String? = null,
    searchLabel: String = "Ara",
) {
    var query by remember { mutableStateOf("") }
    val key = query.trim().turkishLowercase()
    val matches = options.filter { key.isEmpty() || optionLabel(it).turkishLowercase().contains(key) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(AppColors.Base)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().height(64.dp).padding(start = 4.dp, end = 8.dp),
            ) {
                IconButton(onClick = onDismiss) { Icon(AppIcons.Close, contentDescription = "Kapat") }
                Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            }
            Box(Modifier.padding(horizontal = 20.dp)) {
                AppTextField(query, { query = it.take(40) }, searchLabel, leadingIcon = AppIcons.Search)
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
                if (noneLabel != null && key.isEmpty()) {
                    item {
                        PickerRow(noneLabel, isSelected = selected == null, muted = true) { onSelect(null) }
                    }
                }
                items(matches) { option ->
                    PickerRow(optionLabel(option), isSelected = option == selected) { onSelect(option) }
                }
                if (matches.isEmpty()) {
                    item {
                        Text("Sonuç bulunamadı", color = AppColors.Muted, modifier = Modifier.padding(vertical = 20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerRow(label: String, isSelected: Boolean, muted: Boolean = false, onClick: () -> Unit) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 16.dp, horizontal = 4.dp),
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isSelected) FontWeight.SemiBold else null,
                color = when {
                    isSelected -> AppColors.AccentText
                    muted -> AppColors.Muted
                    else -> AppColors.Ink
                },
                modifier = Modifier.weight(1f),
            )
            if (isSelected) {
                Spacer(Modifier.width(8.dp))
                Icon(AppIcons.Check, contentDescription = "Seçili", tint = AppColors.AccentText, modifier = Modifier.size(20.dp))
            }
        }
        HorizontalDivider(color = AppColors.Line)
    }
}

package com.otoviser.app.core.ui

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.toUpperCase
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val CardShape = RoundedCornerShape(16.dp)
private val ControlShape = RoundedCornerShape(14.dp)

/** Side padding of a card's content; list rows and dividers reach past it to the card's edges. */
private val CardInset = 16.dp

/** For cards that are only a list of rows: the rows' own padding gives the height, so none above or below. */
val MenuCardPadding = PaddingValues(horizontal = CardInset)

/**
 * Lets a row or divider inside a card's [CardInset] padding span the whole card width, so the press highlight and
 * the lines run edge to edge (the card's rounded clip trims the corners).
 */
fun Modifier.bleedToCardEdges(): Modifier = layout { measurable, constraints ->
    val extra = CardInset.roundToPx() * 2
    if (!constraints.hasBoundedWidth) {
        val placeable = measurable.measure(constraints)
        return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
    val placeable = measurable.measure(
        constraints.copy(minWidth = constraints.minWidth + extra, maxWidth = constraints.maxWidth + extra),
    )
    layout(placeable.width - extra, placeable.height) { placeable.place(-extra / 2, 0) }
}

/** White card with a thin grey outline and no shadow. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(AppColors.Surface)
            .border(1.dp, AppColors.Line, CardShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        content = content,
    )
}

/** Plain white page with a 64dp title row; [onBack] adds a back arrow for detail screens. */
@Composable
fun AppScreen(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Base)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(start = if (onBack == null) 20.dp else 4.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(AppIcons.Back, contentDescription = "Geri")
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            actions()
        }
        content()
    }
}

/** Header action: an icon on a soft violet square, as on the add buttons. */
@Composable
fun HeaderIconButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit, tone: Tone = AppColors.Violet) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(tone.container)
            .clickable(onClick = onClick),
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tone.content, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = ControlShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = AppColors.Accent,
            contentColor = Color.White,
            disabledContainerColor = AppColors.Violet.container,
            disabledContentColor = AppColors.Muted,
        ),
        modifier = modifier.fillMaxWidth().height(52.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
        } else {
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: Tone = AppColors.Violet,
    icon: ImageVector? = null,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = ControlShape,
        elevation = null,
        colors = ButtonDefaults.buttonColors(
            containerColor = tone.container,
            contentColor = tone.content,
            disabledContainerColor = AppColors.Subtle,
            disabledContentColor = AppColors.Muted,
        ),
        modifier = modifier.fillMaxWidth().height(52.dp),
    ) {
        icon?.let {
            Icon(it, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    singleLine: Boolean = true,
    minLines: Int = 1,
    leadingIcon: ImageVector? = null,
    suffix: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        leadingIcon = leadingIcon?.let { { Icon(it, contentDescription = null, tint = AppColors.Muted, modifier = Modifier.size(20.dp)) } },
        suffix = suffix?.let { { Text(it, color = AppColors.Muted) } },
        shape = ControlShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AppColors.AccentText,
            unfocusedBorderColor = AppColors.Line,
            focusedLabelColor = AppColors.AccentText,
            unfocusedLabelColor = AppColors.Muted,
            focusedContainerColor = AppColors.Surface,
            unfocusedContainerColor = AppColors.Surface,
            cursorColor = AppColors.AccentText,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

/**
 * Read-only field styled like [AppTextField]. Short lists open a menu as wide as the field; lists longer than
 * [PickerThreshold] (the provinces) open a full-screen [PickerScreen] with search instead.
 */
@Composable
fun <T> SelectField(
    label: String,
    selected: T?,
    options: List<T>,
    optionLabel: (T) -> String,
    onSelect: (T?) -> Unit,
    modifier: Modifier = Modifier,
    noneLabel: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    var fieldWidth by remember { mutableStateOf(0) }
    val density = LocalDensity.current
    val fullScreen = options.size > PickerThreshold

    Box(modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { fieldWidth = it.width }
                .clip(ControlShape)
                .background(AppColors.Surface)
                .border(1.dp, if (expanded) AppColors.AccentText else AppColors.Line, ControlShape)
                .clickable { expanded = true }
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = AppColors.Muted)
                Text(selected?.let(optionLabel) ?: noneLabel ?: "Seçin", style = MaterialTheme.typography.bodyLarge)
            }
            Icon(if (fullScreen) AppIcons.Next else AppIcons.Expand, contentDescription = null, tint = AppColors.Muted,
                modifier = Modifier.size(18.dp))
        }
        if (fullScreen) {
            if (expanded) {
                PickerScreen(
                    title = "$label seçin",
                    options = options,
                    selected = selected,
                    optionLabel = optionLabel,
                    onSelect = {
                        onSelect(it)
                        expanded = false
                    },
                    onDismiss = { expanded = false },
                    noneLabel = noneLabel,
                    searchLabel = "$label ara",
                )
            }
        } else {
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = AppColors.Surface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.width(with(density) { fieldWidth.toDp() }),
            ) {
                if (noneLabel != null) {
                    DropdownMenuItem(text = { Text(noneLabel, color = AppColors.Muted) }, onClick = {
                        onSelect(null)
                        expanded = false
                    })
                }
                options.forEach { option ->
                    val isSelected = option == selected
                    DropdownMenuItem(
                        text = {
                            Text(
                                optionLabel(option),
                                color = if (isSelected) AppColors.AccentText else AppColors.Ink,
                                fontWeight = if (isSelected) FontWeight.SemiBold else null,
                            )
                        },
                        trailingIcon = if (isSelected) {
                            { Icon(AppIcons.Check, contentDescription = null, tint = AppColors.AccentText, modifier = Modifier.size(18.dp)) }
                        } else {
                            null
                        },
                        onClick = {
                            onSelect(option)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

private const val PickerThreshold = 12

/** Licence-plate styled label used wherever a vehicle is referenced. */
@Composable
fun PlateLabel(plate: String, modifier: Modifier = Modifier) {
    Text(
        text = plate,
        style = MaterialTheme.typography.labelLarge,
        modifier = modifier
            .border(1.dp, AppColors.Ink, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        // Locale-aware so Turkish "i" becomes "İ" rather than "I".
        text = text.toUpperCase(Locale("tr")),
        style = MaterialTheme.typography.labelMedium,
        color = AppColors.Muted,
        modifier = modifier.padding(top = 8.dp, bottom = 8.dp),
    )
}

@Composable
fun KeyValueRow(label: String, value: String, valueColor: Color = AppColors.Ink, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(
            value,
            color = valueColor,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.SemiBold else null,
        )
    }
}

@Composable
fun ErrorText(message: String?, modifier: Modifier = Modifier) {
    if (message != null) {
        Text(message, color = AppColors.Danger, style = MaterialTheme.typography.bodyMedium, modifier = modifier)
    }
}

@Composable
fun LoadingContent(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = AppColors.AccentText)
    }
}

@Composable
fun EmptyState(title: String, description: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    AppCard(modifier = modifier, contentPadding = PaddingValues(24.dp)) {
        icon?.let {
            IconTile(it, AppColors.Violet, modifier = Modifier.align(Alignment.CenterHorizontally), size = 48.dp)
            Spacer(Modifier.height(12.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        Text(
            description,
            color = AppColors.Muted,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.Surface,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, color = AppColors.Muted) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirmLabel, color = AppColors.Danger) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Vazgeç", color = AppColors.Ink) }
        },
    )
}

val ScreenPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp)

val ItemSpacing = Arrangement.spacedBy(12.dp)

/** Small soft-filled fact, e.g. "Bekliyor"; [tone] colours it like the icon tiles, `null` keeps it neutral. */
@Composable
fun StatusChip(text: String, tone: Tone? = null) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
        color = tone?.content ?: AppColors.Muted,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tone?.container ?: AppColors.Subtle)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/**
 * Line icon on a soft square, as on the category icons: the corner radius is a third of the size and
 * the background is a pale version of the icon colour.
 */
@Composable
fun IconTile(icon: ImageVector, tone: Tone, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    // The icon's own colour wins, so the same icon looks the same on every screen.
    @Suppress("NAME_SHADOWING") val tone = IconTones.of(icon) ?: tone
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size).clip(RoundedCornerShape(size / 3)).background(tone.container),
    ) {
        Icon(icon, contentDescription = null, tint = tone.content, modifier = Modifier.size(size * 0.55f))
    }
}

/** Single-choice chip: soft violet when selected, outlined otherwise. */
@Composable
fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shape = RoundedCornerShape(10.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = AppColors.Violet.container,
            selectedLabelColor = AppColors.AccentText,
            containerColor = AppColors.Surface,
            labelColor = AppColors.Ink,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = AppColors.Line,
            selectedBorderColor = AppColors.Accent,
        ),
    )
}

/** Tappable row with an icon tile, used for menus and lists inside cards. */
@Composable
fun IconListRow(
    icon: ImageVector,
    tone: Tone,
    title: String,
    onClick: (() -> Unit)?,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .bleedToCardEdges()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = CardInset, vertical = 12.dp),
    ) {
        IconTile(icon, tone)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            subtitle?.let {
                Text(it, color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        when {
            trailing != null -> {
                Spacer(Modifier.width(8.dp))
                trailing()
            }
            onClick != null -> Icon(AppIcons.Next, contentDescription = null, tint = AppColors.Muted, modifier = Modifier.size(18.dp))
        }
    }
}

/** Thin grey rule between rows inside a card. */
@Composable
fun CardDivider() {
    HorizontalDivider(color = AppColors.Line, modifier = Modifier.bleedToCardEdges())
}

/** Figure tile for dashboards: icon, big number and caption. */
@Composable
fun StatTile(icon: ImageVector, tone: Tone, value: String, label: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    AppCard(modifier = modifier, onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        IconTile(icon, tone, size = 34.dp)
        Spacer(Modifier.height(10.dp))
        Text(value, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = AppColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** "‹ 2026 ›" style period switcher. */
@Composable
fun PeriodSwitcher(label: String, onPrevious: () -> Unit, onNext: () -> Unit, canGoNext: Boolean = true) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        IconButton(onClick = onPrevious) { Icon(AppIcons.Previous, contentDescription = "Önceki", tint = AppColors.Ink) }
        Text(label, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        IconButton(onClick = onNext, enabled = canGoNext) {
            Icon(AppIcons.Next, contentDescription = "Sonraki", tint = if (canGoNext) AppColors.Ink else AppColors.Line)
        }
    }
}

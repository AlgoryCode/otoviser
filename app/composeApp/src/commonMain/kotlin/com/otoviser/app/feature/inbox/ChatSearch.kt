package com.otoviser.app.feature.inbox

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

/**
 * Lower case by Turkish rules ("İ" → "i", "I" → "ı"), one character for one, so positions found in the result are
 * positions in the original text.
 */
fun String.trLower(): String = buildString(length) {
    for (c in this@trLower) append(
        when (c) {
            'İ' -> 'i'
            'I' -> 'ı'
            else -> c.lowercaseChar()
        },
    )
}

/** True when [text] contains [query] by Turkish case rules; a blank query matches nothing. */
fun matches(text: String, query: String): Boolean = query.isNotBlank() && text.trLower().contains(query.trim().trLower())

/** [text] with every occurrence of [query] marked: bold on a [background]. */
fun highlight(text: String, query: String, background: Color, color: Color? = null): AnnotatedString {
    val needle = query.trim().trLower()
    if (needle.isEmpty()) return AnnotatedString(text)
    val haystack = text.trLower()
    return buildAnnotatedString {
        var from = 0
        while (true) {
            val at = haystack.indexOf(needle, from)
            if (at < 0) break
            append(text.substring(from, at))
            withStyle(SpanStyle(background = background, fontWeight = FontWeight.SemiBold, color = color ?: Color.Unspecified)) {
                append(text.substring(at, at + needle.length))
            }
            from = at + needle.length
        }
        append(text.substring(from))
    }
}

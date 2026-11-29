package com.otoviser.app.core.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.otoviser.app.resources.Res
import com.otoviser.app.resources.logo_mark
import org.jetbrains.compose.resources.painterResource

/** The brand's own colours, from the logo: a deep ink for "Oto" and the logo's violet for "Viser". */
private val BrandInk = Color(0xFF1E1033)
private val BrandViolet = Color(0xFF6417F9)

/**
 * Opening screen: the logo in the middle of a white screen, where the system launch screen already put it, and the
 * "OtoViser" name under it, so the hand-over from the platform splash does not jump.
 */
@Composable
fun SplashScreen() {
    Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
        Image(painterResource(Res.drawable.logo_mark), contentDescription = null, modifier = Modifier.width(140.dp))
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = BrandInk)) { append("Oto") }
                withStyle(SpanStyle(color = BrandViolet)) { append("Viser") }
            },
            style = TextStyle(fontSize = 38.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
            modifier = Modifier.offset(y = 84.dp),
        )
    }
}

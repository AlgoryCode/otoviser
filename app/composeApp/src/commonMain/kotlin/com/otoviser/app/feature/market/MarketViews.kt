package com.otoviser.app.feature.market

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons

/** Gold of the review stars; the only colour outside the app's tones. */
val StarColor = Color(0xFFF5A524)

/** "★ 4,8 (32)", or "Yeni" before the first review. */
@Composable
fun RatingLabel(business: BusinessDto) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val average = business.ratingAverage
        if (average == null) {
            Text("Yeni", color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
        } else {
            Icon(AppIcons.StarFilled, contentDescription = null, tint = StarColor, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(3.dp))
            Text(average.ratingLabel(), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.width(3.dp))
            Text("(${business.ratingCount})", color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Five stars, [rating] of them filled; tappable when [onRate] is given. */
@Composable
fun Stars(rating: Int, size: Dp = 18.dp, onRate: ((Int) -> Unit)? = null) {
    Row {
        (1..5).forEach { value ->
            Icon(
                if (value <= rating) AppIcons.StarFilled else AppIcons.Star,
                contentDescription = if (onRate != null) "$value yıldız" else null,
                tint = if (value <= rating) StarColor else AppColors.Line,
                modifier = Modifier
                    .size(size)
                    .then(if (onRate != null) Modifier.clip(CircleShape).clickable { onRate(value) } else Modifier),
            )
            if (value < 5) Spacer(Modifier.width(if (onRate != null) 8.dp else 2.dp))
        }
    }
}

@Composable
fun FavoriteButton(favorite: Boolean, onToggle: () -> Unit) {
    IconButton(onClick = onToggle) {
        Icon(
            if (favorite) AppIcons.FavoriteFilled else AppIcons.Favorite,
            contentDescription = if (favorite) "Favorilerden çıkar" else "Favorilere ekle",
            tint = if (favorite) AppColors.Red.content else AppColors.Muted,
        )
    }
}

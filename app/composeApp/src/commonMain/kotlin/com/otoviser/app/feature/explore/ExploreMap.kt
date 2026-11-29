package com.otoviser.app.feature.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.otoviser.app.core.location.GeoPoint
import com.otoviser.app.core.map.OsmMap
import com.otoviser.app.core.map.mercatorX
import com.otoviser.app.core.map.mercatorY
import com.otoviser.app.core.map.rememberOsmMapState
import com.otoviser.app.core.map.zoomScale
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.feature.market.BusinessDto
import com.otoviser.app.feature.market.BusinessPhotoCache
import kotlinx.coroutines.launch
import ovh.plrapps.mapcompose.api.BoundingBox
import ovh.plrapps.mapcompose.api.addMarker
import ovh.plrapps.mapcompose.api.onMarkerClick
import ovh.plrapps.mapcompose.api.onTap
import ovh.plrapps.mapcompose.api.removeAllMarkers
import ovh.plrapps.mapcompose.api.scrollTo
import ovh.plrapps.mapcompose.api.scale
import ovh.plrapps.mapcompose.api.snapScrollTo
import kotlin.math.max

private const val ME = "me"

/**
 * The search results on the map: a pin per business that marked its location, the customer's own position,
 * and the tapped business's card at the bottom. The view fits all pins whenever the results change.
 */
@Composable
fun ExploreMap(
    businesses: List<BusinessDto>,
    position: GeoPoint?,
    photos: BusinessPhotoCache,
    onOpenBusiness: (Long) -> Unit,
    onToggleFavorite: (BusinessDto) -> Unit,
    onLocate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mapState = rememberOsmMapState()
    val scope = rememberCoroutineScope()
    var selectedId by remember { mutableStateOf<Long?>(null) }
    val placed = businesses.filter { it.latitude != null && it.longitude != null }

    LaunchedEffect(mapState) {
        mapState.onMarkerClick { id, _, _ -> selectedId = id.toLongOrNull() }
        mapState.onTap { _, _ -> selectedId = null }
    }

    LaunchedEffect(placed.map { it.id }, position) {
        mapState.removeAllMarkers()
        if (selectedId !in placed.map { it.id }) selectedId = null
        placed.forEach { business ->
            mapState.addMarker(business.id.toString(), mercatorX(business.longitude!!), mercatorY(business.latitude!!)) {
                val selected = selectedId == business.id
                Icon(
                    AppIcons.Pin,
                    contentDescription = business.name,
                    tint = if (selected) AppColors.Red.content else AppColors.Accent,
                    modifier = Modifier.size(if (selected) 44.dp else 36.dp),
                )
            }
        }
        position?.let { me ->
            mapState.addMarker(ME, mercatorX(me.longitude), mercatorY(me.latitude), relativeOffset = Offset(-0.5f, -0.5f),
                clickable = false, zIndex = -1f) { MyPositionDot() }
        }
        fit(mapState, placed.map { GeoPoint(it.latitude!!, it.longitude!!) } + listOfNotNull(position))
    }

    OsmMap(mapState, modifier) {
        val missing = businesses.size - placed.size
        Text(
            if (missing > 0) "${placed.size} işletme haritada · $missing işletmenin konumu yok" else "${placed.size} işletme haritada",
            color = AppColors.Ink,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.align(Alignment.TopStart).padding(12.dp).clip(RoundedCornerShape(10.dp))
                .background(AppColors.Surface).border(1.dp, AppColors.Line, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
        )
        // "Konumum": centres on the customer, asking for the position first if needed.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).size(44.dp).shadow(3.dp, CircleShape)
                .clip(CircleShape).background(AppColors.Surface).clickable {
                    if (position == null) onLocate()
                    else scope.launch { mapState.scrollTo(mercatorX(position.longitude), mercatorY(position.latitude), zoomScale(14)) }
                },
        ) {
            Icon(AppIcons.MyLocation, contentDescription = "Konumum", tint = AppColors.Blue.content)
        }
        placed.firstOrNull { it.id == selectedId }?.let { business ->
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 28.dp)) {
                BusinessCard(business, photos, onClick = { onOpenBusiness(business.id) },
                    onToggleFavorite = { onToggleFavorite(business) })
            }
        }
    }
}

/** Shows every point with some margin, at once (no animation); a single point gets a street-level view. */
private suspend fun fit(mapState: ovh.plrapps.mapcompose.ui.state.MapState, points: List<GeoPoint>) {
    when (points.size) {
        0 -> Unit
        1 -> {
            mapState.scale = zoomScale(14)
            mapState.snapScrollTo(mercatorX(points[0].longitude), mercatorY(points[0].latitude))
        }
        else -> {
            val xs = points.map { mercatorX(it.longitude) }
            val ys = points.map { mercatorY(it.latitude) }
            // Never closer than a neighbourhood, even when the pins sit on top of each other.
            val pad = max(max(xs.max() - xs.min(), ys.max() - ys.min()) * 0.2, 0.00002)
            mapState.snapScrollTo(BoundingBox(xs.min() - pad, ys.min() - pad, xs.max() + pad, ys.max() + pad))
        }
    }
}

@Composable
private fun MyPositionDot() {
    Box(Modifier.size(20.dp).clip(CircleShape).background(AppColors.Surface), contentAlignment = Alignment.Center) {
        Box(Modifier.size(14.dp).clip(CircleShape).background(AppColors.Blue.content))
    }
}

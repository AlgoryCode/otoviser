package com.otoviser.app.core.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.otoviser.app.core.location.GeoPoint
import com.otoviser.app.core.platform.APP_VERSION
import com.otoviser.app.core.ui.AppColors
import io.ktor.client.HttpClient
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.statement.readRawBytes
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.Buffer
import kotlinx.io.RawSource
import ovh.plrapps.mapcompose.api.addLayer
import ovh.plrapps.mapcompose.core.TileStreamProvider
import ovh.plrapps.mapcompose.ui.MapUI
import ovh.plrapps.mapcompose.ui.layout.Fit
import ovh.plrapps.mapcompose.ui.state.MapState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan

/**
 * OpenStreetMap on a Web Mercator square. The map library places things in 0..1 coordinates over the whole
 * world; [mercatorX] / [mercatorY] turn a position into them, and zoom level z is the scale 2^(z - [MAX_ZOOM]).
 */
const val MAX_ZOOM = 18
private const val TILE_SIZE = 256
private const val FULL_SIZE = TILE_SIZE shl MAX_ZOOM

fun mercatorX(longitude: Double): Double = (longitude + 180.0) / 360.0

fun mercatorY(latitude: Double): Double {
    val rad = latitude * PI / 180.0
    return (1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0
}

fun zoomScale(zoom: Int): Double = 2.0.pow(zoom - MAX_ZOOM)

/** Turkey as a whole: where the map opens before anything is placed on it. */
val TurkeyCenter = GeoPoint(39.0, 35.2)

/**
 * Tiles from tile.openstreetmap.org. Its usage policy asks for an identifying User-Agent and for clients to
 * keep what they downloaded, so recent tiles stay in memory. For heavy production traffic this URL should
 * be switched to a paid OSM tile host or our own; nothing else changes.
 */
private object OsmTiles : TileStreamProvider {
    private const val URL = "https://tile.openstreetmap.org"
    private const val CACHE_SIZE = 300

    private val client by lazy {
        HttpClient {
            expectSuccess = false
            defaultRequest { headers.append(HttpHeaders.UserAgent, "OtoViser/$APP_VERSION (mobile app)") }
        }
    }
    private val lock = Mutex()
    private val cache = LinkedHashMap<String, ByteArray>()

    override suspend fun getTileStream(row: Int, col: Int, zoomLvl: Int): RawSource? {
        val key = "$zoomLvl/$col/$row"
        val bytes = lock.withLock { cache.remove(key)?.also { cache[key] = it } } ?: download(key)?.also { fresh ->
            lock.withLock {
                cache[key] = fresh
                if (cache.size > CACHE_SIZE) cache.remove(cache.keys.first())
            }
        }
        return bytes?.let { Buffer().apply { write(it) } }
    }

    // The map library treats a thrown error as fatal, so a failed tile is simply left blank.
    private suspend fun download(key: String): ByteArray? = try {
        val response = client.get("$URL/$key.png")
        if (response.status.isSuccess()) response.readRawBytes() else null
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
        null
    }
}

/** A map state with the OSM layer, opened on [center] at [zoom]; stopped when it leaves the screen. */
@Composable
fun rememberOsmMapState(center: GeoPoint = TurkeyCenter, zoom: Int = 5): MapState {
    val state = remember {
        MapState(levelCount = MAX_ZOOM + 1, fullWidth = FULL_SIZE, fullHeight = FULL_SIZE, tileSize = TILE_SIZE, workerCount = 4) {
            minimumScaleMode(Fit)
            maxScale(1.0)
            scale(zoomScale(zoom))
            scroll(mercatorX(center.longitude), mercatorY(center.latitude))
        }.apply { addLayer(OsmTiles) }
    }
    DisposableEffect(state) { onDispose { state.shutdown() } }
    return state
}

/** The map with the attribution OSM's licence requires; [overlay] draws on top (buttons, cards). */
@Composable
fun OsmMap(state: MapState, modifier: Modifier = Modifier, overlay: @Composable BoxScope.() -> Unit = {}) {
    Box(modifier.background(AppColors.Line)) {
        MapUI(Modifier, state = state)
        Text(
            "© OpenStreetMap katkıcıları",
            color = AppColors.Muted,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).clip(RoundedCornerShape(4.dp))
                .background(AppColors.Surface.copy(alpha = 0.85f)).padding(horizontal = 4.dp, vertical = 1.dp),
        )
        overlay()
    }
}

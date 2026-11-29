package com.otoviser.app.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/** Framework LocationManager (no Play Services needed): a fresh fix when possible, else the last known one. */
@Composable
actual fun rememberLocationRequester(onResult: (GeoPoint?, String?) -> Unit): LocationRequester {
    val context = LocalContext.current
    val currentOnResult by rememberUpdatedState(onResult)

    fun read() = readLocation(context) { location ->
        if (location != null) currentOnResult(GeoPoint(location.latitude, location.longitude), null)
        else currentOnResult(null, "Konum alınamadı. Konum servisinin açık olduğundan emin olun.")
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) read() else currentOnResult(null, "Konum izni verilmedi.")
    }
    return remember {
        object : LocationRequester {
            override fun request() {
                if (hasPermission(context)) read()
                else permission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
            }
        }
    }
}

private fun hasPermission(context: Context) = listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
    .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

@SuppressLint("MissingPermission")
private fun readLocation(context: Context, onDone: (Location?) -> Unit) {
    val manager = context.getSystemService(LocationManager::class.java)
    val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter { manager.isProviderEnabled(it) }
    val lastKnown = providers.mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
    val provider = providers.firstOrNull()
    if (provider == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
        onDone(lastKnown)
        return
    }
    manager.getCurrentLocation(provider, CancellationSignal(), ContextCompat.getMainExecutor(context)) { fresh ->
        onDone(fresh ?: lastKnown)
    }
}

/** Android's Geocoder in Turkish; its "adminArea" is the province. Works offline only if the device can. */
@Composable
actual fun rememberProvinceResolver(): ProvinceResolver {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        ProvinceResolver { point ->
            if (!android.location.Geocoder.isPresent()) return@ProvinceResolver null
            val geocoder = android.location.Geocoder(context, java.util.Locale.forLanguageTag("tr-TR"))
            val area: String? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                kotlinx.coroutines.suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(point.latitude, point.longitude, 1, object : android.location.Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<android.location.Address>) {
                            if (cont.isActive) cont.resumeWith(Result.success(addresses.firstOrNull()?.adminArea))
                        }

                        override fun onError(errorMessage: String?) {
                            if (cont.isActive) cont.resumeWith(Result.success(null))
                        }
                    })
                }
            } else {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    @Suppress("DEPRECATION")
                    runCatching { geocoder.getFromLocation(point.latitude, point.longitude, 1)?.firstOrNull()?.adminArea }.getOrNull()
                }
            }
            matchProvince(area)
        }
    }
}

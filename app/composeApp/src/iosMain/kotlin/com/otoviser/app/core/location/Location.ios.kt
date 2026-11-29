package com.otoviser.app.core.location

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLAuthorizationStatusDenied
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.CoreLocation.kCLAuthorizationStatusRestricted
import platform.CoreLocation.kCLLocationAccuracyHundredMeters
import platform.Foundation.NSError
import platform.darwin.NSObject

/** CLLocationManager: asks "when in use" the first time, then one requestLocation. */
@Composable
actual fun rememberLocationRequester(onResult: (GeoPoint?, String?) -> Unit): LocationRequester {
    val currentOnResult by rememberUpdatedState(onResult)
    return remember { IosLocationRequester { point, error -> currentOnResult(point, error) } }
}

private class IosLocationRequester(private val onResult: (GeoPoint?, String?) -> Unit) : LocationRequester {

    private val manager = CLLocationManager()
    private var waiting = false

    // The manager only holds its delegate weakly, so this object keeps it alive.
    private val delegate = object : NSObject(), CLLocationManagerDelegateProtocol {
        override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
            if (!waiting) return
            when (manager.authorizationStatus) {
                kCLAuthorizationStatusAuthorizedWhenInUse, kCLAuthorizationStatusAuthorizedAlways -> manager.requestLocation()
                kCLAuthorizationStatusDenied, kCLAuthorizationStatusRestricted -> finish(null, "Konum izni verilmedi.")
                else -> Unit
            }
        }

        @OptIn(ExperimentalForeignApi::class)
        override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
            val location = didUpdateLocations.lastOrNull() as? CLLocation ?: return
            location.coordinate.useContents { finish(GeoPoint(latitude, longitude), null) }
        }

        override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) {
            finish(null, "Konum alınamadı. Konum servisinin açık olduğundan emin olun.")
        }
    }

    init {
        manager.delegate = delegate
        manager.desiredAccuracy = kCLLocationAccuracyHundredMeters
    }

    override fun request() {
        waiting = true
        when (manager.authorizationStatus) {
            kCLAuthorizationStatusNotDetermined -> manager.requestWhenInUseAuthorization()
            kCLAuthorizationStatusDenied, kCLAuthorizationStatusRestricted -> finish(null, "Konum izni verilmedi. Ayarlar'dan açabilirsiniz.")
            else -> manager.requestLocation()
        }
    }

    private fun finish(point: GeoPoint?, error: String?) {
        if (!waiting) return
        waiting = false
        onResult(point, error)
    }
}

/** CLGeocoder in Turkish; "administrativeArea" is the province. */
@Composable
actual fun rememberProvinceResolver(): ProvinceResolver = remember {
    ProvinceResolver { point ->
        kotlinx.coroutines.suspendCancellableCoroutine { cont ->
            platform.CoreLocation.CLGeocoder().reverseGeocodeLocation(
                CLLocation(latitude = point.latitude, longitude = point.longitude),
                preferredLocale = platform.Foundation.NSLocale(localeIdentifier = "tr_TR"),
            ) { placemarks, _ ->
                val area = (placemarks?.firstOrNull() as? platform.CoreLocation.CLPlacemark)?.administrativeArea
                if (cont.isActive) cont.resumeWith(Result.success(matchProvince(area)))
            }
        }
    }
}

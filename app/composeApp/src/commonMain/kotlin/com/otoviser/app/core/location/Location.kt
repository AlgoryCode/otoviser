package com.otoviser.app.core.location

import androidx.compose.runtime.Composable
import com.otoviser.app.core.format.Cities
import com.otoviser.app.core.format.turkishLowercase

/** A position on the map. */
data class GeoPoint(val latitude: Double, val longitude: Double)

/** Asks for permission when needed, then reads the phone's position once. */
interface LocationRequester {
    fun request()
}

/**
 * [onResult] gets the position, or `null` with a reason the customer can read ("Konum izni verilmedi").
 * Called on the main thread.
 */
@Composable
expect fun rememberLocationRequester(onResult: (GeoPoint?, String?) -> Unit): LocationRequester

/** Finds the province (il) a position is in, through the platform's own geocoder. */
fun interface ProvinceResolver {
    /** One of the 81 provinces ("İstanbul"), or `null` when offline, abroad or not recognised. */
    suspend fun provinceAt(point: GeoPoint): String?
}

@Composable
expect fun rememberProvinceResolver(): ProvinceResolver

/**
 * Matches a geocoder's area name to one of the 81 provinces: accents, Turkish casing and suffixes such as
 * "İli" / "Province" are ignored, so "Istanbul", "İstanbul İli" and "istanbul" all give "İstanbul".
 */
fun matchProvince(area: String?): String? {
    if (area.isNullOrBlank()) return null
    val key = area.provinceKey()
        .removeSuffix(" ili").removeSuffix(" province").removeSuffix(" il").trim()
    return Cities.firstOrNull { it.provinceKey() == key }
}

private fun String.provinceKey(): String = turkishLowercase()
    .replace("i\u0307", "i") // "İ" lowercased outside Turkish rules keeps a combining dot
    .map { c ->
        when (c) {
            'ç' -> 'c'; 'ğ' -> 'g'; 'ı' -> 'i'; 'ö' -> 'o'; 'ş' -> 's'; 'ü' -> 'u'; 'â' -> 'a'; 'î' -> 'i'; 'û' -> 'u'
            else -> c
        }
    }
    .joinToString("")
    .trim()

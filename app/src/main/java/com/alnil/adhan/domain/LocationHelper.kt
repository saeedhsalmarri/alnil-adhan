package com.alnil.adhan.domain

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.alnil.adhan.util.PermissionUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class ResolvedLocation(
    val latitude: Double,
    val longitude: Double,
    val labelEn: String,
    val labelAr: String
)

/**
 * 100% offline-first GPS/Network location resolver using Android's native LocationManager
 * (no Google Play Services dependency). Falls back gracefully to last known location or
 * cached/manual coordinates.
 */
object LocationHelper {

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocation(context: Context): ResolvedLocation? {
        if (!PermissionUtils.hasLocationPermission(context)) return null

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null

        val freshLocation = withTimeoutOrNull(8_000L) {
            requestSingleLocation(context, locationManager)
        }

        val location = freshLocation ?: bestLastKnownLocation(locationManager) ?: return null
        val lat = location.latitude
        val lon = location.longitude

        val (labelEn, labelAr) = resolveOfflineOrGeocodedLabels(context, lat, lon)
        return ResolvedLocation(
            latitude = lat,
            longitude = lon,
            labelEn = labelEn,
            labelAr = labelAr
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleLocation(
        context: Context,
        locationManager: LocationManager
    ): Location? {
        val provider = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                locationManager.isProviderEnabled(LocationManager.FUSED_PROVIDER) ->
                LocationManager.FUSED_PROVIDER
            locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ->
                LocationManager.NETWORK_PROVIDER
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ->
                LocationManager.GPS_PROVIDER
            else -> return null
        }

        return suspendCancellableCoroutine { cont ->
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            try {
                LocationManagerCompat.getCurrentLocation(
                    locationManager,
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(context)
                ) { loc ->
                    if (cont.isActive) cont.resume(loc)
                }
            } catch (_: Exception) {
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun bestLastKnownLocation(locationManager: LocationManager): Location? {
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        return providers.mapNotNull { provider ->
            runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }
    }

    @Suppress("DEPRECATION")
    private suspend fun resolveOfflineOrGeocodedLabels(
        context: Context,
        lat: Double,
        lon: Double
    ): Pair<String, String> = withContext(Dispatchers.IO) {
        val enCtx = com.alnil.adhan.util.LocaleContextHelper.localizedContext(
            context,
            com.alnil.adhan.model.AppLanguage.ENGLISH
        )
        val arCtx = com.alnil.adhan.util.LocaleContextHelper.localizedContext(
            context,
            com.alnil.adhan.model.AppLanguage.ARABIC
        )
        val coordsFallbackEn = enCtx.getString(
            com.alnil.adhan.R.string.location_gps_coords_format,
            String.format(Locale.US, "%.2f", lat),
            String.format(Locale.US, "%.2f", lon)
        )
        val coordsFallbackAr = arCtx.getString(
            com.alnil.adhan.R.string.location_gps_coords_format,
            String.format(Locale.US, "%.2f", lat),
            String.format(Locale.US, "%.2f", lon)
        )

        if (!Geocoder.isPresent()) {
            return@withContext coordsFallbackEn to coordsFallbackAr
        }

        val enName = runCatching {
            val geo = Geocoder(context, Locale.ENGLISH)
            val addr = geo.getFromLocation(lat, lon, 1)?.firstOrNull()
            listOfNotNull(addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea, addr?.countryName)
                .joinToString(", ")
                .ifBlank { null }
        }.getOrNull()

        val arName = runCatching {
            val geo = Geocoder(context, Locale("ar"))
            val addr = geo.getFromLocation(lat, lon, 1)?.firstOrNull()
            listOfNotNull(addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea, addr?.countryName)
                .joinToString("، ")
                .ifBlank { null }
        }.getOrNull()

        (enName ?: coordsFallbackEn) to (arName ?: enName ?: coordsFallbackAr)
    }
}

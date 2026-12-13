package com.example.system

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import com.example.model.AegisLanguage
import com.example.model.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume

class WeatherRepository(context: Context) {

    private val appContext = context.applicationContext

    fun hasLocationPermission(): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return coarse
    }

    suspend fun fetchCurrentWeather(language: AegisLanguage): Result<WeatherSnapshot> = withContext(Dispatchers.IO) {
        val isBn = language == AegisLanguage.BN
        if (!hasLocationPermission()) {
            return@withContext Result.failure(
                SecurityException(
                    if (isBn) "আবহাওয়া দেখাতে লোকেশন অনুমতি প্রয়োজন।"
                    else "Location permission is required for live weather.",
                ),
            )
        }

        val location = resolveCoarseLocation()
            ?: return@withContext Result.failure(
                IllegalStateException(
                    if (isBn) "ডিভাইসের লোকেশন পাওয়া যায়নি। লোকেশন চালু করে আবার চেষ্টা করুন।"
                    else "Could not determine device location. Turn on location services and retry.",
                ),
            )

        val lat = String.format(Locale.US, "%.4f", location.latitude)
        val lon = String.format(Locale.US, "%.4f", location.longitude)
        val endpoint =
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m" +
                "&timezone=auto"

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/json")
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException(
                        if (isBn) "আবহাওয়া সার্ভার সাড়া দেয়নি (HTTP $code)।"
                        else "Weather service error (HTTP $code).",
                    ),
                )
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val current = JSONObject(body).getJSONObject("current")
            val cityLabel = resolveLocalityLabel(location.latitude, location.longitude, isBn)
            val updatedAt = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())

            Result.success(
                WeatherSnapshot(
                    temperatureC = current.optDouble("temperature_2m", 0.0),
                    feelsLikeC = current.optDouble("apparent_temperature", current.optDouble("temperature_2m", 0.0)),
                    humidityPercent = current.optInt("relative_humidity_2m", 0),
                    windKmh = current.optDouble("wind_speed_10m", 0.0),
                    weatherCode = current.optInt("weather_code", -1),
                    locationLabel = cityLabel,
                    updatedAtLabel = updatedAt,
                ),
            )
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    if (isBn) "আবহাওয়া লোড করা যায়নি। ইন্টারনেট সংযোগ পরীক্ষা করুন।"
                    else "Unable to fetch weather. Check your internet connection.",
                    e,
                ),
            )
        } finally {
            connection?.disconnect()
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun resolveCoarseLocation(): Location? {
        val manager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }

        val freshestLast = providers
            .mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
            .maxByOrNull { it.time }

        if (freshestLast != null) {
            val ageMs = System.currentTimeMillis() - freshestLast.time
            if (ageMs < 30 * 60 * 1000L) {
                return freshestLast
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val enabledProvider = providers.firstOrNull { provider ->
                runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
            }
            if (enabledProvider != null) {
                val fresh = withTimeoutOrNull(8_000L) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        val signal = CancellationSignal()
                        cont.invokeOnCancellation { signal.cancel() }
                        runCatching {
                            manager.getCurrentLocation(enabledProvider, signal, appContext.mainExecutor) { loc ->
                                if (cont.isActive) cont.resume(loc)
                            }
                        }.onFailure {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }
                if (fresh != null) return fresh
            }
        }

        return freshestLast
    }

    @Suppress("DEPRECATION")
    private suspend fun resolveLocalityLabel(lat: Double, lon: Double, isBn: Boolean): String {
        val fallback = String.format(Locale.US, "%.2f°, %.2f°", lat, lon)
        if (!Geocoder.isPresent()) return fallback
        val geocoder = Geocoder(appContext, if (isBn) Locale.forLanguageTag("bn-BD") else Locale.getDefault())
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                withTimeoutOrNull(3_000L) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocation(lat, lon, 1) { list ->
                            val addr = list.firstOrNull()
                            val label = addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea
                            if (cont.isActive) cont.resume(label?.takeIf { it.isNotBlank() } ?: fallback)
                        }
                    }
                } ?: fallback
            } else {
                val addr = geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
                addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea ?: fallback
            }
        }.getOrDefault(fallback)
    }
}

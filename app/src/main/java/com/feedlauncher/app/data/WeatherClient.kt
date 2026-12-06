package com.feedlauncher.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import java.util.concurrent.TimeUnit

data class WeatherLocation(
    val name: String,
    val region: String = "",
    val country: String = "",
    val latitude: Double,
    val longitude: Double
) {
    /** "Warszawa, Mazovia, Poland" style description for lists. */
    val description: String get() = listOf(name, region, country).filter { it.isNotBlank() }.distinct().joinToString(", ")
}

data class WeatherCurrent(
    val tempC: Double,
    val feelsLikeC: Double,
    val humidity: Int,
    val windKmh: Double,
    val code: Int,
    val isDay: Boolean
)

data class WeatherHour(
    val time: LocalDateTime,
    val tempC: Double,
    val code: Int,
    val precipitationChance: Int,
    val isDay: Boolean
)

data class WeatherDay(
    val date: LocalDate,
    val code: Int,
    val maxC: Double,
    val minC: Double,
    val precipitationChance: Int,
    val sunrise: String,
    val sunset: String
)

data class WeatherData(
    val location: WeatherLocation,
    val fetchedAtMs: Long,
    val current: WeatherCurrent,
    val hourly: List<WeatherHour>,
    val daily: List<WeatherDay>
)

/**
 * Weather from Open-Meteo (https://open-meteo.com): free, no API key, no account. The city is searched by name so no
 * location permission is needed. Temperatures are always fetched in Celsius and converted when shown.
 */
class WeatherClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private fun get(url: String): String {
        val request = Request.Builder().url(url).header("User-Agent", "FeedLauncher").build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
            return response.body?.string().orEmpty()
        }
    }

    /**
     * Searches by city name in the app language and in English (the geocoder only matches names in the requested
     * language, e.g. "Warszawa" finds nothing in English), merged without duplicates.
     */
    suspend fun searchCity(query: String, language: String): List<WeatherLocation> = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val merged = linkedMapOf<String, WeatherLocation>()
        var failure: Exception? = null
        for (lang in listOf(language, "en").distinct()) {
            try {
                val json = JSONObject(
                    get("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=8&language=$lang&format=json")
                )
                val results = json.optJSONArray("results") ?: continue
                for (i in 0 until results.length()) {
                    val r = results.getJSONObject(i)
                    val loc = WeatherLocation(
                        name = r.optString("name"),
                        region = r.optString("admin1"),
                        country = r.optString("country"),
                        latitude = r.getDouble("latitude"),
                        longitude = r.getDouble("longitude")
                    )
                    merged.putIfAbsent("%.2f,%.2f".format(Locale.US, loc.latitude, loc.longitude), loc)
                }
            } catch (e: Exception) {
                failure = e
            }
        }
        if (merged.isEmpty() && failure != null) throw failure
        merged.values.take(10).toList()
    }

    /** Fetches the forecast; returns the raw JSON as well so it can be cached. */
    suspend fun fetchRaw(location: WeatherLocation): String = withContext(Dispatchers.IO) {
        get(
            "https://api.open-meteo.com/v1/forecast?latitude=${location.latitude}&longitude=${location.longitude}" +
                "&current=temperature_2m,apparent_temperature,relative_humidity_2m,is_day,weather_code,wind_speed_10m" +
                "&hourly=temperature_2m,weather_code,precipitation_probability,is_day" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset" +
                "&timezone=auto&forecast_days=7"
        )
    }

    companion object {
        /** Parses a forecast response; throws if it is not a valid one. */
        fun parse(raw: String, location: WeatherLocation, fetchedAtMs: Long): WeatherData {
            val json = JSONObject(raw)
            val cur = json.getJSONObject("current")
            val current = WeatherCurrent(
                tempC = cur.getDouble("temperature_2m"),
                feelsLikeC = cur.optDouble("apparent_temperature", cur.getDouble("temperature_2m")),
                humidity = cur.optInt("relative_humidity_2m"),
                windKmh = cur.optDouble("wind_speed_10m"),
                code = cur.optInt("weather_code"),
                isDay = cur.optInt("is_day", 1) == 1
            )
            val nowHour = LocalDateTime.parse(cur.getString("time")).withMinute(0)

            val h = json.getJSONObject("hourly")
            val hTimes = h.getJSONArray("time")
            val hours = buildList {
                for (i in 0 until hTimes.length()) {
                    val t = LocalDateTime.parse(hTimes.getString(i))
                    if (t.isBefore(nowHour)) continue
                    add(
                        WeatherHour(
                            time = t,
                            tempC = h.getJSONArray("temperature_2m").optDouble(i),
                            code = h.getJSONArray("weather_code").optInt(i),
                            precipitationChance = h.optJSONArray("precipitation_probability")?.optInt(i) ?: 0,
                            isDay = h.optJSONArray("is_day")?.optInt(i, 1) != 0
                        )
                    )
                    if (size >= 24) break
                }
            }

            val d = json.getJSONObject("daily")
            val dTimes = d.getJSONArray("time")
            val days = buildList {
                for (i in 0 until dTimes.length()) {
                    add(
                        WeatherDay(
                            date = LocalDate.parse(dTimes.getString(i)),
                            code = d.getJSONArray("weather_code").optInt(i),
                            maxC = d.getJSONArray("temperature_2m_max").optDouble(i),
                            minC = d.getJSONArray("temperature_2m_min").optDouble(i),
                            precipitationChance = d.optJSONArray("precipitation_probability_max")?.optInt(i) ?: 0,
                            sunrise = d.optJSONArray("sunrise")?.optString(i).orEmpty().substringAfter('T'),
                            sunset = d.optJSONArray("sunset")?.optString(i).orEmpty().substringAfter('T')
                        )
                    )
                }
            }
            return WeatherData(location, fetchedAtMs, current, hours, days)
        }
    }
}

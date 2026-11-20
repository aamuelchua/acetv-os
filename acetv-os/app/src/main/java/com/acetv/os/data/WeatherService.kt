package com.acetv.os.data

import com.acetv.os.model.DailyForecast
import com.acetv.os.model.WeatherData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

class WeatherService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchWeather(
        lat: Double,
        lon: Double,
        city: String,
        unit: String
    ): WeatherData = withContext(Dispatchers.IO) {
        val tempUnitParam = if (unit.equals("F", ignoreCase = true)) "fahrenheit" else "celsius"
        val url =
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,weather_code" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
                "&temperature_unit=$tempUnitParam&timezone=auto&forecast_days=7"

        runCatching {
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Weather HTTP ${resp.code}")
                val body = resp.body?.string() ?: error("Empty weather body")
                val root = json.parseToJsonElement(body).jsonObject

                val current = root["current"]?.jsonObject
                val curTemp = current?.get("temperature_2m")?.jsonPrimitive?.doubleOrNull?.roundToInt() ?: 27
                val curCode = current?.get("weather_code")?.jsonPrimitive?.intOrNull ?: 1

                val dailyObj = root["daily"]?.jsonObject
                val times = dailyObj?.get("time")?.jsonArray ?: JsonArray(emptyList())
                val codes = dailyObj?.get("weather_code")?.jsonArray ?: JsonArray(emptyList())
                val maxs = dailyObj?.get("temperature_2m_max")?.jsonArray ?: JsonArray(emptyList())
                val mins = dailyObj?.get("temperature_2m_min")?.jsonArray ?: JsonArray(emptyList())
                val precips = dailyObj?.get("precipitation_probability_max")?.jsonArray ?: JsonArray(emptyList())

                val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val outFmt = SimpleDateFormat("EEE", Locale.US)

                val dailyList = times.indices.map { i ->
                    val dateStr = times[i].jsonPrimitive.content
                    val dayName = runCatching {
                        outFmt.format(inFmt.parse(dateStr)!!)
                    }.getOrDefault(dateStr.takeLast(2))
                    DailyForecast(
                        dayName = dayName,
                        weatherCode = codes.getOrNull(i)?.jsonPrimitive?.intOrNull ?: 1,
                        maxTemp = maxs.getOrNull(i)?.jsonPrimitive?.doubleOrNull?.roundToInt() ?: curTemp,
                        minTemp = mins.getOrNull(i)?.jsonPrimitive?.doubleOrNull?.roundToInt() ?: curTemp - 4,
                        precipProbability = precips.getOrNull(i)?.jsonPrimitive?.intOrNull ?: 0
                    )
                }

                WeatherData(
                    currentTemp = curTemp,
                    highTemp = dailyList.firstOrNull()?.maxTemp ?: curTemp + 2,
                    lowTemp = dailyList.firstOrNull()?.minTemp ?: curTemp - 3,
                    weatherCode = curCode,
                    conditionText = wmoDescription(curCode),
                    city = city,
                    unit = unit,
                    daily = dailyList
                )
            }
        }.getOrElse {
            WeatherData(city = city, unit = unit)
        }
    }

    companion object {
        fun wmoDescription(code: Int): String = when (code) {
            0 -> "Clear sky"
            1 -> "Mostly clear"
            2 -> "Partly cloudy"
            3 -> "Overcast"
            45, 48 -> "Foggy"
            51, 53, 55 -> "Drizzle"
            61, 63, 65 -> "Rain"
            71, 73, 75 -> "Snow"
            80, 81, 82 -> "Rain showers"
            95, 96, 99 -> "Thunderstorm"
            else -> "Clear"
        }

        fun wmoEmoji(code: Int): String = when (code) {
            0 -> "☀️"
            1, 2 -> "⛅"
            3 -> "☁️"
            45, 48 -> "🌫️"
            51, 53, 55, 61, 63, 65, 80, 81, 82 -> "🌧️"
            71, 73, 75 -> "❄️"
            95, 96, 99 -> "⛈️"
            else -> "🌤️"
        }
    }
}

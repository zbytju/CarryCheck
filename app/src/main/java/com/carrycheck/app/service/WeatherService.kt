package com.carrycheck.app.service

import com.carrycheck.app.domain.WeatherForecastSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

@Serializable
private data class GeoResponse(
    val results: List<GeoPlace> = emptyList()
)

@Serializable
private data class GeoPlace(
    val name: String,
    val country: String = "",
    val latitude: Double,
    val longitude: Double
)

@Serializable
private data class ForecastResponse(
    val daily: DailyForecast? = null
)

@Serializable
private data class DailyForecast(
    @SerialName("temperature_2m_max") val tempMax: List<Double> = emptyList(),
    @SerialName("temperature_2m_min") val tempMin: List<Double> = emptyList(),
    @SerialName("precipitation_probability_max") val precipProbMax: List<Int> = emptyList(),
    @SerialName("wind_speed_10m_max") val windSpeedMax: List<Double> = emptyList()
)

class WeatherService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchForecast(cityQuery: String, days: Int): Result<WeatherForecastSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val query = cityQuery.trim()
                require(query.isNotEmpty()) { "请输入目的地城市名" }

                val encoded = URLEncoder.encode(query, "UTF-8")
                val geoUrl = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=zh&format=json"
                val geoReq = Request.Builder().url(geoUrl).get().build()
                val geoBody = client.newCall(geoReq).execute().use { resp ->
                    if (!resp.isSuccessful) error("地理查询失败 (HTTP ${resp.code})")
                    resp.body?.string().orEmpty()
                }
                val place = json.decodeFromString<GeoResponse>(geoBody).results.firstOrNull()
                    ?: error("未找到城市「$query」，请尝试标准城市名（如 上海、成都、东京）")

                val safeDays = days.coerceIn(1, 14)
                val forecastUrl = "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=${place.latitude}&longitude=${place.longitude}" +
                    "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,wind_speed_10m_max" +
                    "&forecast_days=$safeDays&timezone=auto"
                val fReq = Request.Builder().url(forecastUrl).get().build()
                val fBody = client.newCall(fReq).execute().use { resp ->
                    if (!resp.isSuccessful) error("天气查询失败 (HTTP ${resp.code})")
                    resp.body?.string().orEmpty()
                }
                val daily = json.decodeFromString<ForecastResponse>(fBody).daily
                    ?: error("未返回有效天气数据")

                val minTemp = daily.tempMin.minOrNull() ?: 15.0
                val maxTemp = daily.tempMax.maxOrNull() ?: 24.0
                val maxPrecip = daily.precipProbMax.maxOrNull() ?: 0
                val maxWind = daily.windSpeedMax.maxOrNull() ?: 10.0

                val desc = buildString {
                    append("${place.name} 未来${safeDays}天：")
                    append("${minTemp.toInt()}°C ~ ${maxTemp.toInt()}°C")
                    append(" · 最大降雨概率 ${maxPrecip}%")
                    append(" · 最大风速 ${maxWind.toInt()} km/h")
                }

                WeatherForecastSummary(
                    cityName = place.name,
                    country = place.country,
                    minTempC = minTemp,
                    maxTempC = maxTemp,
                    maxPrecipProb = maxPrecip,
                    maxWindKmh = maxWind,
                    summaryText = desc
                )
            }
        }
}

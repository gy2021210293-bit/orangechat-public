/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.journal

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/** Native weather lookup shared by the journal UI and its AI tools. */
class JournalWeatherService(
    client: OkHttpClient,
    private val json: Json,
) {
    private val httpClient = client.newBuilder()
        .callTimeout(25, TimeUnit.SECONDS)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun forecast(cityInput: String, dateInput: String): JsonObject = withContext(Dispatchers.IO) {
        val city = cityInput.trim()
        require(city.isNotBlank()) { "请先填写城市名称" }
        val date = runCatching { LocalDate.parse(dateInput) }.getOrElse {
            throw IllegalArgumentException("天气日期格式无效")
        }
        val today = LocalDate.now()
        require(!date.isAfter(today.plusDays(MAX_FORECAST_DAYS - 1))) {
            "公开天气预报最多支持未来 $MAX_FORECAST_DAYS 天，请选择近期日期"
        }

        val location = resolveLocation(city)
        if (location != null) {
            val openMeteoRecord = if (date.isBefore(today)) {
                historicalRecord(location, city, date, today)
            } else {
                forecastRecord(location, city, date)
            }
            if (openMeteoRecord != null) return@withContext openMeteoRecord
        }

        if (!date.isBefore(today)) {
            wttrRecord(city, date)?.let { return@withContext it }
        }

        if (location == null) {
            throw IllegalArgumentException("没有找到“$city”对应的地点；请检查城市名称")
        }
        if (date.isBefore(today)) {
            throw IllegalStateException("公开天气源暂时没有 $city 在 $date 的历史天气，请稍后重试")
        }
        throw IllegalStateException("公开天气源暂时没有 $city 在 $date 的预报，请稍后重试")
    }

    private fun resolveLocation(city: String): WeatherLocation? {
        val variants = buildList {
            add(city)
            if (city.endsWith("市") && city.length > 1) add(city.dropLast(1))
            else add("${city}市")
        }.distinct()

        for (variant in variants) {
            val data = runCatching {
                getJson(
                    host = GEOCODING_HOST,
                    path = "v1/search",
                    query = listOf(
                        "name" to variant,
                        "count" to "10",
                        "language" to "zh",
                        "format" to "json",
                    ),
                )
            }.getOrNull() ?: continue
            val results = (data["results"] as? JsonArray).orEmpty()
                .mapNotNull { it as? JsonObject }
            val result = results.firstOrNull { entry ->
                entry["name"]?.jsonPrimitive?.contentOrNull.equals(variant, ignoreCase = true)
            } ?: results.firstOrNull() ?: continue
            val latitude = result.number("latitude") ?: continue
            val longitude = result.number("longitude") ?: continue
            val resolvedName = result.string("name")?.takeIf(String::isNotBlank) ?: city
            return WeatherLocation(resolvedName, latitude, longitude)
        }
        return null
    }

    private fun historicalRecord(
        location: WeatherLocation,
        city: String,
        date: LocalDate,
        today: LocalDate,
    ): JsonObject? {
        val archive = runCatching {
            getJson(
                host = OPEN_METEO_ARCHIVE_HOST,
                path = "v1/archive",
                query = locationQuery(location) + listOf(
                    "start_date" to date.toString(),
                    "end_date" to date.toString(),
                    "daily" to ARCHIVE_DAILY_VARIABLES,
                    "timezone" to "auto",
                    "temperature_unit" to "celsius",
                    "wind_speed_unit" to "kmh",
                    "precipitation_unit" to "mm",
                ),
            )
        }.getOrNull()
        archive?.let {
            JournalWeatherParser.fromOpenMeteoDaily(
                city = location.name.ifBlank { city },
                date = date,
                data = it,
                source = "Open-Meteo 历史天气（再分析）",
            )?.let { record -> return record }
        }

        val daysAgo = ChronoUnit.DAYS.between(date, today).toInt()
        if (daysAgo !in 1..MAX_RECENT_PAST_DAYS) return null
        val recentForecast = runCatching {
            getJson(
                host = OPEN_METEO_FORECAST_HOST,
                path = "v1/forecast",
                query = forecastQuery(location) + listOf(
                    "past_days" to daysAgo.toString(),
                    "forecast_days" to "1",
                ),
            )
        }.getOrNull() ?: return null
        return JournalWeatherParser.fromOpenMeteoDaily(
            city = location.name.ifBlank { city },
            date = date,
            data = recentForecast,
            source = "Open-Meteo 近期历史天气（预报模型回溯）",
        )
    }

    private fun forecastRecord(location: WeatherLocation, city: String, date: LocalDate): JsonObject? {
        val data = runCatching {
            getJson(
                host = OPEN_METEO_FORECAST_HOST,
                path = "v1/forecast",
                query = forecastQuery(location) + listOf("forecast_days" to MAX_FORECAST_DAYS.toString()),
            )
        }.getOrNull()
        data?.let {
            JournalWeatherParser.fromOpenMeteoDaily(
                city = location.name.ifBlank { city },
                date = date,
                data = it,
                source = "Open-Meteo 公开天气预报",
            )?.let { record -> return record }
        }
        return null
    }

    private fun wttrRecord(city: String, date: LocalDate): JsonObject? {
        val data = runCatching {
            val url = HttpUrl.Builder()
                .scheme("https")
                .host(WTTR_HOST)
                .addPathSegment(city)
                .addQueryParameter("format", "j1")
                .addQueryParameter("lang", "zh-cn")
                .build()
            getJson(url)
        }.getOrNull() ?: return null
        val day = (data["weather"] as? JsonArray).orEmpty()
            .mapNotNull { it as? JsonObject }
            .firstOrNull { it.string("date") == date.toString() } ?: return null
        val hourly = (day["hourly"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
        val noon = hourly.minByOrNull { hour ->
            kotlin.math.abs((hour.string("time")?.toIntOrNull() ?: 1200) - 1200)
        }
        val astronomy = (day["astronomy"] as? JsonArray)?.firstOrNull() as? JsonObject
        val description = noon?.get("lang_zh")?.let { it as? JsonArray }
            ?.firstOrNull()?.jsonObject?.string("value")
            ?: noon?.get("weatherDesc")?.let { it as? JsonArray }
                ?.firstOrNull()?.jsonObject?.string("value")
            ?: day.string("hourly")
            ?: "天气"
        val maxTemp = day.number("maxtempC")
        val minTemp = day.number("mintempC")
        val precipitation = day.number("totalPrecipMM")
        val maxWind = hourly.mapNotNull { it.number("windspeedKmph") }.maxOrNull()
        val rainChance = hourly.mapNotNull { it.number("chanceofrain") }.maxOrNull()
        return buildJsonObject {
            put("success", true)
            put("date", date.toString())
            put("city", city)
            put("at", city)
            put("description", description)
            put("max_temp", maxTemp?.let { JsonPrimitive("${it}°C") } ?: JsonNull)
            put("min_temp", minTemp?.let { JsonPrimitive("${it}°C") } ?: JsonNull)
            put("hi", maxTemp?.let(::JsonPrimitive) ?: JsonNull)
            put("lo", minTemp?.let(::JsonPrimitive) ?: JsonNull)
            put("code", JournalWeatherParser.stickerCode(description))
            put("chance_of_rain", rainChance?.let { JsonPrimitive("${it}%") } ?: JsonNull)
            put("rainChance", rainChance?.let(::JsonPrimitive) ?: JsonNull)
            put("precipitation_mm", precipitation?.let(::JsonPrimitive) ?: JsonNull)
            put("mm", precipitation?.let(::JsonPrimitive) ?: JsonNull)
            put("max_wind_kmph", maxWind?.let(::JsonPrimitive) ?: JsonNull)
            put("wind", maxWind?.let(::JsonPrimitive) ?: JsonNull)
            put("sunset", astronomy?.string("sunset")?.let(::JsonPrimitive) ?: JsonNull)
            put("sun", astronomy?.string("sunset")?.let(::JsonPrimitive) ?: JsonNull)
            put("source", "wttr.in 公开天气预报")
            put("src", "wttr.in 公开天气预报")
        }
    }

    private fun forecastQuery(location: WeatherLocation): List<Pair<String, String>> =
        locationQuery(location) + listOf(
            "daily" to FORECAST_DAILY_VARIABLES,
            "timezone" to "auto",
            "temperature_unit" to "celsius",
            "wind_speed_unit" to "kmh",
            "precipitation_unit" to "mm",
        )

    private fun locationQuery(location: WeatherLocation): List<Pair<String, String>> = listOf(
        "latitude" to location.latitude.toString(),
        "longitude" to location.longitude.toString(),
    )

    private fun getJson(host: String, path: String, query: List<Pair<String, String>>): JsonObject {
        val url = HttpUrl.Builder().scheme("https").host(host).addPathSegments(path).apply {
            query.forEach { (key, value) -> addQueryParameter(key, value) }
        }.build()
        return getJson(url)
    }

    private fun getJson(url: HttpUrl): JsonObject {
        val request = Request.Builder().url(url).get().build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("weather service returned HTTP ${response.code}")
            val body = response.body.string()
            return json.parseToJsonElement(body).jsonObject
        }
    }

    private data class WeatherLocation(val name: String, val latitude: Double, val longitude: Double)

    private companion object {
        const val GEOCODING_HOST = "geocoding-api.open-meteo.com"
        const val OPEN_METEO_FORECAST_HOST = "api.open-meteo.com"
        const val OPEN_METEO_ARCHIVE_HOST = "archive-api.open-meteo.com"
        const val WTTR_HOST = "wttr.in"
        const val MAX_FORECAST_DAYS = 16L
        const val MAX_RECENT_PAST_DAYS = 92
        const val FORECAST_DAILY_VARIABLES =
            "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,precipitation_sum,wind_speed_10m_max,sunset"
        const val ARCHIVE_DAILY_VARIABLES =
            "weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,wind_speed_10m_max,sunset"
    }
}

internal object JournalWeatherParser {
    fun fromOpenMeteoDaily(city: String, date: LocalDate, data: JsonObject, source: String): JsonObject? {
        val daily = data["daily"] as? JsonObject ?: return null
        val dates = (daily["time"] as? JsonArray).orEmpty().mapNotNull { it.jsonPrimitive.contentOrNull }
        val index = dates.indexOf(date.toString())
        if (index < 0) return null

        fun value(name: String): JsonElement? = (daily[name] as? JsonArray)?.getOrNull(index)
        fun number(name: String): Double? = value(name)?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()
        val maxTemp = number("temperature_2m_max") ?: return null
        val minTemp = number("temperature_2m_min") ?: return null
        val code = number("weather_code")?.toInt()
        val description = weatherDescription(code)
        val sunset = value("sunset")?.jsonPrimitive?.contentOrNull?.substringAfter('T')

        return buildJsonObject {
            put("success", true)
            put("date", date.toString())
            put("city", city)
            put("at", city)
            put("description", description)
            put("max_temp", "${maxTemp.roundToInt()}°C")
            put("min_temp", "${minTemp.roundToInt()}°C")
            put("hi", maxTemp)
            put("lo", minTemp)
            put("code", stickerCode(code))
            put("chance_of_rain", number("precipitation_probability_max")?.let { JsonPrimitive("${it.toInt()}%") } ?: JsonNull)
            put("rainChance", number("precipitation_probability_max")?.let(::JsonPrimitive) ?: JsonNull)
            put("precipitation_mm", number("precipitation_sum")?.let(::JsonPrimitive) ?: JsonNull)
            put("mm", number("precipitation_sum")?.let(::JsonPrimitive) ?: JsonNull)
            put("max_wind_kmph", number("wind_speed_10m_max")?.let(::JsonPrimitive) ?: JsonNull)
            put("wind", number("wind_speed_10m_max")?.let(::JsonPrimitive) ?: JsonNull)
            put("sunset", sunset?.let(::JsonPrimitive) ?: JsonNull)
            put("sun", sunset?.let(::JsonPrimitive) ?: JsonNull)
            put("source", source)
            put("src", source)
        }
    }

    fun weatherDescription(code: Int?): String = when (code) {
        0 -> "晴朗"
        1 -> "晴间多云"
        2 -> "局部多云"
        3 -> "阴天"
        45, 48 -> "雾"
        51, 53, 55 -> "毛毛雨"
        56, 57 -> "冻毛毛雨"
        61 -> "小雨"
        63 -> "中雨"
        65 -> "大雨"
        66, 67 -> "冻雨"
        71 -> "小雪"
        73 -> "中雪"
        75 -> "大雪"
        77 -> "雪粒"
        80 -> "小阵雨"
        81 -> "中阵雨"
        82 -> "大阵雨"
        85 -> "小阵雪"
        86 -> "大阵雪"
        95 -> "雷阵雨"
        96, 99 -> "雷雨伴冰雹"
        else -> "天气"
    }

    fun stickerCode(description: String?): Int {
        val text = description.orEmpty()
        return when {
            text.contains("雪") || text.contains("冻雨") -> 71
            text.contains("雷") || text.contains("冰雹") || text.contains("大雨") -> 65
            text.contains("雨") -> 61
            text.contains("毛毛雨") -> 51
            text.contains("阴") || text.contains("雾") -> 3
            text.contains("云") -> 1
            else -> 0
        }
    }

    fun stickerCode(code: Int?): Int = when (code) {
        0 -> 0
        1, 2 -> 1
        3, 45, 48 -> 3
        51, 53, 55, 56, 57 -> 51
        61, 63, 80, 81 -> 61
        65, 66, 67, 82, 95, 96, 99 -> 65
        71, 73, 75, 77, 85, 86 -> 71
        else -> 0
    }
}

private fun JsonObject.string(name: String): String? = this[name]?.jsonPrimitive?.contentOrNull

private fun JsonObject.number(name: String): Double? = string(name)?.toDoubleOrNull()

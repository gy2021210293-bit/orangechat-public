/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.journal

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import me.rerere.rikkahub.plugin.data.PluginDataStore
import me.rerere.rikkahub.data.gadgetbridge.GadgetbridgeReader
import me.rerere.rikkahub.data.diet.DietRepository
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object JournalExternalSources {
    suspend fun foodRecords(context: Context, date: String, dietRepository: DietRepository? = null): JsonArray = withContext(Dispatchers.IO) {
        if (dietRepository != null) dietRepository.records(date)
        else readFoodRecords(PluginDataStore(context, DIET_PLUGIN_ID), date)
    }

    suspend fun foodDays(context: Context, year: Int, dietRepository: DietRepository? = null): JsonArray = withContext(Dispatchers.IO) {
        if (dietRepository != null) return@withContext buildJsonArray {
            dietRepository.dates(year).forEach { date ->
                add(buildJsonObject { put("date", date); put("n", dietRepository.records(date).size) })
            }
        }
        val store = PluginDataStore(context, DIET_PLUGIN_ID)
        buildJsonArray {
            store.listData().filter { it.matches(Regex("records:$year-\\d{2}-\\d{2}")) }.sorted().forEach { key ->
                val date = key.removePrefix("records:")
                val count = readFoodRecords(store, date).count {
                    (it as? JsonObject)?.get("meal_type")?.jsonPrimitive?.contentOrNull != "water"
                }
                if (count > 0) add(buildJsonObject { put("date", date); put("n", count) })
            }
        }
    }

    private fun readFoodRecords(store: PluginDataStore, date: String): JsonArray {
        val raw = store.getData("records:$date") ?: return JsonArray(emptyList())
        return JsonArray(Json.parseToJsonElement(raw).jsonArray.filterIsInstance<JsonObject>())
    }

    suspend fun read(context: Context?, date: String, healthDbPath: String, dietRepository: DietRepository? = null): JsonObject = withContext(Dispatchers.IO) {
        val rawFoodRecords = runCatching {
            context?.let { foodRecords(it, date, dietRepository).filterIsInstance<JsonObject>() }.orEmpty()
        }.getOrDefault(emptyList())
        val mealRecords = rawFoodRecords.filter {
            it["meal_type"]?.jsonPrimitive?.contentOrNull != "water"
        }
        val food = mealRecords.firstOrNull()?.let { first ->
            val mealName = when (first["meal_type"]?.jsonPrimitive?.contentOrNull) {
                "breakfast" -> "早餐"
                "lunch" -> "午餐"
                "dinner" -> "晚餐"
                else -> "加餐"
            }
            buildJsonObject {
                put("meal", mealName)
                put("at", mealRecords.firstNotNullOfOrNull {
                    it["restaurant"]?.jsonPrimitive?.contentOrNull?.takeIf(String::isNotBlank)
                }.orEmpty())
                put("t", localTime(first["created_at"]?.jsonPrimitive?.contentOrNull.orEmpty()))
                put("items", buildJsonArray {
                    mealRecords.forEach { record ->
                        add(buildJsonArray {
                            add(JsonPrimitive(record["food_name"]?.jsonPrimitive?.contentOrNull.orEmpty()))
                            add(record["rating"] ?: JsonNull)
                        })
                    }
                })
                put("q", mealRecords.mapNotNull {
                    it["note"]?.jsonPrimitive?.contentOrNull?.takeIf(String::isNotBlank)
                }.distinct().joinToString("；"))
            }
        } ?: JsonNull
        val healthSummary = runCatching {
            GadgetbridgeReader.readDailySummaries(120, healthDbPath).firstOrNull { it.date.toString() == date }
        }.getOrNull()
        val health = buildJsonArray {
            healthSummary?.let { summary ->
                add(buildJsonObject { put("d", date); put("n", "步数"); put("s", "${summary.steps} 步") })
                summary.calories?.let { calories ->
                    add(buildJsonObject { put("d", date); put("n", "活动消耗"); put("s", "$calories 千卡") })
                }
                summary.hrAvg?.let { bpm ->
                    add(buildJsonObject { put("d", date); put("n", "平均心率"); put("s", "$bpm 次/分") })
                }
                summary.spo2Avg?.let { spo2 ->
                    add(buildJsonObject { put("d", date); put("n", "血氧"); put("s", "$spo2%") })
                }
            }
        }
        buildJsonObject {
            put("food", food)
            put("food_records", JsonArray(rawFoodRecords))
            put("health", health)
        }
    }

    private fun localTime(value: String): String = runCatching {
        Instant.parse(value).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))
    }.getOrElse { value.substringAfter('T').take(5) }

    private const val DIET_PLUGIN_ID = "com.qi.diet-tracker"
}

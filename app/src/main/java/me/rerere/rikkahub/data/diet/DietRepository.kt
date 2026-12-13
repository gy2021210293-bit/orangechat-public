/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.diet

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*
import me.rerere.rikkahub.data.gadgetbridge.ActivityCaloriesResult
import me.rerere.rikkahub.data.gadgetbridge.GadgetbridgeReader
import me.rerere.rikkahub.data.memory.v1.MemoryImageService
import java.time.Instant
import java.time.LocalDate
import kotlin.uuid.Uuid

class DietRepository(private val images: MemoryImageService) {
    private val mutex = Mutex()

    suspend fun records(date: String): JsonArray = mutex.withLock {
        images.getDocument(RECORDS, validDate(date)) as? JsonArray ?: JsonArray(emptyList())
    }

    suspend fun allRecords(): List<Pair<String, JsonObject>> = mutex.withLock {
        images.listDocuments(RECORDS).jsonArray.flatMap { row ->
            val obj = row as? JsonObject ?: return@flatMap emptyList()
            val date = obj.string("id")
            val records = obj["data"] as? JsonArray ?: return@flatMap emptyList()
            records.mapNotNull { (it as? JsonObject)?.let { record -> date to record } }
        }
    }

    suspend fun save(date: String, input: JsonObject): JsonObject = mutex.withLock {
        val day = validDate(date)
        val rows = (images.getDocument(RECORDS, day) as? JsonArray)?.toMutableList() ?: mutableListOf()
        val id = input.string("id").ifBlank { Uuid.random().toString() }
        val index = rows.indexOfFirst { (it as? JsonObject)?.string("id") == id }
        val existing = rows.getOrNull(index) as? JsonObject
        val ratingElement = input["rating"]
        val rating = ratingElement?.jsonPrimitive?.intOrNull
        require(ratingElement == null || ratingElement == JsonNull || rating in 1..5) {
            "评分必须在 1 到 5 之间"
        }
        val createdAt = existing?.get("created_at") ?: input["created_at"] ?: JsonPrimitive(Instant.now().toString())
        val saved = buildJsonObject {
            input.forEach { (key, value) -> put(key, value) }
            put("id", id)
            put("date", day)
            put("created_at", createdAt)
            put("updated_at", Instant.now().toString())
        }
        if (index >= 0) rows[index] = saved else rows.add(saved)
        images.setDocument(RECORDS, day, JsonArray(rows))
        saved
    }

    suspend fun delete(id: String, dateHint: String? = null): JsonObject? = mutex.withLock {
        val dates = if (dateHint != null) listOf(validDate(dateHint)) else
            images.listDocuments(RECORDS).jsonArray.mapNotNull { (it as? JsonObject)?.string("id") }
        for (date in dates) {
            val rows = (images.getDocument(RECORDS, date) as? JsonArray)?.toMutableList() ?: continue
            val found = rows.firstOrNull { (it as? JsonObject)?.string("id") == id } as? JsonObject ?: continue
            rows.removeAll { (it as? JsonObject)?.string("id") == id }
            images.setDocument(RECORDS, date, JsonArray(rows))
            return@withLock found
        }
        null
    }

    suspend fun profileHistory(): JsonArray = mutex.withLock {
        images.getDocument(SETTINGS, PROFILE_HISTORY) as? JsonArray ?: JsonArray(emptyList())
    }

    suspend fun createAiRequest(
        date: String,
        conversationId: String,
        assistantId: String,
        description: String,
        imageIds: List<String>,
    ): JsonObject = mutex.withLock {
        val request = buildJsonObject {
            put("id", Uuid.random().toString())
            put("date", validDate(date))
            put("conversation_id", conversationId)
            put("assistant_id", assistantId)
            put("description", description.trim())
            put("image_ids", buildJsonArray { imageIds.distinct().forEach { add(it) } })
            put("status", "queued")
            put("created_at", Instant.now().toString())
        }
        images.setDocument(AI_REQUESTS, request.string("id"), request)
        request
    }

    suspend fun aiRequest(id: String): JsonObject? = mutex.withLock {
        images.getDocument(AI_REQUESTS, id) as? JsonObject
    }

    suspend fun aiRequests(date: String): JsonArray = mutex.withLock {
        buildJsonArray {
            images.listDocuments(AI_REQUESTS).jsonArray.forEach { row ->
                val request = (row as? JsonObject)?.get("data") as? JsonObject ?: return@forEach
                if (request.string("date") == validDate(date)) add(request)
            }
        }
    }

    suspend fun updateAiRequest(id: String, status: String, error: String = "", recordId: String = "") = mutex.withLock {
        val current = images.getDocument(AI_REQUESTS, id) as? JsonObject ?: return@withLock
        if (current.string("status") == "done" && status != "done") return@withLock
        images.setDocument(AI_REQUESTS, id, buildJsonObject {
            current.forEach { (key, value) -> put(key, value) }
            put("status", status)
            put("error", error)
            if (recordId.isNotBlank()) put("record_id", recordId)
            put("updated_at", Instant.now().toString())
        })
    }

    suspend fun deleteAiRequest(id: String) = mutex.withLock {
        images.deleteDocument(AI_REQUESTS, id)
    }

    suspend fun saveProfile(profile: JsonObject): JsonObject = mutex.withLock {
        val date = validDate(profile.string("effective_date").ifBlank { LocalDate.now().toString() })
        val rows = (images.getDocument(SETTINGS, PROFILE_HISTORY) as? JsonArray)?.toMutableList() ?: mutableListOf()
        val saved = buildJsonObject {
            profile.forEach { (key, value) -> put(key, value) }
            put("effective_date", date)
        }
        rows.removeAll { (it as? JsonObject)?.string("effective_date") == date }
        rows.add(saved)
        images.setDocument(SETTINGS, PROFILE_HISTORY, JsonArray(rows.sortedBy { (it as? JsonObject)?.string("effective_date") }))
        saved
    }

    suspend fun customSettings(): JsonObject = mutex.withLock {
        images.getDocument(SETTINGS, CUSTOM_SETTINGS) as? JsonObject
            ?: buildJsonObject { put("fat_ratio", 0.28) }
    }

    suspend fun saveCustomSettings(value: JsonObject): JsonObject = mutex.withLock {
        images.setDocument(SETTINGS, CUSTOM_SETTINGS, value)
        value
    }

    suspend fun snapshot(date: String, healthPath: String): JsonObject = mutex.withLock {
        val day = validDate(date)
        val rows = images.getDocument(RECORDS, day) as? JsonArray ?: JsonArray(emptyList())
        val totals = buildJsonObject {
            FIELDS.forEach { put(it, rounded(rows.sumOf { row -> row.number(it) })) }
        }
        val history = images.getDocument(SETTINGS, PROFILE_HISTORY) as? JsonArray ?: JsonArray(emptyList())
        val profile = history.mapNotNull { it as? JsonObject }
            .filter { it.string("effective_date") <= day }
            .maxByOrNull { it.string("effective_date") }
            ?: (images.getDocument(SETTINGS, LEGACY_PROFILE) as? JsonObject)
        val savedFatRatio = (images.getDocument(SETTINGS, CUSTOM_SETTINGS) as? JsonObject)?.number("fat_ratio")
        val activity = runCatching { GadgetbridgeReader.readActivityCaloriesForDate(day, healthPath) }.getOrNull()
        val targets = calculateDietTargets(profile, savedFatRatio, activity, day == LocalDate.now().toString())
        val calorieTarget = targets.number("calories")
        val consumed = totals.number("calories")
        buildJsonObject {
            put("date", day)
            put("records", rows)
            put("totals", totals)
            put("targets", targets)
            if (calorieTarget > 0) put("progress", kotlin.math.round(consumed / calorieTarget * 100))
            else put("progress", JsonNull)
        }
    }

    suspend fun ratings(
        keyword: String,
        mode: String,
        limit: Int = 6,
        minRating: Int? = null,
    ): JsonArray = mutex.withLock {
        val query = keyword.trim().lowercase()
        val matches = images.listDocuments(RECORDS).jsonArray.flatMap { row ->
            ((row as? JsonObject)?.get("data") as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        }.filter { item ->
            val rating = item["rating"]?.jsonPrimitive?.doubleOrNull ?: 0.0
            val text = listOf(item.string("food_name"), item.string("restaurant"), item.string("note")).joinToString(" ").lowercase()
            rating > 0 &&
                (minRating == null || rating >= minRating) &&
                (query.isBlank() || text.contains(query)) &&
                when (mode) {
                    "blacklist" -> rating <= 2
                    "recommend" -> rating >= 4
                    else -> true
                }
        }.sortedByDescending { it.string("created_at") }
        buildJsonArray { matches.take(limit.coerceIn(1, 20)).forEach { add(it) } }
    }

    suspend fun dates(year: Int): List<String> = mutex.withLock {
        images.listDocuments(RECORDS).jsonArray.mapNotNull { row ->
            val obj = row as? JsonObject ?: return@mapNotNull null
            val date = obj.string("id")
            if (date.startsWith("$year-") && (obj["data"] as? JsonArray)?.isNotEmpty() == true) date else null
        }.sortedDescending()
    }

    private fun validDate(value: String) = LocalDate.parse(value).toString()
    private fun JsonObject.string(key: String) = this[key]?.jsonPrimitive?.contentOrNull.orEmpty()

    companion object {
        const val RECORDS = "diet_records"
        const val AI_REQUESTS = "diet_ai_requests"
        const val SETTINGS = "diet_settings"
        const val PROFILE_HISTORY = "profile_history"
        const val CUSTOM_SETTINGS = "custom_settings"
        const val LEGACY_PROFILE = "user_profile"
        private val FIELDS = listOf("calories", "protein", "carbs", "fat", "fiber")
    }
}

private const val SEDENTARY_ACTIVITY_FACTOR = 1.2

internal fun calculateDietTargets(
    profile: JsonObject?,
    savedFatRatio: Double?,
    activity: ActivityCaloriesResult?,
    isToday: Boolean,
): JsonObject {
    val weight = profile?.number("weight") ?: 0.0
    val height = profile?.number("height") ?: 0.0
    val age = profile?.number("age") ?: 0.0
    val validProfile = weight > 0 && height > 0 && age > 0
    val bmr = if (validProfile) kotlin.math.round(10 * weight + 6.25 * height - 5 * age - 161).toInt() else null
    val protein = if (validProfile) rounded(weight * 1.15) else null
    val fatRatio = profile?.number("fat_ratio")?.takeIf { it > 0 }
        ?: savedFatRatio?.takeIf { it > 0 }
        ?: 0.28
    val activityCalories = activity?.calories
    val calorieTarget = bmr?.let {
        val expenditure = if (activityCalories == null) {
            it * SEDENTARY_ACTIVITY_FACTOR
        } else {
            (it + activityCalories) / 0.9
        }
        kotlin.math.round(expenditure)
    }
    val fat = calorieTarget?.let { rounded(it * fatRatio / 9.0) }
    val carbs = if (calorieTarget != null && protein != null && fat != null) {
        rounded((calorieTarget - protein * 4 - fat * 9) / 4)
    } else null
    val fiber = calorieTarget?.let { rounded(it * 14.0 / 1000) }
    val status = when {
        !validProfile -> "no_profile"
        activityCalories == null -> "estimated_activity"
        else -> "synced"
    }
    return buildJsonObject {
        putNullable("calories", calorieTarget)
        putNullable("protein", protein)
        putNullable("carbs", carbs)
        putNullable("fat", fat)
        putNullable("fiber", fiber)
        putNullable("bmr", bmr?.toDouble())
        putNullable("activity_calories", activityCalories?.toDouble())
        put("activity_status", activity?.status ?: "no_device")
        put("status", status)
        put("is_estimated", isToday || status == "estimated_activity")
    }
}

private fun rounded(value: Double) = kotlin.math.round(value * 10) / 10

private fun JsonElement.number(key: String) = (this as? JsonObject)?.get(key)?.jsonPrimitive?.doubleOrNull ?: 0.0

private fun JsonObjectBuilder.putNullable(key: String, value: Double?) {
    if (value == null) put(key, JsonNull) else put(key, value)
}

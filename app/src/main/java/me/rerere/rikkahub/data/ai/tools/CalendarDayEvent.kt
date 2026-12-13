package me.rerere.rikkahub.data.ai.tools

import com.nlf.calendar.Solar
import java.time.LocalDate
import java.time.MonthDay
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

const val CALENDAR_DAY_EVENT_SOURCE = "orangechat.calendar"

internal fun calendarDayBadges(solar: Solar): List<String> {
    val lunar = solar.lunar
    return (solar.festivals + lunar.festivals + lunar.jieQi).filter(String::isNotBlank).distinct()
}

internal fun JsonObject.matchesCalendarAnniversary(day: LocalDate): Boolean {
    val date = (get("date") as? JsonPrimitive)?.contentOrNull ?: return false
    if (date == day.toString()) return true
    if ((get("yearly") as? JsonPrimitive)?.contentOrNull != "true") return false
    val anniversary = runCatching { LocalDate.parse(date) }.getOrNull() ?: return false
    return MonthDay.from(anniversary) == MonthDay.from(day)
}

internal fun calendarDayEventText(day: LocalDate, documents: JsonArray): String? {
    val solar = Solar.fromYmd(day.year, day.monthValue, day.dayOfMonth)
    val anniversaries = documents.mapNotNull { row ->
        val data = (row as? JsonObject)?.get("data") as? JsonObject ?: return@mapNotNull null
        if (!data.matchesCalendarAnniversary(day)) return@mapNotNull null
        (data["name"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf(String::isNotEmpty)
    }
    val labels = (calendarDayBadges(solar) + anniversaries).distinct()
    if (labels.isEmpty()) return null
    return "$day · ${labels.joinToString("、")}"
}

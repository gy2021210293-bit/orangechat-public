package me.rerere.rikkahub.data.ai.tools

import kotlinx.serialization.json.*
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart
import me.rerere.rikkahub.data.period.*
import java.time.LocalDate

fun buildPeriodTools(repository: PeriodRepository): List<Tool> {
    fun response(json: JsonElement) = listOf(UIMessagePart.Text(json.toString()))
    val read = Tool(name = "get_period_data", description = "查询本地生理周期记录、身体状况和预测。预测是估算，不是实际记录。", parameters = {
        InputSchema.Obj(buildJsonObject { putJsonObject("date") { put("type", "string"); put("description", "可选日期 YYYY-MM-DD") } })
    }, execute = { args ->
        val data = repository.load()
        val date = args.jsonObject["date"]?.jsonPrimitive?.contentOrNull?.let(LocalDate::parse) ?: LocalDate.now()
        val prediction = PeriodCalculator.predict(data)
        response(buildJsonObject {
            put("initialized", data.settings.initialized)
            put("date", date.toString())
            put("periods", Json.encodeToJsonElement(data.periods))
            put("day", Json.encodeToJsonElement(data.days.firstOrNull { it.date == date.toString() }))
            prediction.nextStart?.let { put("predicted_period_start", it.toString()) }
            prediction.nextEnd?.let { put("predicted_period_end", it.toString()) }
            prediction.ovulationStart?.let { put("predicted_ovulation_start", it.toString()) }
            prediction.ovulationEnd?.let { put("predicted_ovulation_end", it.toString()) }
            prediction.ovulationDay?.let { put("estimated_ovulation_day", it.toString()) }
            put("overdue", prediction.overdue)
        })
    })
    val write = Tool(name = "record_period_data", description = "按用户明确说明记录生理周期或当天身体状况。开始和结束必须是实际发生；日期不清楚先询问，绝不把预测写为实际。action: start/end/day。", parameters = {
        InputSchema.Obj(buildJsonObject {
            putJsonObject("action") { put("type", "string"); put("enum", buildJsonArray { listOf("start", "end", "day").forEach { add(JsonPrimitive(it)) } }) }
            putJsonObject("date") { put("type", "string"); put("description", "实际日期 YYYY-MM-DD，省略为今天") }
            putJsonObject("flow") { put("type", "string"); put("description", "经量：多、中或少；用户明确要求清除时传空字符串") }
            putJsonObject("pain") { put("type", "string"); put("description", "痛经：轻度、中度或重度；用户明确要求清除时传空字符串") }
            listOf("symptoms", "mood", "note").forEach { key -> putJsonObject(key) { put("type", "string"); put("description", "用户明确提供的$key") } }
            putJsonObject("choices_operation") {
                put("type", "string")
                put("description", "多选项操作：add追加（默认）、remove移除指定项、replace替换指定字段的全部选项；replace传空数组可清空")
                put("enum", buildJsonArray { listOf("add", "remove", "replace").forEach { add(JsonPrimitive(it)) } })
            }
            listOf(
                Triple("sexual_activity", "性行为记录", PeriodDayChoices.sexualActivity),
                Triple("body_symptoms", "身体症状", PeriodDayChoices.bodySymptoms),
                Triple("discharge", "私处分泌物", PeriodDayChoices.discharge),
            ).forEach { (key, label, choices) ->
                putJsonObject(key) {
                    put("type", "array")
                    put("description", "用户明确说明的${label}，按原意选择，可多选")
                    putJsonObject("items") {
                        put("type", "string")
                        put("enum", buildJsonArray { choices.forEach { add(JsonPrimitive(it)) } })
                    }
                }
            }
        }, listOf("action"))
    }, execute = { args ->
        val p = args.jsonObject
        val date = p["date"]?.jsonPrimitive?.contentOrNull?.let(LocalDate::parse) ?: LocalDate.now()
        val dateString = date.toString()
        val action = p["action"]?.jsonPrimitive?.content
        val choicesOperation = p["choices_operation"]?.jsonPrimitive?.contentOrNull ?: "add"
        require(choicesOperation in listOf("add", "remove", "replace")) { "不支持的选项操作" }
        val dayFields = listOf("flow", "pain", "symptoms", "mood", "note")
        val choiceSpecs = listOf(
            Triple("sexual_activity", PeriodDayChoices.sexualActivity, "无"),
            Triple("body_symptoms", PeriodDayChoices.bodySymptoms, "一切正常"),
            Triple("discharge", PeriodDayChoices.discharge, null),
        )
        val addedChoices = choiceSpecs.associate { (name, allowed, exclusive) ->
            val value = p[name]
            require(value == null || value is JsonArray) { "记录选项格式无效" }
            val added = (value as? JsonArray)?.map { it.jsonPrimitive.content } ?: emptyList()
            require(added.all { it in allowed }) { "记录选项无效" }
            if (choicesOperation != "remove") PeriodDayChoices.merge(emptyList(), added, exclusive)
            name to added
        }
        val hasDayFields = dayFields.any { p[it]?.jsonPrimitive?.contentOrNull != null } ||
            addedChoices.values.any { it.isNotEmpty() } ||
            (choicesOperation == "replace" && choiceSpecs.any { (name, _, _) -> p[name] is JsonArray })
        require(action != "day" || hasDayFields) { "请提供需要记录的身体状况" }
        if (hasDayFields) require(date <= LocalDate.now()) { "身体状况日期不能晚于今天" }
        when (action) {
            "start" -> {
                val existing = repository.load().periods.firstOrNull { it.start == dateString }
                if (existing == null) repository.savePeriod(PeriodRecord(dateString))
            }
            "end" -> {
                val open = repository.load().periods.filter { it.end == null && it.start <= dateString }.maxByOrNull { it.start }
                require(open != null) { "没有可结束的经期，请先确认开始日期" }
                repository.savePeriod(open.copy(end = dateString), open.start)
            }
            "day" -> Unit
            else -> error("不支持的操作")
        }
        if (hasDayFields) {
            repository.update { data ->
                val old = data.days.firstOrNull { it.date == dateString } ?: PeriodDay(dateString)
                fun field(name: String, original: String) = p[name]?.jsonPrimitive?.contentOrNull ?: original
                fun choices(name: String, original: List<String>, exclusive: String? = null): List<String> {
                    if (p[name] == null) return original
                    return PeriodDayChoices.edit(original, addedChoices.getValue(name), choicesOperation, exclusive)
                }
                val day = old.copy(
                    flow = field("flow", old.flow), pain = field("pain", old.pain),
                    symptoms = field("symptoms", old.symptoms), mood = field("mood", old.mood), note = field("note", old.note),
                    sexualActivity = choices("sexual_activity", old.sexualActivity, "无"),
                    bodySymptoms = choices("body_symptoms", old.bodySymptoms, "一切正常"),
                    discharge = choices("discharge", old.discharge),
                )
                data.copy(days = (data.days.filterNot { it.date == dateString } + day).sortedBy { it.date })
            }
        }
        response(buildJsonObject { put("success", true); put("date", dateString); put("action", p["action"] ?: JsonNull) })
    })
    return listOf(read, write)
}

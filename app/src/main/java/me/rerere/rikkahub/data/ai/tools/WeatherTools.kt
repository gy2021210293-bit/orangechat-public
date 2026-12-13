/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.ai.tools

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart
import me.rerere.rikkahub.data.journal.JournalWeatherService
import java.time.LocalDate

fun buildWeatherTools(service: JournalWeatherService, json: Json): List<Tool> {
    fun text(value: JsonElement) = listOf(UIMessagePart.Text(json.encodeToString(JsonElement.serializer(), value)))

    return listOf(
        Tool(
            name = "weather_lookup",
            description = "查询指定城市的天气并把结果返回给当前对话，不会修改手账。date 可省略以查询今天；支持今天起未来 15 天的逐日预报，也支持天气源可提供的历史日期。返回天气描述、最高/最低温、降水、最大风速、日落和数据来源。",
            parameters = {
                InputSchema.Obj(
                    properties = buildJsonObject {
                        put("city", buildJsonObject { put("type", "string"); put("description", "城市或地点，例如上海") })
                        put("date", buildJsonObject { put("type", "string"); put("description", "可选，完整日期 YYYY-MM-DD；省略时查询今天") })
                    },
                    required = listOf("city"),
                )
            },
            execute = { params ->
                try {
                    val values = params.jsonObject
                    val city = values["city"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    val date = values["date"]?.jsonPrimitive?.contentOrNull
                        ?.takeIf(String::isNotBlank)
                        ?.let { LocalDate.parse(it).toString() }
                        ?: LocalDate.now().toString()
                    text(service.forecast(city, date))
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    text(buildJsonObject {
                        put("success", false)
                        put("date", runCatching {
                            params.jsonObject["date"]?.jsonPrimitive?.contentOrNull?.let { LocalDate.parse(it).toString() }
                        }.getOrNull() ?: LocalDate.now().toString())
                        put("error", error.message ?: "天气查询失败")
                    })
                }
            },
        ),
    )
}

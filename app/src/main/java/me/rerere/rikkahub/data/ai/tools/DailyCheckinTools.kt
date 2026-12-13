/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.ai.tools

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart
import me.rerere.rikkahub.data.checkin.DailyCheckinRepository

fun buildDailyCheckinTools(repository: DailyCheckinRepository): List<Tool> {
    val read = Tool(
        name = "get_daily_checkin",
        description = "只读查询「朝暮笺」里的习惯打卡进度、待办事项、生活足迹（如洗头/换床单等）与连续打卡统计。本工具仅支持查询，不能新增、打卡或修改。",
        parameters = {
            InputSchema.Obj(
                properties = buildJsonObject {
                    putJsonObject("scope") {
                        put("type", "string")
                        put(
                            "enum",
                            JsonArray(listOf("overview", "history", "life_events").map(::JsonPrimitive)),
                        )
                        put("description", "查询范围：overview(今日总览，默认)、history(近N天打卡统计)、life_events(生活足迹)")
                    }
                    putJsonObject("days") {
                        put("type", "integer")
                        put("description", "history 模式下查看最近几天（1~90，默认 7）")
                    }
                    putJsonObject("query") {
                        put("type", "string")
                        put("description", "可选关键词过滤习惯、待办或生活足迹名称")
                    }
                },
            )
        },
        execute = { args ->
            val p = args.jsonObject
            val scope = p["scope"]?.jsonPrimitive?.contentOrNull ?: "overview"
            val days = p["days"]?.jsonPrimitive?.intOrNull ?: 7
            val query = p["query"]?.jsonPrimitive?.contentOrNull
            val result = repository.buildReadResult(scope = scope, days = days, query = query)
            listOf(UIMessagePart.Text(result.toString()))
        },
    )
    return listOf(read)
}

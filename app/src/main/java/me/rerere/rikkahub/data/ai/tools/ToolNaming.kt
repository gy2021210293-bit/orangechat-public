/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.ai.tools

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.uuid.Uuid

/**
 * 工具命名工具
 *
 * 给来自不同 MCP server / 插件 的同名工具加上来源命名空间,
 * 防止发给模型 Provider 的 tools 数组里出现重复 name(会触发 400 "Tool names must be unique")。
 *
 * 为什么用 8 位短哈希而不是完整 UUID/pluginId:
 * - Anthropic / OpenAI 兼容接口对 tool name 有 64 字符上限
 * - 完整 UUID(36 字符) + 分隔符会让前缀吃掉 43+ 字符,原始工具名只剩 21 字符,容易超限
 * - pluginId(反向域名,如 com.orangechat.plugin.marketplace)更长且含点号(非法字符)
 * - 8 位十六进制(只含 0-9a-f):前缀固定 13 字符,给原始工具名留 51 字符,且不引入非法字符
 */
object ToolNaming {
    private const val MCP_PREFIX = "mcp_"
    private const val PLUGIN_PREFIX = "plg_"
    private const val SHORT_KEY_LENGTH = 8
    // 前缀(4) + 短键(8) + 分隔符(1) = 13
    private const val HEADER_LENGTH = MCP_PREFIX.length + SHORT_KEY_LENGTH + 1

    /**
     * 构造 MCP 工具最终名字
     *
     * 格式: mcp_ + 8位十六进制(serverId.toString() 的 hashCode) + _ + 原始工具名
     *
     * @param serverId MCP server 的唯一 id
     * @param toolName MCP 工具原始名字
     */
    fun buildMcpToolName(serverId: Uuid, toolName: String): String {
        val shortKey = String.format("%08x", serverId.toString().hashCode())
        return "$MCP_PREFIX${shortKey}_$toolName"
    }

    /**
     * 构造插件工具最终名字
     *
     * 格式: plg_ + 8位十六进制(pluginId 的 hashCode) + _ + 原始工具名
     *
     * @param pluginId 插件 id(反向域名格式,如 com.orangechat.plugin.marketplace)
     * @param toolName 插件工具原始名字
     */
    fun buildPluginToolName(pluginId: String, toolName: String): String {
        val shortKey = String.format("%08x", pluginId.hashCode())
        return "$PLUGIN_PREFIX${shortKey}_$toolName"
    }

    /**
     * 还原显示名
     *
     * 若以 mcp_ 或 plg_ 开头,按固定长度(前缀4 + 短键8 + 分隔符1 = 13)截掉头部,
     * 返回剩余的原始工具名;不是这两种前缀的(本地/系统/技能工具等)原样返回。
     *
     * @param name 工具最终名字(可能带命名空间前缀)
     * @return 给用户看的干净工具名
     */
    fun toDisplayName(name: String): String {
        return when {
            name.length > HEADER_LENGTH && name.startsWith(MCP_PREFIX) ->
                name.substring(HEADER_LENGTH)
            name.length > HEADER_LENGTH && name.startsWith(PLUGIN_PREFIX) ->
                name.substring(HEADER_LENGTH)
            else -> name
        }
    }

    /**
     * 将内部英文工具名与入参映射为自然语言文案，用于折叠胶囊和极简时间线展示。
     */
    fun toNaturalSummary(toolName: String, arguments: JsonElement? = null): String {
        val obj = runCatching { arguments?.jsonObject }.getOrNull()
        fun arg(key: String): String? =
            obj?.get(key)?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

        return when (toolName) {
            "search_web" -> arg("query")?.let { q ->
                val short = if (q.length > 18) q.take(18) + "…" else q
                "联网搜索「$short」"
            } ?: "联网搜索网页"

            "scrape_web" -> "读取网页正文"
            "get_time_info" -> "获取当前时间"

            "memory_tool" -> when (arg("action")) {
                "create" -> "记录一条新记忆"
                "edit" -> "更新记忆内容"
                "delete" -> "清理过期记忆"
                else -> "检索过往记忆"
            }

            "clipboard_tool" -> when (arg("action")) {
                "write" -> "写入剪贴板"
                else -> "读取剪贴板"
            }

            "use_skill" -> arg("name")?.let { "加载技能 $it" } ?: "加载扩展技能"
            "write_files", "zip_files" -> "生成文件打包"
            "workspace_read_file" -> arg("path")?.let { "读取 ${it.substringAfterLast('/')}" } ?: "读取工作区文件"
            "workspace_list_files" -> arg("path")?.let { "查看目录 $it" } ?: "查看工作区目录"
            "workspace_search_files" -> arg("query")?.let { q ->
                val short = if (q.length > 16) q.take(16) + "…" else q
                "搜索工作区「$short」"
            } ?: "搜索工作区文件"

            "workspace_write_file" -> arg("path")?.let { "写入 ${it.substringAfterLast('/')}" } ?: "写入工作区文件"
            "workspace_edit_file" -> arg("path")?.let { "修改 ${it.substringAfterLast('/')}" } ?: "修改工作区文件"
            "workspace_shell" -> "运行工作区命令"
            "workspace_delegate" -> "委派工作区子任务"
            "get_ai_progress" -> "回顾近期动态"
            "update_next_thought" -> "整理下一步思绪"
            "get_gadgetbridge_data" -> "查看穿戴设备数据"
            "autonomous_item_manage" -> "管理事项"
            "post_notification" -> "发送提醒"
            "generate_melody" -> "谱写灵动乐曲"
            "netease_music" -> "检索音乐曲目"
            "query_radio_history" -> "翻阅电台往期节目"
            "generate_radio_audio" -> "录制电台节目"
            "search_radio_music" -> "挑选电台配乐"
            "text_to_speech" -> "生成语音消息"
            "send_image" -> "发送图片"
            "ask_user_question" -> "等待你的确认"
            else -> toDisplayName(toolName).replace('_', ' ').replace('-', ' ')
        }
    }
}
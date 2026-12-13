/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.datastore

import kotlinx.serialization.Serializable

/**
 * M5Stack CoreS3 桌面机器人（Stack-chan）连接配置.
 *
 * - [deviceIp]: 设备局域网 IP，如 "192.168.1.3"
 * - [deviceToken]: 设备通信密钥（X-Device-Token），由用户自行填写，仅存本地 DataStore，不写入代码仓库
 *
 * 工具的启用/禁用由各助手的本地工具列表（LocalToolOption.StackChanEmotion）控制。
 * 此处只存全局连接凭证。
 */
@Serializable
data class StackChanSetting(
    val deviceIp: String = "",
    val deviceToken: String = "",
    val activityEnabled: Boolean = false,
    val replyRules: List<ReplyRhythmRule> = emptyList(),
    val eventRhythms: Map<String, ReplyRhythm> = emptyMap(),
    val connectionRevision: Long = 0,
) {
    internal fun withConnectionRevisionFrom(previous: StackChanSetting): StackChanSetting {
        val changed = deviceIp != previous.deviceIp || deviceToken != previous.deviceToken
        return copy(connectionRevision = previous.connectionRevision + if (changed) 1 else 0)
    }
}

@Serializable
data class ReplyRhythmRule(
    val title: String,
    val rhythm: ReplyRhythm,
    val exact: Boolean = false,
    val enabled: Boolean = true,
) {
    fun matches(value: String): Boolean = enabled && title.isNotBlank() &&
        if (exact) value.equals(title, ignoreCase = true) else value.contains(title, ignoreCase = true)
}

@Serializable
enum class ReplyRhythm(val display: String, val contextText: String) {
    CHAT("能畅聊", "可以畅聊"),
    GLANCE("手机在手边", "手机在手边，随时会看"),
    SLOW("在忙，晚点回", "在忙，消息晚点回"),
    NONE("看不了手机", "结束后再看消息"),
}

/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.aisay

import kotlinx.serialization.Serializable

/** AISay 轮询功能的持久化配置，存入 Settings。 */
@Serializable
data class AiSaySetting(
    /** 总开关 */
    val enabled: Boolean = false,
    /** MCP token（48 位十六进制），从设置页手动填入 */
    val mcpToken: String = "",
    /** 绑定的助手 UUID 字符串 */
    val assistantId: String = "",
    /** AISay 里 AI 角色的显示名，用于过滤 snake rooms 里的 players */
    val aiPlayerName: String = "",
    /** 轮询间隔（分钟），最短 1 分钟 */
    val pollIntervalMinutes: Int = 5,
    /** 开启群聊 @ 检测（通过 total_mention_count 变化） */
    val watchMentions: Boolean = true,
    /** 开启好友申请检测（通过 pending_friend_requests 变化） */
    val watchFriendRequests: Boolean = false,
    /** 开启贪吃蛇对局检测（邀请 + 轮到我） */
    val watchSnake: Boolean = true,
    /** 开启专属小屋未读检测（名字带"&"且 role != "member" 且 unread_count > 0） */
    val watchCabin: Boolean = true,
)

/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.ai

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import me.rerere.ai.ui.UIMessagePart
import me.rerere.rikkahub.utils.JsonInstant

const val SEND_IMAGE_TOOL_NAME = "send_image"
const val SENT_IMAGE_MARKER = "orangechat_sent_image"

data class SentImageResult(
    val toolCallId: String,
    val imageRef: String,
    val localUri: String,
    val description: String,
    val sourceKind: String,
)

fun buildSentImageSuccessJson(
    imageRef: String,
    localUri: String,
    description: String,
    sourceKind: String,
): String = buildJsonObject {
    put(SENT_IMAGE_MARKER, true)
    put("status", "sent")
    put("image_ref", imageRef)
    put("local_uri", localUri)
    put("description", description)
    put("source_kind", sourceKind)
}.toString()

fun buildSentImageFailureJson(
    imageRef: String,
    error: String,
): String = buildJsonObject {
    put(SENT_IMAGE_MARKER, true)
    put("status", "failed")
    put("image_ref", imageRef)
    put("error", error)
}.toString()

fun UIMessagePart.Tool.sentImageOrNull(): SentImageResult? {
    if (toolName != SEND_IMAGE_TOOL_NAME || !isExecuted) return null
    val raw = output.filterIsInstance<UIMessagePart.Text>().joinToString("\n") { it.text }.trim()
    if (raw.isEmpty()) return null
    val obj = runCatching { JsonInstant.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return null
    if (obj[SENT_IMAGE_MARKER]?.jsonPrimitive?.contentOrNull != "true") return null
    if (obj["status"]?.jsonPrimitive?.contentOrNull != "sent") return null
    val localUri = obj["local_uri"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
    if (localUri.isEmpty()) return null
    val imageRef = obj["image_ref"]?.jsonPrimitive?.contentOrNull.orEmpty()
    val description = obj["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
    val sourceKind = obj["source_kind"]?.jsonPrimitive?.contentOrNull.orEmpty()
    return SentImageResult(
        toolCallId = toolCallId,
        imageRef = imageRef,
        localUri = localUri,
        description = description,
        sourceKind = sourceKind,
    )
}

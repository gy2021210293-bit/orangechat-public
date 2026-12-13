/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.ai.tools

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart
import me.rerere.rikkahub.data.ai.ChatImageAssetService
import me.rerere.rikkahub.data.ai.SEND_IMAGE_TOOL_NAME
import me.rerere.rikkahub.data.ai.buildSentImageFailureJson
import me.rerere.rikkahub.data.ai.buildSentImageSuccessJson

fun buildSendImageTool(
    assetService: ChatImageAssetService,
    conversationId: String,
    assistantId: String,
): Tool = Tool(
    name = SEND_IMAGE_TOOL_NAME,
    description = "把你在小红书浏览（xiaohongshu_browse）或记忆库（journal_search_images / 自动召回记忆图片）中看到的已有图片发送给用户查看。只能使用工具结果中真实出现的 image_ref（如 xhs_1、mem_1）或 64 位记忆 image_id，禁止自行编造 URL 或路径。",
    needsApproval = false,
    parameters = {
        InputSchema.Obj(
            properties = buildJsonObject {
                put("image_ref", buildJsonObject {
                    put("type", "string")
                    put("description", "来自 xiaohongshu_browse、journal_search_images 或记忆召回的图片引用 ID（如 xhs_1、mem_1 或 64 位 image_id）")
                })
                put("description", buildJsonObject {
                    put("type", "string")
                    put("description", "用 10~30 字简述这张图的内容，仅用于后续对话上下文记忆，不会展示在聊天图片下方")
                })
            },
            required = listOf("image_ref", "description"),
        )
    },
    execute = { args ->
        val obj = args.jsonObject
        val imageRef = obj["image_ref"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val description = obj["description"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val resultJson = if (imageRef.isEmpty()) {
            buildSentImageFailureJson(imageRef = "", error = "image_ref 不能为空")
        } else if (description.isEmpty()) {
            buildSentImageFailureJson(imageRef = imageRef, error = "description 不能为空")
        } else {
            assetService.resolveAndPersist(
                conversationId = conversationId,
                assistantId = assistantId,
                imageRef = imageRef,
            ).fold(
                onSuccess = { resolved ->
                    buildSentImageSuccessJson(
                        imageRef = resolved.imageRef,
                        localUri = resolved.localUri,
                        description = description,
                        sourceKind = resolved.sourceKind,
                    )
                },
                onFailure = { error ->
                    buildSentImageFailureJson(
                        imageRef = imageRef,
                        error = error.message ?: "发送图片失败",
                    )
                },
            )
        }
        listOf(UIMessagePart.Text(resultJson))
    },
)

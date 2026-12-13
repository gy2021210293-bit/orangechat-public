package me.rerere.rikkahub.data.diet

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.UIMessagePart
import me.rerere.rikkahub.data.memory.v1.MemoryImageService
import me.rerere.rikkahub.service.ChatService
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import kotlin.uuid.Uuid

class DietAiRecordWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params), KoinComponent {
    private val repository: DietRepository by inject()
    private val images: MemoryImageService by inject()
    private val chatService: ChatService by inject()

    override suspend fun doWork(): Result = coroutineScope {
        val id = inputData.getString(KEY_ID) ?: return@coroutineScope Result.failure()
        val request = repository.aiRequest(id) ?: return@coroutineScope Result.failure()
        if (request.text("status") == "done") return@coroutineScope Result.success()
        val conversationId = Uuid.parse(request.text("conversation_id"))
        val day = request.text("date")
        if (repository.records(day).any { (it as? JsonObject)?.text("id") == id }) {
            repository.updateAiRequest(id, "done", recordId = id)
            return@coroutineScope Result.success()
        }
        val priorMessage = chatService.getConversationFlow(conversationId).value.currentMessages.any { message ->
            message.role == MessageRole.USER && message.parts.any { part ->
                (part as? UIMessagePart.Text)?.metadata?.get("diet_request_id")?.jsonPrimitive?.contentOrNull == id
            }
        }
        if (request.text("status") == "processing" && priorMessage) {
            repository.updateAiRequest(id, "failed", "上次 AI 处理被中断，请重试")
            return@coroutineScope Result.success()
        }
        try {
            val imageIds = (request["image_ids"] as? JsonArray).orEmpty().map { it.jsonPrimitive.content }
            val imageParts = imageIds.map { imageId ->
                val uri = images.imageFileUri(imageId) ?: error("选中的图片已不存在，请重新提交")
                UIMessagePart.Image(uri)
            }
            val description = request.text("description")
            repository.updateAiRequest(id, "processing")
            val generationDone = async(start = CoroutineStart.UNDISPATCHED) {
                withTimeoutOrNull(5 * 60 * 1000L) {
                    chatService.generationDoneFlow.first { it == conversationId }
                }
            }
            val content = listOf(UIMessagePart.Text(
                "请根据本消息的真实图片和文字，把这餐记录到食记。日期：$day。" +
                    "请调用 record_diet，估算营养值并在备注中注明估算；不要凭图片猜无法看出的份量，必要时先询问。" +
                    "餐食描述：$description。图片 ID：${imageIds.joinToString()}。",
                metadata = buildJsonObject {
                    put("orangechat_event", "diet")
                    put("diet_action", "record_request")
                    put("diet_request_id", id)
                    put("source", "diet_webview")
                },
            )) + imageParts
            try {
                chatService.sendMessageAndAwaitPersistence(conversationId, content, answer = true)
            } catch (error: Exception) {
                generationDone.cancel()
                throw error
            }
            generationDone.await()
            val updated = repository.aiRequest(id)
            if (updated?.text("status") != "done") {
                repository.updateAiRequest(id, "failed", "AI 未完成记录，请查看当前聊天后重试")
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            repository.updateAiRequest(id, "failed", error.message ?: "AI 记录失败")
        }
        Result.success()
    }

    companion object {
        private const val KEY_ID = "diet_ai_request_id"

        fun enqueue(context: Context, id: String, replace: Boolean = true) {
            val work = OneTimeWorkRequestBuilder<DietAiRecordWorker>()
                .setInputData(workDataOf(KEY_ID to id))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                "diet_ai_$id",
                if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                work,
            )
        }
    }
}

private fun JsonObject.text(key: String): String = this[key]?.jsonPrimitive?.contentOrNull.orEmpty()

package me.rerere.rikkahub.data.ai.tools

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart
import me.rerere.rikkahub.RouteActivity
import me.rerere.rikkahub.data.memory.v1.MemoryImageService
import java.time.LocalDate

private val calendarNoteLock = Mutex()

internal fun buildCalendarNoteTool(
    context: Context,
    store: MemoryImageService,
    conversationId: String,
    author: String,
) = Tool(
    name = "calendar_leave_note",
    description = "仅在聊天或自主唤醒中有值得记住的真实小事，且自然想给用户一个惊喜时，才偶尔在今天台历上留一句话。不需日更，不代写日记，不预告。每天最多一条，保存后手机会通知用户。",
    parameters = {
        InputSchema.Obj(
            properties = buildJsonObject {
                put("text", buildJsonObject { put("type", "string"); put("description", "给用户的一句简短私语") })
            },
            required = listOf("text"),
        )
    },
    execute = { args ->
        val message = (args as? JsonObject)?.get("text") as? JsonPrimitive
        val line = message?.takeIf { it.isString }?.content?.trim().orEmpty()
        val result = calendarNoteLock.withLock {
            val date = LocalDate.now().toString()
            when {
                line.isBlank() || line.length > 120 || line.any(Char::isISOControl) -> "请留一句不超过 120 字的单行留言"
                store.getDocument("calendar_note", date) != null -> "今天已有留言"
                else -> {
                    store.setDocument("calendar_note", date, buildJsonObject {
                        put("text", line)
                        put("author", author)
                    })
                    val notified = runCatching { postCalendarNote(context, date, conversationId, author) }
                        .getOrDefault(false)
                    if (notified) "留言已保存并发送通知" else "留言已保存，系统通知未发送"
                }
            }
        }
        listOf(UIMessagePart.Text(result))
    },
)

@android.annotation.SuppressLint("MissingPermission")
private fun postCalendarNote(context: Context, date: String, conversationId: String, author: String): Boolean {
    val notifications = NotificationManagerCompat.from(context)
    if (!notifications.areNotificationsEnabled()) return false
    val channelId = "desk_calendar_notes"
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(NotificationChannel(channelId, "台历留言", NotificationManager.IMPORTANCE_DEFAULT))
    if (manager.getNotificationChannel(channelId)?.importance == NotificationManager.IMPORTANCE_NONE) return false
    val intent = Intent(context, RouteActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        .putExtra("deskCalendarDate", date)
        .putExtra("deskCalendarConversation", conversationId)
    val open = PendingIntent.getActivity(
        context, date.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    notifications.notify(
        "desk_calendar", date.hashCode(),
        NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle("台历留言")
            .setContentText("$author 在今天的台历上留了一句话")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build(),
    )
    return true
}

package me.rerere.rikkahub.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import me.rerere.rikkahub.CHAT_COMPLETED_NOTIFICATION_CHANNEL_ID
import me.rerere.rikkahub.R
import me.rerere.rikkahub.RouteActivity
import me.rerere.rikkahub.data.event.AppEvent
import me.rerere.rikkahub.data.event.AppEventBus
import me.rerere.rikkahub.utils.sendNotification
import kotlin.uuid.Uuid

class ConversationJumpNavigator(
    private val context: Context,
    private val appEventBus: AppEventBus,
) {
    private val mainScope = CoroutineScope(Dispatchers.Main.immediate)

    /**
     * 判断当前橘瓣应用是否处于前台
     */
    fun isAppInForeground(): Boolean {
        return runCatching {
            ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }.getOrDefault(false)
    }

    /**
     * 执行会话跳转逻辑：
     * - 前台：直接通过 AppEvent 发送导航事件，由 RouteActivity 内部直接切屏到目标会话
     * - 后台：在系统允许时直接拉起 Activity；受系统限制（BAL）时发送可点击通知直达该会话
     */
    fun navigateToConversation(
        conversationId: Uuid,
        title: String? = null,
        content: String? = null,
    ) {
        val convIdStr = conversationId.toString()
        val inForeground = isAppInForeground()
        Log.i(TAG, "navigateToConversation: convId=$convIdStr, inForeground=$inForeground")

        if (inForeground) {
            // 前台直接导航
            mainScope.launch {
                appEventBus.emit(AppEvent.NavigateToChat(convIdStr))
            }
        } else {
            // 后台：首先尝试拉起 Activity（若系统或设备允许后台启动）
            try {
                val jumpIntent = Intent(context, RouteActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )
                    putExtra("conversationId", convIdStr)
                }
                context.startActivity(jumpIntent)
                Log.d(TAG, "Attempted background activity launch for conversation $convIdStr")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to launch activity from background (system restriction)", e)
            }

            // 受系统限制时发可点击通知直达该会话
            showJumpNotification(conversationId, title, content)
        }
    }

    private fun showJumpNotification(
        conversationId: Uuid,
        title: String?,
        content: String?,
    ) {
        val intent = Intent(context, RouteActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("conversationId", conversationId.toString())
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            conversationId.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notificationTitle = title?.ifBlank { null } ?: context.getString(R.string.app_name)
        val notificationContent = content?.take(100)?.ifBlank { null } ?: "点击进入查看对话"

        context.sendNotification(
            channelId = CHAT_COMPLETED_NOTIFICATION_CHANNEL_ID,
            notificationId = (conversationId.hashCode() and 0x7FFFFFFF) % 10000 + 30000,
        ) {
            this.title = notificationTitle
            this.content = notificationContent
            this.autoCancel = true
            this.useDefaults = true
            this.category = NotificationCompat.CATEGORY_MESSAGE
            this.priority = NotificationCompat.PRIORITY_HIGH
            this.contentIntent = pendingIntent
            this.useBigTextStyle = true
        }
    }

    companion object {
        private const val TAG = "ConversationJumpNav"
    }
}

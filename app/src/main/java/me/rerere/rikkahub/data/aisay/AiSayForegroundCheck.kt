package me.rerere.rikkahub.data.aisay

import android.content.Context
import android.util.Log
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.rerere.rikkahub.data.datastore.SettingsStore

/** 每次进入前台只补查一次，持续定时检查由精确闹钟与 WorkManager 负责。 */
fun startAiSayForegroundCheck(context: Context, scope: CoroutineScope, settingsStore: SettingsStore) {
    scope.launch(Dispatchers.Main.immediate) {
        ProcessLifecycleOwner.get().lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val cfg = settingsStore.settingsFlowRaw.first().aiSaySetting
            if (!cfg.enabled || cfg.mcpToken.isBlank() || cfg.assistantId.isBlank()) return@repeatOnLifecycle
            try {
                withContext(Dispatchers.IO) {
                    AiSayPollReceiver.schedule(context, cfg.pollIntervalMinutes)
                    runPollCycle(context, cfg)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AiSayForegroundCheck", "Foreground check failed", e)
            }
        }
    }
}

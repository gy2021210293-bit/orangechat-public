package me.rerere.rikkahub.ui.components.message

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.work.WorkInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.rerere.ai.ui.UIMessagePart
import me.rerere.rikkahub.data.studio.RadioDraft
import me.rerere.rikkahub.data.studio.RadioRecordingWorker
import me.rerere.rikkahub.data.studio.StudioStore
import me.rerere.rikkahub.data.studio.parseRadioScriptImages
import me.rerere.rikkahub.plugin.webview.MusicPlayerService
import me.rerere.rikkahub.utils.JsonInstant
import org.json.JSONObject
import org.koin.compose.koinInject
import java.util.UUID

internal data class RadioRecording(
    val id: UUID,
    val title: String,
    val input: String,
    val failedBeforeQueue: Boolean,
    val draft: RadioDraft,
    val program: String,
) {
    fun isSupersededBy(later: RadioRecording): Boolean =
        id != later.id && !later.failedBeforeQueue &&
            (draft.matches(later.draft) ||
                (failedBeforeQueue && (draft.topic.isBlank() || draft.angle.isBlank()) &&
                    title.isNotBlank() && title == later.title && program == later.program))
}

internal fun supersededRadioRecordings(recordings: List<RadioRecording>): Set<UUID> = buildSet {
    recordings.forEachIndexed { index, recording ->
        if ((index + 1 until recordings.size).any { recording.isSupersededBy(recordings[it]) }) {
            add(recording.id)
        }
    }
}

internal fun UIMessagePart.Tool.radioRecordingOrNull(): RadioRecording? {
    if (toolName != "generate_radio_audio") return null
    val result = output.filterIsInstance<UIMessagePart.Text>().firstOrNull() ?: return null
    return runCatching {
        val resultJson = JsonInstant.parseToJsonElement(result.text).jsonObject
        val data = resultJson["data"] as? JsonObject
        val dataStatus = data?.get("status")?.jsonPrimitive?.contentOrNull
        val resultStatus = resultJson["status"]?.jsonPrimitive?.contentOrNull
        val queued = dataStatus in setOf("queued", "already_recording")
        val failed = !queued && (resultJson.containsKey("error") ||
            resultJson["success"]?.jsonPrimitive?.booleanOrNull == false ||
            dataStatus == "failed") && dataStatus != "duplicate" &&
            resultStatus != "cancelled"
        if (!queued && !failed) return null
        val args = JsonInstant.parseToJsonElement(input).jsonObject
        val rawScript = args["script"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (rawScript.isBlank()) return null
        val title = args["title"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
        val id = if (queued) {
            UUID.fromString(requireNotNull(data?.get("job_id")?.jsonPrimitive?.contentOrNull))
        } else {
            UUID.nameUUIDFromBytes("radio-failed:$toolCallId:$input".toByteArray(Charsets.UTF_8))
        }
        RadioRecording(
            id,
            title,
            input,
            failed,
            RadioDraft(
                parseRadioScriptImages(rawScript).cleanScript,
                args["topic"]?.jsonPrimitive?.contentOrNull.orEmpty().trim().take(200),
                args["angle"]?.jsonPrimitive?.contentOrNull.orEmpty().trim().take(300),
            ),
            args["program"]?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { "truth" },
        )
    }.getOrNull()
}

@Composable
internal fun RadioRecordingCard(recording: RadioRecording, superseded: Boolean) {
    val context = LocalContext.current
    val studio = koinInject<StudioStore>()
    val workFlow = remember(context, recording.id) {
        RadioRecordingWorker.observe(context, recording.id)
    }
    val workResult by produceState<Result<WorkInfo?>?>(null, workFlow) {
        workFlow.collect { value = Result.success(it) }
    }
    val work = workResult?.getOrNull()
    val scope = rememberCoroutineScope()
    var retrying by remember(recording.id) { mutableStateOf(false) }
    var retryError by remember(recording.id) { mutableStateOf<String?>(null) }
    val episodeId = work?.outputData?.getString("episode_id").orEmpty().ifBlank { recording.id.toString() }
    val episode by produceState<Result<JSONObject?>?>(null, episodeId, work?.state) {
        value = null
        value = Result.success(withContext(Dispatchers.IO) { studio.radioEpisode(episodeId) })
    }
    val saved = episode?.getOrNull()
    if (saved != null) {
        RecordedRadioPlayer(episodeId, saved, studio)
        return
    }

    val total = work?.progress?.getInt("total", 0) ?: 0
    val completed = work?.progress?.getInt("completed", 0) ?: 0
    val canRetry = workResult != null && episode != null && work?.state?.isFinished != false
    if (superseded && canRetry) return
    val status = when (work?.state) {
        WorkInfo.State.RUNNING -> when {
            total <= 0 -> "正在准备录制"
            completed >= total -> "正在保存节目"
            else -> "正在录制 · $completed / $total 段"
        }
        WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> "等待录制"
        WorkInfo.State.FAILED -> "录制失败"
        WorkInfo.State.CANCELLED -> "录制已取消"
        else -> when {
            workResult == null || episode == null -> "正在读取节目"
            recording.failedBeforeQueue -> "录制失败"
            else -> "节目音频不可用"
        }
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.material3.Card(Modifier.width(252.dp)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(recording.title.ifBlank { "AI 电台节目" }, style = MaterialTheme.typography.titleSmall)
                Text(if (retrying) "正在提交录制" else status, style = MaterialTheme.typography.labelMedium)
                if (canRetry && !retrying) {
                    val error = retryError ?: work?.outputData?.getString("error")
                    if (!error.isNullOrBlank()) Text(error, style = MaterialTheme.typography.bodySmall)
                    TextButton(
                        onClick = {
                            retrying = true
                            retryError = null
                            scope.launch {
                                try {
                                    studio.retryEpisode(recording.id, recording.input)
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (error: Exception) {
                                    retryError = error.message ?: "无法重新提交录制"
                                } finally {
                                    retrying = false
                                }
                            }
                        },
                    ) {
                        Text("重新录制")
                    }
                }
                if (work?.state == WorkInfo.State.RUNNING) {
                    if (total > 0) {
                        LinearProgressIndicator(
                            progress = { (completed.toFloat() / total).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordedRadioPlayer(id: String, episode: JSONObject, studio: StudioStore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val owner = "radio:$id"
    val title = episode.getString("title")
    val imageCount = episode.optJSONArray("images")?.length() ?: 0
    var state by remember { mutableStateOf("stopped") }
    var position by remember { mutableIntStateOf(0) }
    var duration by remember { mutableIntStateOf(0) }
    var starting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(owner) {
        while (true) {
            val active = MusicPlayerService.getCurrentClient() == owner
            state = if (active) MusicPlayerService.getState() else "stopped"
            position = if (active) MusicPlayerService.getCurrentPosition() else 0
            duration = if (active) MusicPlayerService.getDuration() else episode.optInt("duration_ms")
            delay(250)
        }
    }
    AudioPlayerBubble(
        url = owner,
        title = title,
        subtitle = if (imageCount > 0) "AI 电台 · 含 $imageCount 张配图" else "AI 电台",
        controls = AudioPlaybackControls(
            playing = state == "playing",
            loading = starting || state == "buffering",
            position = position,
            duration = duration,
            error = error,
            toggle = {
                when (state) {
                    "playing" -> MusicPlayerService.pause(context, owner)
                    "paused" -> MusicPlayerService.resume(context, owner)
                    else -> {
                        starting = true
                        error = null
                        val request = MusicPlayerService.reservePlaybackRequest()
                        scope.launch {
                            try {
                                val paths = withContext(Dispatchers.IO) { studio.segments(id) }
                                val background = studio.radioPlaybackBackground(episode.getJSONObject("background"))
                                if (MusicPlayerService.isLatestPlaybackRequest(request)) {
                                    MusicPlayerService.playPlaylist(
                                        context, paths, title, repeat = false, client = owner,
                                        background = background, request = request,
                                    )
                                }
                            } catch (exception: CancellationException) {
                                throw exception
                            } catch (exception: Exception) {
                                error = exception.message ?: "无法播放节目"
                            } finally {
                                starting = false
                            }
                        }
                    }
                }
            },
            seek = if (state in setOf("playing", "paused") && duration > 0) {
                { fraction -> MusicPlayerService.seekTo(context, (duration * fraction).toInt(), owner) }
            } else null,
        ),
    )
}

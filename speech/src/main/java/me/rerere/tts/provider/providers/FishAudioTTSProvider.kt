package me.rerere.tts.provider.providers

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import me.rerere.tts.model.AudioChunk
import me.rerere.tts.model.AudioFormat
import me.rerere.tts.model.TTSRequest
import me.rerere.tts.provider.TTSProvider
import me.rerere.tts.provider.TTSProviderSetting
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class FishAudioTTSProvider : TTSProvider<TTSProviderSetting.FishAudio> {
    private val client = OkHttpClient.Builder().readTimeout(120, TimeUnit.SECONDS).build()

    override val promptGuidance = """
        使用 text_to_speech 朗读时，根据内容和语境自主决定表达方式，
        可以在工具的 text 参数中用英文方括号包裹自然语言描述，表达情绪、语调、语速或声音动作。
        描述不限于固定标签，可用中文自由组合，也可以不添加；情绪提示通常放在相应句子前。
        例如 [委屈撒娇，声音压低，语调适中]、[温柔而坚定]、[轻轻叹气]；
        这些只是表达方式的参考，请根据当时的语境自行选择和组织描述，无需照搬或按顺序使用。
        短暂停顿可使用 [break]，较长停顿可使用 [long-break]。
        这些提示仅写入朗读工具参数，不写入可见回复；朗读正文使用中文。
    """.trimIndent()

    override fun generateSpeech(
        context: Context,
        providerSetting: TTSProviderSetting.FishAudio,
        request: TTSRequest
    ): Flow<AudioChunk> = flow {
        val httpRequest = buildFishAudioRequest(providerSetting, request)
        client.newCall(httpRequest).execute().use { response ->
            check(response.isSuccessful) { "Fish Audio 请求失败（HTTP ${response.code}）" }
            val audio = response.body.bytes()
            check(audio.isNotEmpty()) { "Fish Audio 未返回音频" }
            emit(AudioChunk(data = audio, format = AudioFormat.MP3, isLast = true))
        }
    }
}

internal fun buildFishAudioRequest(setting: TTSProviderSetting.FishAudio, request: TTSRequest): Request {
    require(setting.apiKey.isNotBlank()) { "请填写 Fish Audio API Key" }
    require(setting.voiceId.isNotBlank()) { "请填写 Fish Audio 音色 ID" }
    val model = setting.model.trim()
    require(model.isNotEmpty()) { "请填写 Fish Audio 模型 ID" }
    require(model.all { it in '!'..'~' }) { "Fish Audio 模型 ID 请使用不含空格的英文字符" }
    val body = buildJsonObject {
        put("text", request.text)
        put("reference_id", setting.voiceId.trim())
        put("format", "mp3")
    }
    return Request.Builder()
        .url("https://api.fish.audio/v1/tts")
        .header("Authorization", "Bearer ${setting.apiKey.trim()}")
        .header("model", model)
        .post(body.toString().toRequestBody("application/json".toMediaType()))
        .build()
}

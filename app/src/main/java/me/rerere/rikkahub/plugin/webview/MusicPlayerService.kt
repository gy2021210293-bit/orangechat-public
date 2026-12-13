/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.plugin.webview

import android.app.PendingIntent
import android.app.Service
import android.media.MediaMetadataRetriever
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.view.KeyEvent
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaStyleNotificationHelper
import androidx.media3.exoplayer.source.ConcatenatingMediaSource2
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import me.rerere.rikkahub.MUSIC_PLAYER_NOTIFICATION_CHANNEL_ID
import me.rerere.rikkahub.R
import me.rerere.rikkahub.data.music.MusicCredentialStore
import me.rerere.rikkahub.data.music.NeteaseMusicClient
import org.koin.android.ext.android.inject
import java.io.File
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "MusicPlayerService"
private const val NOTIFICATION_ID = 2001

private const val ACTION_PLAY = "me.rerere.rikkahub.MUSIC_PLAY"
private const val ACTION_PAUSE = "me.rerere.rikkahub.MUSIC_PAUSE"
private const val ACTION_RESUME = "me.rerere.rikkahub.MUSIC_RESUME"
private const val ACTION_STOP = "me.rerere.rikkahub.MUSIC_STOP"
private const val ACTION_PREVIOUS = "me.rerere.rikkahub.MUSIC_PREVIOUS"
private const val ACTION_NEXT = "me.rerere.rikkahub.MUSIC_NEXT"
private const val ACTION_BACKGROUND_PLAY = "me.rerere.rikkahub.MUSIC_BACKGROUND_PLAY"
private const val ACTION_RADIO_BACKGROUND = "me.rerere.rikkahub.MUSIC_RADIO_BACKGROUND"
private const val ACTION_BACKGROUND_STOP = "me.rerere.rikkahub.MUSIC_BACKGROUND_STOP"
private const val ACTION_BACKGROUND_VOLUME = "me.rerere.rikkahub.MUSIC_BACKGROUND_VOLUME"
private const val ACTION_PLAY_PLAYLIST = "me.rerere.rikkahub.MUSIC_PLAY_PLAYLIST"
private const val ACTION_SLEEP_TIMER = "me.rerere.rikkahub.MUSIC_SLEEP_TIMER"
private const val ACTION_MAIN_VOLUME = "me.rerere.rikkahub.MUSIC_MAIN_VOLUME"
private const val ACTION_PLAYLIST_REPEAT = "me.rerere.rikkahub.MUSIC_PLAYLIST_REPEAT"
private const val EXTRA_REPEAT_PLAYLIST = "repeatPlaylist"
private const val EXTRA_FILE_PATH = "filePath"
private const val EXTRA_MEDIA_URI = "mediaUri"
private const val EXTRA_TITLE = "title"
private const val EXTRA_ARTIST = "artist"
private const val EXTRA_CLIENT = "client"

class MusicPlayerService : Service() {
    data class RadioBackground(val songId: Long, val file: String?, val volume: Float) {
        fun writeTo(intent: Intent) {
            intent.putExtra("backgroundSongId", songId)
            intent.putExtra("backgroundFile", file)
            intent.putExtra("backgroundVolume", volume)
        }
    }

    companion object {
        const val CLIENT_SHARED_LISTENING = "shared_listening"
        const val CLIENT_PLUGIN = "plugin"

        const val ACTION_MUSIC_COMPLETED = "me.rerere.rikkahub.MUSIC_COMPLETED"
        const val ACTION_MUSIC_ERROR = "me.rerere.rikkahub.MUSIC_ERROR"
        const val EXTRA_ERROR_MESSAGE = "errorMessage"
        private const val ACTION_SEEK = "me.rerere.rikkahub.MUSIC_SEEK"
        private const val ACTION_PLAYBACK_SPEED = "me.rerere.rikkahub.MUSIC_PLAYBACK_SPEED"
        private const val EXTRA_POSITION = "position"
        private const val EXTRA_PLAYLIST_PATHS = "playlistPaths"

        // 所有共享可变状态的读写都必须经过这把锁：onStartCommand 处理的各种 action、
        // ExoPlayer 的播放状态/错误回调、onDestroy，可能在不同时间点并发触碰这些字段
        private val stateLock = Any()
        private val playbackRequests = AtomicLong()

        fun reservePlaybackRequest(): Long = playbackRequests.incrementAndGet()
        fun isLatestPlaybackRequest(request: Long): Boolean = request == playbackRequests.get()

        private var exoPlayer: ExoPlayer? = null
        private var backgroundPlayer: ExoPlayer? = null
        private var mediaSession: MediaSession? = null

        @Volatile
        var onNextListener: (() -> Unit)? = null
        @Volatile
        var onPreviousListener: (() -> Unit)? = null
        @Volatile
        var onCompletedListener: (() -> Unit)? = null
        @Volatile
        var onErrorListener: ((String) -> Unit)? = null
        @Volatile
        var onPlayListener: (() -> Unit)? = null
        @Volatile
        var onPauseListener: (() -> Unit)? = null
        @Volatile
        var onStopListener: (() -> Unit)? = null
        private var currentState: Int = STATE_STOPPED
        private var currentTitle: String = ""
        private var currentArtist: String = ""
        private var currentFilePath: String = ""
        private var currentClient: String = ""
        private var playlistMode: Boolean = false
        private var sleepDeadline = 0L
        private var sleepSeconds = 0
        private var currentPlaybackSpeed: Float = 1.0f

        private const val STATE_PLAYING = 1
        private const val STATE_PAUSED = 2
        private const val STATE_STOPPED = 3
        private const val STATE_BUFFERING = 4

        fun play(context: Context, filePath: String, title: String, artist: String, client: String = CLIENT_PLUGIN) {
            val intent = Intent(context, MusicPlayerService::class.java).apply {
                action = ACTION_PLAY
                putExtra("playbackRequest", reservePlaybackRequest())
                putExtra(EXTRA_FILE_PATH, filePath)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_ARTIST, artist)
                putExtra(EXTRA_CLIENT, client)
            }
            context.startForegroundService(intent)
        }

        fun playPlaylist(
            context: Context, paths: List<String>, title: String, repeat: Boolean,
            artist: String = "AI 电台", client: String = CLIENT_PLUGIN, volume: Float = 1f,
            background: RadioBackground? = null,
            request: Long = reservePlaybackRequest(),
            speed: Float = synchronized(stateLock) { currentPlaybackSpeed },
        ) {
            val safeSpeed = if (speed.isNaN()) 1.0f else speed.coerceIn(0.25f, 3.0f)
            synchronized(stateLock) {
                currentPlaybackSpeed = safeSpeed
            }
            context.startForegroundService(Intent(context, MusicPlayerService::class.java).apply {
                action = ACTION_PLAY_PLAYLIST
                putExtra("playbackRequest", request)
                putStringArrayListExtra(EXTRA_PLAYLIST_PATHS, ArrayList(paths))
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_ARTIST, artist)
                putExtra(EXTRA_CLIENT, client)
                putExtra("mainVolume", volume)
                putExtra("speed", safeSpeed)
                putExtra(EXTRA_REPEAT_PLAYLIST, repeat)
                background?.writeTo(this)
            })
        }

        fun setRadioBackground(context: Context, background: RadioBackground, expectedClient: String) {
            context.startService(Intent(context, MusicPlayerService::class.java).apply {
                action = ACTION_RADIO_BACKGROUND
                putExtra("expectedClient", expectedClient)
                background.writeTo(this)
            })
        }

        fun setSleepTimer(context: Context, seconds: Int, expectedClient: String) {
            context.startService(Intent(context, MusicPlayerService::class.java).apply {
                action = ACTION_SLEEP_TIMER
                putExtra("expectedClient", expectedClient)
                putExtra("seconds", seconds)
            })
        }

        fun getSleepTimer(): Pair<Int, Long> =
            sleepSeconds to (sleepDeadline - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L)

        fun isRepeating(): Boolean = exoPlayer?.repeatMode?.let { it != Player.REPEAT_MODE_OFF } ?: false

        fun setMainVolume(context: Context, volume: Float, expectedClient: String) {
            context.startService(Intent(context, MusicPlayerService::class.java).apply {
                action = ACTION_MAIN_VOLUME
                putExtra("expectedClient", expectedClient)
                putExtra("mainVolume", volume)
            })
        }

        fun getPlaybackSpeed(): Float = synchronized(stateLock) { currentPlaybackSpeed }

        fun clampPlaybackSpeed(speed: Float): Float = if (speed.isNaN()) 1.0f else speed.coerceIn(0.25f, 3.0f)

        fun setPlaybackSpeed(context: Context, speed: Float, expectedClient: String? = null) {
            val safeSpeed = clampPlaybackSpeed(speed)
            val shouldSendIntent = synchronized(stateLock) {
                currentPlaybackSpeed = safeSpeed
                currentState != STATE_STOPPED && (expectedClient == null || expectedClient == currentClient)
            }
            if (shouldSendIntent) {
                context.startService(Intent(context, MusicPlayerService::class.java).apply {
                    putExtra("expectedClient", expectedClient)
                    action = ACTION_PLAYBACK_SPEED
                    putExtra("speed", safeSpeed)
                })
            }
        }

        fun setPlaybackSpeedForTesting(speed: Float) {
            synchronized(stateLock) {
                currentPlaybackSpeed = clampPlaybackSpeed(speed)
            }
        }

        fun setPlaylistRepeat(context: Context, repeat: Boolean, expectedClient: String? = null) {
            context.startService(Intent(context, MusicPlayerService::class.java).apply {
                putExtra("expectedClient", expectedClient)
                action = ACTION_PLAYLIST_REPEAT
                putExtra(EXTRA_REPEAT_PLAYLIST, repeat)
            })
        }

        fun playUri(
            context: Context, mediaUri: String, title: String, artist: String,
            client: String = CLIENT_SHARED_LISTENING, request: Long = reservePlaybackRequest(),
        ) {
            val parsed = runCatching { Uri.parse(mediaUri) }.getOrNull()
            require((parsed?.scheme == "https" || parsed?.scheme == "http") && !parsed.host.isNullOrBlank()) {
                "Only valid HTTP/HTTPS music streams are supported"
            }
            val intent = Intent(context, MusicPlayerService::class.java).apply {
                action = ACTION_PLAY
                putExtra("playbackRequest", request)
                putExtra(EXTRA_MEDIA_URI, mediaUri)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_ARTIST, artist)
                putExtra(EXTRA_CLIENT, client)
            }
            context.startForegroundService(intent)
        }

        fun pause(context: Context, expectedClient: String? = null) {
            val intent = Intent(context, MusicPlayerService::class.java).apply {
                putExtra("expectedClient", expectedClient)
                action = ACTION_PAUSE
            }
            context.startService(intent)
        }

        fun playBackground(context: Context, source: String, volume: Float, expectedClient: String? = null) {
            val intent = Intent(context, MusicPlayerService::class.java).apply {
                putExtra("expectedClient", expectedClient)
                action = ACTION_BACKGROUND_PLAY
                putExtra(EXTRA_FILE_PATH, source)
                putExtra("backgroundVolume", volume.coerceIn(0f, 1f))
            }
            if (expectedClient == null) context.startForegroundService(intent) else context.startService(intent)
        }

        fun setBackgroundVolume(context: Context, volume: Float, expectedClient: String? = null) {
            context.startService(Intent(context, MusicPlayerService::class.java).apply {
                putExtra("expectedClient", expectedClient)
                action = ACTION_BACKGROUND_VOLUME
                putExtra("backgroundVolume", volume.coerceIn(0f, 1f))
            })
        }

        fun stopBackground(context: Context, expectedClient: String? = null) {
            context.startService(Intent(context, MusicPlayerService::class.java).apply {
                putExtra("expectedClient", expectedClient)
                action = ACTION_BACKGROUND_STOP
            })
        }

        fun resume(context: Context, expectedClient: String? = null) {
            val intent = Intent(context, MusicPlayerService::class.java).apply {
                putExtra("expectedClient", expectedClient)
                action = ACTION_RESUME
            }
            context.startService(intent)
        }

        fun stop(context: Context, expectedClient: String? = null) {
            val intent = Intent(context, MusicPlayerService::class.java).apply {
                putExtra("expectedClient", expectedClient)
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun next(context: Context) {
            val isShared = synchronized(stateLock) { currentClient == CLIENT_SHARED_LISTENING }
            if (isShared) {
                onNextListener?.invoke() ?: run {
                    val intent = Intent(context, MusicPlayerService::class.java).apply {
                        action = ACTION_NEXT
                    }
                    context.startService(intent)
                }
            }
        }

        fun previous(context: Context) {
            val isShared = synchronized(stateLock) { currentClient == CLIENT_SHARED_LISTENING }
            if (isShared) {
                onPreviousListener?.invoke() ?: run {
                    val intent = Intent(context, MusicPlayerService::class.java).apply {
                        action = ACTION_PREVIOUS
                    }
                    context.startService(intent)
                }
            }
        }

        fun isPlaying(): Boolean = synchronized(stateLock) { currentState == STATE_PLAYING }

        fun getCurrentClient(): String = synchronized(stateLock) { currentClient }

        fun getState(): String = synchronized(stateLock) {
            when (currentState) {
                STATE_PLAYING -> "playing"
                STATE_PAUSED -> "paused"
                STATE_BUFFERING -> "buffering"
                else -> "stopped"
            }
        }

        fun getNowPlaying(): Map<String, String> = synchronized(stateLock) {
            mapOf(
                "title" to currentTitle,
                "artist" to currentArtist,
                "filePath" to currentFilePath,
                "state" to getState(),
                "client" to currentClient,
            )
        }

        fun setClientForTesting(client: String) {
            synchronized(stateLock) {
                currentClient = client
            }
        }

        fun resetForTesting() {
            synchronized(stateLock) {
                currentState = STATE_STOPPED
                currentTitle = ""
                currentArtist = ""
                currentFilePath = ""
                currentClient = ""
                currentPlaybackSpeed = 1.0f
                onNextListener = null
                onPreviousListener = null
                onCompletedListener = null
                onErrorListener = null
                onPlayListener = null
                onPauseListener = null
                onStopListener = null
            }
        }

        fun seekTo(context: Context, position: Int, expectedClient: String? = null) {
            val intent = Intent(context, MusicPlayerService::class.java).apply {
                putExtra("expectedClient", expectedClient)
                action = ACTION_SEEK
                putExtra(EXTRA_POSITION, position)
            }
            context.startService(intent)
        }

        // ExoPlayer 的 currentPosition/duration 本身是 Long（毫秒），且只能在创建它的那个线程
        // （这里是 Service 所在的主线程）访问，不能跨线程调用，这点跟原来 MediaPlayer 比要求更严格
        fun getCurrentPosition(): Int = synchronized(stateLock) {
            try {
                exoPlayer?.currentPosition?.toInt() ?: 0
            } catch (e: Exception) {
                Log.e(TAG, "getCurrentPosition failed, err=${e.message}", e)
                0
            }
        }

        fun getDuration(): Int = synchronized(stateLock) {
            try {
                val d = exoPlayer?.duration ?: 0L
                // 播放器还没真正 ready 时，duration 会是 C.TIME_UNSET（一个特殊的很大负数），
                // 不能直接转 Int 返回给前端，否则会显示一个荒谬的数字
                if (d == C.TIME_UNSET || d < 0) 0 else d.toInt()
            } catch (e: Exception) {
                Log.e(TAG, "getDuration failed, err=${e.message}", e)
                0
            }
        }

    }

    private val musicClient by inject<NeteaseMusicClient>()
    private val playbackScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var backgroundJob: Job? = null
    private var radioBackgroundVolume = 0.25f

    private val timerHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val sleepAction = Runnable {
        clearSleepTimer()
        pausePlayback()
    }

    private fun clearSleepTimer() {
        timerHandler.removeCallbacks(sleepAction)
        sleepDeadline = 0
        sleepSeconds = 0
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val expectedClient = intent?.getStringExtra("expectedClient")
        if (expectedClient != null && expectedClient != getCurrentClient()) {
            if (exoPlayer == null && backgroundPlayer == null) stopSelf(startId)
            return START_NOT_STICKY
        }
        if (expectedClient != null && getState() == "stopped") return START_NOT_STICKY

        // 必须最先调用 startForeground()，否则 Android 12+ 会抛出 ForegroundServiceStartNotAllowedException
        startForeground(NOTIFICATION_ID, buildNotification(currentTitle.ifEmpty { "Music" }, currentArtist))
        if (expectedClient == null && getCurrentClient() !in setOf("", CLIENT_PLUGIN)) {
            when (intent?.action) {
                ACTION_PAUSE, ACTION_RESUME, ACTION_STOP, ACTION_SEEK, ACTION_PLAYLIST_REPEAT,
                ACTION_BACKGROUND_PLAY, ACTION_BACKGROUND_STOP, ACTION_BACKGROUND_VOLUME,
                ACTION_PLAYBACK_SPEED -> return START_NOT_STICKY
            }
        }
        val request = intent?.getLongExtra("playbackRequest", 0L) ?: 0L
        if (request != 0L && !isLatestPlaybackRequest(request)) {
            if (exoPlayer == null && backgroundPlayer == null) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf(startId)
            }
            return START_NOT_STICKY
        }


        when (intent?.action) {
            ACTION_PLAY -> {
                val client = intent.getStringExtra(EXTRA_CLIENT) ?: run {
                    if (intent.hasExtra(EXTRA_MEDIA_URI)) CLIENT_SHARED_LISTENING else CLIENT_PLUGIN
                }
                val source = intent.getStringExtra(EXTRA_MEDIA_URI)
                    ?: intent.getStringExtra(EXTRA_FILE_PATH)
                    ?: ""
                val title = intent.getStringExtra(EXTRA_TITLE) ?: ""
                val artist = intent.getStringExtra(EXTRA_ARTIST) ?: ""
                if (source.isNotEmpty()) {
                    startPlayback(source, title, artist, client, request = request)
                }
            }
            ACTION_PLAY_PLAYLIST -> {
                val paths = intent.getStringArrayListExtra(EXTRA_PLAYLIST_PATHS).orEmpty()
                if (paths.isNotEmpty()) {
                    if (intent.hasExtra("speed")) {
                        val speed = intent.getFloatExtra("speed", 1.0f)
                        synchronized(stateLock) {
                            currentPlaybackSpeed = if (speed.isNaN()) 1.0f else speed.coerceIn(0.25f, 3.0f)
                        }
                    }
                    startPlayback(
                        paths.first(), intent.getStringExtra(EXTRA_TITLE).orEmpty(),
                        intent.getStringExtra(EXTRA_ARTIST).orEmpty(),
                        intent.getStringExtra(EXTRA_CLIENT) ?: CLIENT_PLUGIN, paths,
                        intent.getBooleanExtra(EXTRA_REPEAT_PLAYLIST, false),
                        intent.getFloatExtra("mainVolume", 1f),
                        request,
                    )
                    if (intent.hasExtra("backgroundSongId") && getState() != "stopped") {
                        updateRadioBackground(intent)
                    }
                }
            }
            ACTION_PAUSE -> pausePlayback()
            ACTION_RESUME -> resumePlayback()
            ACTION_PLAYLIST_REPEAT -> synchronized(stateLock) {
                if (playlistMode) {
                    exoPlayer?.repeatMode = if (intent.getBooleanExtra(EXTRA_REPEAT_PLAYLIST, false)) {
                        Player.REPEAT_MODE_ALL
                    } else Player.REPEAT_MODE_OFF
                }
            }
            ACTION_PLAYBACK_SPEED -> synchronized(stateLock) {
                val speed = intent.getFloatExtra("speed", 1.0f)
                val safeSpeed = clampPlaybackSpeed(speed)
                currentPlaybackSpeed = safeSpeed
                if (currentClient != CLIENT_SHARED_LISTENING) {
                    exoPlayer?.setPlaybackSpeed(safeSpeed)
                }
            }
            ACTION_SLEEP_TIMER -> {
                clearSleepTimer()
                sleepSeconds = intent.getIntExtra("seconds", 0).coerceIn(0, 3_600)
                if (sleepSeconds > 0) {
                    val delay = sleepSeconds * 1000L
                    sleepDeadline = android.os.SystemClock.elapsedRealtime() + delay
                    timerHandler.postDelayed(sleepAction, delay)
                }
            }
            ACTION_MAIN_VOLUME -> exoPlayer?.volume = intent.getFloatExtra("mainVolume", 1f).coerceIn(0f, 1f)
            ACTION_STOP -> stopPlayback()
            ACTION_BACKGROUND_PLAY -> startBackgroundPlayback(
                intent.getStringExtra(EXTRA_FILE_PATH).orEmpty(), intent.getFloatExtra("backgroundVolume", 0.25f)
            )
            ACTION_RADIO_BACKGROUND -> updateRadioBackground(intent)
            ACTION_BACKGROUND_VOLUME -> {
                radioBackgroundVolume = intent.getFloatExtra("backgroundVolume", 0.25f).coerceIn(0f, 1f)
                backgroundPlayer?.volume = radioBackgroundVolume
            }
            ACTION_BACKGROUND_STOP -> {
                stopBackgroundPlayback()
                if (exoPlayer == null) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
            ACTION_PREVIOUS -> {
                val isShared = synchronized(stateLock) { currentClient == CLIENT_SHARED_LISTENING }
                if (isShared) onPreviousListener?.invoke()
            }
            ACTION_NEXT -> {
                val isShared = synchronized(stateLock) { currentClient == CLIENT_SHARED_LISTENING }
                if (isShared) onNextListener?.invoke()
            }
            ACTION_SEEK -> {
                val position = intent.getIntExtra(EXTRA_POSITION, 0)
                seekPlayback(position)
            }
        }
        return START_NOT_STICKY
    }

    private fun updateRadioBackground(intent: Intent) {
        stopBackgroundPlayback()
        radioBackgroundVolume = intent.getFloatExtra("backgroundVolume", 0.25f)
        val songId = intent.getLongExtra("backgroundSongId", 0L)
        val file = intent.getStringExtra("backgroundFile")
        if (songId <= 0 && file == null) return
        backgroundJob = playbackScope.launch {
            try {
                val source = file ?: musicClient.getPlayableUrl(songId)
                startBackgroundPlayback(source, radioBackgroundVolume)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Radio background unavailable", error)
                notifyBackgroundUnavailable()
            }
        }
    }

    private fun notifyBackgroundUnavailable() {
        android.widget.Toast.makeText(applicationContext, "背景音无法播放，继续播放节目", android.widget.Toast.LENGTH_SHORT).show()
    }

    private fun startBackgroundPlayback(source: String, volume: Float) {
        if (source.isBlank()) return
        runCatching { backgroundPlayer?.release() }
        val parsedSource = Uri.parse(source)
        val playbackUri = if (parsedSource.scheme.isNullOrBlank()) Uri.fromFile(File(source)) else parsedSource
        val httpFactory = DefaultHttpDataSource.Factory().apply {
            setUserAgent("Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0.0.0 Mobile Safari/537.36")
            if (playbackUri.scheme == "https" &&
                (playbackUri.host == "music.163.com" || playbackUri.host.orEmpty().endsWith(".music.163.com"))
            ) {
                val headers = mutableMapOf("Referer" to "https://music.163.com/")
                MusicCredentialStore(applicationContext).readCookie()?.let { headers["Cookie"] = it }
                setDefaultRequestProperties(headers)
            }
        }
        val mediaFactory = DefaultMediaSourceFactory(
            DefaultDataSource.Factory(applicationContext, httpFactory)
        )
        backgroundPlayer = ExoPlayer.Builder(applicationContext).setMediaSourceFactory(mediaFactory).build().apply {
            setWakeMode(C.WAKE_MODE_LOCAL)
            setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                false
            )
            this.volume = volume.coerceIn(0f, 1f)
            setMediaItem(MediaItem.fromUri(playbackUri))
            repeatMode = Player.REPEAT_MODE_ONE
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    if (backgroundPlayer !== this@apply) return
                    notifyBackgroundUnavailable()
                    stopBackgroundPlayback()
                }
            })
            prepare()
            if (exoPlayer?.playWhenReady == true || exoPlayer == null) play()
        }
    }

    private fun stopBackgroundPlayback() {
        backgroundJob?.cancel()
        backgroundJob = null
        runCatching { backgroundPlayer?.release() }
        backgroundPlayer = null
    }

    private fun startPlayback(
        source: String,
        title: String,
        artist: String,
        client: String,
        playlistPaths: List<String> = emptyList(),
        repeatPlaylist: Boolean = false,
        mainVolume: Float = 1f,
        request: Long,
    ) {
        clearSleepTimer()
        stopBackgroundPlayback()
        var startedOk = false
        var startupErrorMessage: String? = null
        val shouldStopPreviousSharedListening = client != CLIENT_SHARED_LISTENING

        synchronized(stateLock) {
            currentClient = client

            val previousPlayer = exoPlayer
            exoPlayer = null
            runCatching { previousPlayer?.release() }

            currentTitle = title
            currentArtist = artist
            currentFilePath = source
        }

        if (shouldStopPreviousSharedListening) {
            onStopListener?.invoke()
        }

        synchronized(stateLock) {
            try {
                val sourceHost = Uri.parse(source).host.orEmpty().lowercase()
                val httpDataSourceFactory = DefaultHttpDataSource.Factory().apply {
                    setUserAgent("Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0.0.0 Mobile Safari/537.36")
                    val headers = mutableMapOf<String, String>()
                    if (client == CLIENT_SHARED_LISTENING && source.startsWith("https://", ignoreCase = true) &&
                        (sourceHost == "music.163.com" || sourceHost.endsWith(".music.163.com"))
                    ) {
                        headers["Referer"] = "https://music.163.com/"
                        MusicCredentialStore(applicationContext).readCookie()?.let { headers["Cookie"] = it }
                    }
                    setDefaultRequestProperties(headers)
                }
                val dataSourceFactory = DefaultDataSource.Factory(applicationContext, httpDataSourceFactory)
                val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
                val player = ExoPlayer.Builder(applicationContext)
                    .setMediaSourceFactory(mediaSourceFactory)
                    .build()

                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build()
                player.setWakeMode(C.WAKE_MODE_LOCAL)
                player.setAudioAttributes(audioAttributes, true)
                player.volume = mainVolume.coerceIn(0f, 1f)
                val speedToUse = if (client == CLIENT_SHARED_LISTENING) 1.0f else currentPlaybackSpeed
                player.setPlaybackSpeed(speedToUse)

                // ExoPlayer 的 prepare() 是异步的：调用后立即返回，真正"是否能正常播放/是否出错"
                // 都要靠下面这个监听器异步上报，不再像原来 MediaPlayer 那样能在同一行代码里 try-catch 拿到结果。
                // STATE_ENDED 是 ExoPlayer 官方标准的"播放到底了"信号，比原来 MediaPlayer 的 onCompletion 更可靠。
                player.addListener(object : Player.Listener {
                    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                        if (exoPlayer !== player) return
                        if (playWhenReady) {
                            backgroundPlayer?.play()
                        } else {
                            backgroundPlayer?.pause()
                            if (currentState == STATE_BUFFERING && !player.isPlaying) {
                                currentState = STATE_PAUSED
                                showNotification(currentTitle, currentArtist)
                            }
                        }
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        val (state, isShared) = synchronized(stateLock) {
                            if (exoPlayer !== player) return
                            currentState = when {
                                isPlaying -> STATE_PLAYING
                                !player.playWhenReady && player.playbackState != Player.STATE_IDLE && player.playbackState != Player.STATE_ENDED -> STATE_PAUSED
                                player.playWhenReady && player.playbackState == Player.STATE_BUFFERING -> STATE_BUFFERING
                                player.playbackState == Player.STATE_READY -> STATE_PAUSED
                                else -> currentState
                            }
                            currentState to (currentClient == CLIENT_SHARED_LISTENING)
                        }
                        showNotification(currentTitle, currentArtist)
                        if (state == STATE_STOPPED) stopForeground(STOP_FOREGROUND_REMOVE)
                        if (isShared) {
                            if (isPlaying) {
                                onPlayListener?.invoke()
                            } else if (state == STATE_PAUSED) {
                                onPauseListener?.invoke()
                            }
                        }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_ENDED) {
                            var shouldNotify = false
                            var isShared = false
                            synchronized(stateLock) {
                                // 过期检查：如果这个回调对应的播放器已经不是当前播放器了，就什么都不做，
                                // 避免把新歌的状态错误地改回"已停止"
                                if (exoPlayer === player) {
                                    currentState = STATE_STOPPED
                                    shouldNotify = true
                                    isShared = (currentClient == CLIENT_SHARED_LISTENING)
                                }
                            }
                            if (shouldNotify) {
                                clearSleepTimer()
                                stopBackgroundPlayback()
                                stopForeground(STOP_FOREGROUND_REMOVE)
                                LocalBroadcastManager.getInstance(this@MusicPlayerService)
                                    .sendBroadcast(Intent(ACTION_MUSIC_COMPLETED))
                                if (isShared && (request == 0L || isLatestPlaybackRequest(request))) {
                                    onCompletedListener?.invoke()
                                }
                            }
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        if (exoPlayer === player) {
                            clearSleepTimer()
                            stopBackgroundPlayback()
                        }
                        val httpStatus = generateSequence(error as Throwable?) { it.cause }
                            .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
                            .firstOrNull()?.responseCode
                        val errorMessage = if (httpStatus != null) "播放失败：音源 HTTP $httpStatus（$sourceHost）"
                            else "播放失败：${error.errorCodeName}"
                        Log.e(
                            TAG,
                            "ExoPlayer error: ${error.errorCodeName}, title=$title",
                            error
                        )
                        var shouldStopForeground = false
                        var isShared = false
                        synchronized(stateLock) {
                            if (exoPlayer === player) {
                                currentState = STATE_STOPPED
                                exoPlayer = null
                                shouldStopForeground = true
                                isShared = (currentClient == CLIENT_SHARED_LISTENING)
                            }
                        }
                        if (shouldStopForeground) stopForeground(STOP_FOREGROUND_REMOVE)
                        if (shouldStopForeground) {
                            LocalBroadcastManager.getInstance(this@MusicPlayerService)
                                .sendBroadcast(Intent(ACTION_MUSIC_ERROR).putExtra(EXTRA_ERROR_MESSAGE, errorMessage))
                            if (isShared) {
                                onErrorListener?.invoke(errorMessage)
                            } else if (client.startsWith("radio:") || client.startsWith("melody:")) {
                                android.widget.Toast.makeText(this@MusicPlayerService, errorMessage, android.widget.Toast.LENGTH_SHORT).show()
                            }
                            player.release()
                            mediaSession?.release()
                            mediaSession = null
                        }
                    }
                })

                val parsedUri = Uri.parse(source)
                val playbackUri = if (parsedUri.scheme.isNullOrBlank()) Uri.fromFile(File(source)) else parsedUri
                val metadata = MediaMetadata.Builder()
                    .setTitle(title.ifEmpty { "一起听歌" })
                    .setArtist(artist.ifEmpty { "OrangeChat" })
                    .build()
                val mediaItem = MediaItem.Builder()
                    .setUri(playbackUri)
                    .setMediaMetadata(metadata)
                    .build()
                playlistMode = playlistPaths.isNotEmpty()
                if (playlistPaths.size <= 1) {
                    player.setMediaItem(mediaItem)
                } else {
                    val silence = MediaItem.fromUri(Uri.fromFile(createSilenceTrack()))
                    val program = ConcatenatingMediaSource2.Builder()
                        .setMediaSourceFactory(mediaSourceFactory)
                        .setMediaItem(mediaItem)
                    playlistPaths.forEachIndexed { index, path ->
                        val uri = Uri.parse(path).let { if (it.scheme.isNullOrBlank()) Uri.fromFile(File(path)) else it }
                        program.add(MediaItem.fromUri(uri), getAudioDuration(path))
                        if (index < playlistPaths.lastIndex) program.add(silence, 1_000)
                    }
                    player.setMediaSource(program.build())
                }
                player.repeatMode = if (repeatPlaylist) {
                    if (playlistMode) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_ONE
                } else Player.REPEAT_MODE_OFF

                try {
                    mediaSession?.release()
                    mediaSession = MediaSession.Builder(this@MusicPlayerService, player)
                        .setId("OrangeChatMusicSession")
                        .setCallback(object : MediaSession.Callback {
                            override fun onMediaButtonEvent(
                                session: MediaSession,
                                controllerInfo: MediaSession.ControllerInfo,
                                intent: Intent
                            ): Boolean {
                                val ke = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
                                } else {
                                    @Suppress("DEPRECATION")
                                    intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
                                }
                                if (ke != null && ke.action == KeyEvent.ACTION_DOWN) {
                                    val isShared = synchronized(stateLock) { currentClient == CLIENT_SHARED_LISTENING }
                                    if (isShared) {
                                        when (ke.keyCode) {
                                            KeyEvent.KEYCODE_MEDIA_NEXT -> {
                                                onNextListener?.invoke()
                                                return true
                                            }
                                            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                                                onPreviousListener?.invoke()
                                                return true
                                            }
                                        }
                                    }
                                }
                                return super.onMediaButtonEvent(session, controllerInfo, intent)
                            }
                        })
                        .build()
                } catch (e: Exception) {
                    Log.w(TAG, "MediaSession initialization error: ${e.message}")
                }
                exoPlayer = player
                currentState = STATE_BUFFERING
                player.prepare()
                player.play()

                startedOk = true
                Log.i(TAG, "Playback started: $artist - $title")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start playback: ${e.message}", e)
                currentState = STATE_STOPPED
                startupErrorMessage = "播放失败：${e.message ?: "播放器初始化失败"}"
            }
        }

        if (startedOk) {
            showNotification(title, artist)
        } else {
            stopForeground(STOP_FOREGROUND_REMOVE)
            if (client == CLIENT_SHARED_LISTENING) {
                onErrorListener?.invoke(startupErrorMessage ?: "播放失败：播放器初始化失败")
            } else if (client.startsWith("radio:") || client.startsWith("melody:")) {
                android.widget.Toast.makeText(this, startupErrorMessage, android.widget.Toast.LENGTH_SHORT).show()
            }
            stopSelf()
        }
    }

    private fun createSilenceTrack(): File {
        val file = File(cacheDir, "radio_segment_silence_1s.wav")
        if (file.exists()) return file
        val sampleRate = 44_100
        val dataSize = sampleRate * 2
        file.outputStream().use { output ->
            fun writeInt(value: Int) { repeat(4) { output.write(value ushr (it * 8) and 0xff) } }
            fun writeShort(value: Int) { output.write(value and 0xff); output.write(value ushr 8 and 0xff) }
            output.write("RIFF".toByteArray(Charsets.US_ASCII)); writeInt(36 + dataSize)
            output.write("WAVEfmt ".toByteArray(Charsets.US_ASCII)); writeInt(16); writeShort(1); writeShort(1)
            writeInt(sampleRate); writeInt(sampleRate * 2); writeShort(2); writeShort(16)
            output.write("data".toByteArray(Charsets.US_ASCII)); writeInt(dataSize)
            repeat(dataSize) { output.write(0) }
        }
        return file
    }

    private fun getAudioDuration(path: String): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (e: Exception) {
            Log.w(TAG, "Unable to read playlist item duration: ${e.message}")
            0L
        } finally {
            retriever.release()
        }
    }

    private fun pausePlayback() {
        backgroundPlayer?.pause()
        var shouldNotify = false
        var isShared = false
        synchronized(stateLock) {
            try {
                exoPlayer?.let {
                    if (currentState != STATE_PAUSED && currentState != STATE_STOPPED) {
                        it.pause()
                        currentState = STATE_PAUSED
                        shouldNotify = true
                        isShared = (currentClient == CLIENT_SHARED_LISTENING)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Pause error: ${e.message}", e)
            }
        }
        if (shouldNotify) {
            showNotification(currentTitle, currentArtist)
            if (isShared) {
                onPauseListener?.invoke()
            }
        }
    }

    private fun resumePlayback() {
        backgroundPlayer?.play()
        var shouldUpdateNotification = false
        synchronized(stateLock) {
            try {
                exoPlayer?.let {
                    if (!it.isPlaying && currentState == STATE_PAUSED) {
                        currentState = STATE_BUFFERING
                        it.play()
                        if (it.isPlaying) {
                            currentState = STATE_PLAYING
                        }
                        shouldUpdateNotification = true
                    } else if (it.isPlaying && currentState == STATE_PAUSED) {
                        currentState = STATE_PLAYING
                        shouldUpdateNotification = true
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Resume error: ${e.message}", e)
            }
        }
        if (shouldUpdateNotification) {
            showNotification(currentTitle, currentArtist)
        }
    }

    private fun stopPlayback() {
        clearSleepTimer()
        stopBackgroundPlayback()
        var isShared = false
        synchronized(stateLock) {
            try {
                exoPlayer?.let {
                    if (it.isPlaying) it.stop()
                    it.release()
                }
            } catch (_: Exception) {}
            exoPlayer = null
            try {
                mediaSession?.release()
            } catch (_: Exception) {}
            mediaSession = null
            currentState = STATE_STOPPED
            currentTitle = ""
            currentArtist = ""
            currentFilePath = ""
            isShared = (currentClient == CLIENT_SHARED_LISTENING)
            currentClient = ""
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        if (isShared) {
            onStopListener?.invoke()
        }
        stopSelf()
    }

    private fun seekPlayback(position: Int) {
        synchronized(stateLock) {
            try {
                exoPlayer?.seekTo(position.toLong().coerceAtLeast(0L))
            } catch (e: Exception) {
                Log.e(TAG, "Seek failed, position=$position, err=${e.message}", e)
            }
        }
    }

    override fun onDestroy() {
        playbackScope.cancel()
        clearSleepTimer()
        var isShared = false
        synchronized(stateLock) {
            try {
                exoPlayer?.let {
                    if (it.isPlaying) it.stop()
                    it.release()
                }
            } catch (_: Exception) {}
            exoPlayer = null
            try { backgroundPlayer?.release() } catch (_: Exception) {}
            backgroundPlayer = null
            try {
                mediaSession?.release()
            } catch (_: Exception) {}
            mediaSession = null
            currentState = STATE_STOPPED
            isShared = (currentClient == CLIENT_SHARED_LISTENING)
            currentClient = ""
        }
        if (isShared) {
            onStopListener?.invoke()
        }
        super.onDestroy()
    }

    private fun buildNotification(title: String, artist: String): android.app.Notification {
        val launchPendingIntent = PendingIntent.getActivity(
            this, 0,
            packageManager.getLaunchIntentForPackage(packageName),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, MusicPlayerService::class.java).apply {
            action = ACTION_STOP
            putExtra("expectedClient", currentClient)
        }
        val prevIntent = Intent(this, MusicPlayerService::class.java).apply { action = ACTION_PREVIOUS }
        val prevPendingIntent = PendingIntent.getService(
            this, 10, prevIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val active = currentState == STATE_PLAYING || currentState == STATE_BUFFERING
        val playPauseAction = if (active) ACTION_PAUSE else ACTION_RESUME
        val playPauseIntent = Intent(this, MusicPlayerService::class.java).apply {
            action = playPauseAction
            putExtra("expectedClient", currentClient)
        }
        val playPausePendingIntent = PendingIntent.getService(
            this, 11, playPauseIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val nextIntent = Intent(this, MusicPlayerService::class.java).apply { action = ACTION_NEXT }
        val nextPendingIntent = PendingIntent.getService(
            this, 12, nextIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopPendingIntent = PendingIntent.getService(
            this, 1, stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, MUSIC_PLAYER_NOTIFICATION_CHANNEL_ID)
            .setContentTitle("🎵 $title")
            .setContentText(artist)
            .setSmallIcon(R.drawable.small_icon)
            .setContentIntent(launchPendingIntent)
            .apply { if (currentClient == CLIENT_SHARED_LISTENING) addAction(android.R.drawable.ic_media_previous, "上一首", prevPendingIntent) }
            .addAction(
                if (active) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (active) "暂停" else "播放",
                playPausePendingIntent
            )
            .apply { if (currentClient == CLIENT_SHARED_LISTENING) addAction(android.R.drawable.ic_media_next, "下一首", nextPendingIntent) }
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "关闭", stopPendingIntent)
            .setOngoing(active)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .apply {
                mediaSession?.let { session ->
                    setStyle(
                        MediaStyleNotificationHelper.MediaStyle(session)
                            .setShowActionsInCompactView(*(if (currentClient == CLIENT_SHARED_LISTENING) intArrayOf(0, 1, 2) else intArrayOf(0, 1)))
                    )
                }
            }
            .build()
    }

    private fun showNotification(title: String, artist: String) {
        val notification = buildNotification(title, artist)

        if (currentState == STATE_PLAYING) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(
                    this, NOTIFICATION_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } else {
            val nm = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
            nm.notify(NOTIFICATION_ID, notification)
        }
    }
}

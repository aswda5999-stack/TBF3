package com.athar.muslim.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.athar.muslim.data.KingFahadQuranRepository
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/** مقطع قيد التشغيل: سورة كاملة لقارئ محدد. */
class QuranTrack(
    val reciter: AudioReciter,
    val surah: Int,
    val surahName: String,
    val file: File
)

/**
 * مشغّل القرآن الكريم: تنزيل السورة مرة واحدة ثم تشغيلها محلياً، مع الانتقال التلقائي للسورة التالية.
 * حالته (Compose State) تُقرأ من الواجهة، وتحدّث الخدمة الأمامية إشعار التحكم.
 */
object QuranPlayer {
    var current by mutableStateOf<QuranTrack?>(null)
    var isPlaying by mutableStateOf(false)
    var isPreparing by mutableStateOf(false)
    var positionMs by mutableLongStateOf(0L)
    var durationMs by mutableLongStateOf(0L)
    var repeatOne by mutableStateOf(false)
    var lastError by mutableStateOf<String?>(null)
    var downloadTick by mutableIntStateOf(0)
    val downloads = mutableStateMapOf<String, Float>()

    /** تُستدعى عند أي تغيّر في الحالة ليحدّث الإشعار وجلسة الوسائط. */
    @Volatile
    var listener: (() -> Unit)? = null

    private val main = Handler(Looper.getMainLooper())
    private val executor = Executors.newCachedThreadPool()
    private var player: MediaPlayer? = null
    private var requestId = 0
    private var appContext: Context? = null
    private var audioManager: AudioManager? = null
    private var hasFocus = false
    private var resumeOnFocus = false

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                resumeOnFocus = false
                pause()
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                if (isPlaying) {
                    resumeOnFocus = true
                    pause()
                }
            }

            AudioManager.AUDIOFOCUS_GAIN -> {
                if (resumeOnFocus) {
                    resumeOnFocus = false
                    resume()
                }
            }
        }
    }

    private val ticker = object : Runnable {
        override fun run() {
            val mp = player
            if (mp != null && isPlaying) {
                try {
                    positionMs = mp.currentPosition.toLong()
                } catch (_: Exception) {
                }
                main.postDelayed(this, 500L)
            }
        }
    }

    fun key(reciterId: Int, surah: Int) = "$reciterId:$surah"

    fun fileOf(context: Context, reciter: AudioReciter, surah: Int): File =
        File(File(context.filesDir, "quran_audio/" + reciter.id), String.format(java.util.Locale.US, "%03d.mp3", surah))

    fun isDownloaded(context: Context, reciter: AudioReciter, surah: Int): Boolean {
        val file = fileOf(context, reciter, surah)
        return file.exists() && file.length() > 100_000L
    }

    private fun notifyListener() {
        listener?.invoke()
    }

    private fun surahName(surah: Int): String =
        KingFahadQuranRepository.getFullSurahIndex().firstOrNull { it.number == surah }?.name ?: ("سورة " + surah)

    // ===== التنزيل =====

    private fun downloadFile(context: Context, reciter: AudioReciter, surah: Int, onProgress: (Float) -> Unit): File? {
        val target = fileOf(context, reciter, surah)
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(reciter.urlOf(surah)).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 30000
                instanceFollowRedirects = true
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val total = connection.contentLengthLong
            target.parentFile?.mkdirs()
            val temp = File(target.parentFile, target.name + ".part")
            var done = 0L
            var lastReported = -1f
            connection.inputStream.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        if (total > 0) {
                            val fraction = done.toFloat() / total.toFloat()
                            if (fraction - lastReported >= 0.01f) {
                                lastReported = fraction
                                onProgress(fraction)
                            }
                        }
                    }
                }
            }
            if (temp.length() > 100_000L && (total <= 0 || temp.length() >= total) && temp.renameTo(target)) {
                target
            } else {
                temp.delete()
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    // ===== التحكم =====

    /** تشغيل سورة: تُنزَّل أول مرة فقط (مع مؤشر تقدم) ثم تُشغَّل تلقائياً. */
    fun playSurah(context: Context, reciter: AudioReciter, surah: Int) {
        if (surah < 1 || surah > 114) return
        val app = context.applicationContext
        appContext = app
        lastError = null
        isPreparing = true
        val id = ++requestId
        QuranAudioService.start(app)
        notifyListener()

        executor.execute {
            val dlKey = key(reciter.id, surah)
            var file: File? = fileOf(app, reciter, surah)
            if (!isDownloaded(app, reciter, surah)) {
                main.post { downloads[dlKey] = 0f }
                file = downloadFile(app, reciter, surah) { fraction ->
                    main.post { downloads[dlKey] = fraction }
                }
                main.post {
                    downloads.remove(dlKey)
                    downloadTick += 1
                }
            }
            val ready = file
            main.post {
                if (id != requestId) return@post // طلب أحدث ألغى هذا
                if (ready == null) {
                    isPreparing = false
                    lastError = "تعذّر تنزيل السورة. تأكد من الإنترنت وأعد المحاولة."
                    notifyListener()
                } else {
                    startPlayback(app, QuranTrack(reciter, surah, surahName(surah), ready))
                }
            }
        }
    }

    /** تنزيل سورة دون تشغيلها. */
    fun downloadOnly(context: Context, reciter: AudioReciter, surah: Int) {
        val app = context.applicationContext
        val dlKey = key(reciter.id, surah)
        if (downloads.containsKey(dlKey) || isDownloaded(app, reciter, surah)) return
        downloads[dlKey] = 0f
        executor.execute {
            val file = downloadFile(app, reciter, surah) { fraction -> main.post { downloads[dlKey] = fraction } }
            main.post {
                downloads.remove(dlKey)
                downloadTick += 1
                if (file == null) lastError = "تعذّر تنزيل السورة. تأكد من الإنترنت وأعد المحاولة."
            }
        }
    }

    private fun requestFocus(context: Context): Boolean {
        val manager = audioManager ?: (context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)
        audioManager = manager
        if (manager == null) return true
        @Suppress("DEPRECATION")
        val result = manager.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        hasFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return hasFocus
    }

    private fun abandonFocus() {
        if (hasFocus) {
            @Suppress("DEPRECATION")
            audioManager?.abandonAudioFocus(focusListener)
            hasFocus = false
        }
    }

    private fun releasePlayer() {
        main.removeCallbacks(ticker)
        val mp = player
        player = null
        if (mp != null) {
            try {
                mp.setOnCompletionListener(null)
                mp.setOnErrorListener(null)
                mp.setOnPreparedListener(null)
                mp.stop()
            } catch (_: Exception) {
            }
            try {
                mp.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun startPlayback(context: Context, track: QuranTrack) {
        releasePlayer()
        val mp = MediaPlayer()
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
            mp.setDataSource(track.file.absolutePath)
            mp.setOnPreparedListener { prepared ->
                durationMs = prepared.duration.toLong()
                if (requestFocus(context)) {
                    prepared.start()
                    isPlaying = true
                    isPreparing = false
                    positionMs = 0L
                    main.removeCallbacks(ticker)
                    main.postDelayed(ticker, 500L)
                } else {
                    isPlaying = false
                    isPreparing = false
                }
                notifyListener()
            }
            mp.setOnCompletionListener { onCompleted(context) }
            mp.setOnErrorListener { _, _, _ ->
                isPlaying = false
                isPreparing = false
                lastError = "تعذّر تشغيل الملف الصوتي. أعد المحاولة."
                // ملف تالف: نحذفه ليُعاد تنزيله
                runCatching { track.file.delete() }
                downloadTick += 1
                notifyListener()
                true
            }
            player = mp
            current = track
            positionMs = 0L
            durationMs = 0L
            isPlaying = false
            isPreparing = true
            mp.prepareAsync()
        } catch (_: Exception) {
            try {
                mp.release()
            } catch (_: Exception) {
            }
            player = null
            isPreparing = false
            lastError = "تعذّر تشغيل الملف الصوتي. أعد المحاولة."
        }
        notifyListener()
    }

    private fun onCompleted(context: Context) {
        val track = current ?: return
        isPlaying = false
        main.removeCallbacks(ticker)
        if (repeatOne) {
            playSurah(context, track.reciter, track.surah)
        } else if (track.surah < 114) {
            playSurah(context, track.reciter, track.surah + 1)
        } else {
            positionMs = durationMs
            notifyListener()
        }
    }

    fun pause() {
        val mp = player ?: return
        try {
            if (mp.isPlaying) mp.pause()
        } catch (_: Exception) {
        }
        isPlaying = false
        main.removeCallbacks(ticker)
        try {
            positionMs = mp.currentPosition.toLong()
        } catch (_: Exception) {
        }
        notifyListener()
    }

    fun resume() {
        val mp = player ?: return
        val ctx = appContext
        if (ctx != null && !requestFocus(ctx)) return
        try {
            mp.start()
            isPlaying = true
            main.removeCallbacks(ticker)
            main.postDelayed(ticker, 500L)
        } catch (_: Exception) {
        }
        notifyListener()
    }

    fun togglePlayPause() {
        if (isPlaying) pause() else resume()
    }

    fun seekTo(ms: Long) {
        val mp = player ?: return
        try {
            val target = ms.coerceIn(0L, durationMs.coerceAtLeast(0L)).toInt()
            mp.seekTo(target)
            positionMs = target.toLong()
        } catch (_: Exception) {
        }
        notifyListener()
    }

    fun seekBy(deltaMs: Long) {
        seekTo(positionMs + deltaMs)
    }

    fun next(context: Context) {
        val track = current ?: return
        if (track.surah < 114) playSurah(context, track.reciter, track.surah + 1)
    }

    fun previous(context: Context) {
        val track = current ?: return
        if (positionMs > 3000L || track.surah <= 1) {
            seekTo(0L)
        } else {
            playSurah(context, track.reciter, track.surah - 1)
        }
    }

    fun stop() {
        requestId++
        releasePlayer()
        abandonFocus()
        current = null
        isPlaying = false
        isPreparing = false
        positionMs = 0L
        durationMs = 0L
        notifyListener()
    }
}

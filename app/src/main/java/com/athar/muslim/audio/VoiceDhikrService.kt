package com.athar.muslim.audio

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** خدمة تشغيل الذكر الصوتي: تقرأ الآية بصوت القارئ المختار ثم تُبقي الإشعار للقراءة. */
class VoiceDhikrService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private var currentClip: DhikrClip? = null
    private var focusRequested = false

    private val focusListener = AudioManager.OnAudioFocusChangeListener { }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                finish(VoiceDhikrNotifier.STATUS_DONE, keepNotification = true)
                return START_NOT_STICKY
            }

            ACTION_DISABLE -> {
                val cfg = VoiceDhikrPrefs.load(this)
                VoiceDhikrPrefs.save(this, cfg.copy(enabled = false))
                VoiceDhikrScheduler.cancel(this)
                job?.cancel()
                AyahAudioPlayer.stop()
                try {
                    NotificationManagerCompat.from(this).cancel(VoiceDhikrNotifier.NOTIFICATION_ID)
                } catch (_: Exception) {
                }
                finish(VoiceDhikrNotifier.STATUS_DONE, keepNotification = false)
                return START_NOT_STICKY
            }
        }

        val clip = VoiceDhikrCatalog.find(intent?.getStringExtra(EXTRA_CLIP) ?: "")
        if (clip == null) {
            // يجب استدعاء startForeground بعد startForegroundService حتى عند الخطأ
            val fallback = VoiceDhikrCatalog.general.first()
            enterForeground(fallback, VoiceDhikrNotifier.STATUS_DONE)
            finish(VoiceDhikrNotifier.STATUS_DONE, keepNotification = false)
            return START_NOT_STICKY
        }
        currentClip = clip
        enterForeground(clip, VoiceDhikrNotifier.STATUS_PLAYING)
        job?.cancel()
        job = scope.launch { playClip(clip) }
        return START_NOT_STICKY
    }

    private fun enterForeground(clip: DhikrClip, status: Int) {
        VoiceDhikrNotifier.ensureChannel(this)
        val notification = VoiceDhikrNotifier.build(this, clip, status)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    VoiceDhikrNotifier.NOTIFICATION_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(VoiceDhikrNotifier.NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
        }
    }

    private suspend fun playClip(clip: DhikrClip) {
        val cfg = VoiceDhikrPrefs.load(this)
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val silent = audioManager != null && audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL
        // لا نقاطع تلاوة القرآن الجارية ولا نُصدر صوتاً في وضع الصامت
        if (silent || QuranPlayer.isPlaying) {
            finish(VoiceDhikrNotifier.STATUS_DONE, keepNotification = true)
            return
        }
        requestFocus(audioManager)
        var ok = true
        for (ayah in clip.fromAyah..clip.toAyah) {
            if (!scope.isActive) return
            val played = AyahAudioPlayer.play(applicationContext, cfg.reciterFolder, clip.surah, ayah)
            if (!played) {
                ok = false
                break
            }
        }
        finish(if (ok) VoiceDhikrNotifier.STATUS_DONE else VoiceDhikrNotifier.STATUS_FAILED, keepNotification = true)
    }

    @Suppress("DEPRECATION")
    private fun requestFocus(audioManager: AudioManager?) {
        if (audioManager == null) return
        focusRequested = audioManager.requestAudioFocus(
            focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
        ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    @Suppress("DEPRECATION")
    private fun abandonFocus() {
        if (focusRequested) {
            (getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.abandonAudioFocus(focusListener)
            focusRequested = false
        }
    }

    private fun finish(status: Int, keepNotification: Boolean) {
        job?.cancel()
        AyahAudioPlayer.stop()
        abandonFocus()
        val clip = currentClip
        try {
            if (keepNotification && clip != null) {
                // نُبقي الإشعار في الشريط بعد انتهاء التشغيل (قابلاً للإزالة بالسحب)
                VoiceDhikrNotifier.show(this, clip, status)
                stopForeground(Service.STOP_FOREGROUND_DETACH)
            } else {
                stopForeground(Service.STOP_FOREGROUND_REMOVE)
            }
        } catch (_: Exception) {
        }
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        abandonFocus()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.athar.muslim.VOICE_DHIKR_STOP"
        const val ACTION_DISABLE = "com.athar.muslim.VOICE_DHIKR_DISABLE"
        const val EXTRA_CLIP = "clip"

        fun start(context: Context, clipId: String) {
            val intent = Intent(context, VoiceDhikrService::class.java).putExtra(EXTRA_CLIP, clipId)
            ContextCompat.startForegroundService(context, intent)
        }
    }
}

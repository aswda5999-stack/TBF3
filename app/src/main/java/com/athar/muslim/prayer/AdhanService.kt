package com.athar.muslim.prayer

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import java.io.File

/** خدمة أمامية تشغّل الأذان كاملاً مع إشعار فيه زر الإيقاف. */
class AdhanService : Service() {
    private var player: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private val timeout = Runnable { finishAll() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            finishAll()
            return START_NOT_STICKY
        }
        val prayer = (intent?.getIntExtra(EXTRA_PRAYER, 0) ?: 0).coerceIn(0, 4)
        val notification = PrayerNotifier.adhanServiceNotification(this, prayer)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    PrayerNotifier.NOTIF_ADHAN_SERVICE, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(PrayerNotifier.NOTIF_ADHAN_SERVICE, notification)
            }
        } catch (_: Exception) {
            PrayerNotifier.showTimeReached(this, prayer, true)
            stopSelf()
            return START_NOT_STICKY
        }
        handler.removeCallbacks(timeout)
        handler.postDelayed(timeout, 6 * 60 * 1000L)
        preparePlayback(prayer)
        return START_NOT_STICKY
    }

    private fun preparePlayback(prayer: Int) {
        val cfg = PrayerPrefs.load(this)
        val local = MuezzinCatalog.localFileFor(this, cfg.muezzinId, prayer == PrayerNames.FAJR)
        if (local != null) {
            play(local)
        } else {
            // لم يُنزَّل الصوت بعد: نحاول التنزيل الآن ثم التشغيل، وإلا نستخدم صوت النظام
            Thread {
                val ok = try {
                    MuezzinCatalog.download(applicationContext, cfg.muezzinId)
                } catch (_: Exception) {
                    false
                }
                val file = if (ok) MuezzinCatalog.localFileFor(applicationContext, cfg.muezzinId, prayer == PrayerNames.FAJR) else null
                handler.post { play(file) }
            }.start()
        }
    }

    private fun play(file: File?) {
        releasePlayer()
        val mp = MediaPlayer()
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
            if (file != null) {
                mp.setDataSource(file.absolutePath)
            } else {
                mp.setDataSource(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
            }
            mp.setOnPreparedListener { it.start() }
            mp.setOnCompletionListener { finishAll() }
            mp.setOnErrorListener { _, _, _ ->
                finishAll()
                true
            }
            player = mp
            mp.prepareAsync()
        } catch (_: Exception) {
            try {
                mp.release()
            } catch (_: Exception) {
            }
            finishAll()
        }
    }

    private fun releasePlayer() {
        val current = player
        player = null
        if (current != null) {
            try {
                current.setOnCompletionListener(null)
                current.setOnErrorListener(null)
                current.stop()
            } catch (_: Exception) {
            }
            try {
                current.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun finishAll() {
        handler.removeCallbacks(timeout)
        releasePlayer()
        try {
            stopForeground(Service.STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacks(timeout)
        releasePlayer()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.athar.muslim.ADHAN_STOP"
        const val EXTRA_PRAYER = "prayer"

        fun start(context: Context, prayer: Int) {
            val intent = Intent(context, AdhanService::class.java).putExtra(EXTRA_PRAYER, prayer)
            androidx.core.content.ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.startService(Intent(context, AdhanService::class.java).apply { action = ACTION_STOP })
        }
    }
}

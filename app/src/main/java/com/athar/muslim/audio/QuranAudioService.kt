package com.athar.muslim.audio

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.athar.muslim.MainActivity
import com.athar.muslim.R

/**
 * خدمة أمامية لتشغيل القرآن في الخلفية: إشعار وسائط (سابق / تشغيل / تالٍ / إغلاق)،
 * وجلسة وسائط تدعم أزرار الشاشة المقفلة والسماعات.
 */
class QuranAudioService : Service() {
    private var session: MediaSessionCompat? = null
    private var foregroundStarted = false
    private var noisyRegistered = false

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) QuranPlayer.pause()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
        val mediaSession = MediaSessionCompat(this, "QuranAudio")
        mediaSession.setCallback(object : MediaSessionCompat.Callback() {
            override fun onPlay() = QuranPlayer.resume()
            override fun onPause() = QuranPlayer.pause()
            override fun onSkipToNext() = QuranPlayer.next(applicationContext)
            override fun onSkipToPrevious() = QuranPlayer.previous(applicationContext)
            override fun onSeekTo(pos: Long) = QuranPlayer.seekTo(pos)
            override fun onStop() = QuranPlayer.stop()
        })
        mediaSession.isActive = true
        session = mediaSession
        QuranPlayer.listener = { refresh() }
        try {
            registerReceiver(noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
            noisyRegistered = true
        } catch (_: Exception) {
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> QuranPlayer.togglePlayPause()
            ACTION_NEXT -> QuranPlayer.next(applicationContext)
            ACTION_PREVIOUS -> QuranPlayer.previous(applicationContext)
            ACTION_CLOSE -> QuranPlayer.stop()
            else -> Unit
        }
        // يجب استدعاء startForeground فوراً بعد startForegroundService حتى لو انتهى التشغيل
        if (!foregroundStarted) {
            updateSession()
            enterForeground(buildNotification())
        }
        refresh()
        return START_NOT_STICKY
    }

    private fun enterForeground(notification: android.app.Notification) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            foregroundStarted = true
        } catch (_: Exception) {
        }
    }

    private fun refresh() {
        val active = QuranPlayer.current != null || QuranPlayer.isPreparing
        if (!active) {
            shutDown()
            return
        }
        updateSession()
        val notification = buildNotification()
        if (!foregroundStarted) {
            enterForeground(notification)
        } else {
            try {
                val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                manager?.notify(NOTIFICATION_ID, notification)
            } catch (_: Exception) {
            }
        }
    }

    private fun shutDown() {
        try {
            stopForeground(Service.STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        foregroundStarted = false
        stopSelf()
    }

    private fun updateSession() {
        val mediaSession = session ?: return
        val track = QuranPlayer.current
        val state = when {
            QuranPlayer.isPlaying -> PlaybackStateCompat.STATE_PLAYING
            QuranPlayer.isPreparing -> PlaybackStateCompat.STATE_BUFFERING
            else -> PlaybackStateCompat.STATE_PAUSED
        }
        val actions = PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or PlaybackStateCompat.ACTION_SEEK_TO or
            PlaybackStateCompat.ACTION_STOP
        mediaSession.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(actions)
                .setState(state, QuranPlayer.positionMs, if (QuranPlayer.isPlaying) 1f else 0f)
                .build()
        )
        mediaSession.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, track?.surahName ?: "القرآن الكريم")
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, track?.reciter?.name ?: "")
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, QuranPlayer.durationMs)
                .build()
        )
    }

    private fun actionIntent(action: String, code: Int): PendingIntent {
        val intent = Intent(this, QuranAudioService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            this, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildNotification(): android.app.Notification {
        val track = QuranPlayer.current
        val title = track?.surahName ?: "القرآن الكريم"
        val text = when {
            QuranPlayer.isPreparing -> "جاري التحضير…"
            track != null -> track.reciter.name
            else -> ""
        }
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            this, 0, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_mosque)
            .setColor(0xFF1B5E20.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(contentIntent)
            .setOnlyAlertOnce(true)
            .setOngoing(QuranPlayer.isPlaying || QuranPlayer.isPreparing)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .addAction(android.R.drawable.ic_media_previous, "السابقة", actionIntent(ACTION_PREVIOUS, 11))
            .addAction(
                if (QuranPlayer.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (QuranPlayer.isPlaying) "إيقاف مؤقت" else "تشغيل",
                actionIntent(ACTION_TOGGLE, 12)
            )
            .addAction(android.R.drawable.ic_media_next, "التالية", actionIntent(ACTION_NEXT, 13))
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "إغلاق", actionIntent(ACTION_CLOSE, 14))
        val token = session?.sessionToken
        val style = androidx.media.app.NotificationCompat.MediaStyle().setShowActionsInCompactView(0, 1, 2)
        if (token != null) style.setMediaSession(token)
        builder.setStyle(style)
        return builder.build()
    }

    override fun onDestroy() {
        if (QuranPlayer.listener != null) QuranPlayer.listener = null
        if (noisyRegistered) {
            try {
                unregisterReceiver(noisyReceiver)
            } catch (_: Exception) {
            }
            noisyRegistered = false
        }
        session?.isActive = false
        session?.release()
        session = null
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // يستمر التشغيل في الخلفية عند إغلاق التطبيق من قائمة التطبيقات الأخيرة
        super.onTaskRemoved(rootIntent)
    }

    companion object {
        private const val CHANNEL_ID = "quran_audio_v1"
        private const val NOTIFICATION_ID = 8500
        const val ACTION_TOGGLE = "com.athar.muslim.QURAN_TOGGLE"
        const val ACTION_NEXT = "com.athar.muslim.QURAN_NEXT"
        const val ACTION_PREVIOUS = "com.athar.muslim.QURAN_PREVIOUS"
        const val ACTION_CLOSE = "com.athar.muslim.QURAN_CLOSE"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(CHANNEL_ID, "تلاوة القرآن الكريم", NotificationManager.IMPORTANCE_LOW).apply {
                description = "إشعار التحكم في تشغيل التلاوة"
                setSound(null, null)
            }
            manager.createNotificationChannel(channel)
        }

        fun start(context: Context) {
            try {
                ensureChannel(context)
                ContextCompat.startForegroundService(context, Intent(context, QuranAudioService::class.java))
            } catch (_: Exception) {
            }
        }
    }
}

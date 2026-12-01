package com.athar.muslim.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.athar.muslim.MainActivity
import com.athar.muslim.R

/** إشعار الأذكار الصوتية: يظهر أعلى الشاشة (Heads-up) وفي شريط الإشعارات بتصميم هادئ. */
object VoiceDhikrNotifier {
    private const val CHANNEL = "voice_dhikr_v1"
    const val NOTIFICATION_ID = 8600
    const val STATUS_PLAYING = 0
    const val STATUS_DONE = 1
    const val STATUS_FAILED = 2

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(CHANNEL, "الأذكار الصوتية", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "تذكير دوري بذكر الله بصوت أحد القرّاء"
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun serviceAction(context: Context, action: String, code: Int): PendingIntent {
        val intent = Intent(context, VoiceDhikrService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun build(context: Context, clip: DhikrClip, status: Int): Notification {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context, 0, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val verseLine = "﴿ " + clip.verse + " ﴾"
        val statusLine = when (status) {
            STATUS_PLAYING -> "\nجارٍ التلاوة…"
            STATUS_FAILED -> "\nتعذّر تشغيل الصوت الآن. تأكد من الاتصال بالإنترنت ثم أعد المحاولة."
            else -> ""
        }
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_mosque)
            .setColor(0xFF1B5E20.toInt())
            .setContentTitle(clip.title)
            .setContentText(verseLine)
            .setStyle(NotificationCompat.BigTextStyle().bigText(verseLine + statusLine))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setOngoing(status == STATUS_PLAYING)
            .setTimeoutAfter(15 * 60 * 1000L)
            .setContentIntent(contentIntent)
        if (status == STATUS_PLAYING) {
            builder.addAction(0, "إيقاف الصوت", serviceAction(context, VoiceDhikrService.ACTION_STOP, 21))
        }
        builder.addAction(0, "إيقاف الأذكار الدورية", serviceAction(context, VoiceDhikrService.ACTION_DISABLE, 22))
        return builder.build()
    }

    fun show(context: Context, clip: DhikrClip, status: Int) {
        try {
            ensureChannel(context)
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, build(context, clip, status))
        } catch (_: Exception) {
        }
    }
}

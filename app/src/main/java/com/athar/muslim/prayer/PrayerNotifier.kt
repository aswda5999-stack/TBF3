package com.athar.muslim.prayer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.athar.muslim.MainActivity
import com.athar.muslim.R

/** صوت تنبيه ما قبل الصلاة (rawRes = 0 يعني صوت النظام الافتراضي). */
data class PreSound(val id: String, val name: String, val rawRes: Int)

object PrayerNotifier {
    private const val CH_ADHAN = "prayer_adhan_v1"
    private const val CH_IQAMA = "prayer_iqama_v1"
    private const val NOTIF_PRE_BASE = 8100
    private const val NOTIF_IQAMA_BASE = 8200
    private const val NOTIF_TIME_BASE = 8300
    const val NOTIF_ADHAN_SERVICE = 8400
    private const val ACCENT = 0xFF1B5E20.toInt()

    val preSounds: List<PreSound> = listOf(
        PreSound("birds", "عصافير", R.raw.reminder_birds),
        PreSound("bell", "جرس هادئ", R.raw.reminder_soft_bell),
        PreSound("chime", "نغمة لطيفة", R.raw.reminder_chime),
        PreSound("drops", "قطرات ماء", R.raw.reminder_drops),
        PreSound("harp", "قيثارة", R.raw.reminder_harp),
        PreSound("default", "صوت النظام الافتراضي", 0)
    )

    fun preSoundById(id: String): PreSound = preSounds.firstOrNull { it.id == id } ?: preSounds.first()

    private fun rawUri(context: Context, res: Int): Uri =
        Uri.parse("android.resource://" + context.packageName + "/" + res)

    private fun soundUriOf(context: Context, sound: PreSound): Uri =
        if (sound.rawRes != 0) rawUri(context, sound.rawRes) else RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

    private fun preChannelId(sound: PreSound) = "prayer_pre_" + sound.id + "_v1"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val audio = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val adhan = NotificationChannel(CH_ADHAN, "الأذان", NotificationManager.IMPORTANCE_LOW).apply {
            description = "إشعار تشغيل الأذان مع زر الإيقاف"
            setSound(null, null)
        }
        manager.createNotificationChannel(adhan)

        val iqama = NotificationChannel(CH_IQAMA, "الإقامة", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "تنبيه إقامة الصلاة بعد الأذان"
            setSound(rawUri(context, R.raw.iqama_bell), audio)
            enableVibration(true)
        }
        manager.createNotificationChannel(iqama)

        preSounds.forEach { sound ->
            val channel = NotificationChannel(
                preChannelId(sound), "قبل الصلاة - " + sound.name, NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "تنبيه قبل دخول وقت الصلاة"
                setSound(soundUriOf(context, sound), audio)
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun openAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun notify(context: Context, id: Int, notification: Notification) {
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: Exception) {
        }
    }

    /** تنبيه «بعد X دقائق صلاة ...». */
    fun showPre(context: Context, cfg: PrayerConfig, prayer: Int, minutes: Int, timeText: String) {
        val sound = preSoundById(cfg.preSound)
        val name = PrayerNames.ar[prayer]
        val builder = NotificationCompat.Builder(context, preChannelId(sound))
            .setSmallIcon(R.drawable.ic_stat_mosque)
            .setColor(ACCENT)
            .setContentTitle("اقترب موعد صلاة $name")
            .setContentText("بعد $minutes دقائق • الساعة $timeText")
            .setStyle(NotificationCompat.BigTextStyle().bigText("بعد $minutes دقائق تحين صلاة $name (الساعة $timeText). استعد للصلاة."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setSound(soundUriOf(context, sound))
        }
        notify(context, NOTIF_PRE_BASE + prayer, builder.build())
    }

    /** تنبيه إقامة الصلاة. */
    fun showIqama(context: Context, prayer: Int) {
        val name = PrayerNames.ar[prayer]
        val builder = NotificationCompat.Builder(context, CH_IQAMA)
            .setSmallIcon(R.drawable.ic_stat_mosque)
            .setColor(ACCENT)
            .setContentTitle("حان وقت إقامة صلاة $name")
            .setContentText("قُمْ إلى الصلاة، فقد أُقيمت الصلاة")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setSound(rawUri(context, R.raw.iqama_bell))
        }
        notify(context, NOTIF_IQAMA_BASE + prayer, builder.build())
    }

    /** إشعار «حان وقت الصلاة» الصامت (عند إيقاف المؤذن أو تعذّر تشغيل الخدمة). */
    fun showTimeReached(context: Context, prayer: Int, withSound: Boolean) {
        val name = PrayerNames.ar[prayer]
        val channel = if (withSound) preChannelId(preSoundById("bell")) else CH_ADHAN
        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_mosque)
            .setColor(ACCENT)
            .setContentTitle("حان الآن وقت صلاة $name")
            .setContentText("حيّ على الصلاة، حيّ على الفلاح")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context))
        notify(context, NOTIF_TIME_BASE + prayer, builder.build())
    }

    /** إشعار الخدمة الأمامية أثناء تشغيل الأذان مع زر إيقاف. */
    fun adhanServiceNotification(context: Context, prayer: Int): Notification {
        val stopIntent = Intent(context, AdhanService::class.java).apply { action = AdhanService.ACTION_STOP }
        val stopPending = PendingIntent.getService(
            context, 1, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val name = PrayerNames.ar[prayer]
        return NotificationCompat.Builder(context, CH_ADHAN)
            .setSmallIcon(R.drawable.ic_stat_mosque)
            .setColor(ACCENT)
            .setContentTitle("حان الآن وقت صلاة $name")
            .setContentText("يُرفع الأذان الآن")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setContentIntent(openAppIntent(context))
            .addAction(0, "إيقاف الأذان", stopPending)
            .build()
    }
}

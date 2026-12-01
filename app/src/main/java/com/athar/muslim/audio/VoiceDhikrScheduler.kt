package com.athar.muslim.audio

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

/** جدولة الذكر الصوتي الدوري: منبّه واحد يُعاد ضبطه بعد كل إطلاق. */
object VoiceDhikrScheduler {
    const val ACTION_TRIGGER = "com.athar.muslim.VOICE_DHIKR_TRIGGER"
    private const val REQUEST_CODE = 7900

    private fun pending(context: Context, create: Boolean): PendingIntent? {
        val intent = Intent(context, VoiceDhikrReceiver::class.java).apply { action = ACTION_TRIGGER }
        val flags = (if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE) or
            PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, REQUEST_CODE, intent, flags)
    }

    fun cancel(context: Context) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        pending(context, false)?.let { manager.cancel(it) }
    }

    /** يضبط الموعد التالي بعد الفاصل المحدد من الآن. */
    fun scheduleNext(context: Context) {
        val cfg = VoiceDhikrPrefs.load(context)
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        if (!cfg.enabled) {
            cancel(context)
            return
        }
        val at = System.currentTimeMillis() + cfg.intervalMin * 60_000L
        val intent = pending(context, true) ?: return
        try {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
            if (canExact) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
            }
        } catch (_: SecurityException) {
            try {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
            } catch (_: Exception) {
            }
        } catch (_: Exception) {
        }
    }

    /** عند فتح التطبيق: نضمن وجود منبّه دون إعادة ضبط المؤقت إن كان موجوداً. */
    fun ensureScheduled(context: Context) {
        val cfg = VoiceDhikrPrefs.load(context)
        if (!cfg.enabled) {
            cancel(context)
            return
        }
        if (pending(context, false) == null) scheduleNext(context)
    }

    /** إطلاق ذكر الآن (للتجربة أو عند حلول الموعد). */
    fun deliver(context: Context, cfg: VoiceDhikrConfig, clip: DhikrClip) {
        if (cfg.soundEnabled) {
            try {
                VoiceDhikrService.start(context, clip.id)
            } catch (_: Exception) {
                VoiceDhikrNotifier.show(context, clip, VoiceDhikrNotifier.STATUS_FAILED)
            }
        } else {
            VoiceDhikrNotifier.show(context, clip, VoiceDhikrNotifier.STATUS_DONE)
        }
    }
}

class VoiceDhikrReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        try {
            if (intent.action != VoiceDhikrScheduler.ACTION_TRIGGER) {
                VoiceDhikrScheduler.scheduleNext(context)
                return
            }
            val cfg = VoiceDhikrPrefs.load(context)
            if (!cfg.enabled) return
            VoiceDhikrScheduler.scheduleNext(context)
            if (VoiceDhikrPrefs.isQuietNow(cfg)) return
            val clip = VoiceDhikrCatalog.pickNext(context, cfg)
            VoiceDhikrScheduler.deliver(context, cfg, clip)
        } catch (_: Exception) {
        }
    }
}

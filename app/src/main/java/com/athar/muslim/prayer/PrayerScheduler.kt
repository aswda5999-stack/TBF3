package com.athar.muslim.prayer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

/** جدولة تنبيهات الصلاة: لكل (نوع، صلاة) منبّه واحد للموعد القادم، يُعاد جدولته عند الإطلاق. */
object PrayerScheduler {
    const val ACTION_ALARM = "com.athar.muslim.PRAYER_ALARM"
    const val EXTRA_TYPE = "type"
    const val EXTRA_PRAYER = "prayer"
    const val EXTRA_AT = "at"
    const val TYPE_PRE = 0
    const val TYPE_ADHAN = 1
    const val TYPE_IQAMA = 2

    private fun requestCode(type: Int, prayer: Int) = 7000 + type * 10 + prayer

    private fun pendingIntent(context: Context, type: Int, prayer: Int, at: Long, create: Boolean): PendingIntent? {
        val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            action = ACTION_ALARM
            putExtra(EXTRA_TYPE, type)
            putExtra(EXTRA_PRAYER, prayer)
            putExtra(EXTRA_AT, at)
        }
        val flags = (if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE) or
            PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, requestCode(type, prayer), intent, flags)
    }

    private fun enabled(cfg: PrayerConfig, type: Int, prayer: Int): Boolean {
        if (!cfg.hasLocation || !cfg.prayerEnabled.getOrElse(prayer) { true }) return false
        return when (type) {
            TYPE_PRE -> cfg.preEnabled
            TYPE_IQAMA -> cfg.iqamaEnabled
            else -> true
        }
    }

    /** موعد التنبيه القادم بعد الوقت المعطى أو null. */
    fun nextTime(cfg: PrayerConfig, type: Int, prayer: Int, after: Long): Long? {
        if (!enabled(cfg, type, prayer)) return null
        for (dayOffset in 0..2) {
            val times = PrayerEngine.timesFor(cfg, after, dayOffset) ?: continue
            val base = times.prayers[prayer]
            val at = when (type) {
                TYPE_PRE -> base - cfg.preMinutes * 60_000L
                TYPE_IQAMA -> base + cfg.iqamaMinutes * 60_000L
                else -> base
            }
            if (at > after + 1000) return at
        }
        return null
    }

    fun scheduleOne(context: Context, type: Int, prayer: Int, after: Long = System.currentTimeMillis()) {
        val cfg = PrayerPrefs.load(context)
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val at = nextTime(cfg, type, prayer, after)
        if (at == null) {
            pendingIntent(context, type, prayer, 0L, false)?.let { manager.cancel(it) }
            return
        }
        val pending = pendingIntent(context, type, prayer, at, true) ?: return
        try {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
            if (canExact) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            }
        } catch (_: SecurityException) {
            try {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            } catch (_: Exception) {
            }
        } catch (_: Exception) {
        }
    }

    fun scheduleAll(context: Context) {
        for (type in 0..2) {
            for (prayer in 0..4) {
                scheduleOne(context, type, prayer)
            }
        }
    }

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return true
        return manager.canScheduleExactAlarms()
    }
}

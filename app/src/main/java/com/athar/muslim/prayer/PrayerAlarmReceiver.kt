package com.athar.muslim.prayer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** يستقبل منبّهات الصلاة وإعادة التشغيل وتغيير الوقت لإعادة الجدولة. */
class PrayerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        try {
            PrayerNotifier.ensureChannels(context)
            if (intent.action != PrayerScheduler.ACTION_ALARM) {
                PrayerScheduler.scheduleAll(context)
                return
            }
            val type = intent.getIntExtra(PrayerScheduler.EXTRA_TYPE, -1)
            val prayer = intent.getIntExtra(PrayerScheduler.EXTRA_PRAYER, -1)
            val at = intent.getLongExtra(PrayerScheduler.EXTRA_AT, System.currentTimeMillis())
            if (type !in 0..2 || prayer !in 0..4) return

            val cfg = PrayerPrefs.load(context)
            if (cfg.hasLocation && cfg.prayerEnabled.getOrElse(prayer) { true }) {
                when (type) {
                    PrayerScheduler.TYPE_PRE -> if (cfg.preEnabled) {
                        val tz = PrayerEngine.timeZoneOf(cfg)
                        val prayerTime = at + cfg.preMinutes * 60_000L
                        PrayerNotifier.showPre(
                            context, cfg, prayer, cfg.preMinutes, PrayerEngine.formatTime12(prayerTime, tz)
                        )
                    }

                    PrayerScheduler.TYPE_ADHAN -> {
                        if (cfg.adhanEnabled) {
                            try {
                                AdhanService.start(context, prayer)
                            } catch (_: Exception) {
                                PrayerNotifier.showTimeReached(context, prayer, true)
                            }
                        } else {
                            PrayerNotifier.showTimeReached(context, prayer, false)
                        }
                    }

                    PrayerScheduler.TYPE_IQAMA -> if (cfg.iqamaEnabled) {
                        PrayerNotifier.showIqama(context, prayer)
                    }
                }
            }
            // جدولة الموعد التالي لنفس النوع والصلاة
            PrayerScheduler.scheduleOne(context, type, prayer, at + 60_000L)
        } catch (_: Exception) {
        }
    }
}

package com.athar.muslim.audio

import android.content.Context

/** إعدادات الأذكار الصوتية الدورية (مطفأة افتراضياً). */
data class VoiceDhikrConfig(
    val enabled: Boolean = false,
    val intervalMin: Int = 30,
    val reciterFolder: String = QuranReciters.all.first().folder,
    val soundEnabled: Boolean = true,
    val quietEnabled: Boolean = true,
    val quietStart: Int = 23,
    val quietEnd: Int = 5,
    val fridayEnabled: Boolean = true,
    val ramadanEnabled: Boolean = true
)

object VoiceDhikrPrefs {
    private const val FILE = "athar_muslim_prefs"
    private const val P = "vd_"

    fun load(context: Context): VoiceDhikrConfig {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val d = VoiceDhikrConfig()
        return try {
            VoiceDhikrConfig(
                enabled = prefs.getBoolean(P + "enabled", d.enabled),
                intervalMin = prefs.getInt(P + "interval", d.intervalMin).coerceIn(1, 1440),
                reciterFolder = QuranReciters.byFolder(prefs.getString(P + "reciter", d.reciterFolder)).folder,
                soundEnabled = prefs.getBoolean(P + "sound", d.soundEnabled),
                quietEnabled = prefs.getBoolean(P + "quiet", d.quietEnabled),
                quietStart = prefs.getInt(P + "quiet_start", d.quietStart).coerceIn(0, 23),
                quietEnd = prefs.getInt(P + "quiet_end", d.quietEnd).coerceIn(0, 23),
                fridayEnabled = prefs.getBoolean(P + "friday", d.fridayEnabled),
                ramadanEnabled = prefs.getBoolean(P + "ramadan", d.ramadanEnabled)
            )
        } catch (_: Exception) {
            d
        }
    }

    fun save(context: Context, c: VoiceDhikrConfig) {
        runCatching {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
                .putBoolean(P + "enabled", c.enabled)
                .putInt(P + "interval", c.intervalMin)
                .putString(P + "reciter", c.reciterFolder)
                .putBoolean(P + "sound", c.soundEnabled)
                .putBoolean(P + "quiet", c.quietEnabled)
                .putInt(P + "quiet_start", c.quietStart)
                .putInt(P + "quiet_end", c.quietEnd)
                .putBoolean(P + "friday", c.fridayEnabled)
                .putBoolean(P + "ramadan", c.ramadanEnabled)
                .apply()
        }
    }

    /** يعيد مؤشر التناوب الحالي ثم يزيده. */
    fun advanceIndex(context: Context): Int {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val current = prefs.getInt(P + "index", 0)
        runCatching { prefs.edit().putInt(P + "index", (current + 1) % 10_000).apply() }
        return current
    }

    fun isQuietNow(cfg: VoiceDhikrConfig): Boolean {
        if (!cfg.quietEnabled || cfg.quietStart == cfg.quietEnd) return false
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        return if (cfg.quietStart < cfg.quietEnd) {
            hour >= cfg.quietStart && hour < cfg.quietEnd
        } else {
            hour >= cfg.quietStart || hour < cfg.quietEnd
        }
    }
}

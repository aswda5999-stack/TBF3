package com.athar.muslim.prayer

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

/** مواقيت يوم واحد بالميلي ثانية (بعد تطبيق الضبط اليدوي). */
data class DayTimes(
    val prayers: List<Long>,
    val sunrise: Long
)

object PrayerEngine {
    fun timeZoneOf(cfg: PrayerConfig): TimeZone =
        if (cfg.tzId.isNotBlank()) TimeZone.getTimeZone(cfg.tzId) else TimeZone.getDefault()

    private fun millisOf(tz: TimeZone, year: Int, month: Int, day: Int, hours: Double): Long {
        val totalSeconds = (hours * 3600.0).roundToInt().coerceIn(0, 86399)
        val cal = Calendar.getInstance(tz)
        cal.clear()
        cal.set(year, month - 1, day, totalSeconds / 3600, (totalSeconds % 3600) / 60, totalSeconds % 60)
        return cal.timeInMillis
    }

    /** مواقيت اليوم (dayOffset = 0) أو الغد (1) ... حسب التوقيت المحلي للمكان. */
    fun timesFor(cfg: PrayerConfig, baseMillis: Long, dayOffset: Int): DayTimes? {
        if (!cfg.hasLocation) return null
        val tz = timeZoneOf(cfg)
        val cal = Calendar.getInstance(tz)
        cal.timeInMillis = baseMillis
        cal.add(Calendar.DAY_OF_YEAR, dayOffset)
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.HOUR_OF_DAY, 12)
        val tzHours = tz.getOffset(cal.timeInMillis) / 3_600_000.0

        val raw = try {
            PrayerCalculator.compute(
                year, month, day, cfg.lat, cfg.lng, tzHours,
                CalcMethods.byId(cfg.methodId), cfg.asrHanafi
            )
        } catch (_: Exception) {
            return null
        }

        val mapping = intArrayOf(0, 2, 3, 4, 5) // فجر، ظهر، عصر، مغرب، عشاء
        val prayers = List(5) { p ->
            val manual = cfg.manualTimes.getOrNull(p).orEmpty()
            val parts = manual.split(":")
            val manualHours = if (parts.size == 2) {
                val h = parts[0].toIntOrNull()
                val m = parts[1].toIntOrNull()
                if (h != null && m != null && h in 0..23 && m in 0..59) h + m / 60.0 else null
            } else {
                null
            }
            if (manualHours != null) {
                millisOf(tz, year, month, day, manualHours)
            } else {
                millisOf(tz, year, month, day, raw[mapping[p]]) + cfg.offsets.getOrElse(p) { 0 } * 60_000L
            }
        }
        return DayTimes(prayers, millisOf(tz, year, month, day, raw[1]))
    }

    fun formatTime12(millis: Long, tz: TimeZone, withSeconds: Boolean = false): String {
        val cal = Calendar.getInstance(tz)
        cal.timeInMillis = millis
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val hour12 = if (hour24 % 12 == 0) 12 else hour24 % 12
        val minute = cal.get(Calendar.MINUTE)
        val base = String.format(Locale.US, "%d:%02d", hour12, minute)
        val withSec = if (withSeconds) base + String.format(Locale.US, ":%02d", cal.get(Calendar.SECOND)) else base
        return withSec + if (hour24 < 12) " ص" else " م"
    }

    fun formatCountdown(millis: Long): String {
        val total = (millis / 1000).coerceAtLeast(0)
        return String.format(Locale.US, "%02d:%02d:%02d", total / 3600, (total % 3600) / 60, total % 60)
    }
}

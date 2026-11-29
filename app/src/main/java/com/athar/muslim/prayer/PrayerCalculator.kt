package com.athar.muslim.prayer

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/**
 * حساب مواقيت الصلاة فلكياً دون اتصال (خوارزمية PrayTimes المعروفة).
 * النتيجة بالساعات (توقيت المكان): [الفجر، الشروق، الظهر، العصر، المغرب، العشاء].
 */
object PrayerCalculator {
    private fun rad(d: Double) = Math.toRadians(d)
    private fun deg(r: Double) = Math.toDegrees(r)
    private fun fix(a: Double, b: Double): Double = a - b * floor(a / b)
    private fun fixAngle(a: Double) = fix(a, 360.0)
    private fun fixHour(a: Double) = fix(a, 24.0)

    private fun julian(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private class Sun(val declination: Double, val equation: Double)

    private fun sunPosition(jd: Double): Sun {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sin(rad(g)) + 0.020 * sin(rad(2 * g)))
        val e = 23.439 - 0.00000036 * d
        val ra = deg(atan2(cos(rad(e)) * sin(rad(l)), cos(rad(l)))) / 15.0
        val equation = q / 15.0 - fixHour(ra)
        val declination = deg(asin(sin(rad(e)) * sin(rad(l))))
        return Sun(declination, equation)
    }

    private fun midDay(jd: Double, t: Double): Double = fixHour(12 - sunPosition(jd + t).equation)

    private fun angleTime(jd: Double, lat: Double, angle: Double, t: Double, counterClockwise: Boolean): Double {
        val decl = sunPosition(jd + t).declination
        val noon = midDay(jd, t)
        val x = (-sin(rad(angle)) - sin(rad(decl)) * sin(rad(lat))) / (cos(rad(decl)) * cos(rad(lat)))
        if (x > 1.0 || x < -1.0) return Double.NaN
        val hours = deg(acos(x)) / 15.0
        return noon + if (counterClockwise) -hours else hours
    }

    private fun asrTime(jd: Double, lat: Double, factor: Double, t: Double): Double {
        val decl = sunPosition(jd + t).declination
        val angle = -deg(atan(1.0 / (factor + tan(rad(abs(lat - decl))))))
        return angleTime(jd, lat, angle, t, false)
    }

    fun compute(
        year: Int,
        month: Int,
        day: Int,
        lat: Double,
        lng: Double,
        timeZoneHours: Double,
        method: CalcMethod,
        asrHanafi: Boolean
    ): DoubleArray {
        val jd = julian(year, month, day) - lng / (15.0 * 24.0)
        val asrFactor = if (asrHanafi) 2.0 else 1.0
        // fajr, sunrise, dhuhr, asr, sunset, isha
        var t = doubleArrayOf(5.0 / 24, 6.0 / 24, 12.0 / 24, 13.0 / 24, 18.0 / 24, 18.0 / 24)
        var times = DoubleArray(6)
        repeat(2) {
            val fajr = angleTime(jd, lat, method.fajrAngle, t[0], true)
            val sunrise = angleTime(jd, lat, 0.833, t[1], true)
            val dhuhr = midDay(jd, t[2])
            val asr = asrTime(jd, lat, asrFactor, t[3])
            val sunset = angleTime(jd, lat, 0.833, t[4], false)
            val isha = if (method.ishaMinutes > 0) Double.NaN else angleTime(jd, lat, method.ishaAngle, t[5], false)
            times = doubleArrayOf(fajr, sunrise, dhuhr, asr, sunset, isha)
            t = DoubleArray(6) { i -> (if (times[i].isNaN()) t[i] * 24.0 else times[i]) / 24.0 }
        }

        val shift = timeZoneHours - lng / 15.0
        var fajr = times[0] + shift
        val sunrise = times[1] + shift
        val dhuhr = times[2] + shift
        val asr = times[3] + shift
        val maghrib = times[4] + shift
        var isha = times[5] + shift

        if (method.ishaMinutes > 0) {
            isha = maghrib + method.ishaMinutes / 60.0
        }
        // خطوط العرض العالية: عند تعذر حساب الفجر أو العشاء نستخدم سُبع الليل
        val night = fixHour(sunrise - maghrib)
        if (fajr.isNaN()) fajr = sunrise - night / 7.0
        if (isha.isNaN()) isha = maghrib + night / 7.0

        return doubleArrayOf(
            fixHour(fajr), fixHour(sunrise), fixHour(dhuhr),
            fixHour(asr), fixHour(maghrib), fixHour(isha)
        )
    }
}

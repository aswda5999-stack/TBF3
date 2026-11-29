package com.athar.muslim.prayer

import android.content.Context

object PrayerNames {
    const val FAJR = 0
    const val DHUHR = 1
    const val ASR = 2
    const val MAGHRIB = 3
    const val ISHA = 4
    val ar: List<String> = listOf("الفجر", "الظهر", "العصر", "المغرب", "العشاء")
}

/** طريقة حساب المواقيت (زاويتا الفجر والعشاء أو دقائق العشاء بعد المغرب). */
data class CalcMethod(
    val id: String,
    val name: String,
    val fajrAngle: Double,
    val ishaAngle: Double,
    val ishaMinutes: Int = 0
)

object CalcMethods {
    val all: List<CalcMethod> = listOf(
        CalcMethod("mwl", "رابطة العالم الإسلامي", 18.0, 17.0),
        CalcMethod("egypt", "الهيئة المصرية العامة للمساحة", 19.5, 17.5),
        CalcMethod("makkah", "أم القرى (مكة المكرمة)", 18.5, 0.0, 90),
        CalcMethod("karachi", "جامعة العلوم الإسلامية - كراتشي", 18.0, 18.0),
        CalcMethod("isna", "أمريكا الشمالية (ISNA)", 15.0, 15.0),
        CalcMethod("kuwait", "الكويت", 18.0, 17.5),
        CalcMethod("qatar", "قطر", 18.0, 0.0, 90)
    )

    fun byId(id: String): CalcMethod = all.firstOrNull { it.id == id } ?: all.first()
}

data class PrayerCity(
    val id: String,
    val name: String,
    val lat: Double,
    val lng: Double,
    val tz: String,
    val method: String
)

object PrayerCities {
    val all: List<PrayerCity> = listOf(
        PrayerCity("jerusalem", "القدس", 31.7683, 35.2137, "Asia/Jerusalem", "egypt"),
        PrayerCity("gaza", "غزة", 31.5017, 34.4668, "Asia/Gaza", "egypt"),
        PrayerCity("ramallah", "رام الله", 31.9038, 35.2034, "Asia/Jerusalem", "egypt"),
        PrayerCity("nablus", "نابلس", 32.2211, 35.2544, "Asia/Jerusalem", "egypt"),
        PrayerCity("hebron", "الخليل", 31.5326, 35.0998, "Asia/Jerusalem", "egypt"),
        PrayerCity("amman", "عمّان", 31.9454, 35.9284, "Asia/Amman", "egypt"),
        PrayerCity("damascus", "دمشق", 33.5138, 36.2765, "Asia/Damascus", "egypt"),
        PrayerCity("aleppo", "حلب", 36.2021, 37.1343, "Asia/Damascus", "egypt"),
        PrayerCity("beirut", "بيروت", 33.8938, 35.5018, "Asia/Beirut", "egypt"),
        PrayerCity("baghdad", "بغداد", 33.3152, 44.3661, "Asia/Baghdad", "egypt"),
        PrayerCity("kuwait", "الكويت", 29.3759, 47.9774, "Asia/Kuwait", "kuwait"),
        PrayerCity("riyadh", "الرياض", 24.7136, 46.6753, "Asia/Riyadh", "makkah"),
        PrayerCity("jeddah", "جدة", 21.4858, 39.1925, "Asia/Riyadh", "makkah"),
        PrayerCity("makkah", "مكة المكرمة", 21.3891, 39.8579, "Asia/Riyadh", "makkah"),
        PrayerCity("madinah", "المدينة المنورة", 24.5247, 39.5692, "Asia/Riyadh", "makkah"),
        PrayerCity("dammam", "الدمام", 26.4207, 50.0888, "Asia/Riyadh", "makkah"),
        PrayerCity("abudhabi", "أبوظبي", 24.4539, 54.3773, "Asia/Dubai", "makkah"),
        PrayerCity("dubai", "دبي", 25.2048, 55.2708, "Asia/Dubai", "makkah"),
        PrayerCity("doha", "الدوحة", 25.2854, 51.5310, "Asia/Qatar", "qatar"),
        PrayerCity("manama", "المنامة", 26.2285, 50.5860, "Asia/Bahrain", "makkah"),
        PrayerCity("muscat", "مسقط", 23.5880, 58.3829, "Asia/Muscat", "makkah"),
        PrayerCity("sanaa", "صنعاء", 15.3694, 44.1910, "Asia/Aden", "makkah"),
        PrayerCity("aden", "عدن", 12.7855, 45.0187, "Asia/Aden", "makkah"),
        PrayerCity("cairo", "القاهرة", 30.0444, 31.2357, "Africa/Cairo", "egypt"),
        PrayerCity("alexandria", "الإسكندرية", 31.2001, 29.9187, "Africa/Cairo", "egypt"),
        PrayerCity("khartoum", "الخرطوم", 15.5007, 32.5599, "Africa/Khartoum", "egypt"),
        PrayerCity("tripoli", "طرابلس (ليبيا)", 32.8872, 13.1913, "Africa/Tripoli", "egypt"),
        PrayerCity("tunis", "تونس", 36.8065, 10.1815, "Africa/Tunis", "karachi"),
        PrayerCity("algiers", "الجزائر", 36.7538, 3.0588, "Africa/Algiers", "mwl"),
        PrayerCity("casablanca", "الدار البيضاء", 33.5731, -7.5898, "Africa/Casablanca", "mwl"),
        PrayerCity("rabat", "الرباط", 34.0209, -6.8416, "Africa/Casablanca", "mwl"),
        PrayerCity("nouakchott", "نواكشوط", 18.0735, -15.9582, "Africa/Nouakchott", "mwl"),
        PrayerCity("istanbul", "إسطنبول", 41.0082, 28.9784, "Europe/Istanbul", "mwl"),
        PrayerCity("ankara", "أنقرة", 39.9334, 32.8597, "Europe/Istanbul", "mwl"),
        PrayerCity("karachi", "كراتشي", 24.8607, 67.0011, "Asia/Karachi", "karachi"),
        PrayerCity("islamabad", "إسلام آباد", 33.6844, 73.0479, "Asia/Karachi", "karachi"),
        PrayerCity("dhaka", "دكا", 23.8103, 90.4125, "Asia/Dhaka", "karachi"),
        PrayerCity("jakarta", "جاكرتا", -6.2088, 106.8456, "Asia/Jakarta", "mwl"),
        PrayerCity("kualalumpur", "كوالالمبور", 3.1390, 101.6869, "Asia/Kuala_Lumpur", "mwl"),
        PrayerCity("london", "لندن", 51.5074, -0.1278, "Europe/London", "mwl"),
        PrayerCity("paris", "باريس", 48.8566, 2.3522, "Europe/Paris", "mwl"),
        PrayerCity("berlin", "برلين", 52.5200, 13.4050, "Europe/Berlin", "mwl"),
        PrayerCity("newyork", "نيويورك", 40.7128, -74.0060, "America/New_York", "isna"),
        PrayerCity("chicago", "شيكاغو", 41.8781, -87.6298, "America/Chicago", "isna"),
        PrayerCity("losangeles", "لوس أنجلوس", 34.0522, -118.2437, "America/Los_Angeles", "isna"),
        PrayerCity("toronto", "تورنتو", 43.6532, -79.3832, "America/Toronto", "isna"),
        PrayerCity("sydney", "سيدني", -33.8688, 151.2093, "Australia/Sydney", "mwl")
    )
}

/** كل إعدادات الصلاة والأذان والتنبيهات. */
data class PrayerConfig(
    val locationMode: String = "gps",
    val hasLocation: Boolean = false,
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val placeName: String = "",
    val tzId: String = "",
    val methodId: String = "mwl",
    val asrHanafi: Boolean = false,
    val offsets: List<Int> = List(5) { 0 },
    val manualTimes: List<String> = List(5) { "" },
    val prayerEnabled: List<Boolean> = List(5) { true },
    val adhanEnabled: Boolean = true,
    val muezzinId: String = "mala",
    val preEnabled: Boolean = true,
    val preMinutes: Int = 10,
    val preSound: String = "birds",
    val iqamaEnabled: Boolean = true,
    val iqamaMinutes: Int = 10
)

object PrayerPrefs {
    private const val FILE = "athar_muslim_prefs"
    private const val P = "prayer_"

    private fun <T> parseList(raw: String?, size: Int, default: T, convert: (String) -> T?, sep: String): List<T> {
        val parts = raw?.split(sep) ?: emptyList()
        return List(size) { index -> parts.getOrNull(index)?.let(convert) ?: default }
    }

    fun load(context: Context): PrayerConfig {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val d = PrayerConfig()
        return try {
            PrayerConfig(
                locationMode = prefs.getString(P + "loc_mode", d.locationMode) ?: d.locationMode,
                hasLocation = prefs.getBoolean(P + "has_loc", d.hasLocation),
                lat = prefs.getString(P + "lat", null)?.toDoubleOrNull() ?: d.lat,
                lng = prefs.getString(P + "lng", null)?.toDoubleOrNull() ?: d.lng,
                placeName = prefs.getString(P + "place", d.placeName) ?: d.placeName,
                tzId = prefs.getString(P + "tz", d.tzId) ?: d.tzId,
                methodId = prefs.getString(P + "method", d.methodId) ?: d.methodId,
                asrHanafi = prefs.getBoolean(P + "asr_hanafi", d.asrHanafi),
                offsets = parseList(prefs.getString(P + "offsets", null), 5, 0, { it.toIntOrNull() }, ","),
                manualTimes = parseList(prefs.getString(P + "manual", null), 5, "", { it }, ","),
                prayerEnabled = parseList(prefs.getString(P + "enabled", null), 5, true, { it == "1" }, ","),
                adhanEnabled = prefs.getBoolean(P + "adhan", d.adhanEnabled),
                muezzinId = prefs.getString(P + "muezzin", d.muezzinId) ?: d.muezzinId,
                preEnabled = prefs.getBoolean(P + "pre", d.preEnabled),
                preMinutes = prefs.getInt(P + "pre_min", d.preMinutes).coerceIn(1, 60),
                preSound = prefs.getString(P + "pre_sound", d.preSound) ?: d.preSound,
                iqamaEnabled = prefs.getBoolean(P + "iqama", d.iqamaEnabled),
                iqamaMinutes = prefs.getInt(P + "iqama_min", d.iqamaMinutes).coerceIn(1, 60)
            )
        } catch (_: Exception) {
            d
        }
    }

    fun save(context: Context, c: PrayerConfig) {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        runCatching {
            prefs.edit()
                .putString(P + "loc_mode", c.locationMode)
                .putBoolean(P + "has_loc", c.hasLocation)
                .putString(P + "lat", c.lat.toString())
                .putString(P + "lng", c.lng.toString())
                .putString(P + "place", c.placeName)
                .putString(P + "tz", c.tzId)
                .putString(P + "method", c.methodId)
                .putBoolean(P + "asr_hanafi", c.asrHanafi)
                .putString(P + "offsets", c.offsets.joinToString(","))
                .putString(P + "manual", c.manualTimes.joinToString(","))
                .putString(P + "enabled", c.prayerEnabled.joinToString(",") { if (it) "1" else "0" })
                .putBoolean(P + "adhan", c.adhanEnabled)
                .putString(P + "muezzin", c.muezzinId)
                .putBoolean(P + "pre", c.preEnabled)
                .putInt(P + "pre_min", c.preMinutes)
                .putString(P + "pre_sound", c.preSound)
                .putBoolean(P + "iqama", c.iqamaEnabled)
                .putInt(P + "iqama_min", c.iqamaMinutes)
                .apply()
        }
    }
}

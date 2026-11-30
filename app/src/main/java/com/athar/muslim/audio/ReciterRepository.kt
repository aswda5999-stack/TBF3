package com.athar.muslim.audio

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** قارئ للقرآن كاملاً (ملف mp3 لكل سورة) من مصدر mp3quran.net الرسمي. */
data class AudioReciter(val id: Int, val name: String, val server: String) {
    fun urlOf(surah: Int): String = server + String.format(java.util.Locale.US, "%03d.mp3", surah)
}

/**
 * يجلب قائمة القرّاء من واجهة mp3quran.net (v3) ويختار أشهر 30 قارئاً برواية حفص (مرتل) لكامل القرآن.
 * تُحفظ القائمة محلياً لتعمل دون اتصال بعد أول جلب.
 */
object ReciterRepository {
    private const val API = "https://mp3quran.net/api/v3/reciters?language=ar"
    private const val MAX_AGE_MS = 7L * 24 * 3600 * 1000

    // الترتيب = أولوية الظهور (ماهر المعيقلي أولاً كقارئ افتراضي)، كل عنصر كلمات يجب أن تظهر في الاسم
    private val wanted: List<List<String>> = listOf(
        listOf("ماهر", "المعيقلي"),
        listOf("مشاري", "العفاسي"),
        listOf("عبدالباسط"),
        listOf("السديس"),
        listOf("سعود", "الشريم"),
        listOf("ياسر", "الدوسري"),
        listOf("سعد", "الغامدي"),
        listOf("الحصري"),
        listOf("المنشاوي"),
        listOf("ناصر", "القطامي"),
        listOf("علي", "الحذيفي"),
        listOf("احمد", "العجمي"),
        listOf("بصفر"),
        listOf("هاني", "الرفاعي"),
        listOf("محمد", "ايوب"),
        listOf("الشاطري"),
        listOf("فارس", "عباد"),
        listOf("ادريس", "ابكر"),
        listOf("خالد", "الجليل"),
        listOf("الطبلاوي"),
        listOf("عبدالله", "الجهني"),
        listOf("صلاح", "بوخاطر"),
        listOf("محمد", "جبريل"),
        listOf("توفيق", "الصايغ"),
        listOf("علي", "جابر"),
        listOf("صلاح", "الهاشم"),
        listOf("بندر", "بليلة"),
        listOf("خالد", "القحطاني"),
        listOf("كناكري"),
        listOf("عبدالرحمن", "العوسي"),
        listOf("ماهر", "الشعشاعي"),
        listOf("نبيل", "الرفاعي"),
        listOf("عبدالولي", "الاركاني"),
        listOf("سعد", "المقرن")
    )

    @Volatile
    private var memory: List<AudioReciter>? = null

    fun cachedInMemory(): List<AudioReciter>? = memory

    private fun normalize(text: String): String {
        val sb = StringBuilder()
        for (ch in text) {
            val code = ch.code
            if (code in 0x064B..0x065F || code == 0x0670 || code == 0x0640 || ch == ' ') continue
            sb.append(
                when (ch) {
                    'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                    'ة' -> 'ه'
                    'ى' -> 'ي'
                    else -> ch
                }
            )
        }
        return sb.toString()
    }

    private fun cacheFile(context: Context) = File(File(context.filesDir, "quran_audio"), "reciters.json")

    private fun pickMoshafServer(moshaf: JSONArray?): String? {
        if (moshaf == null) return null
        var fallback: String? = null
        for (i in 0 until moshaf.length()) {
            val m = moshaf.optJSONObject(i) ?: continue
            val server = m.optString("server", "")
            if (server.isBlank() || m.optInt("surah_total", 0) != 114) continue
            val name = m.optString("name", "")
            val normalized = normalize(name)
            val isHafs = normalized.contains("حفص")
            val isMurattal = normalized.contains("مرتل")
            val isMujawwad = normalized.contains("مجود")
            if (isHafs && isMurattal && !isMujawwad) return server
            if (isHafs && !isMujawwad && fallback == null) fallback = server
        }
        return fallback
    }

    private fun select(root: JSONObject): List<AudioReciter> {
        val reciters = root.optJSONArray("reciters") ?: return emptyList()
        val prepared = mutableListOf<Triple<Int, String, String>>() // id, name, server
        for (i in 0 until reciters.length()) {
            val obj = reciters.optJSONObject(i) ?: continue
            val server = pickMoshafServer(obj.optJSONArray("moshaf")) ?: continue
            prepared.add(Triple(obj.optInt("id"), obj.optString("name", ""), server))
        }
        val result = mutableListOf<AudioReciter>()
        val usedIds = HashSet<Int>()
        for (tokens in wanted) {
            if (result.size >= 30) break
            val normalizedTokens = tokens.map { normalize(it) }
            val match = prepared.firstOrNull { (id, name, _) ->
                !usedIds.contains(id) && normalizedTokens.all { normalize(name).contains(it) }
            } ?: continue
            usedIds.add(match.first)
            result.add(AudioReciter(match.first, match.second.trim(), match.third))
        }
        return result
    }

    private fun toJson(list: List<AudioReciter>): String {
        val array = JSONArray()
        list.forEach { r ->
            array.put(JSONObject().put("id", r.id).put("name", r.name).put("server", r.server))
        }
        return JSONObject().put("saved", System.currentTimeMillis()).put("list", array).toString()
    }

    private fun readCache(context: Context, ignoreAge: Boolean): List<AudioReciter>? {
        return try {
            val file = cacheFile(context)
            if (!file.exists()) return null
            val root = JSONObject(file.readText())
            if (!ignoreAge && System.currentTimeMillis() - root.optLong("saved", 0L) > MAX_AGE_MS) return null
            val array = root.optJSONArray("list") ?: return null
            val result = mutableListOf<AudioReciter>()
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val server = o.optString("server", "")
                if (server.isNotBlank()) result.add(AudioReciter(o.optInt("id"), o.optString("name", ""), server))
            }
            if (result.isEmpty()) null else result
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchRemote(): List<AudioReciter>? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 25000
                setRequestProperty("Accept", "application/json")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val raw = connection.inputStream.bufferedReader().use { it.readText() }
            val list = select(JSONObject(raw))
            if (list.isEmpty()) null else list
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    /** يُستدعى من خيط الخلفية. يعيد null عند الفشل التام (يُعرض «هذا القسم قيد التطوير»). */
    fun load(context: Context): List<AudioReciter>? {
        memory?.let { return it }
        readCache(context, ignoreAge = false)?.let {
            memory = it
            return it
        }
        val remote = fetchRemote()
        if (remote != null) {
            runCatching {
                val file = cacheFile(context)
                file.parentFile?.mkdirs()
                file.writeText(toJson(remote))
            }
            memory = remote
            return remote
        }
        val stale = readCache(context, ignoreAge = true)
        if (stale != null) memory = stale
        return stale
    }
}

package com.athar.muslim.data

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** نتيجة تنزيل: نجاح، أو فشل مع تحديد هل السبب انقطاع الاتصال. */
data class StoreResult(val ok: Boolean, val offline: Boolean)

/** سطر في فهرس البحث (آية واحدة). */
class SearchEntry(
    val surah: Int,
    val ayah: Int,
    val page: Int,
    val text: String,
    val norm: String,
    val skeleton: String
)

private class UthmaniData(
    val pages: Map<Int, List<PageAyah>>,
    val entries: List<SearchEntry>
)

/**
 * المصحف كاملاً للعمل دون إنترنت والبحث بالكلمات: نص عثماني + تجويد + التفسير الميسر.
 * يُنزَّل كل جزء مرة واحدة ويُحفظ.
 */
object QuranFullStore {
    private const val API = "https://api.alquran.cloud/v1/quran/"
    const val ED_TEXT = "quran-uthmani"
    const val ED_TAJWEED = "quran-tajweed"
    const val ED_TAFSIR = "ar.muyassar"
    private const val MIN_BYTES = 100_000L

    @Volatile private var uthmani: UthmaniData? = null
    @Volatile private var tajweedMap: Map<Int, String>? = null
    @Volatile private var tafsirMap: Map<Int, String>? = null

    private fun file(context: Context, edition: String) =
        File(File(context.filesDir, "quran_full"), "$edition.json")

    fun isDownloaded(context: Context, edition: String): Boolean {
        val f = file(context, edition)
        return f.exists() && f.length() > MIN_BYTES
    }

    fun isFullyDownloaded(context: Context): Boolean =
        isDownloaded(context, ED_TEXT) && isDownloaded(context, ED_TAJWEED) && isDownloaded(context, ED_TAFSIR)

    /** ينزّل نسخة كاملة (بلا تكرار إن كانت موجودة). يُستدعى من خيط الخلفية. */
    fun download(context: Context, edition: String): StoreResult {
        if (isDownloaded(context, edition)) return StoreResult(true, false)
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(API + edition).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 60000
                setRequestProperty("Accept", "application/json")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return StoreResult(false, false)
            val raw = connection.inputStream.bufferedReader().use { it.readText() }
            val target = file(context, edition)
            target.parentFile?.mkdirs()
            val temp = File(target.parentFile, target.name + ".part")
            temp.writeText(raw)
            // نتحقق أن الملف صالح قبل اعتماده
            JSONObject(raw).optJSONObject("data")?.optJSONArray("surahs") ?: run {
                temp.delete()
                return StoreResult(false, false)
            }
            if (temp.length() > MIN_BYTES && temp.renameTo(target)) {
                invalidate()
                StoreResult(true, false)
            } else {
                temp.delete()
                StoreResult(false, false)
            }
        } catch (_: java.io.IOException) {
            StoreResult(false, true)
        } catch (_: Exception) {
            StoreResult(false, false)
        } finally {
            connection?.disconnect()
        }
    }

    fun invalidate() {
        uthmani = null
        tajweedMap = null
        tafsirMap = null
    }

    // ===== التطبيع للبحث =====

    fun normalize(text: String): String {
        val sb = StringBuilder()
        for (ch in text) {
            val c = ch.code
            if (c in 0x064B..0x065F || c == 0x0670 || c == 0x0640 || c in 0x06D6..0x06ED) continue
            when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                'ى' -> sb.append('ي')
                'ة' -> sb.append('ه')
                'ؤ' -> sb.append('و')
                'ئ' -> sb.append('ي')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /** هيكل الكلمة: بدون حروف المد واللين والمسافات، لمطابقة الإملاء العثماني مع الكتابة العادية. */
    fun skeleton(normalized: String): String =
        normalized.filter { it != 'ا' && it != 'و' && it != 'ي' && it != 'ء' && it != ' ' }

    private fun stripBasmala(text: String): String {
        val words = text.split(" ").filter { it.isNotBlank() }
        if (words.size > 4 && normalize(words[0]).startsWith("بسم")) {
            return words.drop(4).joinToString(" ")
        }
        return text
    }

    @Synchronized
    private fun loadUthmani(context: Context): UthmaniData? {
        uthmani?.let { return it }
        if (!isDownloaded(context, ED_TEXT)) return null
        return try {
            val root = JSONObject(file(context, ED_TEXT).readText())
            val surahs = root.optJSONObject("data")?.optJSONArray("surahs") ?: return null
            val pages = HashMap<Int, MutableList<PageAyah>>()
            val entries = ArrayList<SearchEntry>(6300)
            for (i in 0 until surahs.length()) {
                val surah = surahs.optJSONObject(i) ?: continue
                val surahNumber = surah.optInt("number", 0)
                val ayahs = surah.optJSONArray("ayahs") ?: continue
                for (j in 0 until ayahs.length()) {
                    val a = ayahs.optJSONObject(j) ?: continue
                    val number = a.optInt("numberInSurah", 0)
                    var text = a.optString("text", "").trim()
                    val page = a.optInt("page", 0)
                    if (surahNumber == 0 || number == 0 || page == 0 || text.isBlank()) continue
                    if (number == 1 && surahNumber != 1 && surahNumber != 9) text = stripBasmala(text)
                    val ayah = PageAyah(surahNumber, number, text, a.optInt("juz", 0))
                    pages.getOrPut(page) { mutableListOf() }.add(ayah)
                    val norm = normalize(text)
                    entries.add(SearchEntry(surahNumber, number, page, text, norm, skeleton(norm)))
                }
            }
            val data = UthmaniData(pages, entries)
            uthmani = data
            data
        } catch (_: Exception) {
            null
        }
    }

    fun pageAyahs(context: Context, page: Int): List<PageAyah>? = loadUthmani(context)?.pages?.get(page)

    fun searchIndex(context: Context): List<SearchEntry>? = loadUthmani(context)?.entries

    private fun loadTextMap(context: Context, edition: String): Map<Int, String>? {
        if (!isDownloaded(context, edition)) return null
        return try {
            val root = JSONObject(file(context, edition).readText())
            val surahs = root.optJSONObject("data")?.optJSONArray("surahs") ?: return null
            val result = HashMap<Int, String>(6400)
            for (i in 0 until surahs.length()) {
                val surah = surahs.optJSONObject(i) ?: continue
                val surahNumber = surah.optInt("number", 0)
                val ayahs = surah.optJSONArray("ayahs") ?: continue
                for (j in 0 until ayahs.length()) {
                    val a = ayahs.optJSONObject(j) ?: continue
                    val number = a.optInt("numberInSurah", 0)
                    val text = a.optString("text", "")
                    if (surahNumber > 0 && number > 0 && text.isNotBlank()) result[surahNumber * 1000 + number] = text
                }
            }
            result
        } catch (_: Exception) {
            null
        }
    }

    @Synchronized
    fun tajweedRaw(context: Context): Map<Int, String>? {
        tajweedMap?.let { return it }
        val map = loadTextMap(context, ED_TAJWEED)
        tajweedMap = map
        return map
    }

    @Synchronized
    fun tafsir(context: Context): Map<Int, String>? {
        tafsirMap?.let { return it }
        val map = loadTextMap(context, ED_TAFSIR)
        tafsirMap = map
        return map
    }
}

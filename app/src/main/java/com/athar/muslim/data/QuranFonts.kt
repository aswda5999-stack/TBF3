package com.athar.muslim.data

import android.content.Context
import android.graphics.Typeface
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** خط للقرآن الكريم يُنزَّل مرة واحدة ويُحفظ. */
data class QuranFont(
    val id: String,
    val name: String,
    val note: String,
    val fileName: String,
    val urls: List<String>
)

object QuranFonts {
    private const val RAW = "https://raw.githubusercontent.com/google/fonts/main/ofl/"
    private const val CDN = "https://cdn.jsdelivr.net/gh/google/fonts@main/ofl/"
    private const val HAFS_URL =
        "https://cdn.jsdelivr.net/gh/thetruetruth/quran-data-kfgqpc@main/hafs/font/hafs.18.ttf"
    private const val MIN_BYTES = 30_000L

    const val DEFAULT_ID = "scheherazade"
    const val SAMPLE = "بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ"

    private fun open(family: String, file: String): List<String> {
        val encoded = URLEncoder.encode(file, "UTF-8").replace("+", "%20")
        return listOf(RAW + family + "/" + encoded, CDN + family + "/" + encoded)
    }

    val all: List<QuranFont> = listOf(
        QuranFont(
            "scheherazade", "شهرزاد الجديد", "واسع وواضح جداً — الأنسب للقراءة",
            "scheherazade_medium.ttf", open("scheherazadenew", "ScheherazadeNew-Medium.ttf")
        ),
        QuranFont(
            "scheherazade_bold", "شهرزاد الجديد (عريض)", "أوضح وأثقل للشاشات الصغيرة",
            "scheherazade_bold.ttf", open("scheherazadenew", "ScheherazadeNew-Bold.ttf")
        ),
        QuranFont(
            "amiri", "الأميري القرآني", "خط مصحف تقليدي أنيق",
            "amiri_quran.ttf", open("amiriquran", "AmiriQuran-Regular.ttf")
        ),
        QuranFont(
            "naskh", "نسخ نوتو", "نسخ حديث بسيط ومريح",
            "noto_naskh.ttf", open("notonaskharabic", "NotoNaskhArabic[wght].ttf")
        ),
        QuranFont(
            "lateef", "لطيف", "خط ناعم متوازن",
            "lateef_medium.ttf", open("lateef", "Lateef-Medium.ttf")
        ),
        QuranFont(
            "hafs", "حفص — مجمع الملك فهد", "الرسم العثماني الأصيل",
            "hafs18.ttf", listOf(HAFS_URL)
        )
    )

    fun find(id: String): QuranFont = all.firstOrNull { it.id == id } ?: all.first()

    private fun file(context: Context, font: QuranFont) = File(File(context.filesDir, "fonts"), font.fileName)

    fun isDownloaded(context: Context, id: String): Boolean {
        val f = file(context, find(id))
        return f.exists() && f.length() > MIN_BYTES
    }

    fun loadCached(context: Context, id: String): Typeface? {
        return try {
            val f = file(context, find(id))
            if (f.exists() && f.length() > MIN_BYTES) Typeface.createFromFile(f) else null
        } catch (_: Exception) {
            null
        }
    }

    /** ينزّل الخط مرة واحدة. يُستدعى من خيط الخلفية. */
    fun download(context: Context, id: String): Typeface? {
        val font = find(id)
        val target = file(context, font)
        for (url in font.urls) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 12000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                }
                if (connection.responseCode != HttpURLConnection.HTTP_OK) continue
                val bytes = connection.inputStream.use { it.readBytes() }
                if (bytes.size < MIN_BYTES) continue
                target.parentFile?.mkdirs()
                target.writeBytes(bytes)
                val typeface = loadCached(context, id)
                if (typeface != null) return typeface
                target.delete()
            } catch (_: Exception) {
                // نجرّب الرابط التالي
            } finally {
                connection?.disconnect()
            }
        }
        return null
    }
}

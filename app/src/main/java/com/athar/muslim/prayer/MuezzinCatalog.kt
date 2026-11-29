package com.athar.muslim.prayer

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** مؤذن: ملف الأذان العادي وملف أذان الفجر (اختياري، فيه «الصلاة خير من النوم»). */
data class Muezzin(
    val id: String,
    val name: String,
    val place: String,
    val files: List<String>,
    val fajrFiles: List<String> = emptyList()
)

/**
 * 15 مؤذناً من مستودع Kiwifu/adhan-mp3 المفتوح (مجاني للتطبيقات الإسلامية).
 * يُنزَّل الصوت مرة واحدة فقط ثم يُحفظ ويعمل دون اتصال.
 */
object MuezzinCatalog {
    private const val CDN = "https://cdn.jsdelivr.net/gh/Kiwifu/adhan-mp3@main/"
    private const val RAW = "https://raw.githubusercontent.com/Kiwifu/adhan-mp3/main/"
    private const val MIN_BYTES = 20_000L

    val all: List<Muezzin> = listOf(
        Muezzin(
            "mala", "علي بن أحمد ملا", "الحرم المكي",
            listOf("Ali_Ibn_Ahmad_Mala_1_-_Al_Haram_Al_Maki_(علي_بن_أحمد_ملا_-_الحرم_المكي).mp3"),
            listOf("Adhan_Fajr_Al_Haram_Al_Maki_(أذان_الفجر_الحرم_المكي).mp3")
        ),
        Muezzin(
            "madani", "أذان الحرم المدني", "المدينة المنورة",
            listOf("Adhan_Al_Haram_Al_Madani_-_Al_Madinah_1_(أذان_الحرم_المدني_-_المدينة_المنورة).mp3"),
            listOf("Adhan_Fajr_Al_Haram_Al_Madani_(أذان_الفجر_الحرم_المدني).mp3")
        ),
        Muezzin(
            "afasy", "مشاري راشد العفاسي", "الكويت",
            listOf(
                "Mishary_Rashid_Alafasy_1_-_Kuwait_(مشاري_راشد_العفاسي_-_الكويت).mp3",
                "Mishary_Rashid_Alafasy_(مشاري_راشد_العفاسي).mp3"
            )
        ),
        Muezzin(
            "basit", "عبدالباسط عبدالصمد", "مصر",
            listOf("Abdulbasit_Abdusamad_1_-_Egypt_(عبد_الباسط_عبد_الصمد_-_مصر).mp3"),
            listOf("Abdulbasit_Abdusamad_6_-_Fajr_Egypt_(عبد_الباسط_عبد_الصمد_-_فجر_مصر).mp3")
        ),
        Muezzin(
            "aqsa", "أذان المسجد الأقصى", "القدس",
            listOf("Adhan_Al_Aqsa_-_Jerusalem_(أذان_المسجد_الأقصى_-_القدس).mp3")
        ),
        Muezzin(
            "shuaisha", "أبو العينين شعيشع", "القاهرة",
            listOf("Abul_Ainain_Shuaisha_-_Cairo_(أبو_العينين_شعيشع_-_القاهرة).mp3")
        ),
        Muezzin(
            "nuinaa", "أحمد نعينع", "مصر",
            listOf("Ahmed_Nuinaa_1_-_Egypt_(أحمد_نعينع_-_مصر).mp3")
        ),
        Muezzin(
            "amadi", "أحمد العمادي", "قطر",
            listOf("Ahmad_Al_Amade_1_-_Qatar_(أحمد_العمادي_-_قطر).mp3")
        ),
        Muezzin(
            "trablsy", "أحمد الطرابلسي", "الكويت",
            listOf("Ahmd_At-Trablsy_1_(أحمد_الطرابلسي).mp3"),
            listOf("Ahmd_At-Trablsy_-_Fajr_Kuwait_(أحمد_الطرابلسي_-_فجر_الكويت).mp3")
        ),
        Muezzin(
            "kuwait", "أذان الكويت", "الكويت",
            listOf("Adhan_Kuwait_(أذان_الكويت).mp3"),
            listOf("Adhan_Fajr_Kuwait_1_(أذان_الفجر_الكويت).mp3")
        ),
        Muezzin(
            "rajhi", "أذان مسجد الراجحي", "السعودية",
            listOf("Adhan_Masjid_Al_Rajehe_Saudi_Arabia_1_(أذان_مسجد_الراجحي_السعودية).mp3")
        ),
        Muezzin(
            "dubai", "أذان دبي", "الإمارات",
            listOf("Adhan_Dubai_UAE_(أذان_دبي_الإمارات).mp3")
        ),
        Muezzin(
            "riyadh", "أذان الرياض", "السعودية",
            listOf("Adhan_Riyadh_Saudi_Arabia_(أذان_الرياض_السعودية).mp3")
        ),
        Muezzin(
            "mejlad", "أحمد نواف المجلد", "الكويت",
            listOf("Ahmad_Nawaf_Al_Mejlad_1_(أحمد_نواف_المجلد).mp3"),
            listOf("Ahmad_Nawaf_Al_Mejlad_2_-_Fajr_(أحمد_نواف_المجلد_-_الفجر).mp3")
        ),
        Muezzin(
            "surehi", "عبدالمجيد السريحي", "الحرم المكي",
            listOf("Abdul_Majid_Al_Surehi_1_(عبدالمجيد_السريحي).mp3")
        )
    )

    fun find(id: String): Muezzin = all.firstOrNull { it.id == id } ?: all.first()

    private fun dir(context: Context) = File(context.filesDir, "adhan")

    private fun regularFile(context: Context, m: Muezzin) = File(dir(context), m.id + ".mp3")

    private fun fajrFile(context: Context, m: Muezzin) = File(dir(context), m.id + "_fajr.mp3")

    private fun valid(file: File) = file.exists() && file.length() > MIN_BYTES

    fun isDownloaded(context: Context, id: String): Boolean = valid(regularFile(context, find(id)))

    /** الملف المحلي المناسب للصلاة (الفجر يستخدم نسخة الفجر إن وُجدت)، أو null إن لم يُنزَّل. */
    fun localFileFor(context: Context, id: String, isFajr: Boolean): File? {
        val m = find(id)
        if (isFajr) {
            val fajr = fajrFile(context, m)
            if (valid(fajr)) return fajr
        }
        val regular = regularFile(context, m)
        return if (valid(regular)) regular else null
    }

    private fun downloadOne(names: List<String>, target: File): Boolean {
        for (name in names) {
            val encoded = URLEncoder.encode(name, "UTF-8").replace("+", "%20")
            for (base in listOf(CDN, RAW)) {
                var connection: HttpURLConnection? = null
                try {
                    connection = (URL(base + encoded).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 12000
                        readTimeout = 30000
                        instanceFollowRedirects = true
                    }
                    if (connection.responseCode != HttpURLConnection.HTTP_OK) continue
                    target.parentFile?.mkdirs()
                    val temp = File(target.parentFile, target.name + ".part")
                    connection.inputStream.use { input ->
                        temp.outputStream().use { output -> input.copyTo(output) }
                    }
                    if (temp.length() > MIN_BYTES && temp.renameTo(target)) return true
                    temp.delete()
                } catch (_: Exception) {
                    // نجرّب الرابط التالي
                } finally {
                    connection?.disconnect()
                }
            }
        }
        return false
    }

    /** ينزّل المؤذن (والفجر إن وُجد) مرة واحدة. يُستدعى من خيط الخلفية. */
    fun download(context: Context, id: String): Boolean {
        val m = find(id)
        val regularOk = valid(regularFile(context, m)) || downloadOne(m.files, regularFile(context, m))
        if (m.fajrFiles.isNotEmpty() && !valid(fajrFile(context, m))) {
            downloadOne(m.fajrFiles, fajrFile(context, m))
        }
        return regularOk
    }
}

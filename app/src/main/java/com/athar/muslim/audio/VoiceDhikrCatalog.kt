package com.athar.muslim.audio

import android.content.Context
import java.util.Calendar

/** ذكر صوتي: تلاوة آية أو آيات من القرآن الكريم يقرأها الشيخ المختار. */
data class DhikrClip(
    val id: String,
    val title: String,
    val verse: String,
    val surah: Int,
    val fromAyah: Int,
    val toAyah: Int
)

object VoiceDhikrCatalog {
    val general: List<DhikrClip> = listOf(
        DhikrClip("tasbih", "سبحان الله", "فَسُبْحَانَ اللَّهِ حِينَ تُمْسُونَ وَحِينَ تُصْبِحُونَ", 30, 17, 17),
        DhikrClip("hamd", "الحمد لله", "الْحَمْدُ لِلَّهِ رَبِّ الْعَالَمِينَ", 1, 2, 2),
        DhikrClip("tahleel", "لا إله إلا الله", "فَاعْلَمْ أَنَّهُ لَا إِلَٰهَ إِلَّا اللَّهُ", 47, 19, 19),
        DhikrClip("takbir", "الله أكبر", "وَلَذِكْرُ اللَّهِ أَكْبَرُ", 29, 45, 45),
        DhikrClip("istighfar", "أستغفر الله", "وَاسْتَغْفِرِ اللَّهَ ۖ إِنَّ اللَّهَ كَانَ غَفُورًا رَحِيمًا", 4, 106, 106),
        DhikrClip(
            "salawat", "اللهم صلِّ وسلِّم على نبينا محمد",
            "إِنَّ اللَّهَ وَمَلَائِكَتَهُ يُصَلُّونَ عَلَى النَّبِيِّ ۚ يَا أَيُّهَا الَّذِينَ آمَنُوا صَلُّوا عَلَيْهِ وَسَلِّمُوا تَسْلِيمًا",
            33, 56, 56
        ),
        DhikrClip("hawqala", "لا حول ولا قوة إلا بالله", "مَا شَاءَ اللَّهُ لَا قُوَّةَ إِلَّا بِاللَّهِ", 18, 39, 39),
        DhikrClip("hasbala", "حسبنا الله ونعم الوكيل", "حَسْبُنَا اللَّهُ وَنِعْمَ الْوَكِيلُ", 3, 173, 173),
        DhikrClip("tranquil", "اطمئنان القلوب", "أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ", 13, 28, 28),
        DhikrClip("remember", "اذكروني أذكركم", "فَاذْكُرُونِي أَذْكُرْكُمْ وَاشْكُرُوا لِي وَلَا تَكْفُرُونِ", 2, 152, 152),
        DhikrClip(
            "dunya", "ربنا آتنا في الدنيا حسنة",
            "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ", 2, 201, 201
        ),
        DhikrClip("yunus", "لا إله إلا أنت سبحانك", "لَا إِلَٰهَ إِلَّا أَنتَ سُبْحَانَكَ إِنِّي كُنتُ مِنَ الظَّالِمِينَ", 21, 87, 87),
        DhikrClip("ghafara", "رب اغفر وارحم", "وَقُل رَّبِّ اغْفِرْ وَارْحَمْ وَأَنتَ خَيْرُ الرَّاحِمِينَ", 23, 118, 118),
        DhikrClip("sharh", "رب اشرح لي صدري", "رَبِّ اشْرَحْ لِي صَدْرِي وَيَسِّرْ لِي أَمْرِي", 20, 25, 26),
        DhikrClip("kursi", "آية الكرسي", "اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ", 2, 255, 255),
        DhikrClip("ikhlas", "سورة الإخلاص", "قُلْ هُوَ اللَّهُ أَحَدٌ", 112, 1, 4),
        DhikrClip("falaq", "سورة الفلق", "قُلْ أَعُوذُ بِرَبِّ الْفَلَقِ", 113, 1, 5),
        DhikrClip("nas", "سورة الناس", "قُلْ أَعُوذُ بِرَبِّ النَّاسِ", 114, 1, 6)
    )

    val friday: List<DhikrClip> = listOf(
        DhikrClip(
            "f_salawat", "جمعة مباركة • أكثروا من الصلاة على النبي ﷺ",
            "إِنَّ اللَّهَ وَمَلَائِكَتَهُ يُصَلُّونَ عَلَى النَّبِيِّ", 33, 56, 56
        ),
        DhikrClip(
            "f_kahf", "جمعة مباركة • أوائل سورة الكهف",
            "الْحَمْدُ لِلَّهِ الَّذِي أَنزَلَ عَلَىٰ عَبْدِهِ الْكِتَابَ", 18, 1, 10
        ),
        DhikrClip(
            "f_call", "جمعة مباركة • فاسعوا إلى ذكر الله",
            "إِذَا نُودِيَ لِلصَّلَاةِ مِن يَوْمِ الْجُمُعَةِ فَاسْعَوْا إِلَىٰ ذِكْرِ اللَّهِ", 62, 9, 9
        ),
        DhikrClip(
            "f_kahf_end", "جمعة مباركة • خواتيم سورة الكهف",
            "قُلْ إِنَّمَا أَنَا بَشَرٌ مِّثْلُكُمْ يُوحَىٰ إِلَيَّ أَنَّمَا إِلَٰهُكُمْ إِلَٰهٌ وَاحِدٌ", 18, 101, 110
        ),
        DhikrClip(
            "f_dua", "جمعة مباركة • ساعة الإجابة",
            "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً", 2, 201, 201
        )
    )

    val ramadan: List<DhikrClip> = listOf(
        DhikrClip("r_quran", "رمضان كريم • شهر القرآن", "شَهْرُ رَمَضَانَ الَّذِي أُنزِلَ فِيهِ الْقُرْآنُ", 2, 185, 185),
        DhikrClip("r_near", "رمضان كريم • إني قريب", "وَإِذَا سَأَلَكَ عِبَادِي عَنِّي فَإِنِّي قَرِيبٌ", 2, 186, 186),
        DhikrClip(
            "r_fast", "رمضان كريم • كُتب عليكم الصيام",
            "يَا أَيُّهَا الَّذِينَ آمَنُوا كُتِبَ عَلَيْكُمُ الصِّيَامُ لَعَلَّكُمْ تَتَّقُونَ", 2, 183, 183
        ),
        DhikrClip("r_qadr", "رمضان كريم • ليلة القدر", "إِنَّا أَنزَلْنَاهُ فِي لَيْلَةِ الْقَدْرِ", 97, 1, 5),
        DhikrClip(
            "r_forgive", "رمضان كريم • سارعوا إلى المغفرة",
            "وَسَارِعُوا إِلَىٰ مَغْفِرَةٍ مِّن رَّبِّكُمْ وَجَنَّةٍ عَرْضُهَا السَّمَاوَاتُ وَالْأَرْضُ", 3, 133, 133
        )
    )

    fun all(): List<DhikrClip> = general + friday + ramadan

    fun find(id: String): DhikrClip? = all().firstOrNull { it.id == id }

    fun isFriday(): Boolean = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY

    /** شهر رمضان بالتقويم الهجري (أم القرى). */
    fun isRamadan(): Boolean {
        return try {
            val cal = android.icu.util.IslamicCalendar()
            cal.calculationType = android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
            cal.get(android.icu.util.Calendar.MONTH) == 8
        } catch (_: Throwable) {
            false
        }
    }

    /** قائمة التناوب: الأذكار العامة بالترتيب، تتخللها أذكار الجمعة ورمضان في أيامها. */
    fun pool(cfg: VoiceDhikrConfig): List<DhikrClip> {
        val special = mutableListOf<DhikrClip>()
        if (cfg.fridayEnabled && isFriday()) special.addAll(friday)
        if (cfg.ramadanEnabled && isRamadan()) special.addAll(ramadan)
        if (special.isEmpty()) return general
        val result = mutableListOf<DhikrClip>()
        general.forEachIndexed { index, clip ->
            result.add(clip)
            if (index % 2 == 1) result.add(special[(index / 2) % special.size])
        }
        return result
    }

    /** الذكر التالي في التناوب (يتقدّم المؤشر المحفوظ). */
    fun pickNext(context: Context, cfg: VoiceDhikrConfig): DhikrClip {
        val pool = pool(cfg)
        val index = VoiceDhikrPrefs.advanceIndex(context)
        return pool[index % pool.size]
    }

    fun totalAyahs(): Int = all().sumOf { it.toAyah - it.fromAyah + 1 }

    fun cachedAyahs(context: Context, folder: String): Int {
        var count = 0
        all().forEach { clip ->
            for (ayah in clip.fromAyah..clip.toAyah) {
                if (AyahAudioPlayer.isCached(context, folder, clip.surah, ayah)) count++
            }
        }
        return count
    }

    /** ينزّل كل ملفات الأذكار للقارئ المختار. يُستدعى من خيط الخلفية. */
    fun prefetchAll(context: Context, folder: String, onProgress: (Int, Int) -> Unit): Boolean {
        val total = totalAyahs()
        var done = 0
        var allOk = true
        all().forEach { clip ->
            for (ayah in clip.fromAyah..clip.toAyah) {
                val file = AyahAudioPlayer.ensureFile(context, folder, clip.surah, ayah)
                if (file == null) allOk = false
                done++
                onProgress(done, total)
            }
        }
        return allOk
    }
}

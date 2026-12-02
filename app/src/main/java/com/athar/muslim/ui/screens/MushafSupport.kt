package com.athar.muslim.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.athar.muslim.data.PageAyah
import com.athar.muslim.data.QuranPageRepository
import com.athar.muslim.data.TajweedRun
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val MUSHAF_PREFS = "athar_muslim_prefs"
internal const val MK_LAST_PAGE = "mushaf_last_page"
internal const val MK_LAST_SURAH = "mushaf_last_surah"
internal const val MK_NIGHT = "mushaf_night"
internal const val MK_FONT_SP = "mushaf_font_sp"
internal const val MK_TAJWEED = "mushaf_tajweed"
internal const val MK_LIST_MODE = "mushaf_list_mode"
internal const val MK_RECITER = "mushaf_reciter"
internal const val MK_SCROLL_SPEED = "mushaf_scroll_speed"
internal const val MK_FONT_ID = "mushaf_font_id"
internal const val MK_LINE_SPACING = "mushaf_line_spacing"
internal const val MK_BG = "mushaf_bg"
internal const val MK_KEEP_SCREEN = "mushaf_keep_screen"
internal const val MK_CONTINUOUS = "mushaf_continuous_read"
internal const val MK_SHOW_HEADER = "mushaf_show_header"
internal const val MUSHAF_BASMALA = "بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ"
internal const val MUSHAF_FAVORITE_BASE = 90_000_000
internal const val MUSHAF_AYAH_TAG = "ayah"

internal fun toArabicDigits(number: Int): String {
    val builder = StringBuilder()
    number.toString().forEach { ch ->
        builder.append(if (ch in '0'..'9') ('\u0660' + (ch - '0')) else ch)
    }
    return builder.toString()
}

/** ألوان صفحة المصحف. */
internal class ReaderStyle(val paper: Color, val ink: Color, val accent: Color, val night: Boolean)

internal fun readerStyle(night: Boolean, background: String): ReaderStyle {
    if (night) return ReaderStyle(Color(0xFF0B1420), Color(0xFFEDE7D6), Color(0xFFD4AF37), true)
    val paper = when (background) {
        "white" -> Color(0xFFFFFFFF)
        "sepia" -> Color(0xFFF3E7CC)
        else -> Color(0xFFFBF6E9)
    }
    return ReaderStyle(paper, Color(0xFF1A1A1A), Color(0xFF8B6914), false)
}

// ===================== التجويد =====================

internal class TajweedLegendItem(val title: String, val description: String, val code: Char)

internal val TAJWEED_LEGEND: List<TajweedLegendItem> = listOf(
    TajweedLegendItem("ما لا يُنطق", "همزة الوصل والحرف الساكن واللام الشمسية", 'h'),
    TajweedLegendItem("المد الطبيعي", "مدّ حركتين", 'n'),
    TajweedLegendItem("المد الجائز", "مدّ ٢ أو ٤ أو ٦ حركات", 'p'),
    TajweedLegendItem("المد الواجب", "مدّ ٤ إلى ٥ حركات", 'o'),
    TajweedLegendItem("المد اللازم", "مدّ ٦ حركات", 'm'),
    TajweedLegendItem("القلقلة", "حروف قطب جد", 'q'),
    TajweedLegendItem("الإخفاء", "نون ساكنة أو تنوين عند حروف الإخفاء", 'f'),
    TajweedLegendItem("الإخفاء الشفوي", "ميم ساكنة قبل الباء", 'c'),
    TajweedLegendItem("الإقلاب", "قلب النون الساكنة ميماً قبل الباء", 'w'),
    TajweedLegendItem("الإدغام بغنة", "حروف (ينمو) مع الغنة", 'i'),
    TajweedLegendItem("الإدغام بغير غنة", "اللام والراء", 'u'),
    TajweedLegendItem("الغنة", "غنة النون والميم المشددتين (حركتان)", 'g'),
    TajweedLegendItem("إدغام المتجانسين والمتقاربين", "التقاء حرفين متماثلين أو متقاربين", 'd')
)

internal fun tajweedColor(code: Char, night: Boolean): Color? = when (code) {
    'h', 's', 'l' -> if (night) Color(0xFF8E8E8E) else Color(0xFF9A9A9A)
    'n' -> if (night) Color(0xFF7FA6FF) else Color(0xFF3F6FEF)
    'p' -> if (night) Color(0xFF93A0FF) else Color(0xFF4050FF)
    'm' -> if (night) Color(0xFF7683FF) else Color(0xFF1B2BC9)
    'o' -> if (night) Color(0xFF6FA0FF) else Color(0xFF2C55D6)
    'q' -> Color(0xFFE0121C)
    'c' -> Color(0xFFD500B7)
    'f' -> Color(0xFFA100B5)
    'w' -> Color(0xFF45A800)
    'i' -> Color(0xFF12A8EA)
    'a', 'u' -> Color(0xFF169200)
    'd', 'b' -> if (night) Color(0xFFB4B4B4) else Color(0xFF8A8A8A)
    'g' -> Color(0xFFFF7E1E)
    else -> null
}

// ===================== بناء نص الصفحة =====================

internal class MarkerSpec(val id: String, val number: Int)

internal sealed interface PageBlock {
    data class Header(val surahNumber: Int) : PageBlock
    data object Basmala : PageBlock
    class Body(val text: AnnotatedString, val markers: List<MarkerSpec>) : PageBlock
    class Single(val ayah: PageAyah, val text: AnnotatedString, val markers: List<MarkerSpec>) : PageBlock
}

private fun AnnotatedString.Builder.appendAyah(
    ayah: PageAyah,
    runs: List<TajweedRun>?,
    night: Boolean,
    highlight: Color?,
    markers: MutableList<MarkerSpec>
) {
    val start = length
    if (runs != null) {
        runs.forEach { run ->
            val color = run.code?.let { tajweedColor(it, night) }
            if (color != null) {
                pushStyle(SpanStyle(color = color))
                append(run.text)
                pop()
            } else {
                append(run.text)
            }
        }
    } else {
        append(ayah.text)
    }
    append(" ")
    // رقم الآية: علامة مرسومة (دائرة + رقم) بدل رمز الخط، فلا يظهر الرقم مرتين
    val id = "m" + ayah.key
    appendInlineContent(id, "﴿" + ayah.numberInSurah + "﴾")
    markers.add(MarkerSpec(id, ayah.numberInSurah))
    val end = length
    addStringAnnotation(MUSHAF_AYAH_TAG, ayah.key.toString(), start, end)
    if (highlight != null) addStyle(SpanStyle(background = highlight), start, end)
    append(" ")
}

internal fun buildBlocks(
    ayahs: List<PageAyah>,
    tajweed: Map<Int, List<TajweedRun>>?,
    night: Boolean,
    listMode: Boolean,
    highlightKeys: Set<Int>,
    highlight: Color
): List<PageBlock> {
    val blocks = mutableListOf<PageBlock>()
    var builder: AnnotatedString.Builder? = null
    var markers = mutableListOf<MarkerSpec>()

    fun flush() {
        val current = builder
        if (current != null) {
            blocks.add(PageBlock.Body(current.toAnnotatedString(), markers))
            builder = null
            markers = mutableListOf()
        }
    }

    for (ayah in ayahs) {
        if (ayah.numberInSurah == 1) {
            flush()
            blocks.add(PageBlock.Header(ayah.surahNumber))
            if (ayah.surahNumber != 1 && ayah.surahNumber != 9) blocks.add(PageBlock.Basmala)
        }
        val runs = tajweed?.get(ayah.key)
        val mark = if (highlightKeys.contains(ayah.key)) highlight else null
        if (listMode) {
            flush()
            val singleMarkers = mutableListOf<MarkerSpec>()
            val text = buildAnnotatedString { appendAyah(ayah, runs, night, mark, singleMarkers) }
            blocks.add(PageBlock.Single(ayah, text, singleMarkers))
        } else {
            val target = builder ?: AnnotatedString.Builder().also { builder = it }
            target.appendAyah(ayah, runs, night, mark, markers)
        }
    }
    flush()
    return blocks
}

@Composable
internal fun AyahMarker(number: Int, fontSizeSp: Float, accent: Color) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(1.5.dp)
            .border(BorderStroke(1.3.dp, accent), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = toArabicDigits(number),
            color = accent,
            fontSize = (fontSizeSp * 0.5f).sp,
            lineHeight = (fontSizeSp * 0.6f).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
internal fun rememberMarkerMap(
    markers: List<MarkerSpec>,
    fontSizeSp: Float,
    accent: Color
): Map<String, InlineTextContent> {
    return remember(markers, fontSizeSp, accent) {
        val map = HashMap<String, InlineTextContent>()
        markers.forEach { marker ->
            val wide = marker.number >= 100
            map[marker.id] = InlineTextContent(
                Placeholder(
                    width = (fontSizeSp * (if (wide) 1.6f else 1.3f)).sp,
                    height = (fontSizeSp * 1.25f).sp,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.Center
                )
            ) { AyahMarker(marker.number, fontSizeSp, accent) }
        }
        map
    }
}

// ===================== تحميل الصفحة =====================

internal sealed interface PageState {
    data object Loading : PageState
    class Ready(val ayahs: List<PageAyah>) : PageState
    class Failed(val offline: Boolean) : PageState
}

internal class PageHolder(
    val state: PageState,
    val tajweed: Map<Int, List<TajweedRun>>?,
    val retry: () -> Unit
)

@Composable
internal fun rememberPageHolder(pageNumber: Int, tajweedOn: Boolean): PageHolder {
    val context = LocalContext.current
    var state by remember(pageNumber) {
        mutableStateOf<PageState>(
            QuranPageRepository.cached(pageNumber)?.let { PageState.Ready(it) } ?: PageState.Loading
        )
    }
    var tajweed by remember(pageNumber) { mutableStateOf(QuranPageRepository.cachedTajweed(pageNumber)) }
    var tick by remember(pageNumber) { mutableIntStateOf(0) }

    LaunchedEffect(pageNumber, tick) {
        if (state !is PageState.Ready) {
            state = PageState.Loading
            val loaded = withContext(Dispatchers.IO) {
                runCatching { QuranPageRepository.loadPage(context, pageNumber) }.getOrNull()
            }
            state = if (loaded != null) {
                PageState.Ready(loaded)
            } else {
                PageState.Failed(!QuranPageRepository.isOnline(context))
            }
        }
    }

    val ready = state is PageState.Ready
    LaunchedEffect(pageNumber, tajweedOn, ready) {
        if (tajweedOn && ready && tajweed == null) {
            tajweed = withContext(Dispatchers.IO) {
                runCatching { QuranPageRepository.loadTajweedPage(context, pageNumber) }.getOrNull()
            }
        }
    }
    return PageHolder(state, tajweed) { tick += 1 }
}

/** عرض حالة التحميل أو الفشل بالنص المطلوب (دون ذكر أي مصدر). */
@Composable
internal fun PageStatusView(
    state: PageState,
    pageNumber: Int,
    ink: Color,
    accent: Color,
    paper: Color,
    compact: Boolean,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (compact) it.padding(vertical = 28.dp, horizontal = 20.dp) else it.fillMaxSize().padding(24.dp) },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        when (state) {
            is PageState.Failed -> {
                Text(
                    text = if (state.offline) "تحميل السورة لأول مرة فقط" else "هذا القسم قيد التطوير",
                    color = ink,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (state.offline) {
                        "اتصل بالإنترنت لتحميل الصفحة $pageNumber، وبعدها تعمل دون إنترنت."
                    } else {
                        "تعذّر التحميل الآن، حاول مرة أخرى بعد قليل."
                    },
                    color = ink.copy(alpha = 0.75f),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent)
                ) {
                    Text("إعادة المحاولة", color = paper, fontWeight = FontWeight.Bold)
                }
            }

            else -> {
                CircularProgressIndicator(color = accent)
            }
        }
    }
}

// ===================== نسخ ومشاركة =====================

internal fun copyToClipboard(context: Context, text: String) {
    runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("أثر مسلم", text))
        Toast.makeText(context, "تم النسخ", Toast.LENGTH_SHORT).show()
    }
}

internal fun shareText(context: Context, text: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text + "\n\n— تطبيق أثر مسلم")
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة"))
    }
}

package com.athar.muslim.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.athar.muslim.data.KingFahadQuranRepository
import com.athar.muslim.data.QuranFullStore
import com.athar.muslim.data.QuranPageRepository
import com.athar.muslim.data.SearchEntry
import com.athar.muslim.model.QuranSurahMeta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val JUZ_START_PAGES = intArrayOf(
    1, 22, 42, 62, 82, 102, 122, 142, 162, 182, 202, 222, 242, 262, 282,
    302, 322, 342, 362, 382, 402, 422, 442, 462, 482, 502, 522, 542, 562, 582
)

private fun surahAtPage(page: Int): Int {
    var surah = 1
    val starts = QuranPageRepository.SURAH_START_PAGES
    for (i in starts.indices) {
        if (starts[i] <= page) surah = i + 1
    }
    return surah
}

private sealed interface SearchResult {
    class PageJump(val page: Int) : SearchResult
    class SurahHit(val meta: QuranSurahMeta) : SearchResult
    class AyahHit(val entry: SearchEntry, val surahName: String) : SearchResult
}

private fun computeResults(
    query: String,
    surahs: List<QuranSurahMeta>,
    index: List<SearchEntry>?
): List<SearchResult> {
    val q = query.trim()
    if (q.isBlank()) return emptyList()
    val results = mutableListOf<SearchResult>()

    val number = q.filter { it.isDigit() }.toIntOrNull()
    if (number != null && q.all { it.isDigit() }) {
        if (number in 1..QuranPageRepository.PAGE_COUNT) results.add(SearchResult.PageJump(number))
        surahs.firstOrNull { it.number == number }?.let { results.add(SearchResult.SurahHit(it)) }
        return results
    }

    val qNorm = QuranFullStore.normalize(q.removePrefix("سورة").trim())
    if (qNorm.isBlank()) return results
    surahs.filter { QuranFullStore.normalize(it.name.removePrefix("سورة").trim()).contains(qNorm) }
        .forEach { results.add(SearchResult.SurahHit(it)) }

    if (index != null && qNorm.length >= 2) {
        val seen = HashSet<Int>()
        val hits = mutableListOf<SearchEntry>()
        fun add(entry: SearchEntry) {
            if (hits.size < 60 && seen.add(entry.surah * 1000 + entry.ayah)) hits.add(entry)
        }
        // 1) مطابقة الكتابة العادية للعبارة
        for (e in index) if (e.norm.contains(qNorm)) add(e)
        // 2) مطابقة هيكل الحروف (تتجاوز اختلاف الإملاء العثماني عن العادي)
        val qSk = QuranFullStore.skeleton(qNorm)
        if (hits.size < 60 && qSk.length >= 2) {
            for (e in index) if (e.skeleton.contains(qSk)) add(e)
        }
        // 3) كل كلمات البحث موجودة في الآية
        val tokens = qNorm.split(" ").map { QuranFullStore.skeleton(it) }.filter { it.length >= 2 }
        if (hits.size < 60 && tokens.size > 1) {
            for (e in index) if (tokens.all { e.skeleton.contains(it) }) add(e)
        }
        hits.forEach { e ->
            val name = surahs.firstOrNull { it.number == e.surah }?.name.orEmpty()
            results.add(SearchResult.AyahHit(e, name))
        }
    }
    return results
}

@Composable
internal fun MushafIndex(onOpenPage: (Int) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val surahs = remember { KingFahadQuranRepository.getFullSurahIndex() }

    var query by remember { mutableStateOf("") }
    var tab by remember { mutableIntStateOf(0) }
    var index by remember { mutableStateOf<List<SearchEntry>?>(null) }
    var results by remember { mutableStateOf<List<SearchResult>>(emptyList()) }
    var downloading by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<Boolean?>(null) } // null: لا فشل، true: بلا اتصال، false: خطأ خادم

    LaunchedEffect(Unit) {
        if (QuranFullStore.isDownloaded(context, QuranFullStore.ED_TEXT)) {
            index = withContext(Dispatchers.IO) { runCatching { QuranFullStore.searchIndex(context) }.getOrNull() }
        }
    }

    LaunchedEffect(query, index) {
        delay(200)
        val q = query
        val idx = index
        results = withContext(Dispatchers.Default) { computeResults(q, surahs, idx) }
    }

    fun downloadIndex() {
        if (downloading) return
        downloading = true
        failure = null
        scope.launch {
            val result = withContext(Dispatchers.IO) { QuranFullStore.download(context, QuranFullStore.ED_TEXT) }
            if (result.ok) {
                index = withContext(Dispatchers.IO) { runCatching { QuranFullStore.searchIndex(context) }.getOrNull() }
                if (index == null) failure = false
            } else {
                failure = result.offline || !QuranPageRepository.isOnline(context)
            }
            downloading = false
        }
    }

    val isTextQuery = query.isNotBlank() && !query.trim().all { it.isDigit() }
    val needsIndex = isTextQuery && index == null

    Column(modifier = modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = {
                Text("ابحث: اسم السورة أو رقم الصفحة أو كلمة من القرآن", fontSize = 12.sp, color = scheme.onSurfaceVariant)
            },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = scheme.primary) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "مسح", tint = scheme.onSurfaceVariant)
                    }
                }
            },
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp)
        )

        if (query.isBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IndexTab("السور", tab == 0, { tab = 0 }, Modifier.weight(1f))
                IndexTab("الأجزاء", tab == 1, { tab = 1 }, Modifier.weight(1f))
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 20.dp)
        ) {
            if (query.isBlank()) {
                if (tab == 0) {
                    items(surahs, key = { it.number }) { surah ->
                        SurahCard(surah) { onOpenPage(QuranPageRepository.startPageOf(surah.number)) }
                    }
                } else {
                    items(JUZ_START_PAGES.indices.toList(), key = { it }) { i ->
                        val page = JUZ_START_PAGES[i]
                        val surahName = surahs.firstOrNull { it.number == surahAtPage(page) }?.name.orEmpty()
                        JuzCard(juz = i + 1, page = page, surahName = surahName) { onOpenPage(page) }
                    }
                }
            } else {
                if (needsIndex) {
                    item(key = "needs_index") {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = scheme.surface),
                            border = BorderStroke(1.dp, scheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val failed = failure
                                if (failed == null) {
                                    Text(
                                        text = "البحث بالكلمات: تحميل نص القرآن لأول مرة فقط",
                                        color = scheme.onSurface,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "بعد التحميل يعمل البحث بالكلمات دون إنترنت.",
                                        color = scheme.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center
                                    )
                                } else if (failed) {
                                    Text(
                                        text = "تحميل نص القرآن لأول مرة فقط",
                                        color = scheme.onSurface,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "اتصل بالإنترنت ثم أعد المحاولة.",
                                        color = scheme.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center
                                    )
                                } else {
                                    Text(
                                        text = "هذا القسم قيد التطوير",
                                        color = scheme.onSurface,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "تعذّر التحميل الآن، حاول مرة أخرى بعد قليل.",
                                        color = scheme.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                if (downloading) {
                                    CircularProgressIndicator(color = scheme.primary, modifier = Modifier.size(28.dp))
                                } else {
                                    Button(
                                        onClick = { downloadIndex() },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = scheme.primary)
                                    ) {
                                        Text(
                                            text = if (failure == null) "تحميل" else "إعادة المحاولة",
                                            color = scheme.onPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (results.isEmpty() && !needsIndex) {
                    item(key = "empty") {
                        Text(
                            text = "لا توجد نتائج مطابقة",
                            color = scheme.onSurfaceVariant,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp)
                        )
                    }
                }

                items(results.size, key = { it }) { i ->
                    when (val r = results[i]) {
                        is SearchResult.PageJump -> ResultCard(
                            title = "الذهاب إلى الصفحة " + r.page,
                            subtitle = "سورة " + surahAtPage(r.page).let { n ->
                                surahs.firstOrNull { it.number == n }?.name?.removePrefix("سورة ").orEmpty()
                            },
                            snippet = null
                        ) { onOpenPage(r.page) }

                        is SearchResult.SurahHit -> ResultCard(
                            title = r.meta.name,
                            subtitle = r.meta.ayahCount.toString() + " آية • صفحة " + QuranPageRepository.startPageOf(r.meta.number),
                            snippet = null
                        ) { onOpenPage(QuranPageRepository.startPageOf(r.meta.number)) }

                        is SearchResult.AyahHit -> ResultCard(
                            title = r.surahName + " • الآية " + r.entry.ayah,
                            subtitle = "صفحة " + r.entry.page,
                            snippet = r.entry.text
                        ) { onOpenPage(r.entry.page) }
                    }
                }
            }
        }
    }
}

@Composable
private fun IndexTab(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) scheme.primary else scheme.surface,
        border = BorderStroke(1.dp, if (selected) scheme.primary else scheme.outlineVariant),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = if (selected) scheme.onPrimary else scheme.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun SurahCard(surah: QuranSurahMeta, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
        border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(shape = CircleShape, color = scheme.primaryContainer, modifier = Modifier.size(40.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = surah.number.toString(),
                            color = scheme.onPrimaryContainer,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                    }
                }
                Column {
                    Text(
                        text = surah.name,
                        color = scheme.onSurface,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = surah.ayahCount.toString() + " آية • " + surah.revelationType +
                            " • صفحة " + QuranPageRepository.startPageOf(surah.number),
                        color = scheme.onSurfaceVariant,
                        fontSize = 11.5.sp
                    )
                }
            }
            Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun JuzCard(juz: Int, page: Int, surahName: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
        border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(shape = CircleShape, color = scheme.primaryContainer, modifier = Modifier.size(40.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = juz.toString(),
                            color = scheme.onPrimaryContainer,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                    }
                }
                Column {
                    Text(
                        text = "الجزء " + juz,
                        color = scheme.onSurface,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "يبدأ قرب " + surahName + " • صفحة " + page,
                        color = scheme.onSurfaceVariant,
                        fontSize = 11.5.sp
                    )
                }
            }
            Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun ResultCard(title: String, subtitle: String, snippet: String?, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
        border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                    Text(title, color = scheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                }
                Text(subtitle, color = scheme.onSurfaceVariant, fontSize = 11.5.sp)
            }
            if (snippet != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = snippet,
                    color = scheme.onSurface,
                    fontSize = 15.sp,
                    lineHeight = 26.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

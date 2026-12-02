@file:OptIn(ExperimentalFoundationApi::class)

package com.athar.muslim.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.athar.muslim.audio.AyahAudioPlayer
import com.athar.muslim.audio.QuranReciters
import com.athar.muslim.data.KingFahadQuranRepository
import com.athar.muslim.data.PageAyah
import com.athar.muslim.data.QuranFonts
import com.athar.muslim.data.QuranPageRepository
import com.athar.muslim.model.QuranSurahMeta
import com.athar.muslim.model.ZikrItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

// ============================ نقطة الدخول ============================

@Composable
fun MushafReaderScreen(
    soundEnabled: Boolean,
    hapticEnabled: Boolean,
    favoriteIds: Set<Int> = emptySet(),
    onToggleFavorite: (ZikrItem) -> Unit = {},
    openLastPage: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(MUSHAF_PREFS, Context.MODE_PRIVATE) }
    var openPage by remember {
        mutableIntStateOf(if (openLastPage) prefs.getInt(MK_LAST_PAGE, 0) else 0)
    }

    if (openPage <= 0) {
        MushafIndex(
            onOpenPage = { page -> openPage = page.coerceIn(1, QuranPageRepository.PAGE_COUNT) },
            modifier = modifier
        )
    } else {
        MushafReader(
            startPage = openPage,
            favoriteIds = favoriteIds,
            onToggleFavorite = onToggleFavorite,
            onClose = { openPage = 0 },
            modifier = modifier
        )
    }
}

// ============================ القارئ ============================

@Composable
private fun MushafReader(
    startPage: Int,
    favoriteIds: Set<Int>,
    onToggleFavorite: (ZikrItem) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences(MUSHAF_PREFS, Context.MODE_PRIVATE) }
    val surahs = remember { KingFahadQuranRepository.getFullSurahIndex() }

    var options by remember { mutableStateOf(loadReaderOptions(context)) }
    var nightMode by remember { mutableStateOf(prefs.getBoolean(MK_NIGHT, false)) }
    var currentPage by remember { mutableIntStateOf(startPage) }
    var navTarget by remember { mutableStateOf<Int?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var showLegend by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Pair<Int, PageAyah>?>(null) }
    var tafsirTarget by remember { mutableStateOf<Pair<Int, PageAyah>?>(null) }
    var playingKey by remember { mutableStateOf<Int?>(null) }
    var fontFamily by remember { mutableStateOf<FontFamily?>(null) }
    var fontLoadingId by remember { mutableStateOf<String?>(null) }
    val jobHolder = remember { arrayOfNulls<Job>(1) }

    fun updateOptions(updated: ReaderOptions) {
        options = updated
        saveReaderOptions(context, updated)
    }

    fun stopPlayback() {
        jobHolder[0]?.cancel()
        jobHolder[0] = null
        AyahAudioPlayer.stop()
        playingKey = null
    }

    fun startPlayback(fromPage: Int, fromAyah: PageAyah) {
        stopPlayback()
        val folder = options.reciterFolder
        val continuous = options.continuous
        jobHolder[0] = scope.launch {
            var page = fromPage
            var firstKey: Int? = fromAyah.key
            var failed = false
            var finished = false
            while (isActive && !failed && !finished && page <= QuranPageRepository.PAGE_COUNT) {
                val ayahs = withContext(Dispatchers.IO) {
                    runCatching { QuranPageRepository.loadPage(context, page) }.getOrNull()
                }
                if (ayahs == null) {
                    failed = true
                } else {
                    var started = firstKey == null
                    for (ayah in ayahs) {
                        if (!started) {
                            if (ayah.key == firstKey) started = true else continue
                        }
                        playingKey = ayah.key
                        val ok = AyahAudioPlayer.play(context, folder, ayah.surahNumber, ayah.numberInSurah)
                        if (!ok) {
                            failed = true
                            break
                        }
                        // الافتراضي: قراءة الآية المختارة فقط
                        if (!continuous) {
                            finished = true
                            break
                        }
                    }
                    firstKey = null
                    if (!failed && !finished) {
                        page += 1
                        if (page <= QuranPageRepository.PAGE_COUNT) navTarget = page
                    }
                }
            }
            playingKey = null
            if (failed) {
                Toast.makeText(context, "تعذّر تشغيل التلاوة. تأكد من الإنترنت (يلزم مرة واحدة لكل آية).", Toast.LENGTH_LONG).show()
            }
        }
    }

    BackHandler {
        stopPlayback()
        onClose()
    }

    DisposableEffect(Unit) {
        onDispose {
            jobHolder[0]?.cancel()
            AyahAudioPlayer.stop()
        }
    }

    DisposableEffect(options.keepScreen) {
        view.keepScreenOn = options.keepScreen
        onDispose { view.keepScreenOn = false }
    }

    LaunchedEffect(options.fontId) {
        val id = options.fontId
        val cached = QuranFonts.loadCached(context, id)
        if (cached != null) {
            fontFamily = FontFamily(cached)
        } else {
            if (fontFamily == null) {
                QuranFonts.loadCached(context, "hafs")?.let { fontFamily = FontFamily(it) }
            }
            fontLoadingId = id
            val downloaded = withContext(Dispatchers.IO) { QuranFonts.download(context, id) }
            fontLoadingId = null
            if (downloaded != null) {
                fontFamily = FontFamily(downloaded)
            } else {
                Toast.makeText(context, "تعذّر تحميل الخط الآن، يُستخدم الخط الحالي.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(currentPage) {
        runCatching { prefs.edit().putInt(MK_LAST_PAGE, currentPage).apply() }
        withContext(Dispatchers.IO) {
            val ayahs = runCatching { QuranPageRepository.loadPage(context, currentPage) }.getOrNull()
            val surah = ayahs?.firstOrNull()?.surahNumber
            if (surah != null) {
                runCatching { prefs.edit().putInt(MK_LAST_SURAH, surah).apply() }
            }
            runCatching { QuranPageRepository.loadPage(context, currentPage + 1) }
            runCatching { QuranPageRepository.loadPage(context, currentPage - 1) }
        }
    }

    val style = readerStyle(nightMode, options.background)
    val activeFont = fontFamily ?: FontFamily.Serif
    val highlightKeys = setOfNotNull(playingKey, selected?.second?.key, tafsirTarget?.second?.key)

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // الشريط العلوي: زران فقط (القائمة + الوضع الليلي)
            Surface(
                color = scheme.surface,
                border = BorderStroke(1.dp, scheme.outlineVariant),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Rounded.Menu, contentDescription = "الإعدادات", tint = scheme.primary)
                    }
                    Text(
                        text = "الصفحة " + currentPage,
                        color = scheme.onSurface,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    IconButton(
                        onClick = {
                            nightMode = !nightMode
                            runCatching { prefs.edit().putBoolean(MK_NIGHT, nightMode).apply() }
                        }
                    ) {
                        Icon(
                            imageVector = if (nightMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "الوضع الليلي",
                            tint = scheme.primary
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                if (options.listMode) {
                    ListContent(
                        startPage = currentPage,
                        style = style,
                        fontFamily = activeFont,
                        options = options,
                        highlightKeys = highlightKeys,
                        surahs = surahs,
                        navTarget = navTarget,
                        onNavHandled = { navTarget = null },
                        onPageChanged = { page -> currentPage = page },
                        onAyahTap = { page, ayah -> selected = Pair(page, ayah) }
                    )
                } else {
                    PagerContent(
                        startPage = currentPage,
                        style = style,
                        fontFamily = activeFont,
                        options = options,
                        highlightKeys = highlightKeys,
                        surahs = surahs,
                        navTarget = navTarget,
                        onNavHandled = { navTarget = null },
                        onPageChanged = { page -> currentPage = page },
                        onAyahTap = { page, ayah -> selected = Pair(page, ayah) }
                    )
                }
            }

            if (!options.listMode) {
                PageSlider(currentPage = currentPage, onJump = { page -> navTarget = page })
            }
        }

        if (playingKey != null) {
            Surface(
                color = scheme.primary,
                shape = RoundedCornerShape(26.dp),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 64.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 18.dp, end = 6.dp)
                ) {
                    Text(
                        text = "جارٍ التلاوة • " + QuranReciters.byFolder(options.reciterFolder).name,
                        color = scheme.onPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { stopPlayback() }) {
                        Icon(Icons.Rounded.Stop, contentDescription = "إيقاف", tint = scheme.onPrimary)
                    }
                }
            }
        }
    }

    val actionPair = selected
    if (actionPair != null) {
        val actionAyah = actionPair.second
        val surahName = surahs.firstOrNull { it.number == actionAyah.surahNumber }?.name.orEmpty()
        val favoriteId = MUSHAF_FAVORITE_BASE + actionAyah.key
        val shareLine = actionAyah.text + " ﴿" + toArabicDigits(actionAyah.numberInSurah) + "﴾ [" + surahName + "]"
        AyahActionsDialog(
            ayah = actionAyah,
            surahName = surahName,
            fontFamily = activeFont,
            isFavorite = favoriteIds.contains(favoriteId),
            onDismiss = { selected = null },
            onCopy = {
                copyToClipboard(context, shareLine)
                selected = null
            },
            onShare = {
                shareText(context, shareLine)
                selected = null
            },
            onFavorite = {
                onToggleFavorite(
                    ZikrItem(
                        id = favoriteId,
                        title = surahName + " • آية " + actionAyah.numberInSurah,
                        text = actionAyah.text,
                        count = 1,
                        benefit = "",
                        category = "القرآن الكريم"
                    )
                )
            },
            onTafsir = {
                tafsirTarget = actionPair
                selected = null
            },
            onPlay = {
                selected = null
                startPlayback(actionPair.first, actionAyah)
            }
        )
    }

    val tafsirPair = tafsirTarget
    if (tafsirPair != null) {
        TafsirDialog(
            ayah = tafsirPair.second,
            page = tafsirPair.first,
            fontFamily = activeFont,
            onShare = { text -> shareText(context, text) },
            onDismiss = { tafsirTarget = null }
        )
    }

    if (showSettings) {
        ReaderSettingsDialog(
            options = options,
            onOptions = { updated -> updateOptions(updated) },
            fontLoadingId = fontLoadingId,
            onJump = { page -> navTarget = page.coerceIn(1, QuranPageRepository.PAGE_COUNT) },
            onOpenLegend = { showLegend = true },
            onDismiss = { showSettings = false }
        )
    }

    if (showLegend) {
        TajweedLegendDialog(night = nightMode, onDismiss = { showLegend = false })
    }
}

// ============================ شريط التنقل السريع ============================

@Composable
private fun PageSlider(currentPage: Int, onJump: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(currentPage.toFloat()) }
    val shown = if (dragging) dragValue else currentPage.toFloat()

    Surface(
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("١", color = scheme.onSurfaceVariant, fontSize = 12.sp)
            Slider(
                value = shown.coerceIn(1f, 604f),
                onValueChange = {
                    dragging = true
                    dragValue = it
                },
                onValueChangeFinished = {
                    dragging = false
                    onJump(dragValue.roundToInt().coerceIn(1, 604))
                },
                valueRange = 1f..604f,
                modifier = Modifier.weight(1f)
            )
            Text("٦٠٤", color = scheme.onSurfaceVariant, fontSize = 12.sp)
        }
    }
}

// ============================ وضع الصفحة (سحب يميناً ويساراً) ============================

@Composable
private fun PagerContent(
    startPage: Int,
    style: ReaderStyle,
    fontFamily: FontFamily,
    options: ReaderOptions,
    highlightKeys: Set<Int>,
    surahs: List<QuranSurahMeta>,
    navTarget: Int?,
    onNavHandled: () -> Unit,
    onPageChanged: (Int) -> Unit,
    onAyahTap: (Int, PageAyah) -> Unit
) {
    val pagerState = rememberPagerState(
        initialPage = (startPage - 1).coerceIn(0, QuranPageRepository.PAGE_COUNT - 1),
        pageCount = { QuranPageRepository.PAGE_COUNT }
    )

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page -> onPageChanged(page + 1) }
    }

    LaunchedEffect(navTarget) {
        val target = navTarget
        if (target != null) {
            val index = (target - 1).coerceIn(0, QuranPageRepository.PAGE_COUNT - 1)
            if (abs(index - pagerState.currentPage) > 1) {
                pagerState.scrollToPage(index)
            } else {
                pagerState.animateScrollToPage(index)
            }
            onNavHandled()
        }
    }

    HorizontalPager(
        state = pagerState,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) { index ->
        MushafPage(
            pageNumber = index + 1,
            style = style,
            fontFamily = fontFamily,
            options = options,
            highlightKeys = highlightKeys,
            surahs = surahs,
            onAyahTap = onAyahTap
        )
    }
}

@Composable
private fun MushafPage(
    pageNumber: Int,
    style: ReaderStyle,
    fontFamily: FontFamily,
    options: ReaderOptions,
    highlightKeys: Set<Int>,
    surahs: List<QuranSurahMeta>,
    onAyahTap: (Int, PageAyah) -> Unit
) {
    val holder = rememberPageHolder(pageNumber, options.tajweed)
    Surface(
        color = style.paper,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, style.accent.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxSize()
    ) {
        val state = holder.state
        if (state is PageState.Ready) {
            PageBody(
                ayahs = state.ayahs,
                tajweed = holder.tajweed,
                pageNumber = pageNumber,
                style = style,
                fontFamily = fontFamily,
                options = options,
                highlightKeys = highlightKeys,
                surahs = surahs,
                onAyahTap = onAyahTap
            )
        } else {
            PageStatusView(state, pageNumber, style.ink, style.accent, style.paper, false, holder.retry)
        }
    }
}

@Composable
private fun PageBody(
    ayahs: List<PageAyah>,
    tajweed: Map<Int, List<com.athar.muslim.data.TajweedRun>>?,
    pageNumber: Int,
    style: ReaderStyle,
    fontFamily: FontFamily,
    options: ReaderOptions,
    highlightKeys: Set<Int>,
    surahs: List<QuranSurahMeta>,
    onAyahTap: (Int, PageAyah) -> Unit
) {
    val activeTajweed = if (options.tajweed) tajweed else null
    val highlight = style.accent.copy(alpha = 0.38f)
    val blocks = remember(ayahs, activeTajweed, style.night, highlightKeys) {
        buildBlocks(ayahs, activeTajweed, style.night, false, highlightKeys, highlight)
    }
    // الخط يتقلّص تلقائياً حتى تتّسع الصفحة كاملة دون تمرير عمودي
    var scale by remember(pageNumber, options.fontSp, options.lineSpacing, options.showHeader, options.fontId) {
        mutableFloatStateOf(1f)
    }
    val fontSize = options.fontSp * scale
    val first = ayahs.first()
    val headerSurah = surahs.firstOrNull { it.number == first.surahNumber }?.name.orEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val availableHeight = constraints.maxHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(Alignment.CenterVertically, unbounded = true)
                .onSizeChanged { size ->
                    if (size.height > availableHeight && scale > 0.4f) {
                        val ratio = sqrt(availableHeight.toFloat() / size.height.toFloat())
                        scale = (scale * ratio * 0.99f).coerceIn(0.4f, scale)
                    }
                }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (options.showHeader) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = if (first.juz > 0) "الجزء " + first.juz else "",
                        color = style.ink.copy(alpha = 0.6f),
                        fontSize = 13.sp
                    )
                    Text(text = headerSurah, color = style.ink.copy(alpha = 0.6f), fontSize = 13.sp)
                }
            }
            blocks.forEach { block ->
                when (block) {
                    is PageBlock.Header -> {
                        val name = surahs.firstOrNull { it.number == block.surahNumber }?.name.orEmpty()
                        SurahBanner(name, fontFamily, fontSize, style)
                    }

                    is PageBlock.Basmala -> {
                        Text(
                            text = MUSHAF_BASMALA,
                            color = style.accent,
                            fontFamily = fontFamily,
                            fontSize = fontSize.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    is PageBlock.Body -> {
                        AyahText(
                            text = block.text,
                            markers = block.markers,
                            style = style,
                            fontFamily = fontFamily,
                            fontSize = fontSize,
                            lineFactor = options.lineSpacing / 100f,
                            textAlign = TextAlign.Justify,
                            onAyahKey = { key -> ayahs.firstOrNull { it.key == key }?.let { onAyahTap(pageNumber, it) } }
                        )
                    }

                    is PageBlock.Single -> {
                        AyahText(
                            text = block.text,
                            markers = block.markers,
                            style = style,
                            fontFamily = fontFamily,
                            fontSize = fontSize,
                            lineFactor = options.lineSpacing / 100f,
                            textAlign = TextAlign.Justify,
                            onAyahKey = { key -> ayahs.firstOrNull { it.key == key }?.let { onAyahTap(pageNumber, it) } }
                        )
                    }
                }
            }
            Text(
                text = toArabicDigits(pageNumber),
                color = style.accent,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun SurahBanner(name: String, fontFamily: FontFamily, fontSize: Float, style: ReaderStyle) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = style.accent.copy(alpha = 0.55f))
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = style.accent.copy(alpha = 0.13f),
            border = BorderStroke(1.dp, style.accent)
        ) {
            Text(
                text = name,
                color = style.ink,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (fontSize * 0.9f).coerceAtLeast(14f).sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
            )
        }
        HorizontalDivider(modifier = Modifier.weight(1f), color = style.accent.copy(alpha = 0.55f))
    }
}

@Composable
private fun AyahText(
    text: AnnotatedString,
    markers: List<MarkerSpec>,
    style: ReaderStyle,
    fontFamily: FontFamily,
    fontSize: Float,
    lineFactor: Float,
    textAlign: TextAlign,
    onAyahKey: (Int) -> Unit
) {
    var layout by remember(text) { mutableStateOf<TextLayoutResult?>(null) }
    val inline = rememberMarkerMap(markers, fontSize, style.accent)
    Text(
        text = text,
        color = style.ink,
        fontFamily = fontFamily,
        fontSize = fontSize.sp,
        lineHeight = (fontSize * lineFactor).sp,
        textAlign = textAlign,
        inlineContent = inline,
        onTextLayout = { layout = it },
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(text) {
                detectTapGestures { position ->
                    val result = layout
                    if (result != null) {
                        val offset = result.getOffsetForPosition(position)
                        val annotation = text.getStringAnnotations(MUSHAF_AYAH_TAG, offset, offset).firstOrNull()
                        val key = annotation?.item?.toIntOrNull()
                        if (key != null) onAyahKey(key)
                    }
                }
            }
    )
}

// ============================ وضع القائمة (القرآن كاملاً بتمرير عمودي) ============================

@Composable
private fun ListContent(
    startPage: Int,
    style: ReaderStyle,
    fontFamily: FontFamily,
    options: ReaderOptions,
    highlightKeys: Set<Int>,
    surahs: List<QuranSurahMeta>,
    navTarget: Int?,
    onNavHandled: () -> Unit,
    onPageChanged: (Int) -> Unit,
    onAyahTap: (Int, PageAyah) -> Unit
) {
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (startPage - 1).coerceIn(0, QuranPageRepository.PAGE_COUNT - 1)
    )

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }.collect { index -> onPageChanged(index + 1) }
    }

    LaunchedEffect(navTarget) {
        val target = navTarget
        if (target != null) {
            listState.scrollToItem((target - 1).coerceIn(0, QuranPageRepository.PAGE_COUNT - 1))
            onNavHandled()
        }
    }

    LaunchedEffect(options.autoScroll, options.scrollSpeed) {
        if (options.autoScroll) {
            delay(600)
            while (isActive) {
                try {
                    listState.scrollBy(options.scrollSpeed * 0.9f)
                } catch (e: CancellationException) {
                    // لمس المستخدم القائمة: نواصل التمرير بعد انتهاء لمسه
                    if (!isActive) throw e
                }
                delay(16)
            }
        }
    }

    Surface(color = style.paper, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
        ) {
            items(QuranPageRepository.PAGE_COUNT, key = { it }) { index ->
                ListPageItem(
                    pageNumber = index + 1,
                    style = style,
                    fontFamily = fontFamily,
                    options = options,
                    highlightKeys = highlightKeys,
                    surahs = surahs,
                    onAyahTap = onAyahTap
                )
            }
        }
    }
}

@Composable
private fun ListPageItem(
    pageNumber: Int,
    style: ReaderStyle,
    fontFamily: FontFamily,
    options: ReaderOptions,
    highlightKeys: Set<Int>,
    surahs: List<QuranSurahMeta>,
    onAyahTap: (Int, PageAyah) -> Unit
) {
    val holder = rememberPageHolder(pageNumber, options.tajweed)
    val fontSize = options.fontSp.toFloat()

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f), color = style.accent.copy(alpha = 0.35f))
            Text(
                text = "صفحة " + toArabicDigits(pageNumber),
                color = style.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            HorizontalDivider(modifier = Modifier.weight(1f), color = style.accent.copy(alpha = 0.35f))
        }

        val state = holder.state
        if (state is PageState.Ready) {
            val activeTajweed = if (options.tajweed) holder.tajweed else null
            val highlight = style.accent.copy(alpha = 0.38f)
            val blocks = remember(state.ayahs, activeTajweed, style.night, highlightKeys) {
                buildBlocks(state.ayahs, activeTajweed, style.night, true, highlightKeys, highlight)
            }
            blocks.forEach { block ->
                when (block) {
                    is PageBlock.Header -> {
                        val name = surahs.firstOrNull { it.number == block.surahNumber }?.name.orEmpty()
                        SurahBanner(name, fontFamily, fontSize, style)
                    }

                    is PageBlock.Basmala -> {
                        Text(
                            text = MUSHAF_BASMALA,
                            color = style.accent,
                            fontFamily = fontFamily,
                            fontSize = fontSize.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    is PageBlock.Single -> {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            AyahText(
                                text = block.text,
                                markers = block.markers,
                                style = style,
                                fontFamily = fontFamily,
                                fontSize = fontSize,
                                lineFactor = options.lineSpacing / 100f,
                                textAlign = TextAlign.Start,
                                onAyahKey = { key ->
                                    state.ayahs.firstOrNull { it.key == key }?.let { onAyahTap(pageNumber, it) }
                                }
                            )
                            HorizontalDivider(
                                color = style.accent.copy(alpha = 0.18f),
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }

                    is PageBlock.Body -> Unit
                }
            }
        } else if (state is PageState.Loading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = style.accent)
            }
        } else {
            PageStatusView(state, pageNumber, style.ink, style.accent, style.paper, true, holder.retry)
        }
    }
}

// ============================ النوافذ ============================

@Composable
private fun AyahActionsDialog(
    ayah: PageAyah,
    surahName: String,
    fontFamily: FontFamily,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onFavorite: () -> Unit,
    onTafsir: () -> Unit,
    onPlay: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = scheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = surahName + " • الآية " + ayah.numberInSurah,
                    color = scheme.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = ayah.text,
                    color = scheme.onSurface,
                    fontFamily = fontFamily,
                    fontSize = 21.sp,
                    lineHeight = 38.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider(color = scheme.outlineVariant)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    ActionItem(Icons.Rounded.ContentCopy, "نسخ", false, onCopy)
                    ActionItem(Icons.Rounded.Share, "مشاركة", false, onShare)
                    ActionItem(
                        if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        "مفضلة", isFavorite, onFavorite
                    )
                    ActionItem(Icons.Rounded.MenuBook, "تفسير", false, onTafsir)
                    ActionItem(Icons.Rounded.PlayArrow, "قراءة", false, onPlay)
                }
            }
        }
    }
}

@Composable
private fun ActionItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = if (active) scheme.tertiary else scheme.primaryContainer,
            modifier = Modifier.size(46.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) scheme.onTertiary else scheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = label, color = scheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TafsirDialog(
    ayah: PageAyah,
    page: Int,
    fontFamily: FontFamily,
    onShare: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var tafsir by remember(ayah.key) { mutableStateOf(QuranPageRepository.cachedTafsir(page)?.get(ayah.key)) }
    var failure by remember(ayah.key) { mutableStateOf<Boolean?>(null) } // true: بلا اتصال، false: خطأ
    var retryTick by remember(ayah.key) { mutableIntStateOf(0) }

    LaunchedEffect(ayah.key, retryTick) {
        if (tafsir == null) {
            failure = null
            val map = withContext(Dispatchers.IO) {
                runCatching { QuranPageRepository.loadTafsirPage(context, page) }.getOrNull()
            }
            val text = map?.get(ayah.key)
            if (text == null) {
                failure = !QuranPageRepository.isOnline(context)
            } else {
                tafsir = text
            }
        }
    }

    val ayahLine = ayah.text + " ﴿" + toArabicDigits(ayah.numberInSurah) + "﴾"
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = scheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = ayahLine,
                    color = scheme.onSurface,
                    fontFamily = fontFamily,
                    fontSize = 22.sp,
                    lineHeight = 40.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider(color = scheme.outlineVariant)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 80.dp, max = 300.dp)
                ) {
                    val text = tafsir
                    val failed = failure
                    if (text != null) {
                        Text(
                            text = text,
                            color = scheme.onSurface,
                            fontSize = 16.sp,
                            lineHeight = 28.sp,
                            textAlign = TextAlign.Start,
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        )
                    } else if (failed != null) {
                        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (failed) "تحميل التفسير لأول مرة فقط" else "هذا القسم قيد التطوير",
                                color = scheme.onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = if (failed) "اتصل بالإنترنت ثم أعد المحاولة." else "تعذّر التحميل الآن، حاول لاحقاً.",
                                color = scheme.onSurfaceVariant,
                                fontSize = 12.5.sp,
                                textAlign = TextAlign.Center
                            )
                            TextButton(onClick = { retryTick += 1 }) {
                                Text("إعادة المحاولة", color = scheme.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = scheme.primary)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            val body = tafsir
                            onShare(if (body == null) ayahLine else ayahLine + "\n\n" + body)
                        },
                        enabled = tafsir != null,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("مشاركة", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.primary),
                        modifier = Modifier.weight(1f)
                    ) { Text("حسناً", color = scheme.onPrimary, fontWeight = FontWeight.ExtraBold) }
                }
            }
        }
    }
}

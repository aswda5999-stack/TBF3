package com.athar.muslim.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.athar.muslim.audio.AudioReciter
import com.athar.muslim.audio.QuranPlayer
import com.athar.muslim.audio.ReciterRepository
import com.athar.muslim.data.KingFahadQuranRepository
import com.athar.muslim.model.QuranSurahMeta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private const val AUDIO_PREFS = "athar_muslim_prefs"
private const val KEY_AUDIO_RECITER = "audio_reciter_id"

private fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%02d:%02d", m, s)
}

@Composable
fun QuranAudioScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val prefs = remember { context.getSharedPreferences(AUDIO_PREFS, Context.MODE_PRIVATE) }
    val surahs = remember { KingFahadQuranRepository.getFullSurahIndex() }

    var reciters by remember { mutableStateOf(ReciterRepository.cachedInMemory()) }
    var loadFailed by remember { mutableStateOf(false) }
    var retryTick by remember { mutableIntStateOf(0) }
    var selectedId by remember { mutableIntStateOf(prefs.getInt(KEY_AUDIO_RECITER, -1)) }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showReciters by remember { mutableStateOf(false) }
    var showFull by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    LaunchedEffect(retryTick) {
        if (reciters == null) {
            loadFailed = false
            val list = withContext(Dispatchers.IO) {
                runCatching { ReciterRepository.load(context) }.getOrNull()
            }
            if (list == null) loadFailed = true else reciters = list
        }
    }

    val error = QuranPlayer.lastError
    LaunchedEffect(error) {
        if (error != null) {
            Toast.makeText(context, error, Toast.LENGTH_LONG).show()
            QuranPlayer.lastError = null
        }
    }

    BackHandler(enabled = showFull) { showFull = false }

    val list = reciters
    val reciter: AudioReciter? = list?.firstOrNull { it.id == selectedId } ?: list?.firstOrNull()

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun onSurahClick(surah: Int) {
        val r = reciter ?: return
        val current = QuranPlayer.current
        if (current != null && current.surah == surah && current.reciter.id == r.id) {
            QuranPlayer.togglePlayPause()
        } else {
            requestNotificationPermissionIfNeeded()
            QuranPlayer.playSurah(context, r, surah)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (list == null) {
            AudioUnavailable(loading = !loadFailed, onRetry = { retryTick += 1 })
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // الهامش العلوي: عدسة البحث + اختيار القارئ
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = scheme.surface,
                    border = BorderStroke(1.dp, scheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (searchOpen) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                placeholder = { Text("ابحث باسم السورة أو رقمها", fontSize = 13.sp) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    searchOpen = false
                                    query = ""
                                }
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "إغلاق البحث", tint = scheme.primary)
                            }
                        } else {
                            IconButton(onClick = { searchOpen = true }) {
                                Icon(Icons.Rounded.Search, contentDescription = "بحث", tint = scheme.primary)
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = scheme.primaryContainer,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { showReciters = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = scheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("اختيار القارئ", color = scheme.onPrimaryContainer.copy(alpha = 0.75f), fontSize = 11.sp)
                                        Text(
                                            text = reciter?.name ?: "—",
                                            color = scheme.onPrimaryContainer,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        Icons.Rounded.ChevronLeft,
                                        contentDescription = null,
                                        tint = scheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                val filtered = remember(query) {
                    val q = query.trim()
                    if (q.isBlank()) surahs else surahs.filter { it.name.contains(q) || it.number.toString() == q }
                }
                val hasPlayer = QuranPlayer.current != null || QuranPlayer.isPreparing

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(top = 2.dp, bottom = if (hasPlayer) 110.dp else 20.dp)
                ) {
                    if (query.isBlank()) {
                        item(key = "hint") {
                            Text(
                                text = "اضغط على السورة للاستماع. يُنزَّل الصوت مرة واحدة فقط ثم يعمل دون إنترنت.",
                                color = scheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp)
                            )
                        }
                    }
                    items(filtered, key = { it.number }) { surah ->
                        SurahAudioRow(
                            surah = surah,
                            reciter = reciter,
                            onClick = { onSurahClick(surah.number) },
                            onDownload = {
                                val r = reciter
                                if (r != null) QuranPlayer.downloadOnly(context, r, surah.number)
                            }
                        )
                    }
                }
            }

            // المشغّل المصغّر
            if (QuranPlayer.current != null || QuranPlayer.isPreparing) {
                MiniPlayer(
                    onOpen = { showFull = true },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }

            if (showFull) {
                FullPlayer(onClose = { showFull = false })
            }
        }
    }

    if (showReciters && list != null) {
        AlertDialog(
            onDismissRequest = { showReciters = false },
            containerColor = scheme.surface,
            title = {
                Text("اختيار القارئ", color = scheme.onSurface, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(list, key = { it.id }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedId = item.id
                                    runCatching { prefs.edit().putInt(KEY_AUDIO_RECITER, item.id).apply() }
                                    showReciters = false
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = reciter?.id == item.id,
                                onClick = {
                                    selectedId = item.id
                                    runCatching { prefs.edit().putInt(KEY_AUDIO_RECITER, item.id).apply() }
                                    showReciters = false
                                }
                            )
                            Text(
                                text = item.name,
                                color = scheme.onSurface,
                                fontSize = 15.sp,
                                fontWeight = if (reciter?.id == item.id) FontWeight.ExtraBold else FontWeight.Normal
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showReciters = false }) { Text("إغلاق", color = scheme.primary) }
            }
        )
    }
}

@Composable
private fun AudioUnavailable(loading: Boolean, onRetry: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (loading) {
            CircularProgressIndicator(color = scheme.primary)
            Spacer(modifier = Modifier.height(14.dp))
            Text("جاري تحميل قائمة القرّاء…", color = scheme.onSurfaceVariant, fontSize = 14.sp)
        } else {
            Icon(Icons.Rounded.Mosque, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(56.dp))
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "هذا القسم قيد التطوير",
                color = scheme.onSurface,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "تعذّر تحميل قائمة القرّاء الآن. تأكد من الإنترنت ثم أعد المحاولة.",
                color = scheme.onSurfaceVariant,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = scheme.primary)
            ) { Text("إعادة المحاولة", color = scheme.onPrimary, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun SurahAudioRow(
    surah: QuranSurahMeta,
    reciter: AudioReciter?,
    onClick: () -> Unit,
    onDownload: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val tick = QuranPlayer.downloadTick
    val downloaded = remember(reciter?.id, surah.number, tick) {
        reciter != null && QuranPlayer.isDownloaded(context, reciter, surah.number)
    }
    val progress = if (reciter != null) QuranPlayer.downloads[QuranPlayer.key(reciter.id, surah.number)] else null
    val current = QuranPlayer.current
    val isCurrent = current != null && reciter != null && current.surah == surah.number && current.reciter.id == reciter.id

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrent) scheme.primaryContainer else scheme.surface
        ),
        border = BorderStroke(if (isCurrent) 1.5.dp else 1.dp, if (isCurrent) scheme.primary else scheme.outlineVariant),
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
                Surface(
                    shape = CircleShape,
                    color = if (isCurrent) scheme.primary else scheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = surah.number.toString(),
                            color = if (isCurrent) scheme.onPrimary else scheme.onPrimaryContainer,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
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
                        text = surah.ayahCount.toString() + " آية • " + surah.revelationType,
                        color = scheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
            }

            when {
                progress != null -> {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(44.dp)) {
                        CircularProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            color = scheme.primary,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = (progress * 100).toInt().toString(),
                            color = scheme.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                isCurrent -> {
                    Icon(
                        imageVector = if (QuranPlayer.isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Pause,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }

                downloaded -> {
                    Surface(shape = CircleShape, color = scheme.primaryContainer, modifier = Modifier.size(40.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "تشغيل", tint = scheme.primary)
                        }
                    }
                }

                else -> {
                    IconButton(
                        onClick = onDownload,
                        modifier = Modifier
                            .size(42.dp)
                            .background(scheme.surface, CircleShape)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "تنزيل", tint = scheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniPlayer(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val track = QuranPlayer.current
    val duration = QuranPlayer.durationMs.coerceAtLeast(1L)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = scheme.surface,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpen)
                ) {
                    Text(
                        text = track?.surahName ?: "جاري التحضير…",
                        color = scheme.onSurface,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                    Text(
                        text = track?.reciter?.name ?: "",
                        color = scheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { QuranPlayer.previous(context) }) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "السابقة", tint = scheme.primary)
                }
                if (QuranPlayer.isPreparing) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(48.dp)) {
                        CircularProgressIndicator(color = scheme.primary, strokeWidth = 3.dp, modifier = Modifier.size(26.dp))
                    }
                } else {
                    IconButton(onClick = { QuranPlayer.togglePlayPause() }) {
                        Icon(
                            imageVector = if (QuranPlayer.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "تشغيل / إيقاف",
                            tint = scheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                IconButton(onClick = { QuranPlayer.next(context) }) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "التالية", tint = scheme.primary)
                }
                IconButton(onClick = { QuranPlayer.stop() }) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = scheme.onSurfaceVariant)
                }
            }
            LinearProgressIndicator(
                progress = { (QuranPlayer.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f) },
                color = scheme.tertiary,
                trackColor = scheme.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
            )
        }
    }
}

@Composable
private fun FullPlayer(onClose: () -> Unit) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val track = QuranPlayer.current
    val duration = QuranPlayer.durationMs.coerceAtLeast(1L)
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    val sliderValue = if (dragging) dragValue else (QuranPlayer.positionMs.toFloat() / duration.toFloat())

    Surface(color = scheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "تصغير", tint = scheme.primary, modifier = Modifier.size(32.dp))
                }
                Text("يُشغَّل الآن", color = scheme.onSurfaceVariant, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.size(48.dp))
            }

            Spacer(modifier = Modifier.weight(1f))

            Surface(
                shape = CircleShape,
                color = scheme.primary,
                shadowElevation = 12.dp,
                modifier = Modifier.size(230.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.background(
                        Brush.radialGradient(listOf(scheme.tertiary.copy(alpha = 0.55f), scheme.primary))
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mosque,
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(104.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(26.dp))
            Text(
                text = track?.surahName ?: "جاري التحضير…",
                color = scheme.onSurface,
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = track?.reciter?.name ?: "",
                color = scheme.onSurfaceVariant,
                fontSize = 16.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.weight(1f))

            Slider(
                value = sliderValue.coerceIn(0f, 1f),
                onValueChange = {
                    dragging = true
                    dragValue = it
                },
                onValueChangeFinished = {
                    QuranPlayer.seekTo((dragValue * duration).toLong())
                    dragging = false
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatTime(if (dragging) (dragValue * duration).toLong() else QuranPlayer.positionMs),
                    color = scheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
                Text(text = formatTime(QuranPlayer.durationMs), color = scheme.onSurfaceVariant, fontSize = 13.sp)
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(onClick = { QuranPlayer.repeatOne = !QuranPlayer.repeatOne }) {
                    Icon(
                        imageVector = if (QuranPlayer.repeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "تكرار السورة",
                        tint = if (QuranPlayer.repeatOne) scheme.primary else scheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { QuranPlayer.previous(context) }) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "السابقة", tint = scheme.primary, modifier = Modifier.size(34.dp))
                }
                IconButton(onClick = { QuranPlayer.seekBy(-10_000L) }) {
                    Icon(Icons.Rounded.Replay10, contentDescription = "رجوع 10 ثوانٍ", tint = scheme.primary, modifier = Modifier.size(30.dp))
                }
                Surface(shape = CircleShape, color = scheme.primary, shadowElevation = 6.dp, modifier = Modifier.size(68.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        if (QuranPlayer.isPreparing) {
                            CircularProgressIndicator(color = scheme.onPrimary, strokeWidth = 3.dp, modifier = Modifier.size(30.dp))
                        } else {
                            IconButton(onClick = { QuranPlayer.togglePlayPause() }) {
                                Icon(
                                    imageVector = if (QuranPlayer.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "تشغيل / إيقاف",
                                    tint = scheme.onPrimary,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }
                    }
                }
                IconButton(onClick = { QuranPlayer.seekBy(10_000L) }) {
                    Icon(Icons.Rounded.Forward10, contentDescription = "تقديم 10 ثوانٍ", tint = scheme.primary, modifier = Modifier.size(30.dp))
                }
                IconButton(onClick = { QuranPlayer.next(context) }) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "التالية", tint = scheme.primary, modifier = Modifier.size(34.dp))
                }
                IconButton(onClick = {
                    QuranPlayer.stop()
                    onClose()
                }) {
                    Icon(Icons.Rounded.Close, contentDescription = "إيقاف", tint = scheme.onSurfaceVariant)
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

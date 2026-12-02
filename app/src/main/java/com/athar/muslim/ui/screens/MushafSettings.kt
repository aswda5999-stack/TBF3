package com.athar.muslim.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.athar.muslim.audio.QuranReciters
import com.athar.muslim.data.QuranFonts
import com.athar.muslim.data.QuranFullStore
import com.athar.muslim.data.QuranPageRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** كل خيارات قارئ المصحف (تُحفظ في التفضيلات ما عدا التمرير التلقائي). */
internal data class ReaderOptions(
    val listMode: Boolean = false,
    val fontId: String = QuranFonts.DEFAULT_ID,
    val fontSp: Int = 26,
    val lineSpacing: Int = 190,
    val tajweed: Boolean = true,
    val background: String = "cream",
    val keepScreen: Boolean = false,
    val showHeader: Boolean = true,
    val continuous: Boolean = false,
    val reciterFolder: String = QuranReciters.all.first().folder,
    val autoScroll: Boolean = false,
    val scrollSpeed: Int = 3
)

internal fun loadReaderOptions(context: Context): ReaderOptions {
    val prefs = context.getSharedPreferences(MUSHAF_PREFS, Context.MODE_PRIVATE)
    val d = ReaderOptions()
    return try {
        ReaderOptions(
            listMode = prefs.getBoolean(MK_LIST_MODE, d.listMode),
            fontId = QuranFonts.find(prefs.getString(MK_FONT_ID, d.fontId) ?: d.fontId).id,
            fontSp = prefs.getInt(MK_FONT_SP, d.fontSp).coerceIn(12, 60),
            lineSpacing = prefs.getInt(MK_LINE_SPACING, d.lineSpacing).coerceIn(140, 280),
            tajweed = prefs.getBoolean(MK_TAJWEED, d.tajweed),
            background = prefs.getString(MK_BG, d.background) ?: d.background,
            keepScreen = prefs.getBoolean(MK_KEEP_SCREEN, d.keepScreen),
            showHeader = prefs.getBoolean(MK_SHOW_HEADER, d.showHeader),
            continuous = prefs.getBoolean(MK_CONTINUOUS, d.continuous),
            reciterFolder = QuranReciters.byFolder(prefs.getString(MK_RECITER, d.reciterFolder)).folder,
            autoScroll = false,
            scrollSpeed = prefs.getInt(MK_SCROLL_SPEED, d.scrollSpeed).coerceIn(1, 10)
        )
    } catch (_: Exception) {
        d
    }
}

internal fun saveReaderOptions(context: Context, o: ReaderOptions) {
    runCatching {
        context.getSharedPreferences(MUSHAF_PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(MK_LIST_MODE, o.listMode)
            .putString(MK_FONT_ID, o.fontId)
            .putInt(MK_FONT_SP, o.fontSp)
            .putInt(MK_LINE_SPACING, o.lineSpacing)
            .putBoolean(MK_TAJWEED, o.tajweed)
            .putString(MK_BG, o.background)
            .putBoolean(MK_KEEP_SCREEN, o.keepScreen)
            .putBoolean(MK_SHOW_HEADER, o.showHeader)
            .putBoolean(MK_CONTINUOUS, o.continuous)
            .putString(MK_RECITER, o.reciterFolder)
            .putInt(MK_SCROLL_SPEED, o.scrollSpeed)
            .apply()
    }
}

@Composable
private fun SettingsTitle(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.primary,
        fontSize = 15.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun SettingsSwitch(title: String, subtitle: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = scheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            if (subtitle.isNotBlank()) Text(subtitle, color = scheme.onSurfaceVariant, fontSize = 11.5.sp)
        }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

@Composable
private fun OptionChip(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) scheme.primaryContainer else scheme.surface,
        border = BorderStroke(1.dp, if (selected) scheme.primary else scheme.outlineVariant),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, color = scheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = scheme.onSurfaceVariant, fontSize = 10.5.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
internal fun ReaderSettingsDialog(
    options: ReaderOptions,
    onOptions: (ReaderOptions) -> Unit,
    fontLoadingId: String?,
    onJump: (Int) -> Unit,
    onOpenLegend: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var reciterMenu by remember { mutableStateOf(false) }
    var jumpText by remember { mutableStateOf("") }
    var offlineStep by remember { mutableIntStateOf(0) }
    var offlineBusy by remember { mutableStateOf(false) }
    var offlineMessage by remember { mutableStateOf<String?>(null) }
    var offlineTick by remember { mutableIntStateOf(0) }

    val fullyDownloaded = remember(offlineTick, offlineBusy) { QuranFullStore.isFullyDownloaded(context) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = scheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 660.dp)
                .padding(horizontal = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "إعدادات الصفحة",
                    color = scheme.onSurface,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold
                )

                // نمط العرض
                SettingsTitle("نمط عرض الآيات")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OptionChip(
                        "صفحة", "تنقّل بالسحب يميناً ويساراً", !options.listMode,
                        { onOptions(options.copy(listMode = false, autoScroll = false)) }, Modifier.weight(1f)
                    )
                    OptionChip(
                        "قائمة", "القرآن كاملاً بتمرير للأعلى والأسفل", options.listMode,
                        { onOptions(options.copy(listMode = true)) }, Modifier.weight(1f)
                    )
                }
                HorizontalDivider(color = scheme.outlineVariant)

                // الخط
                SettingsTitle("نوع الخط")
                QuranFonts.all.forEach { font ->
                    val selected = options.fontId == font.id
                    val loading = fontLoadingId == font.id
                    val downloaded = remember(font.id, fontLoadingId) { QuranFonts.isDownloaded(context, font.id) }
                    val family = remember(font.id, fontLoadingId) {
                        QuranFonts.loadCached(context, font.id)?.let { FontFamily(it) } ?: FontFamily.Serif
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) scheme.primaryContainer.copy(alpha = 0.6f) else scheme.surface,
                        border = BorderStroke(1.dp, if (selected) scheme.primary else scheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOptions(options.copy(fontId = font.id)) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selected, onClick = { onOptions(options.copy(fontId = font.id)) })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(font.name, color = scheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                                Text(font.note, color = scheme.onSurfaceVariant, fontSize = 11.sp)
                                if (downloaded) {
                                    Text(
                                        text = QuranFonts.SAMPLE,
                                        color = scheme.onSurface,
                                        fontFamily = family,
                                        fontSize = 20.sp,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                            when {
                                loading -> CircularProgressIndicator(
                                    color = scheme.primary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(22.dp)
                                )

                                downloaded -> Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )

                                else -> Icon(
                                    Icons.Rounded.Download,
                                    contentDescription = null,
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("حجم الخط", color = scheme.onSurface, fontSize = 14.sp)
                    Text(options.fontSp.toString(), color = scheme.primary, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                }
                Slider(
                    value = options.fontSp.toFloat(),
                    onValueChange = { onOptions(options.copy(fontSp = it.toInt().coerceIn(12, 60))) },
                    valueRange = 12f..60f,
                    steps = 47
                )
                if (!options.listMode) {
                    Text(
                        text = "في وضع الصفحة يتقلّص الخط تلقائياً ليتّسع النص كاملاً داخل الصفحة.",
                        color = scheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("تباعد الأسطر", color = scheme.onSurface, fontSize = 14.sp)
                    Text(
                        text = String.format(Locale.US, "%.1f", options.lineSpacing / 100f),
                        color = scheme.primary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Slider(
                    value = options.lineSpacing.toFloat(),
                    onValueChange = { onOptions(options.copy(lineSpacing = (it / 10f).toInt() * 10)) },
                    valueRange = 140f..280f,
                    steps = 13
                )
                HorizontalDivider(color = scheme.outlineVariant)

                // التجويد
                SettingsTitle("التجويد")
                SettingsSwitch(
                    "إظهار أحكام التجويد", "تلوين الحروف حسب أحكام التجويد",
                    options.tajweed
                ) { onOptions(options.copy(tajweed = it)) }
                OutlinedButton(
                    onClick = onOpenLegend,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("دليل ألوان التجويد", fontWeight = FontWeight.Bold) }
                HorizontalDivider(color = scheme.outlineVariant)

                // الخلفية والشاشة
                SettingsTitle("الخلفية والشاشة")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OptionChip("كريمي", "", options.background == "cream", { onOptions(options.copy(background = "cream")) }, Modifier.weight(1f))
                    OptionChip("أبيض", "", options.background == "white", { onOptions(options.copy(background = "white")) }, Modifier.weight(1f))
                    OptionChip("ورقي", "", options.background == "sepia", { onOptions(options.copy(background = "sepia")) }, Modifier.weight(1f))
                }
                SettingsSwitch(
                    "إبقاء الشاشة مضاءة", "لا تنطفئ الشاشة أثناء القراءة",
                    options.keepScreen
                ) { onOptions(options.copy(keepScreen = it)) }
                SettingsSwitch(
                    "إظهار ترويسة الصفحة", "اسم السورة ورقم الجزء أعلى الصفحة",
                    options.showHeader
                ) { onOptions(options.copy(showHeader = it)) }
                HorizontalDivider(color = scheme.outlineVariant)

                // القارئ
                SettingsTitle("القارئ والتلاوة")
                Box {
                    OutlinedButton(
                        onClick = { reciterMenu = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = QuranReciters.byFolder(options.reciterFolder).name,
                            color = scheme.onSurface,
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text("▾", color = scheme.primary, fontSize = 16.sp)
                    }
                    DropdownMenu(expanded = reciterMenu, onDismissRequest = { reciterMenu = false }) {
                        QuranReciters.all.forEach { reciter ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = reciter.name,
                                        fontWeight = if (reciter.folder == options.reciterFolder) FontWeight.ExtraBold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    onOptions(options.copy(reciterFolder = reciter.folder))
                                    reciterMenu = false
                                }
                            )
                        }
                    }
                }
                SettingsSwitch(
                    "متابعة التلاوة بعد الآية", "عند الإطفاء تُقرأ الآية المختارة فقط",
                    options.continuous
                ) { onOptions(options.copy(continuous = it)) }

                // التمرير التلقائي (في وضع القائمة فقط)
                if (options.listMode) {
                    HorizontalDivider(color = scheme.outlineVariant)
                    SettingsTitle("التمرير التلقائي")
                    SettingsSwitch(
                        "تمرير تلقائي للأسفل", "تتحرك القائمة لوحدها بالسرعة المختارة",
                        options.autoScroll
                    ) { onOptions(options.copy(autoScroll = it)) }
                    if (options.autoScroll) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("السرعة", color = scheme.onSurface, fontSize = 14.sp)
                            Text(options.scrollSpeed.toString(), color = scheme.primary, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Slider(
                            value = options.scrollSpeed.toFloat(),
                            onValueChange = { onOptions(options.copy(scrollSpeed = it.toInt().coerceIn(1, 10))) },
                            valueRange = 1f..10f,
                            steps = 8
                        )
                    }
                }
                HorizontalDivider(color = scheme.outlineVariant)

                // المصحف دون إنترنت
                SettingsTitle("العمل دون إنترنت")
                Text(
                    text = if (fullyDownloaded) {
                        "المصحف كاملاً (النص والتجويد والتفسير) جاهز دون إنترنت."
                    } else {
                        "حمّل المصحف كاملاً مرة واحدة ليعمل كل شيء دون إنترنت."
                    },
                    color = scheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
                if (offlineBusy) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = scheme.primary, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                        Text("جاري التحميل… (" + offlineStep + " من 3)", color = scheme.onSurface, fontSize = 13.sp)
                    }
                }
                offlineMessage?.let { message ->
                    Text(message, color = scheme.error, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
                if (!fullyDownloaded) {
                    Button(
                        onClick = {
                            if (!offlineBusy) {
                                offlineBusy = true
                                offlineMessage = null
                                scope.launch {
                                    var failure: Boolean? = null
                                    val editions = listOf(QuranFullStore.ED_TEXT, QuranFullStore.ED_TAJWEED, QuranFullStore.ED_TAFSIR)
                                    for ((i, edition) in editions.withIndex()) {
                                        offlineStep = i + 1
                                        val result = withContext(Dispatchers.IO) { QuranFullStore.download(context, edition) }
                                        if (!result.ok) {
                                            failure = result.offline || !QuranPageRepository.isOnline(context)
                                            break
                                        }
                                    }
                                    offlineBusy = false
                                    offlineTick += 1
                                    if (failure == null) {
                                        Toast.makeText(context, "اكتمل تحميل المصحف", Toast.LENGTH_SHORT).show()
                                    } else if (failure) {
                                        offlineMessage = "تحميل المصحف لأول مرة فقط: اتصل بالإنترنت ثم أعد المحاولة."
                                    } else {
                                        offlineMessage = "هذا القسم قيد التطوير"
                                    }
                                }
                            }
                        },
                        enabled = !offlineBusy,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (offlineMessage != null) "إعادة المحاولة" else "تحميل المصحف كاملاً",
                            color = scheme.onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                HorizontalDivider(color = scheme.outlineVariant)

                // الانتقال
                SettingsTitle("الانتقال إلى صفحة")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = jumpText,
                        onValueChange = { value -> jumpText = value.filter { it.isDigit() }.take(3) },
                        singleLine = true,
                        placeholder = { Text("من 1 إلى " + QuranPageRepository.PAGE_COUNT) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val target = jumpText.toIntOrNull()
                            if (target != null) {
                                onJump(target)
                                jumpText = ""
                                onDismiss()
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.primary)
                    ) { Text("انتقال", color = scheme.onPrimary, fontWeight = FontWeight.Bold) }
                }

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.primary),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("تم", color = scheme.onPrimary, fontWeight = FontWeight.ExtraBold) }
            }
        }
    }
}

@Composable
internal fun TajweedLegendDialog(night: Boolean, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = scheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .padding(horizontal = 14.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("دليل ألوان التجويد", color = scheme.onSurface, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                TAJWEED_LEGEND.forEach { item ->
                    val color = tajweedColor(item.code, night)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .background(color ?: scheme.outline, CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, color = scheme.onSurface, fontSize = 14.5.sp, fontWeight = FontWeight.ExtraBold)
                            Text(item.description, color = scheme.onSurfaceVariant, fontSize = 11.5.sp)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.primary),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("حسناً", color = scheme.onPrimary, fontWeight = FontWeight.ExtraBold) }
            }
        }
    }
}

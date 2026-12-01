package com.athar.muslim.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.athar.muslim.audio.QuranPlayer
import com.athar.muslim.prayer.MuezzinCatalog
import com.athar.muslim.prayer.PrayerPrefs
import com.athar.muslim.prayer.PrayerScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private const val EXTRA_PREFS = "athar_muslim_prefs"

@Composable
private fun ExtraCard(content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
        border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun ExtraSwitchRow(title: String, subtitle: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = scheme.onSurface, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            if (subtitle.isNotBlank()) {
                Text(text = subtitle, color = scheme.onSurfaceVariant, fontSize = 11.sp)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(
                checkedThumbColor = scheme.onPrimary,
                checkedTrackColor = scheme.primary
            )
        )
    }
}

// ===================== الصلاة والأذان =====================

@Composable
fun PrayerSettingsSection(onOpenFullPrayerSettings: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var cfg by remember { mutableStateOf(PrayerPrefs.load(context)) }

    fun update(updated: com.athar.muslim.prayer.PrayerConfig) {
        cfg = updated
        PrayerPrefs.save(context, updated)
        PrayerScheduler.scheduleAll(context)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 22.dp)
    ) {
        item {
            ExtraCard {
                ExtraSwitchRow(
                    title = "الأذان عند دخول الوقت",
                    subtitle = "المؤذن: " + MuezzinCatalog.find(cfg.muezzinId).name,
                    checked = cfg.adhanEnabled,
                    onChecked = { update(cfg.copy(adhanEnabled = it)) }
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                ExtraSwitchRow(
                    title = "التنبيه قبل الصلاة",
                    subtitle = "قبل " + cfg.preMinutes + " دقائق من كل صلاة",
                    checked = cfg.preEnabled,
                    onChecked = { update(cfg.copy(preEnabled = it)) }
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                ExtraSwitchRow(
                    title = "إقامة الصلاة",
                    subtitle = "بعد الأذان بـ " + cfg.iqamaMinutes + " دقائق",
                    checked = cfg.iqamaEnabled,
                    onChecked = { update(cfg.copy(iqamaEnabled = it)) }
                )
            }
        }
        item {
            ExtraCard {
                Text(
                    text = if (cfg.hasLocation) "الموقع الحالي: " + cfg.placeName.ifBlank { "موقعي" } else "لم يتم تحديد الموقع بعد",
                    color = scheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Button(
                    onClick = onOpenFullPrayerSettings,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.primary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("فتح شاشة الصلاة والإعدادات الكاملة", color = scheme.onPrimary, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ===================== القرآن الكريم =====================

@Composable
fun QuranSettingsSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val prefs = remember { context.getSharedPreferences(EXTRA_PREFS, Context.MODE_PRIVATE) }
    var tajweed by remember { mutableStateOf(prefs.getBoolean("mushaf_tajweed", true)) }
    var night by remember { mutableStateOf(prefs.getBoolean("mushaf_night", false)) }
    var listMode by remember { mutableStateOf(prefs.getBoolean("mushaf_list_mode", false)) }
    var fontSp by remember { mutableIntStateOf(prefs.getInt("mushaf_font_sp", 26).coerceIn(12, 60)) }
    var speed by remember { mutableIntStateOf(prefs.getInt("mushaf_scroll_speed", 3).coerceIn(1, 10)) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 22.dp)
    ) {
        item {
            ExtraCard {
                ExtraSwitchRow(
                    title = "إظهار أحكام التجويد",
                    subtitle = "تلوين النص بألوان أحكام التجويد",
                    checked = tajweed,
                    onChecked = {
                        tajweed = it
                        prefs.edit().putBoolean("mushaf_tajweed", it).apply()
                    }
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                ExtraSwitchRow(
                    title = "الوضع الليلي للمصحف",
                    subtitle = "خلفية داكنة مريحة للقراءة ليلاً",
                    checked = night,
                    onChecked = {
                        night = it
                        prefs.edit().putBoolean("mushaf_night", it).apply()
                    }
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                ExtraSwitchRow(
                    title = "عرض الآيات كقائمة",
                    subtitle = "كل آية في سطر مستقل بدل عرض الصفحة",
                    checked = listMode,
                    onChecked = {
                        listMode = it
                        prefs.edit().putBoolean("mushaf_list_mode", it).apply()
                    }
                )
            }
        }
        item {
            ExtraCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("حجم خط المصحف", color = scheme.onSurface, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    Text(fontSp.toString(), color = scheme.primary, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                }
                Slider(
                    value = fontSp.toFloat(),
                    onValueChange = {
                        fontSp = it.toInt().coerceIn(12, 60)
                        prefs.edit().putInt("mushaf_font_sp", fontSp).apply()
                    },
                    valueRange = 12f..60f,
                    steps = 47
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("سرعة التمرير التلقائي", color = scheme.onSurface, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    Text(speed.toString(), color = scheme.primary, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                }
                Slider(
                    value = speed.toFloat(),
                    onValueChange = {
                        speed = it.toInt().coerceIn(1, 10)
                        prefs.edit().putInt("mushaf_scroll_speed", speed).apply()
                    },
                    valueRange = 1f..10f,
                    steps = 8
                )
            }
        }
        item {
            Text(
                text = "يمكنك تغيير القارئ من شاشة الصوتيات، وباقي خيارات المصحف من قائمة الإعدادات داخل القارئ.",
                color = scheme.onSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

// ===================== التخزين والبيانات =====================

private fun folderSize(file: File): Long {
    if (!file.exists()) return 0L
    if (file.isFile) return file.length()
    var total = 0L
    file.listFiles()?.forEach { total += folderSize(it) }
    return total
}

private fun formatSize(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) String.format(Locale.US, "%.1f ميجابايت", mb) else String.format(Locale.US, "%d كيلوبايت", bytes / 1024)
}

private class StorageItem(val key: String, val title: String, val description: String)

private val STORAGE_ITEMS = listOf(
    StorageItem("audio", "تلاوات القرآن المنزَّلة", "ملفات السور الصوتية بعد التنزيل"),
    StorageItem("adhan", "أصوات الأذان", "تسجيلات المؤذنين المنزَّلة"),
    StorageItem("pages", "صفحات المصحف والتفسير", "النص والتجويد والتفسير المحفوظ للقراءة دون إنترنت"),
    StorageItem("hadith", "كتب الأحاديث", "الأقسام المحفوظة من كتب الحديث")
)

private fun storageFiles(context: Context, key: String): List<File> = when (key) {
    "audio" -> (File(context.filesDir, "quran_audio").listFiles()?.filter { it.isDirectory } ?: emptyList())
    "adhan" -> listOf(File(context.filesDir, "adhan"))
    "pages" -> listOf(File(context.filesDir, "quran_pages"))
    else -> listOf(File(context.filesDir, "hadith"))
}

@Composable
fun StorageSettingsSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var sizes by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var confirmKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(refreshTick) {
        sizes = withContext(Dispatchers.IO) {
            STORAGE_ITEMS.associate { item ->
                item.key to storageFiles(context, item.key).sumOf { folderSize(it) }
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 22.dp)
    ) {
        item {
            val total = sizes.values.sum()
            ExtraCard {
                Text("المساحة المستخدمة", color = scheme.onSurfaceVariant, fontSize = 12.sp)
                Text(
                    text = formatSize(total),
                    color = scheme.primary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "كل ما يُنزَّل يُحفظ مرة واحدة ليعمل دون إنترنت، ويمكنك حذفه بأمان وإعادة تنزيله لاحقاً.",
                    color = scheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            }
        }
        STORAGE_ITEMS.forEach { entry ->
            item(key = entry.key) {
                ExtraCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.title, color = scheme.onSurface, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            Text(entry.description, color = scheme.onSurfaceVariant, fontSize = 11.sp)
                        }
                        Text(
                            text = formatSize(sizes[entry.key] ?: 0L),
                            color = scheme.primary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    OutlinedButton(
                        onClick = { confirmKey = entry.key },
                        enabled = (sizes[entry.key] ?: 0L) > 0L,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("حذف الملفات المنزَّلة", color = scheme.error, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    val pending = confirmKey
    if (pending != null) {
        val title = STORAGE_ITEMS.firstOrNull { it.key == pending }?.title.orEmpty()
        AlertDialog(
            onDismissRequest = { confirmKey = null },
            containerColor = scheme.surface,
            title = { Text("تأكيد الحذف", color = scheme.onSurface, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) },
            text = { Text("سيتم حذف: $title. يمكنك تنزيلها مرة أخرى عند الحاجة.", color = scheme.onSurface, fontSize = 14.sp) },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (pending == "audio") QuranPlayer.stop()
                        runCatching { storageFiles(context, pending).forEach { it.deleteRecursively() } }
                        QuranPlayer.downloadTick += 1
                        confirmKey = null
                        refreshTick += 1
                    }
                ) { Text("حذف", color = scheme.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmKey = null }) { Text("إلغاء", color = scheme.onSurface) }
            }
        )
    }
}

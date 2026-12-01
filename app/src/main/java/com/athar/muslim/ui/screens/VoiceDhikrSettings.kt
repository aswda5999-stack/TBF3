package com.athar.muslim.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.athar.muslim.audio.QuranReciters
import com.athar.muslim.audio.VoiceDhikrCatalog
import com.athar.muslim.audio.VoiceDhikrConfig
import com.athar.muslim.audio.VoiceDhikrPrefs
import com.athar.muslim.audio.VoiceDhikrScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val INTERVAL_PRESETS = listOf(5, 10, 20, 30, 60)

private fun intervalLabel(minutes: Int): String = if (minutes == 60) "ساعة" else "$minutes د"

@Composable
private fun VdCard(content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
        border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            content()
        }
    }
}

@Composable
private fun VdTitle(text: String) {
    Text(text = text, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
}

@Composable
private fun VdSwitch(title: String, subtitle: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = scheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            if (subtitle.isNotBlank()) Text(subtitle, color = scheme.onSurfaceVariant, fontSize = 11.5.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(checkedThumbColor = scheme.onPrimary, checkedTrackColor = scheme.primary)
        )
    }
}

@Composable
private fun IntervalChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) scheme.primary else scheme.surface,
        border = BorderStroke(1.dp, if (selected) scheme.primary else scheme.outlineVariant),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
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
private fun HourStepper(label: String, hour: Int, onChange: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = scheme.onSurface, fontSize = 13.5.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { onChange((hour + 23) % 24) },
                shape = RoundedCornerShape(10.dp)
            ) { Text("−", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold) }
            Text(
                text = String.format(Locale.US, "%02d:00", hour),
                color = scheme.primary,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold
            )
            OutlinedButton(
                onClick = { onChange((hour + 1) % 24) },
                shape = RoundedCornerShape(10.dp)
            ) { Text("+", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold) }
        }
    }
}

@Composable
fun VoiceDhikrSettingsSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var cfg by remember { mutableStateOf(VoiceDhikrPrefs.load(context)) }
    var reciterMenu by remember { mutableStateOf(false) }
    var customText by remember { mutableStateOf(cfg.intervalMin.toString()) }
    var prefetching by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var cachedTick by remember { mutableIntStateOf(0) }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun update(updated: VoiceDhikrConfig, reschedule: Boolean) {
        cfg = updated
        VoiceDhikrPrefs.save(context, updated)
        if (reschedule) VoiceDhikrScheduler.scheduleNext(context)
    }

    val total = remember { VoiceDhikrCatalog.totalAyahs() }
    val cachedCount = remember(cfg.reciterFolder, cachedTick, prefetching) {
        VoiceDhikrCatalog.cachedAyahs(context, cfg.reciterFolder)
    }
    val isCustom = cfg.intervalMin !in INTERVAL_PRESETS

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp)
    ) {
        item {
            VdCard {
                VdSwitch(
                    title = "الأذكار الصوتية الدورية",
                    subtitle = if (cfg.enabled) "مفعّلة • كل " + cfg.intervalMin + " دقيقة" else "مطفأة (فعّلها ليبدأ التذكير)",
                    checked = cfg.enabled,
                    onChecked = { enabled ->
                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                            PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        update(cfg.copy(enabled = enabled), true)
                    }
                )
                Text(
                    text = "تذكير هادئ بذكر الله بتلاوة آيات الأذكار بصوت أحد كبار القرّاء، وتتنوّع الأذكار تلقائياً.",
                    color = scheme.onSurfaceVariant,
                    fontSize = 11.5.sp
                )
            }
        }

        item {
            VdCard {
                VdTitle("مدة التكرار")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    INTERVAL_PRESETS.take(3).forEach { minutes ->
                        IntervalChip(
                            label = intervalLabel(minutes),
                            selected = cfg.intervalMin == minutes,
                            onClick = {
                                customText = minutes.toString()
                                update(cfg.copy(intervalMin = minutes), true)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    INTERVAL_PRESETS.drop(3).forEach { minutes ->
                        IntervalChip(
                            label = intervalLabel(minutes),
                            selected = cfg.intervalMin == minutes,
                            onClick = {
                                customText = minutes.toString()
                                update(cfg.copy(intervalMin = minutes), true)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    IntervalChip(
                        label = "مخصص",
                        selected = isCustom,
                        onClick = { },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = customText,
                        onValueChange = { value -> customText = value.filter { it.isDigit() }.take(4) },
                        singleLine = true,
                        label = { Text("مدة مخصصة بالدقائق") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val minutes = customText.toIntOrNull()
                            if (minutes == null || minutes < 1 || minutes > 1440) {
                                Toast.makeText(context, "أدخل مدة بين 1 و 1440 دقيقة", Toast.LENGTH_SHORT).show()
                            } else {
                                update(cfg.copy(intervalMin = minutes), true)
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.primary)
                    ) { Text("حفظ", color = scheme.onPrimary, fontWeight = FontWeight.Bold) }
                }
            }
        }

        item {
            VdCard {
                VdTitle("القارئ والصوت")
                Box {
                    OutlinedButton(
                        onClick = { reciterMenu = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = QuranReciters.byFolder(cfg.reciterFolder).name,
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
                                        fontWeight = if (reciter.folder == cfg.reciterFolder) FontWeight.ExtraBold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    update(cfg.copy(reciterFolder = reciter.folder), false)
                                    reciterMenu = false
                                }
                            )
                        }
                    }
                }
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                VdSwitch(
                    title = "تشغيل الصوت",
                    subtitle = "عند الإطفاء يظهر الإشعار فقط دون صوت",
                    checked = cfg.soundEnabled,
                    onChecked = { update(cfg.copy(soundEnabled = it), false) }
                )
                Text(
                    text = "لا يُشغَّل الصوت أثناء تلاوة القرآن في التطبيق ولا في وضع الصامت.",
                    color = scheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            }
        }

        item {
            VdCard {
                VdTitle("أذكار مميّزة")
                VdSwitch(
                    title = "أذكار يوم الجمعة",
                    subtitle = "الصلاة على النبي ﷺ وسورة الكهف وساعة الإجابة",
                    checked = cfg.fridayEnabled,
                    onChecked = { update(cfg.copy(fridayEnabled = it), false) }
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                VdSwitch(
                    title = "أذكار شهر رمضان",
                    subtitle = "آيات الصيام والقرآن وليلة القدر خلال رمضان",
                    checked = cfg.ramadanEnabled,
                    onChecked = { update(cfg.copy(ramadanEnabled = it), false) }
                )
            }
        }

        item {
            VdCard {
                VdTitle("أوقات الهدوء")
                VdSwitch(
                    title = "عدم الإزعاج في أوقات الراحة",
                    subtitle = "لا تُرسل الأذكار خلال هذه الفترة",
                    checked = cfg.quietEnabled,
                    onChecked = { update(cfg.copy(quietEnabled = it), false) }
                )
                if (cfg.quietEnabled) {
                    HourStepper("من الساعة", cfg.quietStart) { update(cfg.copy(quietStart = it), false) }
                    HourStepper("إلى الساعة", cfg.quietEnd) { update(cfg.copy(quietEnd = it), false) }
                }
            }
        }

        item {
            VdCard {
                VdTitle("تجهيز الأصوات")
                Text(
                    text = "جاهز للعمل دون إنترنت: " + cachedCount + " من " + total,
                    color = scheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                if (prefetching) {
                    LinearProgressIndicator(
                        progress = { if (total > 0) progress.toFloat() / total.toFloat() else 0f },
                        color = scheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                    )
                }
                Button(
                    onClick = {
                        if (!prefetching) {
                            prefetching = true
                            progress = 0
                            val folder = cfg.reciterFolder
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    try {
                                        VoiceDhikrCatalog.prefetchAll(context.applicationContext, folder) { done, _ ->
                                            progress = done
                                        }
                                    } catch (_: Exception) {
                                        false
                                    }
                                }
                                prefetching = false
                                cachedTick += 1
                                Toast.makeText(
                                    context,
                                    if (ok) "تم تجهيز الأصوات" else "تعذّر تجهيز بعض الأصوات. تأكد من الإنترنت وأعد المحاولة.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    },
                    enabled = !prefetching,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.primary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (prefetching) "جاري التجهيز…" else "تجهيز الأصوات الآن",
                        color = scheme.onPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = {
                        val clip = VoiceDhikrCatalog.pickNext(context, cfg)
                        VoiceDhikrScheduler.deliver(context, cfg, clip)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("تجربة الآن", fontWeight = FontWeight.Bold) }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "إن تعذّر جلب الصوت يظهر الذكر في الإشعار برسالة تنبيه دون تشغيل الصوت.",
                    color = scheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            }
        }
    }
}

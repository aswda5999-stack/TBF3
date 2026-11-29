package com.athar.muslim.ui.screens

import android.app.TimePickerDialog
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.widget.Toast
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.athar.muslim.prayer.AdhanService
import com.athar.muslim.prayer.CalcMethods
import com.athar.muslim.prayer.MuezzinCatalog
import com.athar.muslim.prayer.PrayerCities
import com.athar.muslim.prayer.PrayerConfig
import com.athar.muslim.prayer.PrayerEngine
import com.athar.muslim.prayer.PrayerNames
import com.athar.muslim.prayer.PrayerNotifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/** مشغّل معاينة قصير للأصوات (مؤذن أو صوت تنبيه). */
private class PreviewPlayer {
    private var player: MediaPlayer? = null

    fun stop() {
        val current = player
        player = null
        if (current != null) {
            try {
                current.setOnCompletionListener(null)
                current.stop()
            } catch (_: Exception) {
            }
            try {
                current.release()
            } catch (_: Exception) {
            }
        }
    }

    fun play(context: Context, rawRes: Int, file: File?, onDone: () -> Unit): Boolean {
        stop()
        return try {
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            if (file != null) {
                mp.setDataSource(file.absolutePath)
            } else {
                val afd = context.resources.openRawResourceFd(rawRes)
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
            }
            mp.setOnPreparedListener { it.start() }
            mp.setOnCompletionListener {
                stop()
                onDone()
            }
            mp.setOnErrorListener { _, _, _ ->
                stop()
                onDone()
                true
            }
            player = mp
            mp.prepareAsync()
            true
        } catch (_: Exception) {
            stop()
            false
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
        border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = title, color = scheme.primary, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            content()
        }
    }
}

@Composable
private fun SwitchLine(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

@Composable
private fun Stepper(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = scheme.onSurface, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = scheme.primaryContainer
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onMinus) {
                    Icon(Icons.Rounded.Remove, contentDescription = "إنقاص", tint = scheme.primary)
                }
                Text(
                    text = valueText,
                    color = scheme.onPrimaryContainer,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                IconButton(onClick = onPlus) {
                    Icon(Icons.Rounded.Add, contentDescription = "زيادة", tint = scheme.primary)
                }
            }
        }
    }
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) scheme.primaryContainer else scheme.surface,
        border = BorderStroke(1.dp, if (selected) scheme.primary else scheme.outlineVariant),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            RadioButton(selected = selected, onClick = null)
            Text(text = label, color = scheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun signed(value: Int): String = if (value > 0) "+$value د" else "$value د"

@Composable
fun PrayerSettingsPanel(
    cfg: PrayerConfig,
    onChange: (PrayerConfig) -> Unit,
    onUseGps: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val preview = remember { PreviewPlayer() }
    var previewingId by remember { mutableStateOf<String?>(null) }
    var showCities by remember { mutableStateOf(false) }
    var showManualLocation by remember { mutableStateOf(false) }
    var showMuezzins by remember { mutableStateOf(false) }
    var methodMenu by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(setOf<String>()) }
    var downloadTick by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        onDispose { preview.stop() }
    }

    val tz = PrayerEngine.timeZoneOf(cfg)
    val todayTimes = remember(cfg) { PrayerEngine.timesFor(cfg, System.currentTimeMillis(), 0) }

    fun startDownload(id: String, thenPreview: Boolean) {
        if (downloading.contains(id)) return
        downloading = downloading + id
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    MuezzinCatalog.download(context.applicationContext, id)
                } catch (_: Exception) {
                    false
                }
            }
            downloading = downloading - id
            downloadTick += 1
            if (!ok) {
                Toast.makeText(context, "تعذّر تنزيل الصوت. تأكد من الإنترنت وأعد المحاولة.", Toast.LENGTH_LONG).show()
            } else if (thenPreview) {
                val file = MuezzinCatalog.localFileFor(context, id, false)
                if (file != null) {
                    previewingId = "m_" + id
                    val started = preview.play(context, 0, file) { previewingId = null }
                    if (!started) previewingId = null
                }
            }
        }
    }

    fun previewMuezzin(id: String) {
        if (previewingId == "m_" + id) {
            preview.stop()
            previewingId = null
            return
        }
        val file = MuezzinCatalog.localFileFor(context, id, false)
        if (file == null) {
            startDownload(id, true)
        } else {
            previewingId = "m_" + id
            val started = preview.play(context, 0, file) { previewingId = null }
            if (!started) previewingId = null
        }
    }

    fun previewSound(soundId: String) {
        val sound = PrayerNotifier.preSoundById(soundId)
        if (previewingId == "s_" + soundId) {
            preview.stop()
            previewingId = null
        } else if (sound.rawRes != 0) {
            previewingId = "s_" + soundId
            val started = preview.play(context, sound.rawRes, null) { previewingId = null }
            if (!started) previewingId = null
        }
    }

    fun pickTime(prayer: Int) {
        val base = todayTimes?.prayers?.get(prayer)
        val cal = java.util.Calendar.getInstance(tz)
        if (base != null) cal.timeInMillis = base
        TimePickerDialog(
            context,
            TimePickerDialog.OnTimeSetListener { _, hour, minute ->
                val list = cfg.manualTimes.toMutableList()
                list[prayer] = String.format(Locale.US, "%02d:%02d", hour, minute)
                onChange(cfg.copy(manualTimes = list))
            },
            cal.get(java.util.Calendar.HOUR_OF_DAY),
            cal.get(java.util.Calendar.MINUTE),
            false
        ).show()
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع", tint = scheme.primary)
            }
            Text(
                text = "إعدادات الصلاة والأذان",
                color = scheme.onSurface,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp)
        ) {
            // 1) الموقع
            item {
                SectionCard("الموقع") {
                    Text(
                        text = if (cfg.hasLocation) {
                            cfg.placeName.ifBlank { "موقعي" } + String.format(Locale.US, "  (%.3f ، %.3f)", cfg.lat, cfg.lng)
                        } else {
                            "لم يتم تحديد الموقع بعد"
                        },
                        color = scheme.onSurface,
                        fontSize = 14.sp
                    )
                    Button(
                        onClick = onUseGps,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("تحديد موقعي تلقائياً (GPS)", color = scheme.onPrimary, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showCities = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("اختيار مدينة", fontWeight = FontWeight.Bold) }
                        OutlinedButton(
                            onClick = { showManualLocation = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("إحداثيات يدوية", fontWeight = FontWeight.Bold) }
                    }
                }
            }

            // 2) طريقة الحساب
            item {
                SectionCard("طريقة الحساب") {
                    Box {
                        OutlinedButton(
                            onClick = { methodMenu = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = CalcMethods.byId(cfg.methodId).name,
                                color = scheme.onSurface,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text("▾", color = scheme.primary, fontSize = 16.sp)
                        }
                        DropdownMenu(expanded = methodMenu, onDismissRequest = { methodMenu = false }) {
                            CalcMethods.all.forEach { method ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = method.name,
                                            fontWeight = if (method.id == cfg.methodId) FontWeight.ExtraBold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        onChange(cfg.copy(methodId = method.id))
                                        methodMenu = false
                                    }
                                )
                            }
                        }
                    }
                    Text("وقت صلاة العصر", color = scheme.onSurfaceVariant, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        ChoiceChip("الجمهور", !cfg.asrHanafi, { onChange(cfg.copy(asrHanafi = false)) }, Modifier.weight(1f))
                        ChoiceChip("الحنفي", cfg.asrHanafi, { onChange(cfg.copy(asrHanafi = true)) }, Modifier.weight(1f))
                    }
                }
            }

            // 3) ضبط المواقيت يدوياً
            item {
                SectionCard("ضبط المواقيت بالساعات والدقائق") {
                    Text(
                        text = "عدّل أي صلاة بالدقائق (+ / −) أو ثبّت لها وقتاً يدوياً بالساعة والدقيقة.",
                        color = scheme.onSurfaceVariant,
                        fontSize = 12.5.sp
                    )
                    for (prayer in 0..4) {
                        val manual = cfg.manualTimes.getOrElse(prayer) { "" }
                        val computed = todayTimes?.prayers?.get(prayer)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (prayer > 0) HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.6f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(PrayerNames.ar[prayer], color = scheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    text = (if (computed != null) PrayerEngine.formatTime12(computed, tz) else "--:--") +
                                        if (manual.isNotBlank()) "  • يدوي" else "",
                                    color = scheme.primary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Stepper(
                                label = "تعديل بالدقائق",
                                valueText = signed(cfg.offsets.getOrElse(prayer) { 0 }),
                                onMinus = {
                                    val list = cfg.offsets.toMutableList()
                                    list[prayer] = (list[prayer] - 1).coerceIn(-60, 60)
                                    onChange(cfg.copy(offsets = list))
                                },
                                onPlus = {
                                    val list = cfg.offsets.toMutableList()
                                    list[prayer] = (list[prayer] + 1).coerceIn(-60, 60)
                                    onChange(cfg.copy(offsets = list))
                                }
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { pickTime(prayer) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text("ضبط الوقت يدوياً", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                                if (manual.isNotBlank()) {
                                    TextButton(
                                        onClick = {
                                            val list = cfg.manualTimes.toMutableList()
                                            list[prayer] = ""
                                            onChange(cfg.copy(manualTimes = list))
                                        }
                                    ) { Text("إلغاء الضبط اليدوي", color = scheme.error, fontSize = 13.sp) }
                                }
                            }
                        }
                    }
                }
            }

            // 4) الأذان
            item {
                SectionCard("الأذان") {
                    SwitchLine("تشغيل الأذان عند دخول الوقت", cfg.adhanEnabled) { onChange(cfg.copy(adhanEnabled = it)) }
                    val muezzin = MuezzinCatalog.find(cfg.muezzinId)
                    val ready = remember(downloadTick, cfg.muezzinId) { MuezzinCatalog.isDownloaded(context, cfg.muezzinId) }
                    Text(
                        text = "المؤذن: " + muezzin.name + " (" + muezzin.place + ")",
                        color = scheme.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (ready) "الصوت جاهز ويعمل دون إنترنت" else "الصوت غير منزَّل بعد (يُنزَّل مرة واحدة فقط)",
                        color = if (ready) scheme.primary else scheme.onSurfaceVariant,
                        fontSize = 12.5.sp
                    )
                    Button(
                        onClick = { showMuezzins = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("اختيار المؤذن (15 مؤذناً)", color = scheme.onPrimary, fontWeight = FontWeight.Bold) }
                }
            }

            // 5) قبل الصلاة
            item {
                SectionCard("التنبيه قبل الصلاة") {
                    SwitchLine("تنبيه قبل دخول الوقت", cfg.preEnabled) { onChange(cfg.copy(preEnabled = it)) }
                    Stepper(
                        label = "قبل الصلاة بـ",
                        valueText = cfg.preMinutes.toString() + " د",
                        onMinus = { onChange(cfg.copy(preMinutes = (cfg.preMinutes - 1).coerceIn(1, 60))) },
                        onPlus = { onChange(cfg.copy(preMinutes = (cfg.preMinutes + 1).coerceIn(1, 60))) }
                    )
                    Text("صوت التنبيه", color = scheme.onSurfaceVariant, fontSize = 13.sp)
                    PrayerNotifier.preSounds.forEach { sound ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onChange(cfg.copy(preSound = sound.id)) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = cfg.preSound == sound.id, onClick = { onChange(cfg.copy(preSound = sound.id)) })
                            Text(
                                text = sound.name,
                                color = scheme.onSurface,
                                fontSize = 15.sp,
                                modifier = Modifier.weight(1f)
                            )
                            if (sound.rawRes != 0) {
                                IconButton(onClick = { previewSound(sound.id) }) {
                                    Icon(
                                        imageVector = if (previewingId == "s_" + sound.id) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        contentDescription = "معاينة",
                                        tint = scheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6) الإقامة
            item {
                SectionCard("إقامة الصلاة") {
                    SwitchLine("تنبيه الإقامة بعد الأذان", cfg.iqamaEnabled) { onChange(cfg.copy(iqamaEnabled = it)) }
                    Stepper(
                        label = "بعد الأذان بـ",
                        valueText = cfg.iqamaMinutes.toString() + " د",
                        onMinus = { onChange(cfg.copy(iqamaMinutes = (cfg.iqamaMinutes - 1).coerceIn(1, 60))) },
                        onPlus = { onChange(cfg.copy(iqamaMinutes = (cfg.iqamaMinutes + 1).coerceIn(1, 60))) }
                    )
                }
            }

            // 7) اختبار
            item {
                SectionCard("تجربة التنبيهات") {
                    OutlinedButton(
                        onClick = {
                            try {
                                AdhanService.start(context, PrayerNames.DHUHR)
                            } catch (_: Exception) {
                                Toast.makeText(context, "تعذّر تشغيل الأذان التجريبي", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("تجربة الأذان", fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = {
                            PrayerNotifier.ensureChannels(context)
                            PrayerNotifier.showPre(context, cfg, PrayerNames.ASR, cfg.preMinutes, "3:15 م")
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("تجربة التنبيه قبل الصلاة", fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = {
                            PrayerNotifier.ensureChannels(context)
                            PrayerNotifier.showIqama(context, PrayerNames.MAGHRIB)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("تجربة تنبيه الإقامة", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }

    // نافذة اختيار المدينة
    if (showCities) {
        var query by remember { mutableStateOf("") }
        val filtered = remember(query) {
            val q = query.trim()
            if (q.isBlank()) PrayerCities.all else PrayerCities.all.filter { it.name.contains(q) }
        }
        AlertDialog(
            onDismissRequest = { showCities = false },
            containerColor = scheme.surface,
            title = { Text("اختيار المدينة", color = scheme.onSurface, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) },
            text = {
                Column {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        placeholder = { Text("ابحث عن مدينة") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.heightIn(max = 340.dp)) {
                        items(filtered, key = { it.id }) { city ->
                            Text(
                                text = city.name,
                                color = scheme.onSurface,
                                fontSize = 16.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onChange(
                                            cfg.copy(
                                                locationMode = "city",
                                                hasLocation = true,
                                                lat = city.lat,
                                                lng = city.lng,
                                                placeName = city.name,
                                                tzId = city.tz,
                                                methodId = city.method
                                            )
                                        )
                                        showCities = false
                                    }
                                    .padding(vertical = 11.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCities = false }) { Text("إغلاق", color = scheme.primary) } }
        )
    }

    // نافذة الإحداثيات اليدوية
    if (showManualLocation) {
        var latText by remember { mutableStateOf(if (cfg.hasLocation) cfg.lat.toString() else "") }
        var lngText by remember { mutableStateOf(if (cfg.hasLocation) cfg.lng.toString() else "") }
        var nameText by remember { mutableStateOf(cfg.placeName) }
        AlertDialog(
            onDismissRequest = { showManualLocation = false },
            containerColor = scheme.surface,
            title = { Text("إحداثيات يدوية", color = scheme.onSurface, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nameText,
                        onValueChange = { nameText = it },
                        singleLine = true,
                        label = { Text("اسم المكان (اختياري)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = latText,
                        onValueChange = { latText = it },
                        singleLine = true,
                        label = { Text("خط العرض (مثال 31.77)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = lngText,
                        onValueChange = { lngText = it },
                        singleLine = true,
                        label = { Text("خط الطول (مثال 35.21)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val lat = latText.trim().toDoubleOrNull()
                        val lng = lngText.trim().toDoubleOrNull()
                        if (lat == null || lng == null || lat !in -90.0..90.0 || lng !in -180.0..180.0) {
                            Toast.makeText(context, "أدخل إحداثيات صحيحة", Toast.LENGTH_SHORT).show()
                        } else {
                            onChange(
                                cfg.copy(
                                    locationMode = "manual",
                                    hasLocation = true,
                                    lat = lat,
                                    lng = lng,
                                    placeName = nameText.trim().ifBlank { "موقع مخصص" },
                                    tzId = ""
                                )
                            )
                            showManualLocation = false
                        }
                    }
                ) { Text("حفظ", color = scheme.primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showManualLocation = false }) { Text("إلغاء", color = scheme.onSurface) } }
        )
    }

    // نافذة اختيار المؤذن
    if (showMuezzins) {
        AlertDialog(
            onDismissRequest = {
                preview.stop()
                previewingId = null
                showMuezzins = false
            },
            containerColor = scheme.surface,
            title = { Text("اختيار المؤذن", color = scheme.onSurface, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(MuezzinCatalog.all, key = { it.id }) { muezzin ->
                        val isDownloaded = remember(downloadTick, muezzin.id) { MuezzinCatalog.isDownloaded(context, muezzin.id) }
                        val isLoading = downloading.contains(muezzin.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onChange(cfg.copy(muezzinId = muezzin.id))
                                    if (!isDownloaded) startDownload(muezzin.id, false)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = cfg.muezzinId == muezzin.id,
                                onClick = {
                                    onChange(cfg.copy(muezzinId = muezzin.id))
                                    if (!isDownloaded) startDownload(muezzin.id, false)
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(muezzin.name, color = scheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text(muezzin.place, color = scheme.onSurfaceVariant, fontSize = 12.sp)
                            }
                            if (isLoading) {
                                CircularProgressIndicator(
                                    color = scheme.primary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = if (isDownloaded) Icons.Rounded.CheckCircle else Icons.Rounded.Download,
                                    contentDescription = null,
                                    tint = if (isDownloaded) scheme.primary else scheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = { previewMuezzin(muezzin.id) }) {
                                Icon(
                                    imageVector = if (previewingId == "m_" + muezzin.id) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = "استماع",
                                    tint = scheme.primary
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        preview.stop()
                        previewingId = null
                        showMuezzins = false
                    }
                ) { Text("تم", color = scheme.primary, fontWeight = FontWeight.Bold) }
            }
        )
    }
}

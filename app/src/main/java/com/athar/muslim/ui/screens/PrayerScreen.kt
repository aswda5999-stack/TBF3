package com.athar.muslim.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.athar.muslim.prayer.PrayerConfig
import com.athar.muslim.prayer.PrayerEngine
import com.athar.muslim.prayer.PrayerLocation
import com.athar.muslim.prayer.PrayerNames
import com.athar.muslim.prayer.PrayerPrefs
import com.athar.muslim.prayer.PrayerScheduler
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val HIJRI_MONTHS = listOf(
    "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
    "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
)

private fun hijriDateText(): String {
    return try {
        val cal = android.icu.util.IslamicCalendar()
        cal.calculationType = android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
        val day = cal.get(android.icu.util.Calendar.DAY_OF_MONTH)
        val month = cal.get(android.icu.util.Calendar.MONTH)
        val year = cal.get(android.icu.util.Calendar.YEAR)
        day.toString() + " " + HIJRI_MONTHS.getOrElse(month) { "" } + " " + year + " هـ"
    } catch (_: Throwable) {
        ""
    }
}

private fun prayerIcon(index: Int): ImageVector = when (index) {
    PrayerNames.FAJR -> Icons.Rounded.WbTwilight
    PrayerNames.DHUHR -> Icons.Rounded.LightMode
    PrayerNames.ASR -> Icons.Rounded.WbSunny
    PrayerNames.MAGHRIB -> Icons.Rounded.WbTwilight
    else -> Icons.Rounded.Bedtime
}

@Composable
fun PrayerScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var cfg by remember { mutableStateOf(PrayerPrefs.load(context)) }
    var showSettings by remember { mutableStateOf(false) }

    fun applyConfig(newConfig: PrayerConfig) {
        cfg = newConfig
        PrayerPrefs.save(context, newConfig)
        PrayerScheduler.scheduleAll(context)
    }

    fun applyGpsLocation() {
        val location = PrayerLocation.lastKnown(context)
        if (location == null) {
            Toast.makeText(
                context,
                "تعذّر العثور على موقعك. فعّل خدمة الموقع (GPS) ثم أعد المحاولة، أو اختر مدينتك.",
                Toast.LENGTH_LONG
            ).show()
        } else {
            applyConfig(
                cfg.copy(
                    locationMode = "gps",
                    hasLocation = true,
                    lat = location.latitude,
                    lng = location.longitude,
                    placeName = "موقعي الحالي",
                    tzId = ""
                )
            )
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) {
            applyGpsLocation()
        } else {
            Toast.makeText(context, "لم يُمنح إذن الموقع. يمكنك اختيار مدينتك يدوياً.", Toast.LENGTH_LONG).show()
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    fun requestGps() {
        if (PrayerLocation.hasPermission(context)) {
            applyGpsLocation()
        } else {
            locationLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    BackHandler(enabled = showSettings) { showSettings = false }

    if (showSettings) {
        PrayerSettingsPanel(
            cfg = cfg,
            onChange = { updated -> applyConfig(updated) },
            onUseGps = { requestGps() },
            onBack = { showSettings = false },
            modifier = modifier
        )
    } else {
        PrayerMainContent(
            cfg = cfg,
            onChange = { updated -> applyConfig(updated) },
            onUseGps = { requestGps() },
            onOpenSettings = { showSettings = true },
            modifier = modifier
        )
    }
}

@Composable
private fun PrayerMainContent(
    cfg: PrayerConfig,
    onChange: (PrayerConfig) -> Unit,
    onUseGps: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000L - (now % 1000L) + 5L)
        }
    }

    val tz = PrayerEngine.timeZoneOf(cfg)
    val key = now / 600_000L
    val today = remember(cfg, key) { PrayerEngine.timesFor(cfg, now, 0) }
    val tomorrow = remember(cfg, key) { PrayerEngine.timesFor(cfg, now, 1) }
    val yesterday = remember(cfg, key) { PrayerEngine.timesFor(cfg, now, -1) }

    var nextIndex = 0
    var nextTime = 0L
    var prevTime = 0L
    if (today != null) {
        val upcoming = today.prayers.indexOfFirst { it > now }
        if (upcoming >= 0) {
            nextIndex = upcoming
            nextTime = today.prayers[upcoming]
            prevTime = if (upcoming > 0) today.prayers[upcoming - 1] else (yesterday?.prayers?.get(4) ?: (nextTime - 8 * 3_600_000L))
        } else {
            nextIndex = 0
            nextTime = tomorrow?.prayers?.get(0) ?: (now + 3_600_000L)
            prevTime = today.prayers[4]
        }
    }
    val progress = if (nextTime > prevTime) ((now - prevTime).toFloat() / (nextTime - prevTime).toFloat()).coerceIn(0f, 1f) else 0f

    val gregorian = remember(now / 3_600_000L) {
        SimpleDateFormat("EEEE، d MMMM yyyy", Locale("ar")).format(Date())
    }
    val hijri = remember(now / 3_600_000L) { hijriDateText() }
    val exactAllowed = remember(now / 60_000L) { PrayerScheduler.canScheduleExact(context) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp)
    ) {
        // الساعة الرقمية مع الثواني
        item {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = scheme.primary,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = PrayerEngine.formatTime12(now, tz, withSeconds = true),
                        color = scheme.onPrimary,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = gregorian, color = scheme.onPrimary.copy(alpha = 0.92f), fontSize = 14.sp)
                    if (hijri.isNotBlank()) {
                        Text(text = hijri, color = scheme.onPrimary.copy(alpha = 0.85f), fontSize = 13.sp)
                    }
                    if (cfg.hasLocation) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = scheme.onPrimary.copy(alpha = 0.9f),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(
                                text = cfg.placeName.ifBlank { "موقعي" },
                                color = scheme.onPrimary.copy(alpha = 0.9f),
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }

        if (!cfg.hasLocation || today == null) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = scheme.surface),
                    border = BorderStroke(1.dp, scheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "حدّد موقعك لعرض مواقيت الصلاة",
                            color = scheme.onSurface,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "نحسب المواقيت على جهازك دون إنترنت، وتصلك تنبيهات الأذان تلقائياً.",
                            color = scheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onUseGps,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = scheme.primary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("تحديد موقعي تلقائياً", color = scheme.onPrimary, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onOpenSettings,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("اختيار مدينة أو إدخال إحداثيات", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            // الصلاة القادمة والعد التنازلي
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = scheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "الصلاة القادمة",
                            color = scheme.onPrimaryContainer.copy(alpha = 0.8f),
                            fontSize = 13.sp
                        )
                        Text(
                            text = PrayerNames.ar[nextIndex] + " • " + PrayerEngine.formatTime12(nextTime, tz),
                            color = scheme.onPrimaryContainer,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = PrayerEngine.formatCountdown(nextTime - now),
                            color = scheme.primary,
                            fontSize = 38.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.sp
                        )
                        Text(
                            text = "متبقٍّ على الأذان",
                            color = scheme.onPrimaryContainer.copy(alpha = 0.8f),
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            color = scheme.tertiary,
                            trackColor = scheme.surface.copy(alpha = 0.6f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                        )
                    }
                }
            }

            // قائمة المواقيت
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = scheme.surface),
                    border = BorderStroke(1.dp, scheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        for (index in 0..4) {
                            if (index == 1) {
                                SunriseRow(time = PrayerEngine.formatTime12(today.sunrise, tz))
                                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.6f))
                            }
                            PrayerRow(
                                index = index,
                                time = PrayerEngine.formatTime12(today.prayers[index], tz),
                                isNext = index == nextIndex,
                                isPassed = today.prayers[index] <= now && !(nextIndex == 0 && now > today.prayers[4]),
                                enabled = cfg.prayerEnabled.getOrElse(index) { true },
                                onToggle = {
                                    val updated = cfg.prayerEnabled.toMutableList()
                                    updated[index] = !updated[index]
                                    onChange(cfg.copy(prayerEnabled = updated))
                                }
                            )
                            if (index < 4) {
                                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.6f))
                            }
                        }
                    }
                }
            }
        }

        // مفاتيح سريعة
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = scheme.surface),
                border = BorderStroke(1.dp, scheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    QuickSwitch("الأذان عند دخول الوقت", cfg.adhanEnabled) { onChange(cfg.copy(adhanEnabled = it)) }
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.6f))
                    QuickSwitch(
                        "تنبيه قبل الصلاة بـ " + cfg.preMinutes + " دقائق",
                        cfg.preEnabled
                    ) { onChange(cfg.copy(preEnabled = it)) }
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.6f))
                    QuickSwitch("إقامة الصلاة بعد الأذان", cfg.iqamaEnabled) { onChange(cfg.copy(iqamaEnabled = it)) }
                }
            }
        }

        if (!exactAllowed) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = scheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "لضمان وصول الأذان في وقته بدقة، اسمح للتطبيق بالمنبّهات الدقيقة.",
                            color = scheme.onErrorContainer,
                            fontSize = 13.sp
                        )
                        Button(
                            onClick = { openExactAlarmSettings(context) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("فتح الإعدادات", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            Button(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = scheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.size(8.dp))
                Text("إعدادات المواقيت والأذان", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            }
        }
    }
}

private fun openExactAlarmSettings(context: Context) {
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:" + context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}

@Composable
private fun SunriseRow(time: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
                Icons.Rounded.WbSunny,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Text(text = "الشروق", color = scheme.onSurfaceVariant, fontSize = 15.sp)
        }
        Text(text = time, color = scheme.onSurfaceVariant, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PrayerRow(
    index: Int,
    time: String,
    isNext: Boolean,
    isPassed: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val contentColor = if (isPassed && !isNext) scheme.onSurfaceVariant else scheme.onSurface
    Surface(
        color = if (isNext) scheme.primaryContainer.copy(alpha = 0.55f) else scheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = CircleShape,
                    color = if (isNext) scheme.primary else scheme.primaryContainer,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = prayerIcon(index),
                            contentDescription = null,
                            tint = if (isNext) scheme.onPrimary else scheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Text(
                    text = PrayerNames.ar[index],
                    color = contentColor,
                    fontSize = 17.sp,
                    fontWeight = if (isNext) FontWeight.ExtraBold else FontWeight.Bold
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = time,
                    color = if (isNext) scheme.primary else contentColor,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                IconButton(onClick = onToggle) {
                    Icon(
                        imageVector = if (enabled) Icons.Rounded.Notifications else Icons.Rounded.NotificationsOff,
                        contentDescription = "تنبيه الصلاة",
                        tint = if (enabled) scheme.primary else scheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickSwitch(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = scheme.onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

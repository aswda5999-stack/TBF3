package com.athar.muslim.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.athar.muslim.prayer.PrayerEngine
import com.athar.muslim.prayer.PrayerNames
import com.athar.muslim.prayer.PrayerPrefs
import kotlinx.coroutines.delay

private val SUN_COLOR = Color(0xFFE8A200)
private val MOON_COLOR = Color(0xFF6F7FD8)

private class StripSlot(val label: String, val icon: ImageVector, val isMoon: Boolean)

private val SLOTS = listOf(
    StripSlot("الفجر", Icons.Rounded.DarkMode, true),
    StripSlot("الشروق", Icons.Rounded.WbTwilight, false),
    StripSlot("الظهر", Icons.Rounded.WbSunny, false),
    StripSlot("العصر", Icons.Rounded.LightMode, false),
    StripSlot("المغرب", Icons.Rounded.WbTwilight, false),
    StripSlot("العشاء", Icons.Rounded.Bedtime, true)
)

/**
 * شريط الصلاة في أعلى الشاشة الرئيسية: الصلاة القادمة مع عدّاد تنازلي،
 * وتحتها كل المواقيت (فجر، شروق، ظهر، عصر، مغرب، عشاء) بأيقونة شمس أو قمر.
 */
@Composable
fun PrayerHomeStrip(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var cfg by remember { mutableStateOf(PrayerPrefs.load(context)) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        var counter = 0
        while (true) {
            now = System.currentTimeMillis()
            if (counter % 5 == 0) cfg = PrayerPrefs.load(context)
            counter++
            delay(1000L - (now % 1000L) + 5L)
        }
    }

    val tz = PrayerEngine.timeZoneOf(cfg)
    val key = now / 600_000L
    val today = remember(cfg, key) { PrayerEngine.timesFor(cfg, now, 0) }
    val tomorrow = remember(cfg, key) { PrayerEngine.timesFor(cfg, now, 1) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.primaryContainer.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        if (today == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(22.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("مواقيت الصلاة والأذان", color = scheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                    Text("حدّد موقعك لتظهر المواقيت وتصلك تنبيهات الأذان", color = scheme.onSurfaceVariant, fontSize = 11.sp)
                }
                Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(20.dp))
            }
        } else {
            var nextIndex = 0
            var nextTime = 0L
            val upcoming = today.prayers.indexOfFirst { it > now }
            if (upcoming >= 0) {
                nextIndex = upcoming
                nextTime = today.prayers[upcoming]
            } else {
                nextIndex = 0
                nextTime = tomorrow?.prayers?.get(0) ?: (now + 3_600_000L)
            }
            // موضع الصلاة القادمة داخل الشريط (الشروق بين الفجر والظهر)
            val nextSlot = if (nextIndex == 0) 0 else nextIndex + 1
            val slotTimes = listOf(
                today.prayers[0], today.sunrise, today.prayers[1],
                today.prayers[2], today.prayers[3], today.prayers[4]
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("متبقٍّ على أذان", color = scheme.onSurfaceVariant, fontSize = 11.sp)
                        Text(
                            text = PrayerNames.ar[nextIndex],
                            color = scheme.primary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = PrayerEngine.formatCountdown(nextTime - now),
                        color = scheme.onSurface,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    SLOTS.forEachIndexed { index, slot ->
                        val highlighted = index == nextSlot
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (highlighted) scheme.surface else Color.Transparent,
                            border = if (highlighted) BorderStroke(1.dp, scheme.primary.copy(alpha = 0.6f)) else null,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = slot.label,
                                    color = if (highlighted) scheme.primary else scheme.onSurfaceVariant,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (highlighted) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Icon(
                                    imageVector = slot.icon,
                                    contentDescription = null,
                                    tint = if (slot.isMoon) MOON_COLOR else SUN_COLOR,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = PrayerEngine.formatTime12(slotTimes[index], tz),
                                    color = scheme.onSurface,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

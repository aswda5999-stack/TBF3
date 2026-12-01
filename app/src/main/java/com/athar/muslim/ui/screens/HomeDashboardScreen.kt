package com.athar.muslim.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.athar.muslim.data.KingFahadQuranRepository
import com.athar.muslim.data.QuranPageRepository
import com.athar.muslim.ui.components.SoundHelper
import com.athar.muslim.ui.screens.buttons.HomeQuickAction
import com.athar.muslim.ui.screens.buttons.HomeQuickActionRegistry

/** نص «آخر قراءة» من القرآن الكريم (سورة وصفحة) أو دعوة للبدء. */
private fun lastQuranReadingText(context: Context): String {
    val prefs = context.getSharedPreferences("athar_muslim_prefs", Context.MODE_PRIVATE)
    val page = prefs.getInt("mushaf_last_page", 0)
    if (page <= 0) return "لم تبدأ القراءة بعد • اضغط للبدء من الفهرس"
    var surah = prefs.getInt("mushaf_last_surah", 0)
    if (surah <= 0) {
        // تقدير السورة من صفحة بدايتها عند عدم وجود سورة محفوظة
        val starts = QuranPageRepository.SURAH_START_PAGES
        for (i in starts.indices) {
            if (starts[i] <= page) surah = i + 1
        }
    }
    val name = KingFahadQuranRepository.getFullSurahIndex().firstOrNull { it.number == surah }?.name
    return (if (name != null) "$name • " else "") + "صفحة $page"
}

@Composable
fun HomeDashboardScreen(
    soundEnabled: Boolean = true,
    hapticEnabled: Boolean = true,
    onActionClick: (HomeQuickAction) -> Unit,
    onOpenLastReading: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val view = LocalView.current
    val actions = HomeQuickActionRegistry.orderedActions()
    val rows = actions.chunked(4)
    val lastReading = remember { lastQuranReadingText(context) }

    fun triggerSafePress(action: HomeQuickAction) {
        runCatching {
            val isZikrStyle = action == HomeQuickAction.AZKAR ||
                action == HomeQuickAction.DUA ||
                action == HomeQuickAction.TASBIH
            if (isZikrStyle) {
                SoundHelper.playZikrPressSound(
                    enabled = soundEnabled,
                    isCompletion = false,
                    view = view,
                    hapticEnabled = hapticEnabled
                )
            } else {
                SoundHelper.playSystemTouchSound(
                    context = context,
                    enabled = soundEnabled,
                    view = view,
                    hapticEnabled = hapticEnabled
                )
            }
        }
        runCatching {
            onActionClick(action)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background)
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 20.dp)
    ) {
        item(key = "last_reading") {
            Card(
                onClick = {
                    runCatching {
                        SoundHelper.playSystemTouchSound(
                            context = context,
                            enabled = soundEnabled,
                            view = view,
                            hapticEnabled = hapticEnabled
                        )
                    }
                    onOpenLastReading()
                },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = scheme.surface),
                border = BorderStroke(1.dp, scheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = scheme.primaryContainer,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.BookmarkAdded,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "آخر قراءة",
                            color = scheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = lastReading,
                            color = scheme.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        items(rows, key = { row -> row.first().id }) { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { action ->
                    QuickGridButton(
                        action = action,
                        onClick = { triggerSafePress(action) },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(4 - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun QuickGridButton(
    action: HomeQuickAction,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
        border = BorderStroke(1.dp, scheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.height(84.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 2.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = scheme.primaryContainer,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = action.title,
                        tint = scheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = action.title,
                color = scheme.onSurface,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

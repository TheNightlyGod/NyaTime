package xyz.lukioff.nyatime.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import xyz.lukioff.nyatime.R
import xyz.lukioff.nyatime.data.ThemeMode
import xyz.lukioff.nyatime.data.ThemeRepository
import xyz.lukioff.nyatime.data.WidgetBackgroundStyle
import xyz.lukioff.nyatime.data.WidgetConfig
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun ClockPreviewCard(
    config: WidgetConfig,
    selectedSlot: Int,
    onSelectSlot: (Int) -> Unit,
    onShuffleClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(500L)
        }
    }

    val calendar = remember(nowMillis) {
        Calendar.getInstance().apply { timeInMillis = nowMillis }
    }
    val hour24 = calendar.get(Calendar.HOUR_OF_DAY)
    val displayHour = if (config.use24Hour) hour24 else (hour24 % 12).let { if (it == 0) 12 else it }
    val minute = calendar.get(Calendar.MINUTE)
    val second = calendar.get(Calendar.SECOND)
    val colonVisible = !config.blinkingColon || ((nowMillis / 550L) % 2L == 0L)

    val digits = intArrayOf(
        displayHour / 10,
        displayHour % 10,
        minute / 10,
        minute % 10,
        second / 10,
        second % 10
    )

    val slotLabels = listOf(
        stringResource(R.string.slot_h1),
        stringResource(R.string.slot_h2),
        stringResource(R.string.slot_m1),
        stringResource(R.string.slot_m2),
        stringResource(R.string.slot_s1),
        stringResource(R.string.slot_s2)
    )

    val isPerDigit = config.mode == ThemeMode.PER_DIGIT
    val isRandom = config.mode == ThemeMode.RANDOM_ALL || config.mode == ThemeMode.RANDOM_EACH

    // Wallpaper-style stage behind the widget preview
    val stageGradient = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.tertiaryContainer
        )
    )

    val (widgetBgColor, widgetBorderColor, textPrimary, textSecondary) = when (config.backgroundStyle) {
        WidgetBackgroundStyle.TRANSPARENT -> Quad(
            Color.Transparent,
            Color.White.copy(alpha = 0.25f),
            Color.White,
            Color.White.copy(alpha = 0.85f)
        )
        WidgetBackgroundStyle.MATERIAL_TONAL -> Quad(
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.outlineVariant,
            MaterialTheme.colorScheme.onSurface,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        WidgetBackgroundStyle.FROSTED_GLASS -> Quad(
            MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
            Color.White.copy(alpha = 0.45f),
            MaterialTheme.colorScheme.onSurface,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        WidgetBackgroundStyle.DARK_CARD -> Quad(
            Color(0xEB141218),
            Color.White.copy(alpha = 0.14f),
            Color(0xFFF5EFF7),
            Color(0xFFCAC4D0)
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(stageGradient)
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Actual widget surface preview
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(widgetBgColor)
                    .border(1.dp, widgetBorderColor, RoundedCornerShape(26.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (config.showSeconds) 80.dp else 96.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    val activeSlots = if (config.showSeconds) 6 else 4
                    for (slot in 0 until activeSlots) {
                        if (slot == 2) {
                            Text(
                                text = ":",
                                fontSize = if (config.showSeconds) 24.sp else 32.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary,
                                modifier = Modifier
                                    .padding(horizontal = 2.dp)
                                    .alpha(if (colonVisible) 1f else 0.22f)
                            )
                        } else if (slot == 4) {
                            Text(
                                text = ":",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary,
                                modifier = Modifier.padding(horizontal = 2.dp)
                            )
                        }

                        val themeId = config.effectiveThemeIdForSlot(slot)
                        val theme = remember(themeId) { ThemeRepository.findTheme(context, themeId) }
                        val isSelected = isPerDigit && selectedSlot == slot
                        val highlightColor by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            label = "slot_border"
                        )

                        Box(
                            modifier = Modifier
                                .weight(if (slot >= 4) 0.85f else 1f)
                                .height(if (config.showSeconds) 76.dp else 92.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .then(
                                    if (isPerDigit) {
                                        Modifier
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                                else Color.Transparent
                                            )
                                            .border(
                                                width = if (isSelected) 2.dp else 1.dp,
                                                color = if (isSelected) highlightColor else textSecondary.copy(alpha = 0.22f),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .clickable { onSelectSlot(slot) }
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            LiveDigitView(
                                theme = theme,
                                digit = digits[slot],
                                animateGif = config.livingDigits,
                                livingBounce = config.livingDigits,
                                phaseIndex = slot,
                                maxHeightPx = 180
                            )
                            if (isPerDigit) {
                                Text(
                                    text = slotLabels[slot],
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else textSecondary,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.82f))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }

                if (config.showDate || !config.use24Hour) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (config.showDate) {
                            val dateFmt = remember { SimpleDateFormat("EEE, d MMM", Locale.getDefault()) }
                            Text(
                                text = dateFmt.format(calendar.time),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = textSecondary
                            )
                        }
                        if (!config.use24Hour) {
                            if (config.showDate) Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (hour24 < 12) "AM" else "PM",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = textSecondary
                            )
                        }
                    }
                }
            }

            if (isRandom) {
                Spacer(modifier = Modifier.height(10.dp))
                FilledTonalButton(onClick = onShuffleClick) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.reroll_now))
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

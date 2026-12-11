package xyz.lukioff.nyatime.ui.components

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import xyz.lukioff.nyatime.R
import xyz.lukioff.nyatime.data.AutoShuffleInterval
import xyz.lukioff.nyatime.data.ThemeMode
import xyz.lukioff.nyatime.data.WidgetBackgroundStyle
import xyz.lukioff.nyatime.data.WidgetConfig
import xyz.lukioff.nyatime.widget.ClockAlarmScheduler

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    config: WidgetConfig,
    onConfigChange: (WidgetConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val canExact = ClockAlarmScheduler.canScheduleExactAlarms(context)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.close))
                }
            }

            // Background style
            Text(
                text = stringResource(R.string.section_style),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val styles = listOf(
                    WidgetBackgroundStyle.TRANSPARENT to R.string.bg_transparent,
                    WidgetBackgroundStyle.MATERIAL_TONAL to R.string.bg_tonal,
                    WidgetBackgroundStyle.FROSTED_GLASS to R.string.bg_frosted,
                    WidgetBackgroundStyle.DARK_CARD to R.string.bg_dark
                )
                styles.forEach { (style, labelRes) ->
                    FilterChip(
                        selected = config.backgroundStyle == style,
                        onClick = { onConfigChange(config.copy(backgroundStyle = style)) },
                        label = { Text(stringResource(labelRes)) }
                    )
                }
            }

            // Auto-shuffle interval (visible in Random modes)
            if (config.mode == ThemeMode.RANDOM_ALL || config.mode == ThemeMode.RANDOM_EACH) {
                HorizontalDivider()
                Text(
                    text = stringResource(R.string.section_auto_shuffle),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val intervals = listOf(
                        AutoShuffleInterval.MANUAL to R.string.shuffle_manual,
                        AutoShuffleInterval.EVERY_MINUTE to R.string.shuffle_1m,
                        AutoShuffleInterval.EVERY_15_MIN to R.string.shuffle_15m,
                        AutoShuffleInterval.EVERY_HOUR to R.string.shuffle_1h
                    )
                    intervals.forEach { (interval, labelRes) ->
                        FilterChip(
                            selected = config.autoShuffle == interval,
                            onClick = { onConfigChange(config.copy(autoShuffle = interval)) },
                            label = { Text(stringResource(labelRes)) }
                        )
                    }
                }
            }

            HorizontalDivider()
            Text(
                text = stringResource(R.string.section_live_engine),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )

            SettingSwitchRow(
                title = stringResource(R.string.opt_living_digits),
                subtitle = stringResource(R.string.opt_living_digits_desc),
                checked = config.livingDigits,
                onCheckedChange = { onConfigChange(config.copy(livingDigits = it)) }
            )

            SettingSwitchRow(
                title = stringResource(R.string.opt_blinking_colon),
                subtitle = stringResource(R.string.opt_blinking_colon_desc),
                checked = config.blinkingColon,
                onCheckedChange = { onConfigChange(config.copy(blinkingColon = it)) }
            )

            SettingSwitchRow(
                title = stringResource(R.string.opt_show_seconds),
                subtitle = stringResource(R.string.opt_show_seconds_desc),
                checked = config.showSeconds,
                onCheckedChange = { enabled ->
                    onConfigChange(
                        config.copy(
                            showSeconds = enabled,
                            turboLiveMode = if (enabled) true else config.turboLiveMode
                        )
                    )
                }
            )

            SettingSwitchRow(
                title = stringResource(R.string.opt_turbo_live),
                subtitle = stringResource(R.string.opt_turbo_live_desc),
                checked = config.turboLiveMode,
                onCheckedChange = { enabled ->
                    onConfigChange(
                        config.copy(
                            turboLiveMode = enabled,
                            showSeconds = if (!enabled) false else config.showSeconds
                        )
                    )
                }
            )

            HorizontalDivider()

            SettingSwitchRow(
                title = stringResource(R.string.opt_24h),
                subtitle = null,
                checked = config.use24Hour,
                onCheckedChange = { onConfigChange(config.copy(use24Hour = it)) }
            )

            SettingSwitchRow(
                title = stringResource(R.string.opt_show_date),
                subtitle = null,
                checked = config.showDate,
                onCheckedChange = { onConfigChange(config.copy(showDate = it)) }
            )

            if (!canExact) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.exact_alarm_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                context.startActivity(intent)
                            }
                        ) {
                            Text(stringResource(R.string.open_settings))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

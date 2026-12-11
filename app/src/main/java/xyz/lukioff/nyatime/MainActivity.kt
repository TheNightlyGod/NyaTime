package xyz.lukioff.nyatime

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import xyz.lukioff.nyatime.data.ThemeInfo
import xyz.lukioff.nyatime.data.ThemeMode
import xyz.lukioff.nyatime.data.ThemeRepository
import xyz.lukioff.nyatime.data.WidgetConfig
import xyz.lukioff.nyatime.data.WidgetConfigStore
import xyz.lukioff.nyatime.ui.components.ClockPreviewCard
import xyz.lukioff.nyatime.ui.components.LiveDigitView
import xyz.lukioff.nyatime.ui.components.SettingsSheet
import xyz.lukioff.nyatime.ui.theme.NyaTimeTheme
import xyz.lukioff.nyatime.widget.ClockAlarmScheduler
import xyz.lukioff.nyatime.widget.LiveClockService
import xyz.lukioff.nyatime.widget.NyaClockWidgetProvider

class MainActivity : ComponentActivity() {

    private var configuringWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        LiveClockService.syncServiceState(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        configuringWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (configuringWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_CANCELED)
        }

        val targetId = if (configuringWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            configuringWidgetId
        } else {
            WidgetConfigStore.TEMPLATE_WIDGET_ID
        }

        val initialConfig = WidgetConfigStore.load(this, targetId)
        val themes = ThemeRepository.getThemes(this)

        setContent {
            NyaTimeTheme {
                NyaTimeApp(
                    themes = themes,
                    initialConfig = initialConfig,
                    isConfiguringWidget = configuringWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID,
                    onPersistConfig = { updated ->
                        persistAndSync(targetId, updated)
                    },
                    onPrimaryAction = { updated ->
                        persistAndSync(targetId, updated)
                        if (configuringWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                            val resultValue = Intent().putExtra(
                                AppWidgetManager.EXTRA_APPWIDGET_ID,
                                configuringWidgetId
                            )
                            setResult(RESULT_OK, resultValue)
                            finish()
                            true
                        } else {
                            requestPinWidget()
                        }
                    }
                )
            }
        }
    }

    private fun persistAndSync(targetId: Int, config: WidgetConfig) {
        WidgetConfigStore.save(this, targetId, config)

        // If user enabled Turbo Live Mode / Seconds on Android 13+, gently request notification permission
        if (config.needsLiveService() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        if (targetId != WidgetConfigStore.TEMPLATE_WIDGET_ID) {
            NyaClockWidgetProvider.updateSingleWidget(this, targetId)
        } else {
            NyaClockWidgetProvider.updateAllWidgets(this)
        }
        ClockAlarmScheduler.scheduleNextMinuteTick(this)
        ClockAlarmScheduler.ensureWatchdog(this)
        LiveClockService.syncServiceState(this)
    }

    private fun requestPinWidget(): Boolean {
        val manager = AppWidgetManager.getInstance(this)
        val provider = ComponentName(this, NyaClockWidgetProvider::class.java)
        return if (manager.isRequestPinAppWidgetSupported) {
            manager.requestPinAppWidget(provider, null, null)
            true
        } else {
            false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NyaTimeApp(
    themes: List<ThemeInfo>,
    initialConfig: WidgetConfig,
    isConfiguringWidget: Boolean,
    onPersistConfig: (WidgetConfig) -> Unit,
    onPrimaryAction: (WidgetConfig) -> Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var config by remember { mutableStateOf(initialConfig) }
    var selectedSlot by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var animatedOnly by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    fun updateConfig(newConfig: WidgetConfig) {
        config = newConfig
        onPersistConfig(newConfig)
    }

    val filteredThemes = remember(themes, searchQuery, animatedOnly) {
        themes.filter { theme ->
            val matchesQuery = searchQuery.isBlank() ||
                theme.name.contains(searchQuery, ignoreCase = true) ||
                theme.id.contains(searchQuery, ignoreCase = true)
            val matchesAnim = !animatedOnly || theme.animated
            matchesQuery && matchesAnim
        }
    }

    val slotLabels = listOf(
        stringResource(R.string.slot_h1),
        stringResource(R.string.slot_h2),
        stringResource(R.string.slot_m1),
        stringResource(R.string.slot_m2),
        stringResource(R.string.slot_s1),
        stringResource(R.string.slot_s2)
    )

    val modeDesc = when (config.mode) {
        ThemeMode.SINGLE -> stringResource(R.string.mode_single_desc)
        ThemeMode.PER_DIGIT -> stringResource(R.string.editing_slot, slotLabels[selectedSlot])
        ThemeMode.RANDOM_ALL -> stringResource(R.string.mode_random_all_desc)
        ThemeMode.RANDOM_EACH -> stringResource(R.string.mode_random_each_desc)
    }

    val pinnedHint = stringResource(R.string.widget_pinned_hint)
    val unsupportedHint = stringResource(R.string.widget_pin_unsupported)
    val appliedHint = stringResource(R.string.widget_applied)

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.app_name),
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showSettingsSheet = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = stringResource(R.string.settings_title)
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    val ok = onPrimaryAction(config)
                    scope.launch {
                        val msg = when {
                            isConfiguringWidget -> appliedHint
                            ok -> pinnedHint
                            else -> unsupportedHint
                        }
                        snackbarHostState.showSnackbar(msg)
                    }
                },
                icon = {
                    Icon(
                        imageVector = if (isConfiguringWidget) Icons.Rounded.Check else Icons.Rounded.Add,
                        contentDescription = null
                    )
                },
                text = {
                    Text(
                        text = stringResource(
                            if (isConfiguringWidget) R.string.save_widget else R.string.add_widget
                        )
                    )
                }
            )
        }
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 156.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 96.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Live Interactive Clock Preview
            item(span = { GridItemSpan(maxLineSpan) }) {
                ClockPreviewCard(
                    config = config,
                    selectedSlot = selectedSlot,
                    onSelectSlot = { slot -> selectedSlot = slot },
                    onShuffleClick = {
                        val rerolled = WidgetConfigStore.rerollRandom(context, config)
                        updateConfig(rerolled)
                    }
                )
            }

            // 2. Mode Selector (Single / Per Digit / Random All / Full Random)
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val modes = listOf(
                            ThemeMode.SINGLE to R.string.mode_single,
                            ThemeMode.PER_DIGIT to R.string.mode_per_digit,
                            ThemeMode.RANDOM_ALL to R.string.mode_random_all,
                            ThemeMode.RANDOM_EACH to R.string.mode_random_each
                        )
                        items(modes.size) { index ->
                            val (mode, labelRes) = modes[index]
                            FilterChip(
                                selected = config.mode == mode,
                                onClick = {
                                    var next = config.copy(mode = mode)
                                    if (mode == ThemeMode.RANDOM_ALL || mode == ThemeMode.RANDOM_EACH) {
                                        next = WidgetConfigStore.rerollRandom(context, next)
                                    }
                                    updateConfig(next)
                                },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }

                    Text(
                        text = modeDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            // 3. Search & Filter bar
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(stringResource(R.string.search_themes)) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = null)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.weight(1f)
                    )

                    FilterChip(
                        selected = animatedOnly,
                        onClick = { animatedOnly = !animatedOnly },
                        label = { Text(stringResource(R.string.filter_animated)) }
                    )
                }
            }

            // 4. Themes Grid
            if (filteredThemes.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.no_themes_found),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredThemes, key = { it.id }) { theme ->
                    val isSelected = when (config.mode) {
                        ThemeMode.SINGLE -> config.singleThemeId == theme.id
                        ThemeMode.PER_DIGIT -> config.digitThemeIds.getOrNull(selectedSlot) == theme.id
                        ThemeMode.RANDOM_ALL, ThemeMode.RANDOM_EACH ->
                            config.resolvedRandomThemeIds.contains(theme.id)
                    }

                    ThemeGridCard(
                        theme = theme,
                        isSelected = isSelected,
                        onClick = {
                            val updated = when (config.mode) {
                                ThemeMode.SINGLE -> config.copy(
                                    singleThemeId = theme.id,
                                    digitThemeIds = List(WidgetConfig.SLOT_COUNT) { theme.id }
                                )
                                ThemeMode.PER_DIGIT -> {
                                    val mutable = config.digitThemeIds.toMutableList()
                                    if (selectedSlot in mutable.indices) {
                                        mutable[selectedSlot] = theme.id
                                    }
                                    config.copy(digitThemeIds = mutable)
                                }
                                ThemeMode.RANDOM_ALL, ThemeMode.RANDOM_EACH -> {
                                    // Picking a specific theme switches cleanly to Single mode
                                    config.copy(
                                        mode = ThemeMode.SINGLE,
                                        singleThemeId = theme.id,
                                        digitThemeIds = List(WidgetConfig.SLOT_COUNT) { theme.id }
                                    )
                                }
                            }
                            updateConfig(updated)
                        }
                    )
                }
            }
        }
    }

    if (showSettingsSheet) {
        SettingsSheet(
            config = config,
            onConfigChange = { updateConfig(it) },
            onDismiss = { showSettingsSheet = false }
        )
    }
}

@Composable
private fun ThemeGridCard(
    theme: ThemeInfo,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val border = if (isSelected) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        border = border,
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(1, 2, 3, 4).forEach { d ->
                        LiveDigitView(
                            theme = theme,
                            digit = d,
                            animateGif = false,
                            livingBounce = false,
                            maxHeightPx = 100,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                        )
                    }
                }

                if (theme.animated) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Text(
                            text = stringResource(R.string.badge_gif),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }

                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(18.dp)
                            .align(Alignment.TopStart)
                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(9.dp))
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = theme.name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

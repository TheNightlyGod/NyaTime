package xyz.lukioff.nyatime.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import xyz.lukioff.nyatime.MainActivity
import xyz.lukioff.nyatime.R
import xyz.lukioff.nyatime.data.DecodedFrames
import xyz.lukioff.nyatime.data.ThemeRepository
import xyz.lukioff.nyatime.data.WidgetBackgroundStyle
import xyz.lukioff.nyatime.data.WidgetConfig
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object ClockWidgetRenderer {

    // Crisp HD heights transferred as compact lossless WebP bytes via Icon.createWithData
    private const val HD_HEIGHT_STATIC = 320
    private const val HD_HEIGHT_ANIMATED = 240
    private const val MAX_BINDER_BYTES = 450_000

    private val FLIPPER_IDS = intArrayOf(
        R.id.flipper_h1,
        R.id.flipper_h2,
        R.id.flipper_m1,
        R.id.flipper_m2,
        R.id.flipper_s1,
        R.id.flipper_s2
    )

    fun buildRemoteViews(
        context: Context,
        appWidgetId: Int,
        config: WidgetConfig,
        calendar: Calendar = Calendar.getInstance()
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_clock)

        // 1. Background & text colors
        applyBackgroundAndColors(context, views, config.backgroundStyle)

        // 2. Time digits
        val hour24 = calendar.get(Calendar.HOUR_OF_DAY)
        val displayHour = if (config.use24Hour) {
            hour24
        } else {
            val h = hour24 % 12
            if (h == 0) 12 else h
        }
        val minute = calendar.get(Calendar.MINUTE)
        val second = calendar.get(Calendar.SECOND)

        val digits = intArrayOf(
            displayHour / 10,
            displayHour % 10,
            minute / 10,
            minute % 10,
            second / 10,
            second % 10
        )

        val activeSlotCount = if (config.showSeconds) 6 else 4

        // Toggle seconds visibility
        val secVisibility = if (config.showSeconds) View.VISIBLE else View.GONE
        views.setViewVisibility(R.id.colon_ms_static, secVisibility)
        views.setViewVisibility(R.id.flipper_s1, secVisibility)
        views.setViewVisibility(R.id.flipper_s2, secVisibility)

        // 3. Determine animation mode per digit
        // When showSeconds is ON, we push a fresh RemoteViews every second — single frame per digit
        // keeps Binder updates super fast and cycles GIF frames smoothly with wall-clock seconds!
        val useFlipperAnimation = config.livingDigits && !config.showSeconds

        val themesForSlots = List(activeSlotCount) { slot ->
            ThemeRepository.findTheme(context, config.effectiveThemeIdForSlot(slot))
        }

        val framesPerSlot = themesForSlots.map { theme ->
            when {
                !useFlipperAnimation -> 1
                theme.animated -> 8
                else -> 6
            }
        }
        val targetHeight = if (useFlipperAnimation) HD_HEIGHT_ANIMATED else HD_HEIGHT_STATIC
        var usedBytes = 0

        for (slot in 0 until activeSlotCount) {
            val flipperId = FLIPPER_IDS[slot]
            val theme = themesForSlots[slot]
            val digit = digits[slot]

            views.removeAllViews(flipperId)

            if (useFlipperAnimation) {
                val decoded: DecodedFrames = if (theme.animated) {
                    ThemeRepository.loadAnimatedGifFrames(
                        context = context,
                        theme = theme,
                        digit = digit,
                        maxHeightPx = targetHeight,
                        maxFrames = framesPerSlot[slot]
                    )
                } else {
                    val base = ThemeRepository.loadStaticBitmap(context, theme, digit, targetHeight)
                    ThemeRepository.generateLivingBounceFrames(
                        base = base,
                        frameCount = framesPerSlot[slot],
                        phaseIndex = slot
                    )
                }

                var addedFrames = 0
                for (frameBmp in decoded.frames) {
                    val bytes = ThemeRepository.bitmapToIconBytes(frameBmp)
                    if (addedFrames > 0 && usedBytes + bytes.size > MAX_BINDER_BYTES) {
                        break
                    }
                    usedBytes += bytes.size
                    val icon = Icon.createWithData(bytes, 0, bytes.size)
                    val frameView = RemoteViews(context.packageName, R.layout.widget_digit_frame)
                    frameView.setImageViewIcon(R.id.widget_digit_frame_img, icon)
                    views.addView(flipperId, frameView)
                    addedFrames++
                }
                views.setInt(flipperId, "setFlipInterval", decoded.frameDelayMs)
            } else {
                // Single crisp HD frame (or GIF frame stepped by current second in Live Seconds mode)
                val bmp = if (theme.animated && config.showSeconds) {
                    val decoded = ThemeRepository.loadAnimatedGifFrames(
                        context = context,
                        theme = theme,
                        digit = digit,
                        maxHeightPx = targetHeight,
                        maxFrames = 10
                    )
                    decoded.frames[second % decoded.frames.size]
                } else {
                    ThemeRepository.loadStaticBitmap(context, theme, digit, targetHeight)
                }
                val bytes = ThemeRepository.bitmapToIconBytes(bmp)
                val icon = Icon.createWithData(bytes, 0, bytes.size)
                val frameView = RemoteViews(context.packageName, R.layout.widget_digit_frame)
                frameView.setImageViewIcon(R.id.widget_digit_frame_img, icon)
                views.addView(flipperId, frameView)
            }
        }

        // 4. Blinking colon (toggle between animated ViewFlipper and static TextView)
        if (config.blinkingColon && !config.showSeconds) {
            views.setViewVisibility(R.id.flipper_colon_hm, View.VISIBLE)
            views.setViewVisibility(R.id.colon_hm_static, View.GONE)
            views.setInt(R.id.flipper_colon_hm, "setFlipInterval", 550)
        } else {
            views.setViewVisibility(R.id.flipper_colon_hm, View.GONE)
            views.setViewVisibility(R.id.colon_hm_static, View.VISIBLE)
        }

        // 5. Footer: Date & AM/PM
        val showAmPm = !config.use24Hour
        if (config.showDate || showAmPm) {
            views.setViewVisibility(R.id.widget_footer, View.VISIBLE)
            if (config.showDate) {
                val dateFmt = SimpleDateFormat("EEE, d MMM", Locale.getDefault())
                views.setTextViewText(R.id.widget_date_text, dateFmt.format(calendar.time))
                views.setViewVisibility(R.id.widget_date_text, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_date_text, View.GONE)
            }
            if (showAmPm) {
                val amPm = if (hour24 < 12) "AM" else "PM"
                views.setTextViewText(R.id.widget_ampm_text, amPm)
                views.setViewVisibility(R.id.widget_ampm_text, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_ampm_text, View.GONE)
            }
        } else {
            views.setViewVisibility(R.id.widget_footer, View.GONE)
        }

        // 6. Tap to open configurator for this exact widget
        val configIntent = Intent(context, MainActivity::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            appWidgetId,
            configIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

        return views
    }

    private fun applyBackgroundAndColors(
        context: Context,
        views: RemoteViews,
        style: WidgetBackgroundStyle
    ) {
        val bgRes = when (style) {
            WidgetBackgroundStyle.TRANSPARENT -> android.R.color.transparent
            WidgetBackgroundStyle.MATERIAL_TONAL -> R.drawable.widget_bg_tonal
            WidgetBackgroundStyle.FROSTED_GLASS -> R.drawable.widget_bg_frosted
            WidgetBackgroundStyle.DARK_CARD -> R.drawable.widget_bg_dark
        }
        views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)

        val forceLightText = style == WidgetBackgroundStyle.DARK_CARD ||
            style == WidgetBackgroundStyle.TRANSPARENT

        val primaryColor = ContextCompat.getColor(
            context,
            if (forceLightText) R.color.widget_text_on_dark else R.color.widget_text_primary
        )
        val secondaryColor = ContextCompat.getColor(
            context,
            if (forceLightText) R.color.widget_text_on_dark_secondary else R.color.widget_text_secondary
        )
        val dimColor = ContextCompat.getColor(
            context,
            if (forceLightText) R.color.widget_colon_dim_on_dark else R.color.widget_colon_dim
        )

        views.setTextColor(R.id.colon_hm_on, primaryColor)
        views.setTextColor(R.id.colon_hm_off, dimColor)
        views.setTextColor(R.id.colon_hm_static, primaryColor)
        views.setTextColor(R.id.colon_ms_static, primaryColor)
        views.setTextColor(R.id.widget_date_text, secondaryColor)
        views.setTextColor(R.id.widget_ampm_text, secondaryColor)
    }
}

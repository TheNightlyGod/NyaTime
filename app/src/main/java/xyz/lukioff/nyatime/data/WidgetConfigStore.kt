package xyz.lukioff.nyatime.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

object WidgetConfigStore {

    private const val PREFS_NAME = "nyatime_widget_configs"
    const val TEMPLATE_WIDGET_ID = 0

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun keyFor(widgetId: Int): String = "widget_$widgetId"

    fun load(context: Context, widgetId: Int): WidgetConfig {
        val raw = prefs(context).getString(keyFor(widgetId), null)
            ?: prefs(context).getString(keyFor(TEMPLATE_WIDGET_ID), null)
            ?: return defaultWithInitializedRandom(context)
        return parse(raw) ?: defaultWithInitializedRandom(context)
    }

    fun save(context: Context, widgetId: Int, config: WidgetConfig) {
        val json = serialize(config)
        prefs(context).edit()
            .putString(keyFor(widgetId), json)
            .putString(keyFor(TEMPLATE_WIDGET_ID), json)
            .apply()
    }

    fun delete(context: Context, widgetId: Int) {
        if (widgetId == TEMPLATE_WIDGET_ID) return
        prefs(context).edit().remove(keyFor(widgetId)).apply()
    }

    fun rerollRandom(context: Context, config: WidgetConfig, nowMillis: Long = System.currentTimeMillis()): WidgetConfig {
        val themes = ThemeRepository.getThemes(context)
        if (themes.isEmpty()) return config
        val rolled = when (config.mode) {
            ThemeMode.RANDOM_ALL -> {
                val pick = themes.random().id
                List(WidgetConfig.SLOT_COUNT) { pick }
            }
            ThemeMode.RANDOM_EACH -> {
                val shuffled = themes.shuffled()
                List(WidgetConfig.SLOT_COUNT) { i -> shuffled[i % shuffled.size].id }
            }
            else -> config.resolvedRandomThemeIds
        }
        return config.copy(
            resolvedRandomThemeIds = rolled,
            lastShuffleMillis = nowMillis
        )
    }

    fun maybeAutoShuffle(context: Context, widgetId: Int, nowMillis: Long = System.currentTimeMillis()): WidgetConfig {
        val config = load(context, widgetId)
        if (config.mode != ThemeMode.RANDOM_ALL && config.mode != ThemeMode.RANDOM_EACH) {
            return config
        }
        val interval = config.autoShuffle.intervalMillis
        val needsInitial = config.lastShuffleMillis == 0L
        val elapsed = nowMillis - config.lastShuffleMillis
        if (needsInitial || (interval > 0L && elapsed >= interval)) {
            val updated = rerollRandom(context, config, nowMillis)
            save(context, widgetId, updated)
            return updated
        }
        return config
    }

    private fun defaultWithInitializedRandom(context: Context): WidgetConfig {
        val themes = ThemeRepository.getThemes(context)
        val defaultId = themes.firstOrNull { it.id == WidgetConfig.DEFAULT_THEME_ID }?.id
            ?: themes.firstOrNull()?.id
            ?: WidgetConfig.DEFAULT_THEME_ID
        return WidgetConfig(
            singleThemeId = defaultId,
            digitThemeIds = List(WidgetConfig.SLOT_COUNT) { defaultId },
            resolvedRandomThemeIds = List(WidgetConfig.SLOT_COUNT) { defaultId }
        )
    }

    private fun serialize(c: WidgetConfig): String {
        val obj = JSONObject()
        obj.put("mode", c.mode.name)
        obj.put("singleThemeId", c.singleThemeId)
        obj.put("digitThemeIds", JSONArray(c.digitThemeIds))
        obj.put("resolvedRandomThemeIds", JSONArray(c.resolvedRandomThemeIds))
        obj.put("lastShuffleMillis", c.lastShuffleMillis)
        obj.put("autoShuffle", c.autoShuffle.name)
        obj.put("backgroundStyle", c.backgroundStyle.name)
        obj.put("use24Hour", c.use24Hour)
        obj.put("showDate", c.showDate)
        obj.put("blinkingColon", c.blinkingColon)
        obj.put("livingDigits", c.livingDigits)
        obj.put("showSeconds", c.showSeconds)
        obj.put("turboLiveMode", c.turboLiveMode)
        return obj.toString()
    }

    private fun parse(raw: String): WidgetConfig? {
        return try {
            val obj = JSONObject(raw)
            val single = obj.optString("singleThemeId", WidgetConfig.DEFAULT_THEME_ID)
            WidgetConfig(
                mode = enumOrDefault(obj.optString("mode"), ThemeMode.SINGLE),
                singleThemeId = single,
                digitThemeIds = jsonArrayToList(obj.optJSONArray("digitThemeIds"), single),
                resolvedRandomThemeIds = jsonArrayToList(obj.optJSONArray("resolvedRandomThemeIds"), single),
                lastShuffleMillis = obj.optLong("lastShuffleMillis", 0L),
                autoShuffle = enumOrDefault(obj.optString("autoShuffle"), AutoShuffleInterval.EVERY_15_MIN),
                backgroundStyle = enumOrDefault(obj.optString("backgroundStyle"), WidgetBackgroundStyle.FROSTED_GLASS),
                use24Hour = obj.optBoolean("use24Hour", true),
                showDate = obj.optBoolean("showDate", true),
                blinkingColon = obj.optBoolean("blinkingColon", true),
                livingDigits = obj.optBoolean("livingDigits", true),
                showSeconds = obj.optBoolean("showSeconds", false),
                turboLiveMode = obj.optBoolean("turboLiveMode", false)
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun jsonArrayToList(arr: JSONArray?, fallback: String): List<String> {
        if (arr == null) return List(WidgetConfig.SLOT_COUNT) { fallback }
        return List(WidgetConfig.SLOT_COUNT) { i ->
            if (i < arr.length()) arr.optString(i, fallback) else fallback
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T {
        if (name.isNullOrBlank()) return default
        return try {
            enumValueOf<T>(name)
        } catch (_: Exception) {
            default
        }
    }
}

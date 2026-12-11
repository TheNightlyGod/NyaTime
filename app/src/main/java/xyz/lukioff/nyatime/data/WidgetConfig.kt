package xyz.lukioff.nyatime.data

enum class ThemeMode {
    SINGLE,
    PER_DIGIT,
    RANDOM_ALL,
    RANDOM_EACH
}

enum class WidgetBackgroundStyle {
    TRANSPARENT,
    MATERIAL_TONAL,
    FROSTED_GLASS,
    DARK_CARD
}

enum class AutoShuffleInterval(val intervalMillis: Long) {
    MANUAL(0L),
    EVERY_MINUTE(60_000L),
    EVERY_15_MIN(15 * 60_000L),
    EVERY_HOUR(60 * 60_000L)
}

data class WidgetConfig(
    val mode: ThemeMode = ThemeMode.SINGLE,
    val singleThemeId: String = DEFAULT_THEME_ID,
    val digitThemeIds: List<String> = List(SLOT_COUNT) { DEFAULT_THEME_ID },
    val resolvedRandomThemeIds: List<String> = List(SLOT_COUNT) { DEFAULT_THEME_ID },
    val lastShuffleMillis: Long = 0L,
    val autoShuffle: AutoShuffleInterval = AutoShuffleInterval.EVERY_15_MIN,
    val backgroundStyle: WidgetBackgroundStyle = WidgetBackgroundStyle.FROSTED_GLASS,
    val use24Hour: Boolean = true,
    val showDate: Boolean = true,
    val blinkingColon: Boolean = true,
    val livingDigits: Boolean = true,
    val showSeconds: Boolean = false,
    val turboLiveMode: Boolean = false
) {
    fun effectiveThemeIdForSlot(slotIndex: Int): String {
        val idx = slotIndex.coerceIn(0, SLOT_COUNT - 1)
        return when (mode) {
            ThemeMode.SINGLE -> singleThemeId
            ThemeMode.PER_DIGIT -> digitThemeIds.getOrElse(idx) { singleThemeId }
            ThemeMode.RANDOM_ALL, ThemeMode.RANDOM_EACH ->
                resolvedRandomThemeIds.getOrElse(idx) { singleThemeId }
        }
    }

    fun needsLiveService(): Boolean = turboLiveMode || showSeconds

    companion object {
        const val SLOT_COUNT = 6 // H1, H2, M1, M2, S1, S2
        const val DEFAULT_THEME_ID = "cat-girls-yay"
    }
}

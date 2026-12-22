package com.lumpyskate.meshsweep.data

import android.content.Context

enum class AccentPreset(val id: String, val label: String) {
    TEAL("teal", "Slate Teal"),
    INDIGO("indigo", "Cobalt Indigo"),
    EMERALD("emerald", "Pine Emerald"),
    AMBER("amber", "Copper Amber"),
    CUSTOM("custom", "Custom RGB")
}

enum class DensityMode(val id: String, val label: String, val rowPaddingDp: Int) {
    COMFORTABLE("comfortable", "Comfortable", 14),
    COMPACT("compact", "Compact", 10)
}

data class ThemeSettings(
    val darkTheme: Boolean = true,
    val accent: AccentPreset = AccentPreset.AMBER,
    val customR: Int = 22,
    val customG: Int = 163,
    val customB: Int = 175,
    val density: DensityMode = DensityMode.COMFORTABLE,
    val language: AppLanguage = AppLanguage.SYSTEM
) {
    fun customHex(): String = String.format("#%02X%02X%02X", customR.coerceIn(0, 255), customG.coerceIn(0, 255), customB.coerceIn(0, 255))
}

class ThemePrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("meshsweep_theme", Context.MODE_PRIVATE)

    fun load(): ThemeSettings {
        val default = ThemeSettings()
        val accentId = prefs.getString("accent", default.accent.id)
        val densityId = prefs.getString("density", default.density.id)
        val languageCode = prefs.getString("language", default.language.code)
        return ThemeSettings(
            darkTheme = prefs.getBoolean("darkTheme", default.darkTheme),
            accent = AccentPreset.entries.firstOrNull { it.id == accentId } ?: default.accent,
            customR = prefs.getInt("customR", default.customR).coerceIn(0, 255),
            customG = prefs.getInt("customG", default.customG).coerceIn(0, 255),
            customB = prefs.getInt("customB", default.customB).coerceIn(0, 255),
            density = DensityMode.entries.firstOrNull { it.id == densityId } ?: default.density,
            language = AppLanguage.entries.firstOrNull { it.code == languageCode } ?: default.language
        )
    }

    fun save(settings: ThemeSettings) {
        prefs.edit()
            .putBoolean("darkTheme", settings.darkTheme)
            .putString("accent", settings.accent.id)
            .putInt("customR", settings.customR.coerceIn(0, 255))
            .putInt("customG", settings.customG.coerceIn(0, 255))
            .putInt("customB", settings.customB.coerceIn(0, 255))
            .putString("density", settings.density.id)
            .putString("language", settings.language.code)
            .apply()
    }
}

package com.iglesia.cancionero.data.preferences

import android.content.Context
import com.iglesia.cancionero.domain.ChordNotation
import com.iglesia.cancionero.domain.SortOrder
import com.iglesia.cancionero.domain.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val chordNotation: ChordNotation = ChordNotation.ENGLISH,
    val defaultFontSizeSp: Float = 17f,
    val showChordsByDefault: Boolean = true,
    val keepScreenOn: Boolean = true,
    val sortOrder: SortOrder = SortOrder.NUMBER
)

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("cancionero_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<UserSettings> = _settings.asStateFlow()

    private fun load(): UserSettings = UserSettings(
        themeMode = runCatching {
            ThemeMode.valueOf(prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name)
        }.getOrDefault(ThemeMode.SYSTEM),
        chordNotation = runCatching {
            ChordNotation.valueOf(prefs.getString(KEY_NOTATION, ChordNotation.ENGLISH.name) ?: ChordNotation.ENGLISH.name)
        }.getOrDefault(ChordNotation.ENGLISH),
        defaultFontSizeSp = prefs.getFloat(KEY_FONT_SIZE, 17f).coerceIn(13f, 28f),
        showChordsByDefault = prefs.getBoolean(KEY_SHOW_CHORDS, true),
        keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true),
        sortOrder = runCatching {
            SortOrder.valueOf(prefs.getString(KEY_SORT, SortOrder.NUMBER.name) ?: SortOrder.NUMBER.name)
        }.getOrDefault(SortOrder.NUMBER)
    )

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    fun setChordNotation(notation: ChordNotation) {
        prefs.edit().putString(KEY_NOTATION, notation.name).apply()
        _settings.value = _settings.value.copy(chordNotation = notation)
    }

    fun setDefaultFontSizeSp(size: Float) {
        val clamped = size.coerceIn(13f, 28f)
        prefs.edit().putFloat(KEY_FONT_SIZE, clamped).apply()
        _settings.value = _settings.value.copy(defaultFontSizeSp = clamped)
    }

    fun setShowChordsByDefault(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_CHORDS, show).apply()
        _settings.value = _settings.value.copy(showChordsByDefault = show)
    }

    fun setKeepScreenOn(keepOn: Boolean) {
        prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, keepOn).apply()
        _settings.value = _settings.value.copy(keepScreenOn = keepOn)
    }

    fun setSortOrder(order: SortOrder) {
        prefs.edit().putString(KEY_SORT, order.name).apply()
        _settings.value = _settings.value.copy(sortOrder = order)
    }

    companion object {
        private const val KEY_THEME = "theme_mode"
        private const val KEY_NOTATION = "chord_notation"
        private const val KEY_FONT_SIZE = "font_size_sp"
        private const val KEY_SHOW_CHORDS = "show_chords"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_SORT = "sort_order"
    }
}

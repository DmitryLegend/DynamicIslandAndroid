package dev.dynamicisland

import android.content.Context

enum class Setting { Accent, Lyrics, Notices, Clock, Edge, Bass }

data class SettingsSnapshot(
    val accent: Boolean = true,
    val lyrics: Boolean = true,
    val notices: Boolean = true,
    val clock: Boolean = true,
    val edge: Boolean = true,
    val bass: Boolean = false,
) {
    fun get(setting: Setting): Boolean = when (setting) {
        Setting.Accent -> accent
        Setting.Lyrics -> lyrics
        Setting.Notices -> notices
        Setting.Clock -> clock
        Setting.Edge -> edge
        Setting.Bass -> bass
    }

    fun toggled(setting: Setting): SettingsSnapshot = when (setting) {
        Setting.Accent -> copy(accent = !accent)
        Setting.Lyrics -> copy(lyrics = !lyrics)
        Setting.Notices -> copy(notices = !notices)
        Setting.Clock -> copy(clock = !clock)
        Setting.Edge -> copy(edge = !edge)
        Setting.Bass -> copy(bass = !bass)
    }
}

/** The Android counterpart of Settings.cs on Windows: a few switches kept in SharedPreferences. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("island", Context.MODE_PRIVATE)

    fun read() = SettingsSnapshot(
        accent = prefs.getBoolean("accent", true),
        lyrics = prefs.getBoolean("lyrics", true),
        notices = prefs.getBoolean("notices", true),
        clock = prefs.getBoolean("clock", true),
        edge = prefs.getBoolean("edge", true),
        bass = prefs.getBoolean("bass", false),
    )

    fun toggle(setting: Setting): SettingsSnapshot {
        val next = read().toggled(setting)
        prefs.edit()
            .putBoolean("accent", next.accent)
            .putBoolean("lyrics", next.lyrics)
            .putBoolean("notices", next.notices)
            .putBoolean("clock", next.clock)
            .putBoolean("edge", next.edge)
            .putBoolean("bass", next.bass)
            .apply()
        return next
    }
}

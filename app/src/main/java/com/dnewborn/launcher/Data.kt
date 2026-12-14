package com.dnewborn.launcher

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/*
 * Fixed data that stays on the phone: sections, music list and color presets, plus the
 * saved launcher settings. Corps data (members, practices, gigs, RSVPs, news, bookings)
 * comes from Firestore through CorpsRepository.
 * Text in [brackets] is a placeholder for your real details.
 */

val SECTIONS = listOf("Bugle", "Double drum", "Snare", "Triple / Quadro", "Lyre")

data class Song(val title: String, val kind: String, val bpm: Int, val length: String)

val SONGS = listOf(
    Song("[Street beat 1]", "Cadence", 116, "1:20"),
    Song("[Fiesta parade song]", "Parade", 120, "3:05"),
    Song("[Sinulog beat]", "Festival", 124, "2:40"),
    Song("[Opener]", "Field show", 132, "2:15"),
    Song("[Ballad]", "Field show", 72, "2:50"),
    Song("[Drum feature]", "Feature", 140, "1:45"),
    Song("[Closer]", "Field show", 128, "2:30"),
)

data class Preset(val name: String, val primary: Color, val accent: Color)

val PRESETS = listOf(
    Preset("D’Newborn Black & White", Color(0xFF141414), Color(0xFFFFFFFF)),
    Preset("Crimson & Gold", Color(0xFF9B1B30), Color(0xFFE0B23C)),
    Preset("Royal & Silver", Color(0xFF1F3F9A), Color(0xFFB8C0CC)),
    Preset("Emerald & White", Color(0xFF0F6B4A), Color(0xFFE8EFE9)),
    Preset("Black & Orange", Color(0xFF1A1A1A), Color(0xFFF07A1A)),
    Preset("Purple & Gold", Color(0xFF4B2A86), Color(0xFFE2B53A)),
    Preset("Navy & Red", Color(0xFF14284B), Color(0xFFD6343A)),
    // Append only: the chosen preset is saved by index.
    Preset("Naruto Orange & Black", Color(0xFFF5821F), Color(0xFF111111)),
)

/** Launcher settings, saved on the phone. */
class LauncherState(context: Context) {
    private val prefs = context.getSharedPreferences("dnewborn", Context.MODE_PRIVATE)

    var preset by mutableStateOf(prefs.getInt("preset", 0).coerceIn(0, PRESETS.size - 1))
        private set
    var shape by mutableStateOf(prefs.getString("shape", "Squircle") ?: "Squircle")
        private set
    var cols by mutableStateOf(prefs.getInt("cols", 4))
        private set
    var dark by mutableStateOf(prefs.getBoolean("dark", false))
        private set
    var onboarded by mutableStateOf(prefs.getBoolean("onboarded", false))
        private set
    var section by mutableStateOf(prefs.getString("section", "Snare") ?: "Snare")
        private set

    @JvmName("savePreset") fun setPreset(v: Int) { preset = v; prefs.edit().putInt("preset", v).apply() }
    @JvmName("saveShape") fun setShape(v: String) { shape = v; prefs.edit().putString("shape", v).apply() }
    @JvmName("saveCols") fun setCols(v: Int) { cols = v; prefs.edit().putInt("cols", v).apply() }
    @JvmName("saveDark") fun setDark(v: Boolean) { dark = v; prefs.edit().putBoolean("dark", v).apply() }
    @JvmName("saveSection") fun setSection(v: String) { section = v; prefs.edit().putString("section", v).apply() }
    var wallpaper by mutableStateOf(prefs.getString("wallpaper", "Plain")?.takeIf { it in WALLPAPERS } ?: "Plain")
        private set
    @JvmName("saveWallpaper") fun setWallpaper(v: String) { wallpaper = v; prefs.edit().putString("wallpaper", v).apply() }

    /** When the bell panel was last opened; items created after it count as new. */
    var lastSeenMillis by mutableStateOf(prefs.getLong("lastSeen", 0L))
        private set
    fun markSeen(now: Long) { lastSeenMillis = now; prefs.edit().putLong("lastSeen", now).apply() }
    /** The notification permission is asked once; after that, members turn it on in the phone's settings. */
    var askedNotify by mutableStateOf(prefs.getBoolean("askedNotify", false))
        private set
    fun markAskedNotify() { askedNotify = true; prefs.edit().putBoolean("askedNotify", true).apply() }
    fun finishOnboarding() { onboarded = true; prefs.edit().putBoolean("onboarded", true).apply() }
}

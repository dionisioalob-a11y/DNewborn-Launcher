package com.dnewborn.launcher

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/*
 * Sample data for the first version. Replace with Firebase (Firestore) later:
 * collections practices, gigs, members, rsvps, news, bookings.
 * Text in [brackets] is a placeholder for your real details.
 */

val SECTIONS = listOf("Bugle", "Double drum", "Snare", "Triple / Quadro", "Lyre")

/** [phone]: add the real number per member, e.g. `phone = "09171234567"`. */
data class Member(val name: String, val section: String, val role: String, val since: String, val attend: String, val gigs: Int, val size: String, val phone: String = "[09XX XXX XXXX]") {
    val isOfficer get() = role != "Member" && role != "Rookie"
}

val MEMBERS = listOf(
    Member("Paolo Villacarlos", "Double drum", "Corps leader", "2016", "98%", 42, "L"),
    Member("Kim Ybañez", "Snare", "Section leader", "2017", "95%", 38, "M"),
    Member("Jun Rey Monteclaro", "Snare", "Member", "2019", "90%", 30, "M"),
    Member("Aldrin Despi", "Triple / Quadro", "Section leader", "2018", "93%", 35, "L"),
    Member("Mark Gonzaga", "Triple / Quadro", "Member", "2022", "86%", 18, "S"),
    Member("Rica Batiancila", "Lyre", "Section leader", "2016", "97%", 41, "S"),
    Member("Shiela Mae Pepito", "Lyre", "Member", "2023", "88%", 12, "S"),
    Member("Joshua Ilustrisimo", "Double drum", "Member", "2021", "84%", 21, "XL"),
    Member("Kent Arcenal", "Bugle", "Section leader", "2020", "91%", 26, "M"),
    Member("Angel Tabanao", "Bugle", "Member", "2018", "96%", 37, "S"),
    Member("Jessa Ruiz", "Lyre", "Member", "2024", "89%", 8, "S"),
    Member("Vince Desabille", "Bugle", "Rookie", "2026", "80%", 2, "M"),
)

data class Practice(val title: String, val time: String, val focus: String, val going: Int)

val PRACTICE_PLAN = listOf(
    Practice("Weekly practice", "3:00 – 6:00 PM", "Street beat cadences, marching in step", 24),
    Practice("Weekly practice", "3:00 – 6:00 PM", "Fiesta parade routine, lyre melody", 19),
    Practice("Full ensemble", "2:00 – 7:00 PM", "Run the whole parade set, bugles and lyre with drums", 15),
    Practice("Weekly practice", "3:00 – 6:00 PM", "Clean double drum and triple / quadro splits", 9),
)

data class Gig(val mon: String, val day: String, val kind: String, val title: String, val place: String, val call: String, val uniform: String, val last: String, val lastLabel: String)

val GIGS_UPCOMING = listOf(
    Gig("DEC", "[DD]", "Christmas parade", "[Christmas parade]", "[Town plaza], Bantayan", "[TIME]", "Racer", "Open", "RSVP"),
    Gig("JAN", "17", "Festival", "Sinulog contingent", "Cebu City", "[TIME]", "Racer", "Open", "RSVP"),
    Gig("[MON]", "[DD]", "Fiesta", "[Barangay fiesta]", "[Barangay], Bantayan", "[TIME]", "Racer", "Open", "RSVP"),
    Gig("[MON]", "[DD]", "Booking", "[Private event]", "[Venue]", "[TIME]", "Casual", "Open", "RSVP"),
)
val GIGS_PAST = listOf(
    Gig("[MON]", "[DD]", "Anniversary", "10 years of D’Newborn", "Bantayan", "—", "Racer", "[Result]", "Result"),
    Gig("[MON]", "[DD]", "Contest", "[Drum corps contest]", "[Venue]", "—", "Racer", "[Result]", "Result"),
)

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

data class Post(val author: String, val initials: String, val whenText: String, val pinned: Boolean, val title: String, val body: String)

val NEWS = listOf(
    Post("Paolo · Corps leader", "PV", "Pinned", true, "Uniform check before every gig", "Racer jacket zipped, white shoes clean, shades on at step-off. Officers will check at assembly."),
    Post("Kim · Snare section", "KY", "2 hours ago", false, "Bring practice pads on Saturday", "Snare and triple / quadro: we start with 20 minutes of chops on pads before full ensemble."),
    Post("Paolo · Corps leader", "PV", "Yesterday", false, "Sinulog contingent list is up", "Check the Gigs app and RSVP by Sunday so we can book the ferry and bus seats in Trips."),
    Post("Rica · Lyre section", "RB", "3 days ago", false, "Lyre and bugle: new melody parts", "The fiesta parade melody is in Music. Learn the first two phrases before practice."),
)

data class BookingReq(val event: String, val date: String, val place: String, val who: String, val status: String, val notes: String = "")

val BOOKINGS = listOf(
    BookingReq("Barangay fiesta parade", "[Date]", "[Barangay]", "[Barangay captain]", "Pending"),
    BookingReq("Wedding entrance", "[Date]", "[Venue]", "[Client name]", "Pending"),
    BookingReq("School foundation day", "[Date]", "[School]", "[Teacher in charge]", "Accepted"),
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

    /** RSVPs keyed by item id, e.g. "practice:2026-12-12" or "gig:u1". Kept in memory for now. */
    val rsvp = mutableStateMapOf<String, Boolean>()

    /** Booking requests, newest first. Kept in memory for now, like RSVPs. */
    val bookings = mutableStateListOf<BookingReq>().apply { addAll(BOOKINGS) }

    @JvmName("savePreset") fun setPreset(v: Int) { preset = v; prefs.edit().putInt("preset", v).apply() }
    @JvmName("saveShape") fun setShape(v: String) { shape = v; prefs.edit().putString("shape", v).apply() }
    @JvmName("saveCols") fun setCols(v: Int) { cols = v; prefs.edit().putInt("cols", v).apply() }
    @JvmName("saveDark") fun setDark(v: Boolean) { dark = v; prefs.edit().putBoolean("dark", v).apply() }
    @JvmName("saveSection") fun setSection(v: String) { section = v; prefs.edit().putString("section", v).apply() }
    fun finishOnboarding() { onboarded = true; prefs.edit().putBoolean("onboarded", true).apply() }
}

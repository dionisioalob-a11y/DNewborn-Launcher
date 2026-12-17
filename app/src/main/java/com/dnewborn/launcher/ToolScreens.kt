package com.dnewborn.launcher

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle as JTextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---------------- Music ----------------

@Composable
fun MusicScreen(state: LauncherState, onBack: () -> Unit) {
    var part by remember { mutableStateOf(state.section) }
    var playing by remember { mutableStateOf<Int?>(null) }

    AppScreen("Music", "Repertoire · your part: $part", onBack, overlay = {
        val p = playing
        if (p != null) {
            Column(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(12.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp)).background(Ink).padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(SONGS[p].title, color = OnInk, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("$part part · practice track", color = Light, fontSize = 12.sp)
                    }
                    Box(Modifier.size(44.dp).clip(CircleShape).background(OnInk).clickable { playing = null }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Pause, "Pause", tint = Ink)
                    }
                }
                Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(OnInk.copy(alpha = 0.25f))) {
                    Box(Modifier.fillMaxWidth(0.38f).height(4.dp).background(OnInk))
                }
            }
        }
    }) {
        Spacer(Modifier.height(14.dp))
        ChipRow(SECTIONS, part) { part = it }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(SONGS) { i, s ->
                val on = playing == i
                Row(
                    Modifier.fillMaxWidth().card(16.dp, if (on) Ink else Line).clickable { playing = if (on) null else i }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(if (on) Ink else Card).border(1.dp, Ink, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Icon(if (on) Icons.Filled.Pause else Icons.Filled.PlayArrow, null, tint = if (on) OnInk else Ink) }
                    Column(Modifier.weight(1f)) {
                        Text(s.title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text("${s.kind} · ${s.bpm} BPM", color = Muted, fontSize = 13.sp)
                    }
                    Text(s.length, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ---------------- Drill ----------------

private val DRILL_IDS = listOf("S1", "S2", "S3", "S4", "T1", "T2", "T3", "D1", "D2", "D3", "G1", "G2", "G3", "L1", "L2", "L3")

private data class DrillSet(val name: String, val tip: String, val pos: (Int) -> Pair<Float, Float>)

private val DRILL_SETS = listOf(
    DrillSet("Block, step off", "Second row, left of centre. Step off on beat 1.") { i -> Pair(0.16f + (i % 4) * 0.23f, 0.18f + (i / 4) * 0.19f) },
    DrillSet("Wedge", "Slide 2 steps forward and 1 right into the wedge.") { i ->
        val r = i / 4; val c = i % 4
        Pair(0.5f + (c - 1.5f) * (0.11f + r * 0.065f), 0.2f + r * 0.19f)
    },
    DrillSet("Two files", "Peel to the left file, 4 steps apart.") { i -> Pair(if (i % 2 == 1) 0.71f else 0.29f, 0.14f + (i / 2) * 0.1f) },
    DrillSet("Circle, drum feature", "Face in. Drums in the inner ring, bugles and lyres outside.") { i ->
        val inner = i < 10
        val n = if (inner) 10 else 6
        val k = if (inner) i else i - 10
        val a = k.toDouble() / n * 2 * PI
        val rx = if (inner) 0.24 else 0.4
        val ry = if (inner) 0.19 else 0.39
        Pair((0.5 + cos(a) * rx).toFloat(), (0.5 + sin(a) * ry).toFloat())
    },
)

@Composable
fun DrillScreen(onBack: () -> Unit) {
    var set by remember { mutableIntStateOf(0) }
    val s = DRILL_SETS[set]

    AppScreen("Drill", "Parade formation · you are S2", onBack) {
        Column(Modifier.weight(1f).fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("SET ${set + 1}", style = Racing, fontSize = 30.sp, color = Ink)
                Text(" / ${DRILL_SETS.size}", style = Racing, fontSize = 20.sp, color = Muted, modifier = Modifier.weight(1f))
                Text(s.name, color = Muted, fontSize = 14.sp)
            }
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).card()) {
                val w = maxWidth
                val h = maxHeight
                val grid = Line
                Canvas(Modifier.fillMaxSize()) {
                    val stepX = size.width / 10f
                    val stepY = size.height / 10f
                    for (k in 1..9) {
                        drawLine(grid, Offset(k * stepX, 0f), Offset(k * stepX, size.height), 2f)
                        drawLine(grid, Offset(0f, k * stepY), Offset(size.width, k * stepY), 2f)
                    }
                }
                Text("FRONT · AUDIENCE", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp))
                DRILL_IDS.forEachIndexed { i, id ->
                    val p = s.pos(i)
                    val me = id == "S2"
                    val d = if (me) 34.dp else 22.dp
                    val x by animateDpAsState(w * p.first - d / 2, tween(500), label = "x$i")
                    val y by animateDpAsState(h * p.second - d / 2, tween(500), label = "y$i")
                    Box(
                        Modifier.offset(x, y).size(d).clip(CircleShape)
                            .background(if (me) YouOrange else if (i < 10) Ink else Card)
                            .border(2.dp, Ink, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { if (me) Text("YOU", color = LTheme.on(YouOrange), fontSize = 9.sp, fontWeight = FontWeight.Black) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Legend(Ink, false, "Drums"); Legend(Card, true, "Bugle & lyre"); Legend(YouOrange, true, "You")
            }
            Text("Your move: ${s.tip}", color = Ink, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.fillMaxWidth().card(14.dp).padding(horizontal = 14.dp, vertical = 12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BigButton("Previous set", { set = (set + DRILL_SETS.size - 1) % DRILL_SETS.size }, Modifier.weight(1f), filled = false)
                BigButton("Next set", { set = (set + 1) % DRILL_SETS.size }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Legend(c: Color, ring: Boolean, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(c).then(if (ring) Modifier.border(2.dp, Ink, CircleShape) else Modifier))
        Text(label, color = Muted, fontSize = 12.sp)
    }
}

// ---------------- Check-in ----------------

/** Everyone sees their own attendance; officers also open a practice or gig to mark members. */
@Composable
fun CheckInScreen(repo: CorpsRepository, onBack: () -> Unit) {
    val officer = repo.gate == Gate.Officer
    val today = LocalDate.now()
    val events = checkInEvents(repo.practices, repo.gigs, today)
    var openPath by remember { mutableStateOf<String?>(null) }
    val open = if (officer) events.find { it.path == openPath } else null
    if (open != null) {
        BackHandler { openPath = null }
        AttendanceScreen(repo, open) { openPath = null }
        return
    }
    val stats = attendanceStats(events, repo.myMarks, today.year)
    val shown = if (officer) events else events.filter { it.path in repo.myMarks }
    AppScreen("Check-in", if (officer) "Pick a practice or gig to take attendance" else "Officers mark you at practice or call time", onBack) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Stat("${stats.streak}", "Streak", Modifier.weight(1f).card(16.dp))
                    Stat(stats.percent?.let { "$it%" } ?: "–", "This year", Modifier.weight(1f).card(16.dp))
                    Stat("${stats.late}", "Late", Modifier.weight(1f).card(16.dp))
                }
            }
            item { SectionLabel(if (officer) "Take attendance" else "My attendance") }
            if (shown.isEmpty()) item {
                Text(if (officer) "No practices or gigs yet. They show here from the day they happen." else "No attendance taken yet", color = Muted, fontSize = 14.sp)
            }
            items(shown, key = { it.path }) { e ->
                Row(
                    Modifier.fillMaxWidth().card(16.dp).clickable(enabled = officer) { openPath = e.path }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(e.title, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(e.sub, color = Muted, fontSize = 13.sp)
                    }
                    MARKS.find { it.first == repo.myMarks[e.path] }?.let { (status, label) -> Tag(label, dark = status != "absent") }
                }
            }
        }
    }
}

/** Officers' tick-off list for one event. Tapping a member's current mark again clears it. */
@Composable
private fun AttendanceScreen(repo: CorpsRepository, event: CheckInEvent, onBack: () -> Unit) {
    var marks by remember(event.path) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var synced by remember(event.path) { mutableStateOf(false) }
    LifecycleStartEffect(event.path) {
        val reg = repo.watchMarks(event.path) { m, s -> marks = m; synced = s }
        onStopOrDispose { reg?.remove(); synced = false }
    }
    var query by remember { mutableStateOf("") }
    var section by remember { mutableStateOf("All") }
    var confirmRest by remember { mutableStateOf(false) }
    val roster = rosterOf(repo.users, section, "")
    val list = rosterOf(repo.users, section, query)
    val rest = roster.map { it.uid }.filter { it !in marks }
    val here = roster.count { marks[it.uid] == "here" || marks[it.uid] == "late" }

    AppScreen(event.title, "${event.sub}\n$here of ${roster.size} here · ${rest.size} not marked", onBack, backLabel = "Check-in") {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 12.dp)) { SearchField(query, { query = it }, "Search by name") }
        ChipRow(listOf("All") + SECTIONS, section) { section = it }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (list.isEmpty()) item { Text("No members match.", color = Muted, fontSize = 14.sp) }
            items(list, key = { it.uid }) { m ->
                Column(Modifier.fillMaxWidth().card(16.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(m.name, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MARKS.forEach { (status, label) ->
                            val on = marks[m.uid] == status
                            Pill(label, on, { repo.launch { mark(event.path, listOf(m.uid), if (on) null else status) } }, Modifier.weight(1f))
                        }
                    }
                }
            }
            // Only with up-to-date marks, so it can't overwrite what another officer just marked.
            if (rest.isNotEmpty()) item {
                BigButton(if (synced) "Mark the other ${rest.size} absent" else "Connect to mark the rest absent", { confirmRest = true }, Modifier.fillMaxWidth(), filled = false, enabled = synced)
            }
        }
    }
    if (confirmRest) AlertDialog(
        onDismissRequest = { confirmRest = false },
        title = { Text("Mark ${rest.size} absent?") },
        text = { Text("Everyone ${if (section == "All") "in the corps" else "in $section"} without a mark is marked absent. You can change each one after.") },
        confirmButton = {
            TextButton({ confirmRest = false; repo.launch { mark(event.path, rest, "absent") } }, enabled = synced) { Text("Mark absent") }
        },
        dismissButton = { TextButton({ confirmRest = false }) { Text("Cancel") } },
    )
}

// ---------------- Metronome ----------------

@Composable
fun MetronomeScreen(onBack: () -> Unit) {
    var bpm by remember { mutableIntStateOf(120) }
    var sig by remember { mutableIntStateOf(4) }
    var running by remember { mutableStateOf(false) }
    var beat by remember { mutableIntStateOf(-1) }
    val tone = remember { ToneGenerator(AudioManager.STREAM_MUSIC, 90) }
    DisposableEffect(Unit) { onDispose { tone.release() } }

    LaunchedEffect(running, bpm, sig) {
        beat = -1
        val period = 60_000_000_000L / bpm
        var next = System.nanoTime()
        while (running) {
            beat = (beat + 1) % sig
            tone.startTone(if (beat == 0) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP, 40)
            // Schedule from the clock, not from now: a late beat must not push every later beat back.
            next += period
            // After a stall, restart the schedule instead of playing every missed beat at once.
            if (next < System.nanoTime()) next = System.nanoTime()
            delay((next - System.nanoTime()) / 1_000_000)
        }
    }
    val feel = when { bpm < 90 -> "Ballad"; bpm < 126 -> "Parade"; else -> "Street beat" }

    Column(Modifier.fillMaxSize().background(Ink).statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 18.dp)) {
            Text("‹ Home", color = OnInk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.heightIn(min = 44.dp).clickable(onClick = onBack).padding(vertical = 12.dp))
            Text("METRONOME", style = Racing, fontSize = 36.sp, color = OnInk)
        }
        Box(Modifier.fillMaxWidth().height(10.dp).checker(Ink, OnInk, 10.dp))
        Column(Modifier.weight(1f).fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(28.dp)) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(sig) { i ->
                    val hit = running && i == beat
                    Box(Modifier.size(if (i == 0) 30.dp else 22.dp).clip(CircleShape).background(if (hit) OnInk else Color.Transparent).border(2.dp, OnInk, CircleShape))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$bpm", style = Racing, fontSize = 110.sp, color = OnInk, lineHeight = 110.sp)
                Text("BPM · ${feel.uppercase()}", color = Light, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                listOf(-5, -1, 1, 5).forEach { d ->
                    Box(
                        Modifier.size(56.dp).clip(CircleShape).border(2.dp, OnInk, CircleShape).clickable { bpm = (bpm + d).coerceIn(40, 220) },
                        contentAlignment = Alignment.Center,
                    ) { Text(if (d > 0) "+$d" else "−${-d}", color = OnInk, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(2, 3, 4).forEach { n -> Pill("$n/4", sig == n, { sig = n }, Modifier.weight(1f), dark = true) }
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(18.dp)).background(OnInk).clickable { running = !running },
                contentAlignment = Alignment.Center,
            ) { Text(if (running) "STOP" else "START", style = Racing, fontSize = 26.sp, color = Ink) }
        }
    }
}

// ---------------- News ----------------

@Composable
fun NewsScreen(repo: CorpsRepository, onBack: () -> Unit, onEdit: (PostEdit) -> Unit) {
    val officer = repo.gate == Gate.Officer
    val news = sortNews(repo.news)
    val now = System.currentTimeMillis()
    AppScreen("News", "Announcements from the officers", onBack) {
        if (news.isEmpty()) Text("No news yet", color = Muted, fontSize = 15.sp, modifier = Modifier.padding(20.dp))
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(news, key = { it.id }) { p ->
                val path = "news/${p.id}"
                Column(Modifier.fillMaxWidth().card(18.dp, if (p.pinned) Ink else Line).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Initials(p.authorName, 36.dp)
                        Column(Modifier.weight(1f)) {
                            Text(p.authorName, color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(relativeTime(p.createdAtMillis, now), color = Muted, fontSize = 12.sp)
                        }
                        if (p.pinned) Tag("PINNED")
                    }
                    Text(p.title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(p.body, color = LocalLTheme.current.text, fontSize = 14.sp, lineHeight = 21.sp)
                    if (officer) EditDeleteRow(
                        p.title, { onEdit(PostEdit(path, mapOf("title" to p.title, "body" to p.body))) },
                        extra = {
                            TextButton({ repo.launch { update(path, mapOf("pinned" to !p.pinned)) } }) {
                                Text(if (p.pinned) "Unpin" else "Pin", color = Ink, fontWeight = FontWeight.Bold)
                            }
                        },
                    ) { repo.launch { delete(path) } }
                }
            }
        }
    }
}

// ---------------- Trips ----------------

@Composable
fun TripsScreen(onBack: () -> Unit) {
    val legs = listOf(
        "[Time]" to "Assemble at [practice venue], load instruments",
        "[Time]" to "Ferry: Santa Fe port → Hagnaya port",
        "[Time]" to "Bus: Hagnaya → Cebu City",
        "[Time]" to "Arrive, change into uniform, warm up",
    )
    val items = listOf("Racer uniform & white shoes", "Shades", "Sticks / mallets", "Water bottle", "Ferry fare & snacks", "Valid ID")
    val done = remember { mutableStateMapOf(0 to true, 2 to true) }

    AppScreen("Trips", "Bantayan → Cebu City · Sinulog contingent", onBack) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.fillMaxWidth().card().padding(16.dp)) {
                SectionLabel("Travel plan")
                legs.forEachIndexed { i, (time, what) ->
                    Row(Modifier.height(64.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.width(14.dp).padding(top = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(12.dp).clip(CircleShape).background(Ink))
                            if (i < legs.size - 1) Box(Modifier.width(2.dp).weight(1f).background(Ink))
                        }
                        Column(Modifier.padding(top = 10.dp)) {
                            Text(time, color = Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(what, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().card().padding(16.dp)) {
                Row {
                    Box(Modifier.weight(1f)) { SectionLabel("My packing list") }
                    Text("${done.count { it.value }}/${items.size}", color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                items.forEachIndexed { i, label ->
                    val on = done[i] == true
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { done[i] = !on },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(if (on) Ink else Card).border(2.dp, Ink, RoundedCornerShape(7.dp)),
                            contentAlignment = Alignment.Center,
                        ) { if (on) Icon(Icons.Filled.Check, null, tint = OnInk, modifier = Modifier.size(16.dp)) }
                        Text(label, color = if (on) Muted else Ink, fontSize = 15.sp, textDecoration = if (on) TextDecoration.LineThrough else null)
                    }
                }
            }
            Column(Modifier.fillMaxWidth().card().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel("Your seat")
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("[Seat]", style = Racing, fontSize = 40.sp, color = Ink)
                    Text("[Bus / van] · ride with your section. Instruments go in the cargo hold.", color = Muted, fontSize = 14.sp)
                }
            }
        }
    }
}

// ---------------- Calendar ----------------

@Composable
fun CalendarScreen(repo: CorpsRepository, onBack: () -> Unit, open: (String) -> Unit) {
    val today = LocalDate.now()
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var sel by remember { mutableStateOf(today) }
    val entries = calendarEntries(repo.practices, repo.gigs)

    AppScreen("Calendar", null, onBack) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NavCircle(Icons.Filled.ChevronLeft, "Previous month") { month = month.minusMonths(1); sel = month.atDay(1) }
                Text(
                    "${month.month.getDisplayName(JTextStyle.FULL, Locale.getDefault())} ${month.year}".uppercase(),
                    style = Racing, fontSize = 24.sp, color = Ink, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                NavCircle(Icons.Filled.ChevronRight, "Next month") { month = month.plusMonths(1); sel = month.atDay(1) }
            }
            Column(Modifier.fillMaxWidth().card().padding(10.dp)) {
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                    listOf("S", "M", "T", "W", "T", "F", "S").forEach {
                        Text(it, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
                val lead = month.atDay(1).dayOfWeek.value % 7 // Sunday first
                val cells = List(lead) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
                cells.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { d ->
                            Box(Modifier.weight(1f).aspectRatio(1f).padding(1.dp)) {
                                if (d != null) {
                                    val on = d == sel
                                    Column(
                                        Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).background(if (on) Ink else Color.Transparent).clickable { sel = d },
                                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text("${d.dayOfMonth}", color = if (on) OnInk else Ink, fontSize = 14.sp, fontWeight = if (d == today || on) FontWeight.Black else FontWeight.Medium)
                                        Row(Modifier.height(8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                                            val day = entries[d].orEmpty()
                                            if (day.any { it.screen == "practice" }) Box(Modifier.size(6.dp).clip(CircleShape).background(if (on) OnInk else Ink))
                                            if (day.any { it.screen == "gigs" }) Box(Modifier.size(6.dp).background(if (on) OnInk else Ink))
                                        }
                                    }
                                }
                            }
                        }
                        repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Legend(Ink, false, "Practice")
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Box(Modifier.size(10.dp).background(Ink)); Text("Gig", color = Muted, fontSize = 12.sp) }
            }
            SectionLabel("${sel.dayOfWeek.getDisplayName(JTextStyle.FULL, Locale.getDefault())}, ${sel.month.getDisplayName(JTextStyle.FULL, Locale.getDefault())} ${sel.dayOfMonth}")
            val agenda = entries[sel].orEmpty()
            if (agenda.isEmpty()) Text("Nothing scheduled. Rest those wrists.", color = Muted, fontSize = 14.sp)
            agenda.forEach { (title, sub, screen) ->
                Row(
                    Modifier.fillMaxWidth().card(16.dp).clickable { open(screen) }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.width(6.dp).height(40.dp).clip(RoundedCornerShape(3.dp)).background(Ink))
                    Column(Modifier.weight(1f)) {
                        Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(sub, color = Muted, fontSize = 13.sp)
                    }
                    Icon(Icons.Filled.ChevronRight, null, tint = Ink)
                }
            }
        }
    }
}

@Composable
private fun NavCircle(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(CircleShape).background(Card).border(1.dp, Line, CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = Ink)
    }
}

package com.dnewborn.launcher

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class CorpsApp(val label: String, val key: String, val icon: ImageVector)

val CORPS_APPS = listOf(
    CorpsApp("Members", "members", Icons.Filled.Groups),
    CorpsApp("Practice", "practice", Icons.Filled.Event),
    CorpsApp("Gigs", "gigs", Icons.Filled.Celebration),
    CorpsApp("Booking", "booking", Icons.AutoMirrored.Filled.Assignment),
    CorpsApp("Music", "music", Icons.Filled.MusicNote),
    CorpsApp("Drill", "drill", Icons.Filled.GridOn),
    CorpsApp("Check-in", "checkin", Icons.Filled.QrCode2),
)
val FOLDER_APPS = listOf(
    CorpsApp("Metronome", "metronome", Icons.Filled.Timer),
    CorpsApp("News", "news", Icons.Filled.Campaign),
    CorpsApp("Trips", "trips", Icons.Filled.DirectionsBus),
    CorpsApp("Calendar", "calendar", Icons.Filled.CalendarMonth),
)
val DOCK_APPS = listOf(
    CorpsApp("Phone", "Phone", Icons.Filled.Phone),
    CorpsApp("Messages", "Messages", Icons.Filled.Sms),
    CorpsApp("Camera", "Camera", Icons.Filled.PhotoCamera),
    CorpsApp("Browser", "Browser", Icons.Filled.Public),
)

/** The theme every app screen reads; LauncherApp provides the user's choice. */
val LocalLTheme = staticCompositionLocalOf { LTheme(PRESETS[0], false) }

/** Colors worked out from the chosen corps colors, so text always stays readable. */
class LTheme(p: Preset, dark: Boolean) {
    val primary = p.primary
    val accent = p.accent
    val onPrimary = on(p.primary)
    val onAccent = on(p.accent)
    val surface = if (dark) Color(0xFF1B1E23) else Color.White
    val bg = if (dark) Color(0xFF111316) else Color(0xFFF6F5F2)
    val text = if (dark) Color(0xFFF2F2F0) else Color(0xFF16171A)
    val muted = if (dark) Color(0xFFA3A8B0) else Color(0xFF5B5F66)
    val border = if (dark) Color(0xFF2C3038) else Color(0xFFE4E2DD)
    /** Subtle tint for boxes inside cards. */
    val soft = if (dark) Color(0xFF252931) else Color(0xFFF1EFEA)
    val strong = if (contrast(primary, surface) >= contrast(accent, surface)) primary else accent
    val onStrong = on(strong)
    val badge = if (contrast(accent, surface) < 1.6) strong else accent
    val onBadge = on(badge)
    val dock = if (dark) Color(0x59000000) else Color(0x24FFFFFF)

    companion object {
        fun contrast(a: Color, b: Color): Double {
            val x = a.luminance() + 0.05
            val y = b.luminance() + 0.05
            return (maxOf(x, y) / minOf(x, y)).toDouble()
        }
        fun on(c: Color): Color = if (contrast(c, Color.White) >= contrast(c, Color(0xFF111111))) Color.White else Color(0xFF111111)
    }
}

@Composable
fun HomeScreen(
    state: LauncherState,
    repo: CorpsRepository,
    apps: List<InstalledApp>,
    open: (String) -> Unit,
    launch: (String) -> Unit,
    dock: (String) -> Unit,
    homePresses: Int = 0,
    gate: Gate = Gate.SignedOut,
    rosterCount: Int = 0,
    signOut: () -> Unit = {},
) {
    val t = LocalLTheme.current
    val iconShape: Shape = when (state.shape) {
        "Circle" -> CircleShape
        "Square" -> RoundedCornerShape(10.dp)
        else -> RoundedCornerShape(30)
    }
    var overlay by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(homePresses) { overlay = null }
    BackHandler(enabled = overlay != null) { overlay = null }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        // The clock shows minutes only: wake at each full minute, not every second.
        while (true) { now = LocalDateTime.now(); delay(60_000 - System.currentTimeMillis() % 60_000) }
    }
    // delay() doesn't count time asleep, so also refresh when the home screen comes back after the phone wakes.
    LifecycleResumeEffect(Unit) { now = LocalDateTime.now(); onPauseOrDispose {} }
    val today = now.toLocalDate()
    val practice = nextPractice(repo.practices, today)
    val inCorps = gate == Gate.Member || gate == Gate.Officer
    val unseen = newSince(repo.news, repo.practices.map { it to it.createdAtMillis }, repo.gigs.map { it to it.createdAtMillis }, state.lastSeenMillis)
    // The panel keeps showing what was new when it opened, even though opening marks everything seen.
    var panelSince by remember { mutableLongStateOf(0L) }

    Box(Modifier.fillMaxSize().background(t.primary)) {
        Wallpaper(state.wallpaper, t, Modifier.fillMaxSize())
        // Wallpaper: checkered side panel like the racer uniform
        Row(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(24.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.width(3.dp).fillMaxHeight().background(t.accent))
            Box(Modifier.weight(1f).fillMaxHeight().checker(t.accent, t.primary, 8.5.dp))
        }

        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .padding(start = 20.dp, end = 34.dp, top = 16.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header: logo, clock, buttons
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box {
                    Image(
                        painterResource(R.drawable.dnewborn_logo), contentDescription = "D'Newborn logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(84.dp).clip(CircleShape).background(Color.White).border(3.dp, t.accent, CircleShape),
                    )
                    Row(Modifier.align(Alignment.BottomCenter).offset(y = 8.dp).border(1.5.dp, t.accent)) {
                        Box(Modifier.width(14.dp).height(19.dp).checker(t.accent, t.primary, 6.dp))
                        Box(Modifier.background(t.accent).padding(horizontal = 6.dp, vertical = 2.dp)) {
                            Text("10 YEARS", style = Racing, fontSize = 13.sp, color = t.onAccent)
                        }
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(now.format(DateTimeFormatter.ofPattern("h:mm")), style = Racing, fontSize = 56.sp, lineHeight = 52.sp, color = t.onPrimary)
                    Text(now.format(DateTimeFormatter.ofPattern("EEE, MMMM d")), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = t.onPrimary)
                    Text("D’Newborn DBC", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = t.onPrimary)
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RoundIcon(Icons.Filled.Tune, "Launcher settings", t) { overlay = "settings" }
                    if (inCorps) Box {
                        RoundIcon(Icons.Filled.Notifications, "Notifications", t) { panelSince = state.lastSeenMillis; state.markSeen(System.currentTimeMillis()); overlay = "notes" }
                        if (unseen > 0) {
                            Box(
                                Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp).size(20.dp).clip(CircleShape)
                                    .background(t.badge).border(2.dp, t.primary, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { Text("$unseen", fontSize = 11.sp, fontWeight = FontWeight.Black, color = t.onBadge) }
                        }
                    }
                }
            }

            // Next practice widget (corps members only; others get one card saying why)
            if (!inCorps) {
                Text(
                    gateMessage(gate), color = t.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(t.surface)
                        .clickable(enabled = gate == Gate.SignedOut) { open("signin") }.padding(18.dp),
                )
            } else {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(t.surface)
                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.padding(horizontal = 0.dp).fillMaxWidth().offset(x = 0.dp).height(10.dp).checker(t.badge, t.surface, 10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("NEXT PRACTICE · LIGHTS OUT", color = t.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, modifier = Modifier.weight(1f))
                        if (practice != null) Box(Modifier.clip(RoundedCornerShape(8.dp)).background(t.strong).padding(horizontal = 8.dp, vertical = 3.dp)) {
                            Text(countdown(today, practice.date), color = t.onStrong, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (practice == null) {
                        Text(
                            "No practice posted yet", color = t.text, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { open("practice") },
                        )
                    } else {
                        val path = "practices/${practice.id}"
                        Row(
                            Modifier.clip(RoundedCornerShape(12.dp)).clickable { open("practice") },
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            DateBox(practice.date.month.name.take(3), "%02d".format(practice.date.dayOfMonth), t.badge, t.onBadge)
                            Column {
                                Text(practice.title, color = t.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(
                                    listOf(practice.date.format(DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)), practice.time, practice.place)
                                        .filter { it.isNotBlank() }.joinToString(" · "),
                                    color = t.muted, fontSize = 13.sp,
                                )
                            }
                        }
                        ThemedRsvp(repo.rsvps[path]?.get(repo.uid), t) { repo.launch { rsvp(path, it) } }
                    }
                }

                // Small widgets
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val gig = splitGigs(repo.gigs, today).first.firstOrNull()
                    SmallWidget(
                        "Next gig", gig?.date?.format(DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH))?.uppercase() ?: "—",
                        gig?.title ?: "No gigs yet", t, Modifier.weight(1f),
                    ) { open("gigs") }
                    SmallWidget("Roster", "$rosterCount", "members · ${SECTIONS.size} sections", t, Modifier.weight(1f)) { open("members") }
                }
            }

            // Corps apps
            val homeItems: List<CorpsApp?> = CORPS_APPS + listOf(null) // null = Corps folder
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                homeItems.chunked(state.cols).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { app ->
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                if (app == null) FolderIcon(t, iconShape, state.cols) { overlay = "folder" }
                                else AppIcon(app, t.accent, t.onAccent, t.onPrimary, iconShape, state.cols) { open(app.key) }
                            }
                        }
                        repeat(state.cols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            // Dock
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(t.dock)
                    .border(1.dp, Color(0x38FFFFFF), RoundedCornerShape(28.dp)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(22.dp)).background(t.surface)
                        .clickable { overlay = "drawer" }.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Filled.Search, null, tint = t.muted, modifier = Modifier.size(18.dp))
                    Text("Search apps",color = t.muted, fontSize = 14.sp)
                }
                Row(Modifier.fillMaxWidth()) {
                    DOCK_APPS.forEach { d ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Box(
                                Modifier.size(54.dp).clip(iconShape).background(t.surface).clickable { dock(d.key) },
                                contentAlignment = Alignment.Center,
                            ) { Icon(d.icon, d.label, tint = t.text, modifier = Modifier.size(24.dp)) }
                        }
                    }
                }
            }
            Column(
                Modifier.align(Alignment.CenterHorizontally).heightIn(min = 32.dp).clip(RoundedCornerShape(8.dp))
                    .clickable { overlay = "drawer" }.padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Filled.KeyboardArrowUp, null, tint = t.onPrimary, modifier = Modifier.size(20.dp))
                Text("All apps", color = t.onPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        when (overlay) {
            "folder" -> Scrim({ overlay = null }) {
                Column(
                    Modifier.align(Alignment.Center).padding(horizontal = 40.dp).fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp)).background(t.surface).noRipple().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("CORPS", style = Racing, fontSize = 24.sp, color = t.text)
                    FOLDER_APPS.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth()) {
                            row.forEach { app ->
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    AppIcon(app, t.accent, t.onAccent, t.text, iconShape, 5, border = t.border) { overlay = null; open(app.key) }
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            "drawer" -> AppDrawer(t, iconShape, state.cols, apps, onClose = { overlay = null }, open = { overlay = null; open(it) }, launch = launch)
            "settings" -> SettingsSheet(state, t, gate, onClose = { overlay = null }, open = { overlay = null; open(it) }, dock = dock, signOut = { overlay = null; signOut() })
            "notes" -> Scrim({ overlay = null }) {
                Column(
                    Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(12.dp).fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp)).background(t.surface).noRipple().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("NOTIFICATIONS", style = Racing, fontSize = 24.sp, color = t.text)
                    val notes = bellItems(repo.news, repo.practices, repo.gigs, panelSince)
                    val nowMillis = System.currentTimeMillis()
                    if (notes.isEmpty()) Text("You’re all caught up.", color = t.muted, fontSize = 14.sp, modifier = Modifier.padding(vertical = 16.dp))
                    notes.forEach { n ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(t.bg)
                                .clickable { overlay = null; open(n.screen) }.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(t.strong), contentAlignment = Alignment.Center) {
                                val icon = when (n.screen) { "news" -> Icons.Filled.Campaign; "gigs" -> Icons.Filled.Celebration; else -> Icons.Filled.CalendarMonth }
                                Icon(icon, null, tint = t.onStrong, modifier = Modifier.size(20.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(n.title, color = t.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text(n.sub, color = t.muted, fontSize = 13.sp)
                            }
                            Text(relativeTime(n.atMillis, nowMillis), color = t.muted, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

/** Stops taps on a panel from reaching the scrim behind it. */
@Composable
fun Modifier.noRipple(): Modifier = this.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}

@Composable
fun Scrim(onClose: () -> Unit, content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color(0x73000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        content = content,
    )
}

@Composable
fun RoundIcon(icon: ImageVector, label: String, t: LTheme, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(CircleShape).background(t.surface).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = t.text, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun ThemedRsvp(value: Boolean?, t: LTheme, onSet: (Boolean) -> Unit) {
    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((choice, label) in listOf(true to "Going", false to "Can’t make it")) {
            val on = value == choice
            Box(
                Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (on) t.strong else Color.Transparent)
                    .border(1.dp, if (on) t.strong else t.border, RoundedCornerShape(12.dp))
                    .selectable(selected = on, role = Role.RadioButton) { onSet(choice) },
                contentAlignment = Alignment.Center,
            ) { Text(if (on) "✓ $label" else label, color = if (on) t.onStrong else t.text, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
        }
    }
}

@Composable
fun SmallWidget(label: String, big: String, sub: String, t: LTheme, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(t.surface).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(label.uppercase(), color = t.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        Text(big, style = Racing, fontSize = 26.sp, color = t.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(sub, color = t.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun AppIcon(app: CorpsApp, bg: Color, fg: Color, labelColor: Color, shape: Shape, cols: Int, border: Color? = null, onClick: () -> Unit) {
    val size = if (cols >= 5) 54.dp else 60.dp
    Column(
        Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.size(size).clip(shape).background(bg).then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier),
            contentAlignment = Alignment.Center,
        ) { Icon(app.icon, null, tint = fg, modifier = Modifier.size(26.dp)) }
        Text(app.label, color = labelColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun FolderIcon(t: LTheme, shape: Shape, cols: Int, onClick: () -> Unit) {
    val size = if (cols >= 5) 54.dp else 60.dp
    Column(
        Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(Modifier.size(size).clip(shape).background(t.surface).padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(t.badge))
                Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(t.strong))
            }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(t.strong))
                Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(t.badge))
            }
        }
        Text("Corps", color = t.onPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun AppDrawer(
    t: LTheme, shape: Shape, cols: Int, apps: List<InstalledApp>,
    onClose: () -> Unit, open: (String) -> Unit, launch: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()
    val corps = (CORPS_APPS + FOLDER_APPS).filter { q.isEmpty() || it.label.lowercase().contains(q) }
    val installed = apps.filter { q.isEmpty() || it.label.lowercase().contains(q) }
    val iconSize = if (cols >= 5) 54.dp else 60.dp

    Column(Modifier.fillMaxSize().background(t.bg).noRipple().statusBarsPadding().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(23.dp)).background(t.surface)
                    .border(1.dp, t.border, RoundedCornerShape(23.dp)).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Filled.Search, null, tint = t.muted, modifier = Modifier.size(18.dp))
                BasicTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    textStyle = TextStyle(color = t.text, fontSize = 15.sp), cursorBrush = SolidColor(t.text),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner -> if (query.isEmpty()) Text("Search apps", color = t.muted, fontSize = 15.sp); inner() },
                )
            }
            Box(
                Modifier.size(46.dp).clip(CircleShape).background(t.surface).border(1.dp, t.border, CircleShape).clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.KeyboardArrowDown, "Close all apps", tint = t.text) }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(cols),
            modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (corps.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { Box(Modifier.padding(top = 8.dp)) { SectionLabel("Corps", t.muted) } }
                items(corps) { app ->
                    Box(contentAlignment = Alignment.Center) {
                        AppIcon(app, t.accent, t.onAccent, t.text, shape, cols, border = t.border) { open(app.key) }
                    }
                }
            }
            if (installed.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { Box(Modifier.padding(top = 12.dp)) { SectionLabel("All apps", t.muted) } }
                items(installed, key = { it.packageName }) { app ->
                    Column(
                        Modifier.clip(RoundedCornerShape(12.dp)).clickable { launch(app.packageName) }.padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Image(app.icon, app.label, modifier = Modifier.size(iconSize).clip(shape))
                        Text(app.label, color = t.text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (corps.isEmpty() && installed.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text("No apps match “$query”", color = t.muted, fontSize = 14.sp, modifier = Modifier.padding(vertical = 40.dp))
                }
            }
        }
    }
}

@Composable
fun SettingsSheet(
    state: LauncherState, t: LTheme, gate: Gate, onClose: () -> Unit, open: (String) -> Unit, dock: (String) -> Unit, signOut: () -> Unit,
) {
    Scrim(onClose) {
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(t.surface).noRipple()
                .navigationBarsPadding().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(width = 40.dp, height = 5.dp).clip(RoundedCornerShape(3.dp)).background(t.border))
            Text("LAUNCHER SETTINGS", style = Racing, fontSize = 28.sp, color = t.text)

            Text("Corps colors · ${PRESETS[state.preset].name}", color = t.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PRESETS.forEachIndexed { i, p ->
                    Row(
                        Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(14.dp))
                            .border(3.dp, if (i == state.preset) t.strong else Color.Transparent, RoundedCornerShape(14.dp))
                            .clickable { state.setPreset(i) }.padding(4.dp),
                    ) {
                        Box(Modifier.weight(2f).fillMaxHeight().clip(RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp)).background(p.primary))
                        Box(
                            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp)).background(p.accent)
                                .border(1.dp, t.border, RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp)),
                        )
                    }
                }
            }

            Text("Wallpaper", color = t.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WALLPAPERS.forEach { w -> ThemedOption(w, state.wallpaper == w, t, Modifier.weight(1f)) { state.setWallpaper(w) } }
            }
            Text("Icon shape", color = t.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Circle", "Squircle", "Square").forEach { s -> ThemedOption(s, state.shape == s, t, Modifier.weight(1f)) { state.setShape(s) } }
            }
            Text("Home grid", color = t.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(4, 5).forEach { c -> ThemedOption("$c columns", state.cols == c, t, Modifier.weight(1f)) { state.setCols(c) } }
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { state.setDark(!state.dark) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Dark widgets & drawer", color = t.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Switch2(state.dark, t.strong)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (gate == Gate.Officer) ThemedOption("Officer tools", true, t, Modifier.weight(1f)) { open("admin") }
                ThemedOption("Welcome screen", false, t, Modifier.weight(1f)) { open("welcome") }
            }
            ThemedOption("Set as default home app", false, t, Modifier.fillMaxWidth()) { dock("HomeSettings") }
            if (gate != Gate.SignedOut) ThemedOption("Sign out", false, t, Modifier.fillMaxWidth(), onClick = signOut)
        }
    }
}

@Composable
fun ThemedOption(label: String, selected: Boolean, t: LTheme, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(44.dp).clip(RoundedCornerShape(12.dp))
            .background(if (selected) t.strong else Color.Transparent)
            .border(1.dp, if (selected) t.strong else t.border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (selected) t.onStrong else t.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
}

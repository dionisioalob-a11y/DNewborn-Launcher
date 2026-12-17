package com.dnewborn.launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import java.time.LocalDate

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, hint: String) {
    Row(
        Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(23.dp)).background(Card)
            .border(1.dp, Line, RoundedCornerShape(23.dp)).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Filled.Search, null, tint = Muted, modifier = Modifier.size(18.dp))
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = TextStyle(color = Ink, fontSize = 15.sp), cursorBrush = SolidColor(Ink),
            modifier = Modifier.weight(1f),
            decorationBox = { inner -> if (value.isEmpty()) Text(hint, color = Muted, fontSize = 15.sp); inner() },
        )
    }
}

@Composable
fun ChipRow(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { Pill(it, it == selected, { onSelect(it) }) }
    }
}

// ---------------- Members ----------------

@Composable
private fun Modifier.sheet(): Modifier = this.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
    .background(Card).noRipple().navigationBarsPadding().imePadding().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp)

@Composable
fun MembersScreen(repo: CorpsRepository, onBack: () -> Unit) {
    var section by remember { mutableStateOf("All") }
    var query by remember { mutableStateOf("") }
    var selectedUid by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf(false) }
    var showRemoved by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf<UserDoc?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val officer = repo.gate == Gate.Officer
    val total = rosterOf(repo.users, "All", "").size
    val list = rosterOf(repo.users, section, query)
    val pending = if (officer) repo.users.filter { it.status == "pending" } else emptyList()
    val removed = if (officer) repo.users.filter { it.status == "removed" } else emptyList()
    val selected = repo.users.find { it.uid == selectedUid }
    val me = repo.me
    // Back closes the open sheet or dialog before it leaves the screen.
    BackHandler(enabled = selected != null || editing || confirmRemove != null) {
        if (confirmRemove != null) confirmRemove = null else { selectedUid = null; editing = false }
    }

    AppScreen("Members", "${list.size} shown · $total on the roster", onBack, overlay = {
        selected?.let { m ->
            Scrim({ selectedUid = null }) {
                Column(Modifier.align(Alignment.BottomCenter).sheet(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(Modifier.align(Alignment.CenterHorizontally).size(width = 40.dp, height = 5.dp).clip(RoundedCornerShape(3.dp)).background(Line))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Initials(m.name, 64.dp)
                        Column {
                            Text(m.name.uppercase(), style = Racing, fontSize = 26.sp, color = Ink)
                            Text("${m.section} · ${m.role} · since ${m.since}", color = Muted, fontSize = 14.sp)
                        }
                    }
                    Stat(m.uniformSize.ifBlank { "—" }, "Uniform size", Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BigButton("Call", { contactMember(context, m.name, m.phone, text = false) }, Modifier.weight(1f))
                        BigButton("Message", { contactMember(context, m.name, m.phone, text = true) }, Modifier.weight(1f), filled = false)
                    }
                    // Same limits as firestore.rules: nobody manages themselves or a band leader here;
                    // officers manage plain members; only the band leader makes, demotes or removes officers.
                    val iLead = me?.leader == true
                    if (officer && m.uid != repo.uid && !m.leader && (iLead || !m.officer)) {
                        var role by remember(m.uid, m.officer) { mutableStateOf(if (m.officer) "Member" else "Section leader") }
                        if (iLead) FormField(if (m.officer) "Role after removing officer" else "Officer role", role, { role = it }, "e.g. Section leader")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (iLead) BigButton(
                                if (m.officer) "Remove officer" else "Make officer",
                                { repo.launch { setOfficer(m.uid, !m.officer, role.trim()) } },
                                Modifier.weight(1f), filled = false, enabled = role.isNotBlank(),
                            )
                            BigButton("Remove from corps", { confirmRemove = m }, Modifier.weight(1f), filled = false)
                        }
                    }
                }
            }
        }
        if (editing) {
            var name by remember { mutableStateOf(me?.name.orEmpty()) }
            var sec by remember { mutableStateOf(me?.section.orEmpty()) }
            var phone by remember { mutableStateOf(me?.phone?.takeUnless(::isPlaceholderPhone).orEmpty()) }
            Scrim({ editing = false }) {
                Column(Modifier.align(Alignment.BottomCenter).sheet(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("MY PROFILE", style = Racing, fontSize = 26.sp, color = Ink)
                    FormField("Name", name, { name = it }, "Your full name")
                    Text("Section", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SECTIONS.forEach { Pill(it, it == sec, { sec = it }) }
                    }
                    FormField("Mobile number", phone, { phone = it }, "09XX XXX XXXX")
                    BigButton("Save", {
                        repo.launch { updateMyProfile(name.trim(), sec, phone.trim()) }
                        editing = false
                    }, Modifier.fillMaxWidth(), enabled = name.isNotBlank())
                }
            }
        }
        confirmRemove?.let { m ->
            AlertDialog(
                onDismissRequest = { confirmRemove = null },
                title = { Text("Remove ${m.name}?") },
                text = { Text("They lose access to the corps screens. An officer can approve them again later.") },
                confirmButton = {
                    TextButton({ repo.launch { removeMember(m.uid) }; confirmRemove = null; selectedUid = null }) { Text("Remove") }
                },
                dismissButton = { TextButton({ confirmRemove = null }) { Text("Cancel") } },
            )
        }
    }) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp)) { SearchField(query, { query = it }, "Search by name") }
        Spacer(Modifier.height(12.dp))
        ChipRow(listOf("All") + SECTIONS, section) { section = it }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth().card(16.dp).clickable { editing = true }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Initials(me?.name.orEmpty(), bg = Muted)
                    Column(Modifier.weight(1f)) {
                        Text("Edit my profile", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        val phone = me?.phone?.takeUnless(::isPlaceholderPhone) ?: "add your mobile number"
                        Text("${me?.section.orEmpty()} · $phone", color = Muted, fontSize = 13.sp)
                    }
                }
            }
            if (pending.isNotEmpty()) {
                item { SectionLabel("Waiting for approval (${pending.size})") }
                items(pending, key = { "p" + it.uid }) { u ->
                    ApprovalCard(u, { repo.launch { setStatus(u.uid, "approved") } }) { repo.launch { removeMember(u.uid) } }
                }
            }
            if (removed.isNotEmpty()) {
                item {
                    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { showRemoved = !showRemoved }, verticalAlignment = Alignment.CenterVertically) {
                        SectionLabel("Removed (${removed.size})")
                        Spacer(Modifier.weight(1f))
                        Text(if (showRemoved) "Hide" else "Show", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (showRemoved) items(removed, key = { "r" + it.uid }) { u ->
                    ApprovalCard(u, { repo.launch { setStatus(u.uid, "approved") } }, onReject = null)
                }
            }
            if (officer) item { SectionLabel("Roster") }
            items(list, key = { it.uid }) { m ->
                Row(
                    Modifier.fillMaxWidth().card(16.dp).clickable { selectedUid = m.uid }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Initials(m.name)
                    Column(Modifier.weight(1f)) {
                        Text(m.name, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("${m.section} · ${m.role}", color = Muted, fontSize = 13.sp)
                    }
                    if (m.officer) Tag(m.role)
                }
            }
            if (list.isEmpty()) item { Text("No members match.", color = Muted, fontSize = 14.sp, modifier = Modifier.padding(vertical = 40.dp)) }
        }
    }
}

@Composable
private fun ApprovalCard(u: UserDoc, onApprove: () -> Unit, onReject: (() -> Unit)?) {
    Column(Modifier.fillMaxWidth().card(16.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Initials(u.name)
            Column {
                Text(u.name.ifBlank { u.email }, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("${u.section} · ${u.email}", color = Muted, fontSize = 13.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BigButton("Approve", onApprove, Modifier.weight(1f))
            if (onReject != null) BigButton("Reject", onReject, Modifier.weight(1f), filled = false)
        }
    }
}

@Composable
fun Stat(big: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Soft).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(big, style = Racing, fontSize = 24.sp, color = Ink)
        Text(label, color = Muted, fontSize = 12.sp)
    }
}

@Composable
fun Tag(text: String, dark: Boolean = true) {
    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(if (dark) Ink else Track).padding(horizontal = 8.dp, vertical = 4.dp)) {
        Text(text, color = if (dark) OnInk else Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

// ---------------- Practice ----------------

/** Shows a write or listener failure from [repo] as a Toast, once. Called once, in LauncherApp. */
@Composable
fun ShowErrors(repo: CorpsRepository) {
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(repo.lastError) {
        repo.lastError?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show(); repo.lastError = null }
    }
}

private const val ATTENDANCE_WARNING = " Its attendance is deleted too."

/** Officer-only Edit and Delete links for a practice or gig card; Delete asks first. */
@Composable
fun EditDeleteRow(title: String, onEdit: () -> Unit, extra: @Composable () -> Unit = {}, warning: String = "", onDelete: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        extra()
        TextButton(onEdit) { Text("Edit", color = Ink, fontWeight = FontWeight.Bold) }
        TextButton({ confirm = true }) { Text("Delete", color = Ink, fontWeight = FontWeight.Bold) }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Delete “$title”?") },
        text = { Text("It disappears from every member’s launcher.$warning") },
        confirmButton = { TextButton({ confirm = false; onDelete() }) { Text("Delete") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } },
    )
}

@Composable
fun PracticeScreen(repo: CorpsRepository, onBack: () -> Unit, onAdd: () -> Unit, onEdit: (PostEdit) -> Unit) {
    val officer = repo.gate == Gate.Officer
    val list = upcomingPractices(repo.practices, LocalDate.now())
    val mine = { p: PracticeDoc -> repo.rsvps["practices/${p.id}"]?.get(repo.uid) }
    val going = list.count { mine(it) == true }

    AppScreen("Practice", "You’re going to $going of ${list.size}", onBack, overlay = {
        if (officer) Row(
            Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp).height(56.dp)
                .shadow(8.dp, RoundedCornerShape(28.dp)).clip(RoundedCornerShape(28.dp)).background(Ink)
                .clickable(onClick = onAdd).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Filled.Add, null, tint = OnInk)
            Text("Add practice", color = OnInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (list.isEmpty()) item { Text("No practices posted yet", color = Muted, fontSize = 14.sp, modifier = Modifier.padding(vertical = 40.dp)) }
            items(list, key = { it.id }) { p ->
                val path = "practices/${p.id}"
                Column(Modifier.fillMaxWidth().card().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        DateBox(p.date.month.name.take(3), "%02d".format(p.date.dayOfMonth))
                        Column {
                            Text(p.title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(listOf(shortDate(p.date), p.time, p.place).filter { it.isNotBlank() }.joinToString(" · "), color = Muted, fontSize = 13.sp)
                            Text("${goingCount(repo.rsvps, path)} going", color = Muted, fontSize = 13.sp)
                        }
                    }
                    if (p.focus.isNotBlank()) Text(
                        "Focus: ${p.focus}", color = Ink, fontSize = 14.sp, lineHeight = 20.sp,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Soft).padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                    RsvpRow(mine(p)) { repo.launch { rsvp(path, it) } }
                    if (officer) EditDeleteRow(p.title, { onEdit(PostEdit(path, p.fields())) }, warning = ATTENDANCE_WARNING) { repo.launch { delete(path) } }
                }
            }
        }
    }
}

// ---------------- Gigs ----------------

@Composable
fun GigsScreen(repo: CorpsRepository, onBack: () -> Unit, onEdit: (PostEdit) -> Unit) {
    var tab by remember { mutableStateOf("Upcoming") }
    var openId by remember { mutableStateOf<String?>(null) }
    val officer = repo.gate == Gate.Officer
    val today = LocalDate.now()
    val (upcoming, past) = splitGigs(repo.gigs, today)
    val list = if (tab == "Upcoming") upcoming else past

    val sel = repo.gigs.find { it.id == openId }
    BackHandler(enabled = sel != null) { openId = null }
    if (sel != null) {
        val path = "gigs/${sel.id}"
        GigDetail(sel, sel.date >= today, repo.rsvps[path]?.get(repo.uid), { repo.launch { rsvp(path, it) } }) { openId = null }
        return
    }

    AppScreen("Gigs & parades", "Fiestas, Sinulog, parades and contests", onBack) {
        Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp)) { Segmented(listOf("Upcoming", "Past"), tab, { tab = it }) }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (list.isEmpty()) item {
                Text(if (tab == "Upcoming") "No gigs posted yet" else "No past gigs", color = Muted, fontSize = 14.sp, modifier = Modifier.padding(vertical = 40.dp))
            }
            items(list, key = { it.id }) { g ->
                val path = "gigs/${g.id}"
                Column(Modifier.fillMaxWidth().card().clickable { openId = g.id }) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        DateBox(g.date.month.name.take(3), "%02d".format(g.date.dayOfMonth))
                        Column {
                            SectionLabel(g.kind)
                            Text(g.title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(g.place, color = Muted, fontSize = 13.sp)
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                    Row(Modifier.fillMaxWidth()) {
                        Cell("Call time", g.callTime.ifBlank { "—" }, Modifier.weight(1f))
                        Box(Modifier.width(1.dp).height(56.dp).background(Line))
                        Cell("Uniform", g.uniform.ifBlank { "—" }, Modifier.weight(1f))
                        Box(Modifier.width(1.dp).height(56.dp).background(Line))
                        Cell("Going", "${goingCount(repo.rsvps, path)}", Modifier.weight(1f))
                    }
                    if (officer) Box(Modifier.padding(horizontal = 6.dp)) {
                        EditDeleteRow(g.title, { onEdit(PostEdit(path, g.fields())) }, warning = ATTENDANCE_WARNING) { repo.launch { delete(path) } }
                    }
                }
            }
        }
    }
}

@Composable
fun Cell(label: String, value: String, modifier: Modifier) {
    Column(modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(label, color = Muted, fontSize = 11.sp)
        Text(value, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 2)
    }
}

@Composable
fun GigDetail(g: GigDoc, upcoming: Boolean, rsvp: Boolean?, onRsvp: (Boolean) -> Unit, onBack: () -> Unit) {
    AppScreen(g.title, "${g.kind} · ${shortDate(g.date)}", onBack, backLabel = "Gigs") {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.fillMaxWidth().card().padding(horizontal = 16.dp, vertical = 4.dp)) {
                val rows = listOf("Date" to shortDate(g.date), "Call time" to g.callTime, "Venue" to g.place).filter { it.second.isNotBlank() }
                rows.forEachIndexed { i, (k, v) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                        Text(k, color = Muted, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text(v, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    if (i < rows.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                }
            }
            if (g.uniform.isNotBlank()) Column(Modifier.fillMaxWidth().card().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel("Uniform & what to bring")
                Text(g.uniform, color = Ink, fontSize = 14.sp, lineHeight = 21.sp)
            }
            if (upcoming) RsvpRow(rsvp, onRsvp)
        }
    }
}

// ---------------- Booking ----------------

@Composable
fun BookingScreen(repo: CorpsRepository, onBack: () -> Unit) {
    var tab by remember { mutableStateOf("Requests") }
    var type by remember { mutableStateOf("Fiesta") }
    var sent by remember { mutableStateOf(false) }
    val fields = remember { mutableStateMapOf<String, String>() }
    val officer = repo.gate == Gate.Officer
    val bookings = sortBookings(repo.bookings)
    val pending = bookings.count { it.status == "Pending" }
    val ready = listOf("date", "place", "who").all { !fields[it].isNullOrBlank() }

    AppScreen("Booking", "Requests to hire the corps", onBack) {
        Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp)) {
            Segmented(listOf("Requests", "New request"), tab, { tab = it })
        }
        Text(if (tab == "Requests") "$pending waiting for an answer" else "", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(start = 20.dp, top = 8.dp))
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (tab == "Requests") {
                if (bookings.isEmpty()) Text(if (officer) "No requests yet" else "You haven't sent a request yet", color = Muted, fontSize = 14.sp, modifier = Modifier.padding(vertical = 40.dp))
                bookings.forEach { r ->
                    val st = r.status
                    Column(Modifier.fillMaxWidth().card().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row {
                            Column(Modifier.weight(1f)) {
                                Text(r.event, color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text("${r.date} · ${r.place}", color = Muted, fontSize = 13.sp)
                                Text("From ${r.who}", color = Muted, fontSize = 13.sp)
                            }
                            Tag(st, dark = st == "Accepted")
                        }
                        if (r.notes.isNotBlank()) Text(r.notes, color = Ink, fontSize = 14.sp, lineHeight = 20.sp)
                        if (officer && st == "Pending") Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BigButton("Accept", { repo.launch { setBookingStatus(r.id, "Accepted") } }, Modifier.weight(1f))
                            BigButton("Decline", { repo.launch { setBookingStatus(r.id, "Declined") } }, Modifier.weight(1f), filled = false)
                        }
                    }
                }
            } else if (sent) {
                Column(Modifier.fillMaxWidth().card().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(56.dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) { Icon(Icons.Filled.Check, null, tint = OnInk) }
                    Text("REQUEST SENT", style = Racing, fontSize = 26.sp, color = Ink)
                    Text("Sent to the officers.", color = Muted, fontSize = 14.sp, textAlign = TextAlign.Center)
                    BigButton("Send another", { sent = false; fields.clear() }, filled = false, modifier = Modifier.padding(top = 4.dp).width(180.dp))
                }
            } else {
                Text("Type of event", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Fiesta", "Parade", "Wedding", "School event", "Other").forEach { Pill(it, it == type, { type = it }) }
                }
                FormField("Date", fields["date"] ?: "", { fields["date"] = it }, "e.g. Jan 25, 2027")
                FormField("Place", fields["place"] ?: "", { fields["place"] = it }, "Barangay, venue or route")
                FormField("Your name and mobile number", fields["who"] ?: "", { fields["who"] = it }, "Juan Dela Cruz · 09XX XXX XXXX")
                FormField("Notes", fields["notes"] ?: "", { fields["notes"] = it }, "How long, how many songs, anything else", lines = 3)
                BigButton("Send request", {
                    val (e, d, p, w, n) = listOf(type, fields["date"]!!.trim(), fields["place"]!!.trim(), fields["who"]!!.trim(), fields["notes"].orEmpty().trim())
                    // Fire and forget: offline the write waits for sync, but the cache shows it in Requests at once.
                    repo.launch { sendBooking(e, d, p, w, n) }
                    sent = true
                }, Modifier.fillMaxWidth(), enabled = ready)
                if (!ready) Text("Fill in date, place and your name and number to send.", color = Muted, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun FormField(label: String, value: String, onChange: (String) -> Unit, hint: String, lines: Int = 1) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = lines == 1, minLines = lines,
            textStyle = TextStyle(color = Ink, fontSize = 16.sp),
            cursorBrush = SolidColor(Ink),
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).clip(RoundedCornerShape(12.dp))
                .background(Card)
                .border(1.dp, Line, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 14.dp),
            decorationBox = { inner -> if (value.isEmpty()) Text(hint, color = Muted, fontSize = 16.sp); inner() },
        )
    }
}

@Suppress("unused")
private fun unusedFill() = Modifier.fillMaxSize()

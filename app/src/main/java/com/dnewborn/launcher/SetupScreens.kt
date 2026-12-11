package com.dnewborn.launcher

import android.app.Activity
import android.widget.Toast

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

// ---------------- Officer: post practice, gig or news ----------------

@Composable
fun AdminScreen(onBack: () -> Unit, open: (String) -> Unit) {
    var kind by remember { mutableStateOf("Practice") }
    var title by remember { mutableStateOf("Weekly practice") }
    var date by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("3:00 PM") }
    var place by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var push by remember { mutableStateOf(true) }
    var group by remember { mutableStateOf("Everyone") }
    var posted by remember { mutableStateOf(false) }
    val defaults = mapOf("Practice" to "Weekly practice", "Gig" to "[Barangay fiesta]", "News" to "[Announcement title]")
    val isGig = kind == "Gig"
    val isNews = kind == "News"

    AppScreen("Post", "Officers only · goes to every member’s launcher", onBack) {
        if (!posted) {
            Column(
                Modifier.weight(1f).fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Segmented(listOf("Practice", "Gig", "News"), kind, { kind = it; title = defaults[it] ?: "" })
                FormField("Title", title, { title = it }, "Title")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) { FormField("Date", date, { date = it }, "Sat, Jan 9") }
                    Box(Modifier.weight(1f)) { FormField(if (isGig) "Call time" else "Time", time, { time = it }, "3:00 PM") }
                }
                FormField("Place", place, { place = it }, "Venue or assembly point")
                FormField(
                    if (isGig) "Uniform & what to bring" else if (isNews) "Message" else "Focus", note, { note = it },
                    if (isGig) "Racer uniform, white shoes, shades" else if (isNews) "Write the announcement" else "What we will work on", lines = 3,
                )
                Row(
                    Modifier.fillMaxWidth().card(14.dp).clickable { push = !push }.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Send notification", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("All ${if (group == "Everyone") "members" else group.lowercase()} get a push alert", color = Muted, fontSize = 12.sp)
                    }
                    Switch2(push)
                }
                Text("Who should come", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Everyone", "Bugle", "Drums", "Lyre").forEach { Pill(it, it == group, { group = it }) }
                }
                BigButton("Post ${kind.lowercase()}", { posted = true }, Modifier.fillMaxWidth().padding(top = 4.dp))
            }
        } else {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(Modifier.padding(top = 16.dp).size(96.dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(44.dp))
                }
                Text("POSTED", style = Racing, fontSize = 32.sp, color = Ink)
                Text("“$title” is now on every member’s home screen${if (push) " and a notification was sent" else ""}.", color = Muted, fontSize = 15.sp, lineHeight = 22.sp)
                Row(
                    Modifier.fillMaxWidth().card().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Ink), contentAlignment = Alignment.Center) {
                        Text("DNB", style = Racing, fontSize = 13.sp, color = Color.White)
                    }
                    Column {
                        Text("Notification preview", color = Muted, fontSize = 12.sp)
                        Text("New ${kind.lowercase()}: $title", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("Tap to RSVP", color = Muted, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BigButton("Post another", { posted = false }, Modifier.weight(1f), filled = false)
                    BigButton("See it", { open(if (isGig) "gigs" else if (isNews) "news" else "practice") }, Modifier.weight(1f))
                }
            }
        }
    }
}

// ---------------- Welcome / join ----------------

@Composable
fun OnboardingScreen(state: LauncherState, repo: CorpsRepository, startStep: Int = 0, onDone: () -> Unit) {
    var step by remember { mutableIntStateOf(startStep) }
    var busy by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val last = 3
    val signedIn = repo.uid != null
    val signIn: (suspend () -> Result<Unit>) -> Unit = { attempt ->
        if (!busy) scope.launch {
            busy = true
            if (attempt().isFailure) Toast.makeText(context, "Couldn’t sign in. Try again.", Toast.LENGTH_SHORT).show()
            busy = false
        }
    }
    // Step 2's section goes to the user doc: update it, or create it if the doc isn't there yet.
    val saveSection: () -> Unit = {
        if (signedIn) scope.launch {
            val me = repo.me
            if (me == null) myNameAndEmail().let { (n, e) -> repo.ensureMyDoc(n, e, state.section) }
            else if (me.section != state.section) repo.updateMyProfile(me.name, state.section, me.phone)
        }
    }

    Box(Modifier.fillMaxSize().background(Ink)) {
        Row(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(24.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.width(3.dp).fillMaxHeight().background(Color.White))
            Box(Modifier.weight(1f).fillMaxHeight().checker(Color.White, Ink, 8.5.dp))
        }
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
                .padding(start = 24.dp, end = 44.dp, top = 24.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(last + 1) { i ->
                    Box(Modifier.height(5.dp).width(if (i == step) 28.dp else 10.dp).clip(RoundedCornerShape(3.dp)).background(if (i <= step) Color.White else Color(0x59FFFFFF)))
                }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                when (step) {
                    0 -> {
                        Spacer(Modifier.height(24.dp))
                        Image(
                            painterResource(R.drawable.dnewborn_logo), "D'Newborn logo", contentScale = ContentScale.Crop,
                            modifier = Modifier.size(168.dp).clip(CircleShape).background(Color.White).border(4.dp, Color.White, CircleShape),
                        )
                        Text("WE DRIFT DEEP INTO THE SOUND", style = Racing, fontSize = 46.sp, lineHeight = 46.sp, color = Color.White)
                        Text("The home screen for D’Newborn DBC members. Practice, gigs, music and your crew, right where you unlock your phone.", color = Light, fontSize = 16.sp, lineHeight = 24.sp)
                    }
                    1 -> {
                        Text("JOIN THE CORPS", style = Racing, fontSize = 38.sp, color = Color.White)
                        if (signedIn) {
                            Text("You’re signed in${myNameAndEmail().second.takeIf { it.isNotBlank() }?.let { " as $it" } ?: ""}. Tap NEXT.", color = Light, fontSize = 15.sp, lineHeight = 22.sp)
                        } else {
                            Text("Sign in with your Google account. An officer approves you before you see practice and gigs.", color = Light, fontSize = 15.sp, lineHeight = 22.sp)
                            if (BuildConfig.DEBUG) {
                                OutlineButton("Sign in as test officer") { signIn { signInTestUser("officer@test.dnb") } }
                                OutlineButton("Sign in as test member") { signIn { signInTestUser("member@test.dnb") } }
                            } else {
                                OutlineButton("Sign in with Google") { signIn { signInWithGoogle(context as Activity) } }
                            }
                        }
                    }
                    2 -> {
                        Text("YOUR SECTION", style = Racing, fontSize = 38.sp, color = Color.White)
                        Text("You’ll get your music parts, drill spot and section news.", color = Light, fontSize = 15.sp, lineHeight = 22.sp)
                        SECTIONS.chunked(2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                row.forEach { s ->
                                    val on = state.section == s
                                    Box(
                                        Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(14.dp))
                                            .background(if (on) Color.White else Color.Transparent)
                                            .border(2.dp, if (on) Color.White else Muted, RoundedCornerShape(14.dp))
                                            .clickable { state.setSection(s) },
                                        contentAlignment = Alignment.Center,
                                    ) { Text(s, color = if (on) Ink else Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    else -> {
                        Text("MAKE IT YOUR HOME SCREEN", style = Racing, fontSize = 38.sp, lineHeight = 40.sp, color = Color.White)
                        Text("Tap the button below. In the list, pick D’Newborn Launcher as your home app. Then press the Home button.", color = Light, fontSize = 15.sp, lineHeight = 22.sp)
                        OutlineButton("Open home app settings") { openDockApp(context, "HomeSettings") }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (step > startStep) {
                    Box(
                        Modifier.height(56.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, Muted, RoundedCornerShape(16.dp))
                            .clickable { step-- }.padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("Back", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                }
                val canGo = step != 1 || signedIn
                Box(
                    Modifier.weight(1f).height(56.dp).alpha(if (canGo) 1f else 0.4f).clip(RoundedCornerShape(16.dp)).background(Color.White)
                        .clickable(enabled = canGo) { if (step == 2) saveSection(); if (step < last) step++ else onDone() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        when (step) { 0 -> "GET STARTED"; last -> "GO TO HOME SCREEN"; else -> "NEXT" },
                        style = Racing, fontSize = 22.sp, color = Ink,
                    )
                }
            }
        }
    }
}

@Composable
private fun OutlineButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(16.dp)).border(2.dp, Color.White, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
}

@Suppress("unused")
private val keep = Modifier.heightIn(min = 0.dp)

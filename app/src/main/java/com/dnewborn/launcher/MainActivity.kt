package com.dnewborn.launcher

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.util.Consumer
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** An app installed on the phone, for the app drawer. */
data class InstalledApp(val label: String, val packageName: String, val icon: ImageBitmap)

class MainActivity : ComponentActivity() {
    private lateinit var repo: CorpsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val state = LauncherState(applicationContext)
        repo = CorpsRepository(applicationContext)
        scheduleNewPostChecks(applicationContext)
        setContent { LauncherApp(state, repo) }
    }

    override fun onStart() {
        super.onStart()
        repo.start()
    }

    override fun onStop() {
        repo.stop()
        super.onStop()
    }
}

/** Every screen reads the user's corps colors and dark mode from LocalLTheme. */
@Composable
fun LauncherApp(state: LauncherState, repo: CorpsRepository) {
    val t = LTheme(PRESETS[state.preset], state.dark)
    MaterialTheme(colorScheme = colorSchemeFor(t, state.dark)) {
        CompositionLocalProvider(LocalLTheme provides t, LocalContentColor provides t.text) { LauncherRoutes(state, repo) }
    }
}

/** Material colors (dialogs, date picker) taken from the corps theme. */
private fun colorSchemeFor(t: LTheme, dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = t.strong, onPrimary = t.onStrong,
        primaryContainer = t.strong, onPrimaryContainer = t.onStrong,
        secondary = t.badge, onSecondary = t.onBadge,
        background = t.bg, onBackground = t.text,
        surface = t.surface, onSurface = t.text, onSurfaceVariant = t.muted,
        surfaceContainerHigh = t.surface, surfaceContainerHighest = t.surface, surfaceContainer = t.surface,
        outline = t.border, outlineVariant = t.border,
    )
}

/** Dark status/navigation bar icons on light colors, light icons on dark ones. */
@Composable
private fun SystemBarIcons(top: Color, bottom: Color) {
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = LTheme.on(top) != Color.White
            isAppearanceLightNavigationBars = LTheme.on(bottom) != Color.White
        }
    }
}

@Composable
private fun LauncherRoutes(state: LauncherState, repo: CorpsRepository) {
    var screen by rememberSaveable { mutableStateOf("home") }
    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    val context = androidx.compose.ui.platform.LocalContext.current

    // A launcher runs for days: reload the drawer whenever an app is installed, removed or updated.
    var appsVersion by remember { mutableIntStateOf(0) }
    LaunchedEffect(appsVersion) { apps = loadInstalledApps(context) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { appsVersion++ }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        // Package broadcasts come from the system, which reaches a not-exported receiver.
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }

    // The post being edited on the "admin" screen; any other navigation clears it.
    var editing by remember { mutableStateOf<PostEdit?>(null) }
    val go: (String) -> Unit = { editing = null; screen = it }
    val edit: (PostEdit) -> Unit = { editing = it; screen = "admin" }
    val home: () -> Unit = { screen = "home" }
    var homePresses by remember { mutableIntStateOf(0) }
    // singleTask: the Home button re-delivers an intent to this activity instead of recreating it.
    val activity = context as ComponentActivity
    DisposableEffect(activity) {
        val onHome = Consumer<Intent> { screen = "home"; homePresses++ }
        activity.addOnNewIntentListener(onHome)
        onDispose { activity.removeOnNewIntentListener(onHome) }
    }

    // Back goes to the home screen; on the home screen a launcher ignores Back.
    BackHandler(enabled = true) { if (screen != "home") screen = "home" }

    // New sign-ins get their users doc once, as soon as the server confirms there is none (gate Joining).
    LaunchedEffect(repo.uid, repo.gate, repo.ready) {
        if (repo.gate == Gate.Joining && repo.ready) {
            val (name, email) = myNameAndEmail()
            repo.ensureMyDoc(name, email) { state.section }
        }
    }
    // Approved members are asked once to allow new-post notifications (Android 13+ needs the permission at runtime).
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(repo.gate, state.onboarded) {
        val inCorps = repo.gate == Gate.Member || repo.gate == Gate.Officer
        if (Build.VERSION.SDK_INT >= 33 && state.onboarded && inCorps &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            !state.askedNotify
        ) {
            state.markAskedNotify()
            askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val scope = rememberCoroutineScope()
    // One place shows write/listener failures, so a rejection after leaving a screen still toasts.
    ShowErrors(repo)

    // Bar icons follow what is drawn under them: welcome is fixed black, home is the primary color,
    // other screens have an Ink header on a Paper body.
    val t = LocalLTheme.current
    val welcome = !state.onboarded || screen == "welcome" || screen == "signin"
    when {
        welcome -> SystemBarIcons(Color(0xFF141414), Color(0xFF141414))
        screen == "home" -> SystemBarIcons(t.primary, t.primary)
        else -> SystemBarIcons(t.strong, t.bg)
    }

    if (!state.onboarded) {
        OnboardingScreen(state, repo, onDone = { state.finishOnboarding(); screen = "home" })
        return
    }

    val gate = repo.gate
    val corpsScreens = setOf("members", "practice", "gigs", "booking", "news", "calendar", "checkin", "admin")
    val allowed = if (screen == "admin") gate == Gate.Officer else gate == Gate.Member || gate == Gate.Officer
    if (screen in corpsScreens && !allowed) {
        CorpsGateScreen(repo, home)
        return
    }

    when (screen) {
        "members" -> MembersScreen(repo, home)
        "practice" -> PracticeScreen(repo, home, onAdd = { go("admin") }, onEdit = edit)
        "gigs" -> GigsScreen(repo, home, onEdit = edit)
        "booking" -> BookingScreen(repo, home)
        "music" -> MusicScreen(state, home)
        "drill" -> DrillScreen(home)
        "checkin" -> CheckInScreen(repo, home)
        "metronome" -> MetronomeScreen(home)
        "news" -> NewsScreen(repo, home, onEdit = edit)
        "trips" -> TripsScreen(home)
        "calendar" -> CalendarScreen(repo, home, go)
        "admin" -> AdminScreen(repo, home, go, editing)
        "welcome" -> OnboardingScreen(state, repo, onDone = home)
        "signin" -> OnboardingScreen(state, repo, startStep = 1, onDone = home)
        else -> HomeScreen(
            state = state,
            repo = repo,
            apps = apps,
            open = go,
            launch = { launchPackage(context, it) },
            dock = { openDockApp(context, it) },
            homePresses = homePresses,
            gate = gate,
            rosterCount = repo.users.count { it.status == "approved" },
            signOut = { scope.launch { signOutAll(context, repo) } },
        )
    }
}

suspend fun loadInstalledApps(context: Context): List<InstalledApp> = withContext(Dispatchers.Default) {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    pm.queryIntentActivities(intent, 0)
        .filter { it.activityInfo.packageName != context.packageName }
        .map {
            InstalledApp(
                label = it.loadLabel(pm).toString(),
                packageName = it.activityInfo.packageName,
                icon = it.loadIcon(pm).toBitmap(96, 96).asImageBitmap(),
            )
        }
        .distinctBy { it.packageName }
        .sortedBy { it.label.lowercase() }
}

fun launchPackage(context: Context, pkg: String) {
    val i = context.packageManager.getLaunchIntentForPackage(pkg)
    if (i == null) {
        Toast.makeText(context, "Can’t open this app", Toast.LENGTH_SHORT).show()
        return
    }
    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(i)
}

/** Opens the dialer (or messages, when [text]) for a member. The member taps call/send there, so no permission is needed. */
fun contactMember(context: Context, name: String, phone: String, text: Boolean) {
    if (isPlaceholderPhone(phone)) {
        Toast.makeText(context, "No number for $name yet", Toast.LENGTH_SHORT).show()
        return
    }
    val intent = Intent(if (text) Intent.ACTION_SENDTO else Intent.ACTION_DIAL, Uri.parse((if (text) "smsto:" else "tel:") + phone))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, if (text) "No messages app found" else "No phone app found", Toast.LENGTH_SHORT).show()
    }
}

fun openDockApp(context: Context, which: String) {
    val intent = when (which) {
        "Phone" -> Intent(Intent.ACTION_DIAL)
        "Messages" -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING)
        "Camera" -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        "Browser" -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER)
        "HomeSettings" -> Intent(Settings.ACTION_HOME_SETTINGS)
        else -> return
    }
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "No $which app found", Toast.LENGTH_SHORT).show()
    } catch (e: SecurityException) {
        Toast.makeText(context, "Can’t open $which", Toast.LENGTH_SHORT).show()
    }
}

package com.dnewborn.launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// App-screen palette, read from the chosen corps colors and dark mode (LocalLTheme)
val Ink: Color @Composable get() = LocalLTheme.current.strong
/** Text and icons drawn on an Ink fill. */
val OnInk: Color @Composable get() = LocalLTheme.current.onStrong
val Paper: Color @Composable get() = LocalLTheme.current.bg
/** Card, sheet, field and outlined-button backgrounds. */
val Card: Color @Composable get() = LocalLTheme.current.surface
val Muted: Color @Composable get() = LocalLTheme.current.muted
val Line: Color @Composable get() = LocalLTheme.current.border
val Track: Color @Composable get() = LocalLTheme.current.border
val Soft: Color @Composable get() = LocalLTheme.current.soft
/** Secondary text on an Ink fill. */
val Light: Color @Composable get() = LocalLTheme.current.onStrong.copy(alpha = 0.85f)
val YouOrange = Color(0xFFF07A1A)

/** Bold italic "racing" type, like the uniform lettering. */
val Racing = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)

/** Checkered-flag fill. */
fun Modifier.checker(a: Color, b: Color, cell: Dp = 10.dp): Modifier = this.drawBehind {
    val c = cell.toPx()
    drawRect(b)
    var y = 0f
    var row = 0
    while (y < size.height) {
        var x = if (row % 2 == 0) 0f else c
        while (x < size.width) {
            drawRect(a, Offset(x, y), Size(c, c))
            x += 2 * c
        }
        y += c
        row++
    }
}

@Composable
fun Modifier.card(radius: Dp = 18.dp, border: Color = Line, bg: Color = Card): Modifier =
    this.clip(RoundedCornerShape(radius)).background(bg).border(1.dp, border, RoundedCornerShape(radius))

@Composable
fun CheckerStrip(height: Dp = 10.dp) {
    Box(Modifier.fillMaxWidth().height(height).checker(Ink, OnInk, height))
}

/** Black header with back link, racing title and checker strip; content below. */
@Composable
fun AppScreen(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    backLabel: String = "Home",
    overlay: @Composable BoxScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Paper)) {
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxWidth().background(Ink).statusBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onBack).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = OnInk, modifier = Modifier.size(18.dp))
                    Text(backLabel, color = OnInk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(title.uppercase(), style = Racing, fontSize = 36.sp, color = OnInk, lineHeight = 38.sp)
                if (subtitle != null) Text(subtitle, color = Light, fontSize = 14.sp)
            }
            CheckerStrip()
            Column(Modifier.weight(1f).fillMaxWidth().navigationBarsPadding(), content = content)
        }
        overlay()
    }
}

@Composable
fun Pill(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, dark: Boolean = false) {
    // dark = drawn on an Ink fill (Metronome)
    val bg = if (selected) (if (dark) OnInk else Ink) else Color.Transparent
    val fg = if (selected) (if (dark) Ink else OnInk) else (if (dark) OnInk else Ink)
    val br = if (selected) bg else (if (dark) OnInk.copy(alpha = 0.5f) else Line)
    Box(
        modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp))
            .background(if (!selected && !dark) Card else bg)
            .border(1.dp, br, RoundedCornerShape(20.dp))
            .selectable(selected = selected, onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
}

/** Two- or three-way switch, like Upcoming / Past. */
@Composable
fun Segmented(options: List<String>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Track).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { o ->
            Box(
                Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (o == selected) Card else Color.Transparent)
                    .clickable { onSelect(o) },
                contentAlignment = Alignment.Center,
            ) { Text(o, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink) }
        }
    }
}

@Composable
fun DateBox(mon: String, day: String, bg: Color = Ink, fg: Color = OnInk) {
    Column(
        Modifier.size(width = 52.dp, height = 56.dp).clip(RoundedCornerShape(12.dp)).background(bg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(mon, color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text(day, color = fg, style = Racing, fontSize = 24.sp, lineHeight = 24.sp)
    }
}

@Composable
fun BigButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = true, enabled: Boolean = true) {
    Box(
        modifier.height(50.dp).alpha(if (enabled) 1f else 0.4f).clip(RoundedCornerShape(14.dp))
            .background(if (filled) Ink else Card)
            .border(1.dp, if (filled) Ink else Line, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (filled) OnInk else Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
}

@Composable
fun RsvpRow(value: Boolean?, onSet: (Boolean) -> Unit) {
    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((choice, label) in listOf(true to "Going", false to "Can’t make it")) {
            val on = value == choice
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (on) Ink else Card)
                    .border(1.dp, if (on) Ink else Line, RoundedCornerShape(12.dp))
                    .selectable(selected = on, role = Role.RadioButton) { onSet(choice) },
                contentAlignment = Alignment.Center,
            ) { Text(if (on) "✓ $label" else label, color = if (on) OnInk else Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
        }
    }
}

@Composable
fun SectionLabel(text: String, color: Color = Muted) {
    Text(text.uppercase(), color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
}

@Composable
fun Switch2(on: Boolean, track: Color = Ink) {
    Box(
        Modifier.size(width = 50.dp, height = 30.dp).clip(RoundedCornerShape(15.dp))
            .background(if (on) track else Color(0xFF8E8A84)).padding(3.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) { Box(Modifier.size(24.dp).clip(CircleShape).background(if (on) LTheme.on(track) else Color.White)) }
}

@Composable
fun Initials(name: String, size: Dp = 46.dp, bg: Color = Ink) {
    Box(Modifier.size(size).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Text(initialsOf(name), color = LTheme.on(bg), fontWeight = FontWeight.Bold, fontSize = (size.value / 3).sp)
    }
}

@Suppress("unused")
private fun w(d: Dp) = Modifier.width(d)

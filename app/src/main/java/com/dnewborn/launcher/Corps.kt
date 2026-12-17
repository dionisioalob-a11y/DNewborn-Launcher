package com.dnewborn.launcher

import com.google.firebase.Timestamp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private fun Map<String, Any?>.str(k: String) = this[k] as? String ?: ""

// Missing/pending/unknown createdAt counts as "now" so a local pending write sorts newest.
private fun Map<String, Any?>.millis(k: String): Long = when (val v = this[k]) {
    is Timestamp -> v.toDate().time
    is Long -> v
    else -> Long.MAX_VALUE
}

private fun Map<String, Any?>.isoDate(k: String): LocalDate? =
    (this[k] as? String)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

data class UserDoc(
    val uid: String, val name: String, val email: String, val section: String, val role: String,
    val officer: Boolean, val status: String, val phone: String, val since: String, val uniformSize: String,
    /** Band leader: the only one who makes, demotes or removes officers. Set in the Firebase console. */
    val leader: Boolean = false,
) {
    companion object {
        fun from(id: String, m: Map<String, Any?>): UserDoc? {
            val status = m["status"] as? String ?: return null
            return UserDoc(
                id, m.str("name"), m.str("email"), m.str("section"), m.str("role"),
                m["officer"] as? Boolean ?: false, status, m.str("phone"), m.str("since"), m.str("uniformSize"),
                m["leader"] as? Boolean ?: false,
            )
        }
    }
}

data class PracticeDoc(
    val id: String, val title: String, val date: LocalDate, val time: String, val place: String, val focus: String,
    val createdAtMillis: Long = 0L,
) {
    companion object {
        fun from(id: String, m: Map<String, Any?>): PracticeDoc? {
            val d = m.isoDate("date") ?: return null
            return PracticeDoc(id, m.str("title"), d, m.str("time"), m.str("place"), m.str("focus"), m.millis("createdAt"))
        }
    }
}

data class GigDoc(
    val id: String, val kind: String, val title: String, val date: LocalDate,
    val place: String, val callTime: String, val uniform: String, val createdAtMillis: Long = 0L,
) {
    companion object {
        fun from(id: String, m: Map<String, Any?>): GigDoc? {
            val d = m.isoDate("date") ?: return null
            return GigDoc(id, m.str("kind"), m.str("title"), d, m.str("place"), m.str("callTime"), m.str("uniform"), m.millis("createdAt"))
        }
    }
}

data class NewsDoc(
    val id: String, val title: String, val body: String, val pinned: Boolean,
    val authorName: String, val createdAtMillis: Long,
) {
    companion object {
        fun from(id: String, m: Map<String, Any?>) = NewsDoc(
            id, m.str("title"), m.str("body"), m["pinned"] as? Boolean ?: false,
            m.str("authorName"), m.millis("createdAt"),
        )
    }
}

data class BookingDoc(
    val id: String, val event: String, val date: String, val place: String, val who: String,
    val notes: String, val status: String, val createdAtMillis: Long,
) {
    companion object {
        fun from(id: String, m: Map<String, Any?>) = BookingDoc(
            id, m.str("event"), m.str("date"), m.str("place"), m.str("who"),
            m.str("notes"), m.str("status"), m.millis("createdAt"),
        )
    }
}

enum class Gate { SignedOut, Joining, Pending, Removed, Member, Officer }

fun gateFor(signedIn: Boolean, user: UserDoc?): Gate = when {
    !signedIn -> Gate.SignedOut
    user == null -> Gate.Joining
    user.status == "removed" -> Gate.Removed
    user.status == "approved" -> if (user.officer) Gate.Officer else Gate.Member
    else -> Gate.Pending
}

fun nextPractice(list: List<PracticeDoc>, today: LocalDate): PracticeDoc? =
    list.filter { it.date >= today }.minByOrNull { it.date }

fun splitGigs(list: List<GigDoc>, today: LocalDate): Pair<List<GigDoc>, List<GigDoc>> {
    val (up, past) = list.partition { it.date >= today }
    return up.sortedBy { it.date } to past.sortedByDescending { it.date }
}

fun sortNews(list: List<NewsDoc>): List<NewsDoc> =
    list.sortedWith(compareByDescending<NewsDoc> { it.pinned }.thenByDescending { it.createdAtMillis })

fun sortBookings(list: List<BookingDoc>): List<BookingDoc> = list.sortedByDescending { it.createdAtMillis }

fun newSince(
    news: List<NewsDoc>, practices: List<Pair<PracticeDoc, Long>>, gigs: List<Pair<GigDoc, Long>>, lastSeenMillis: Long,
): Int = news.count { it.createdAtMillis > lastSeenMillis } +
    practices.count { it.second > lastSeenMillis } + gigs.count { it.second > lastSeenMillis }

fun isPlaceholderPhone(phone: String): Boolean = phone.isBlank() || phone.startsWith("[")

/** Approved users in [section] ("All" for every section) whose name contains [query], sorted by name. */
fun rosterOf(users: List<UserDoc>, section: String, query: String): List<UserDoc> {
    val q = query.trim().lowercase()
    return users.filter { it.status == "approved" && (section == "All" || it.section == section) && it.name.lowercase().contains(q) }
        .sortedBy { it.name.lowercase() }
}

/** All practices on or after [today], soonest first. */
fun upcomingPractices(list: List<PracticeDoc>, today: LocalDate): List<PracticeDoc> =
    list.filter { it.date >= today }.sortedBy { it.date }

/** How many said Going for [itemPath] ("practices/{id}" or "gigs/{id}"). */
fun goingCount(rsvps: Map<String, Map<String, Boolean>>, itemPath: String): Int =
    rsvps[itemPath].orEmpty().count { it.value }

/** Attendance marks: the stored status and its label. */
val MARKS = listOf("here" to "Here", "late" to "Late", "absent" to "Absent")

/** A practice or gig attendance can be taken for; [path] is "practices/{id}" or "gigs/{id}". */
data class CheckInEvent(val path: String, val title: String, val date: LocalDate, val sub: String)

/** Today's and past practices and gigs, newest first. */
fun checkInEvents(practices: List<PracticeDoc>, gigs: List<GigDoc>, today: LocalDate): List<CheckInEvent> =
    (practices.map { CheckInEvent("practices/${it.id}", it.title, it.date, listOf(shortDate(it.date), it.time, it.place).filter(String::isNotBlank).joinToString(" · ")) } +
        gigs.map { CheckInEvent("gigs/${it.id}", it.title, it.date, listOf(shortDate(it.date), it.callTime, it.place).filter(String::isNotBlank).joinToString(" · ")) })
        .filter { it.date <= today }
        .sortedByDescending { it.date }

/** [percent] (here or late) and [late] count this year only; [percent] is null with no marks this year. */
data class AttendanceStats(val streak: Int, val percent: Int?, val late: Int)

/** Stats for one member's [marks] (path -> status) on [events] (newest first). Events without a mark don't count. */
fun attendanceStats(events: List<CheckInEvent>, marks: Map<String, String>, year: Int): AttendanceStats {
    val marked = events.mapNotNull { e -> marks[e.path]?.let { e.date to it } }
    val thisYear = marked.filter { it.first.year == year }.map { it.second }
    return AttendanceStats(
        streak = marked.takeWhile { it.second != "absent" }.size,
        percent = if (thisYear.isEmpty()) null else thisYear.count { it != "absent" } * 100 / thisYear.size,
        late = thisYear.count { it == "late" },
    )
}

/** "Sat, Jan 9". */
fun shortDate(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH))

fun countdown(today: LocalDate, date: LocalDate): String = when (val n = ChronoUnit.DAYS.between(today, date)) {
    0L -> "Today"
    1L -> "Tomorrow"
    else -> "In $n days"
}

// Material3 DatePicker works in UTC-midnight millis, whatever the phone's time zone.
fun pickerMillis(d: LocalDate): Long = d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
fun dateFromPicker(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

/** Firestore fields of a post of [kind] ("practices", "gigs", "news"); [time] and [note] map to each kind's own field. */
fun postFields(kind: String, title: String, date: String, time: String, place: String, note: String, gigKind: String): Map<String, Any> =
    when (kind) {
        "practices" -> mapOf("title" to title, "date" to date, "time" to time, "place" to place, "focus" to note)
        "gigs" -> mapOf("kind" to gigKind, "title" to title, "date" to date, "place" to place, "callTime" to time, "uniform" to note)
        else -> mapOf("title" to title, "body" to note)
    }

fun PracticeDoc.fields() = postFields("practices", title, date.toString(), time, place, focus, "")
fun GigDoc.fields() = postFields("gigs", title, date.toString(), callTime, place, uniform, kind)

/** "KY" for "Kim Yap": first letters of the first and last word. */
fun initialsOf(name: String): String {
    val parts = name.split(" ").filter { it.isNotBlank() }
    return ((parts.firstOrNull()?.take(1) ?: "") + (if (parts.size > 1) parts.last().take(1) else "")).uppercase()
}

/** "5 min ago", "3 h ago", "Yesterday", "4 days ago", then "Dec 25". Pending writes (Long.MAX_VALUE) and clock skew read "just now". */
fun relativeTime(atMillis: Long, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val min = (nowMillis - atMillis) / 60_000L
    return when {
        atMillis == Long.MAX_VALUE || min < 1 -> "just now"
        min < 60 -> "$min min ago"
        min < 24 * 60 -> "${min / 60} h ago"
        min < 48 * 60 -> "Yesterday"
        min < 7 * 24 * 60 -> "${min / (24 * 60)} days ago"
        else -> Instant.ofEpochMilli(atMillis).atZone(zone).format(DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH))
    }
}

/** A calendar line; [screen] is "practice" or "gigs". */
data class CalEntry(val title: String, val sub: String, val screen: String)

/** Practices then gigs on each day, each by title. */
fun calendarEntries(practices: List<PracticeDoc>, gigs: List<GigDoc>): Map<LocalDate, List<CalEntry>> =
    (practices.sortedBy { it.title }.map { it.date to CalEntry(it.title, listOf(it.time, it.place).filter(String::isNotBlank).joinToString(" · "), "practice") } +
        gigs.sortedBy { it.title }.map { g ->
            val call = if (g.callTime.isBlank()) "" else "Call ${g.callTime}"
            g.date to CalEntry(g.title, listOf(g.kind, call, g.place).filter(String::isNotBlank).joinToString(" · "), "gigs")
        })
        .groupBy({ it.first }, { it.second })

/** A bell-panel line; [screen] is "news", "practice" or "gigs". */
data class BellItem(val title: String, val sub: String, val screen: String, val atMillis: Long)

/** Notification title and text for [items] (newest first, not empty): the item itself, or a count and the titles. */
fun notificationText(items: List<BellItem>): Pair<String, String> =
    if (items.size == 1) items[0].title to items[0].sub
    else "${items.size} new posts" to items.joinToString(" · ") { it.title }

/** Everything created after [lastSeenMillis], newest first. Its size equals [newSince]. */
fun bellItems(news: List<NewsDoc>, practices: List<PracticeDoc>, gigs: List<GigDoc>, lastSeenMillis: Long): List<BellItem> =
    (news.map { BellItem("News: ${it.title}", it.authorName, "news", it.createdAtMillis) } +
        practices.map { BellItem("Practice: ${it.title}", shortDate(it.date), "practice", it.createdAtMillis) } +
        gigs.map { BellItem("New gig: ${it.title}", shortDate(it.date), "gigs", it.createdAtMillis) })
        .filter { it.atMillis > lastSeenMillis }
        .sortedByDescending { it.atMillis }

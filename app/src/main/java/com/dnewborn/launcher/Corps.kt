package com.dnewborn.launcher

import com.google.firebase.Timestamp
import java.time.LocalDate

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
) {
    companion object {
        fun from(id: String, m: Map<String, Any?>): UserDoc? {
            val status = m["status"] as? String ?: return null
            return UserDoc(
                id, m.str("name"), m.str("email"), m.str("section"), m.str("role"),
                m["officer"] as? Boolean ?: false, status, m.str("phone"), m.str("since"), m.str("uniformSize"),
            )
        }
    }
}

data class PracticeDoc(
    val id: String, val title: String, val date: LocalDate, val time: String, val place: String, val focus: String,
) {
    companion object {
        fun from(id: String, m: Map<String, Any?>): PracticeDoc? {
            val d = m.isoDate("date") ?: return null
            return PracticeDoc(id, m.str("title"), d, m.str("time"), m.str("place"), m.str("focus"))
        }
    }
}

data class GigDoc(
    val id: String, val kind: String, val title: String, val date: LocalDate,
    val place: String, val callTime: String, val uniform: String,
) {
    companion object {
        fun from(id: String, m: Map<String, Any?>): GigDoc? {
            val d = m.isoDate("date") ?: return null
            return GigDoc(id, m.str("kind"), m.str("title"), d, m.str("place"), m.str("callTime"), m.str("uniform"))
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

package com.dnewborn.launcher

import com.google.firebase.Timestamp
import java.time.LocalDate
import java.util.Date
import org.junit.Assert.*
import org.junit.Test

class CorpsTest {
    private fun user(status: String, officer: Boolean = false) =
        UserDoc("u", "N", "e", "s", "r", officer, status, "p", "since", "M")

    private fun pr(d: String) = PracticeDoc("p$d", "T", LocalDate.parse(d), "", "", "")
    private fun gig(d: String) = GigDoc("g$d", "Gig", "T", LocalDate.parse(d), "", "", "")
    private fun news(id: String, pinned: Boolean, at: Long) = NewsDoc(id, "t", "b", pinned, "a", at)

    @Test fun gates() {
        assertEquals(Gate.SignedOut, gateFor(false, null))
        assertEquals(Gate.Joining, gateFor(true, null))
        assertEquals(Gate.Pending, gateFor(true, user("pending")))
        assertEquals(Gate.Removed, gateFor(true, user("removed")))
        assertEquals(Gate.Member, gateFor(true, user("approved")))
        assertEquals(Gate.Officer, gateFor(true, user("approved", true)))
        assertEquals(Gate.Removed, gateFor(true, user("removed", true)))
        assertEquals(Gate.Pending, gateFor(true, user("pending", true)))
    }

    @Test fun practiceFrom() {
        val p = PracticeDoc.from("x", mapOf("title" to "T", "date" to "2026-12-12"))!!
        assertEquals(LocalDate.of(2026, 12, 12), p.date)
        assertEquals("", p.place)
        assertNull(PracticeDoc.from("x", mapOf("title" to "T")))
        assertNull(PracticeDoc.from("x", mapOf("date" to "2026-13-40")))
        assertNull(PracticeDoc.from("x", mapOf("date" to 5L)))
        assertNull(GigDoc.from("x", mapOf("date" to "nope")))
    }

    @Test fun userFrom() {
        assertNull(UserDoc.from("u", mapOf("name" to "A")))
        val u = UserDoc.from("u", mapOf("status" to "approved"))!!
        assertFalse(u.officer)
        assertFalse(u.leader)
        assertEquals("u", u.uid)
        assertTrue(UserDoc.from("u", mapOf("status" to "approved", "officer" to true, "leader" to true))!!.leader)
    }

    @Test fun createdAtVariants() {
        assertEquals(7L, NewsDoc.from("n", mapOf("createdAt" to 7L))!!.createdAtMillis)
        assertEquals(Long.MAX_VALUE, NewsDoc.from("n", mapOf("title" to "x"))!!.createdAtMillis)
        assertEquals(Long.MAX_VALUE, NewsDoc.from("n", mapOf("createdAt" to null))!!.createdAtMillis)
        assertEquals(Long.MAX_VALUE, NewsDoc.from("n", mapOf("createdAt" to "junk"))!!.createdAtMillis)
        assertEquals(1234L, BookingDoc.from("b", mapOf("createdAt" to Timestamp(Date(1234L))))!!.createdAtMillis)
        assertEquals("Mar 3", BookingDoc.from("b", mapOf("date" to "Mar 3"))!!.date)
    }

    @Test fun nextPracticePicks() {
        val l = listOf(pr("2026-12-19"), pr("2026-12-05"), pr("2026-12-12"))
        assertEquals(LocalDate.of(2026, 12, 12), nextPractice(l, LocalDate.of(2026, 12, 12))!!.date)
        assertNull(nextPractice(l, LocalDate.of(2027, 1, 1)))
    }

    @Test fun splitGigsWorks() {
        val (up, past) = splitGigs(listOf(gig("2027-01-17"), gig("2026-12-10"), gig("2026-12-11")), LocalDate.of(2026, 12, 11))
        assertEquals(listOf("2026-12-11", "2027-01-17"), up.map { it.date.toString() })
        assertEquals(listOf("2026-12-10"), past.map { it.date.toString() })
    }

    @Test fun sortNewsOrder() {
        assertEquals(listOf("old", "new"), sortNews(listOf(news("new", false, 9), news("old", true, 1))).map { it.id })
        assertEquals(listOf("b", "a"), sortNews(listOf(news("a", false, 1), news("b", false, 2))).map { it.id })
    }

    @Test fun sortBookingsNewestFirstPendingOnTop() {
        fun b(id: String, at: Long) = BookingDoc(id, "e", "d", "p", "w", "", "Pending", at)
        assertEquals(listOf("local", "new", "old"), sortBookings(listOf(b("old", 1), b("local", Long.MAX_VALUE), b("new", 5))).map { it.id })
    }

    @Test fun newSinceCounts() {
        val n = listOf(news("a", false, 10), news("b", false, 3))
        val p = listOf(pr("2026-12-12") to 6L, pr("2026-12-13") to 5L)
        val g = listOf(gig("2026-12-14") to Long.MAX_VALUE)
        assertEquals(3, newSince(n, p, g, 5L))
    }

    @Test fun placeholderPhone() {
        assertTrue(isPlaceholderPhone("[09XX XXX XXXX]"))
        assertTrue(isPlaceholderPhone(""))
        assertFalse(isPlaceholderPhone("09171234567"))
    }

    @Test fun roster() {
        fun u(name: String, section: String, status: String) = UserDoc(name, name, "", section, "Member", false, status, "", "", "")
        val all = listOf(u("Zed Cruz", "Snare", "approved"), u("Ana Lim", "Lyre", "approved"), u("Bo Tan", "Snare", "pending"), u("Cy Uy", "Snare", "removed"))
        assertEquals(listOf("Ana Lim", "Zed Cruz"), rosterOf(all, "All", "").map { it.name })
        assertEquals(listOf("Zed Cruz"), rosterOf(all, "Snare", "").map { it.name })
        assertEquals(listOf("Ana Lim"), rosterOf(all, "All", "  an ").map { it.name })
        assertTrue(rosterOf(all, "Lyre", "zed").isEmpty())
    }

    @Test fun shortDateFormat() {
        assertEquals("Sat, Jan 9", shortDate(LocalDate.of(2027, 1, 9)))
        assertEquals("Fri, Dec 11", shortDate(LocalDate.of(2026, 12, 11)))
    }

    @Test fun countdownLabels() {
        val today = LocalDate.of(2026, 12, 11)
        assertEquals("Today", countdown(today, today))
        assertEquals("Tomorrow", countdown(today, LocalDate.of(2026, 12, 12)))
        assertEquals("In 8 days", countdown(today, LocalDate.of(2026, 12, 19)))
    }

    @Test fun upcomingPracticesFilterAndSort() {
        val l = listOf(pr("2026-12-19"), pr("2026-12-05"), pr("2026-12-11"))
        assertEquals(listOf("2026-12-11", "2026-12-19"), upcomingPractices(l, LocalDate.of(2026, 12, 11)).map { it.date.toString() })
    }

    @Test fun goingCounts() {
        val r = mapOf("practices/a" to mapOf("u1" to true, "u2" to false, "u3" to true))
        assertEquals(2, goingCount(r, "practices/a"))
        assertEquals(0, goingCount(r, "practices/b"))
    }

    @Test fun pickerMillisRoundTrip() {
        val d = LocalDate.of(2027, 1, 9)
        assertEquals(1799452800000L, pickerMillis(d))
        assertEquals(d, dateFromPicker(pickerMillis(d)))
        assertEquals(d, dateFromPicker(1799452800000L + 23 * 3_600_000L))
    }

    @Test fun postFieldNames() {
        assertEquals(
            mapOf("title" to "T", "date" to "2026-12-20", "time" to "3:00 PM", "place" to "Gym", "focus" to "F"),
            postFields("practices", "T", "2026-12-20", "3:00 PM", "Gym", "F", "Parade"),
        )
        assertEquals(
            mapOf("kind" to "Parade", "title" to "T", "date" to "2026-12-20", "place" to "Gym", "callTime" to "9:00 AM", "uniform" to "Racer"),
            postFields("gigs", "T", "2026-12-20", "9:00 AM", "Gym", "Racer", "Parade"),
        )
        assertEquals(mapOf("title" to "T", "body" to "B"), postFields("news", "T", "", "", "", "B", ""))
        val p = PracticeDoc("x", "T", LocalDate.of(2026, 12, 20), "3:00 PM", "Gym", "F")
        assertEquals(postFields("practices", "T", "2026-12-20", "3:00 PM", "Gym", "F", ""), p.fields())
        val g = GigDoc("x", "Parade", "T", LocalDate.of(2026, 12, 20), "Gym", "9:00 AM", "Racer")
        assertEquals(postFields("gigs", "T", "2026-12-20", "9:00 AM", "Gym", "Racer", "Parade"), g.fields())
    }

    @Test fun initials() {
        assertEquals("KY", initialsOf("kim  yap"))
        assertEquals("PV", initialsOf("Paolo de la Vega"))
        assertEquals("A", initialsOf(" Ana "))
        assertEquals("", initialsOf(""))
    }

    @Test fun relativeTimes() {
        val now = 1_800_000_000_000L
        val min = 60_000L
        val utc = java.time.ZoneOffset.UTC
        assertEquals("just now", relativeTime(Long.MAX_VALUE, now, utc))
        assertEquals("just now", relativeTime(now + 5 * min, now, utc)) // clock skew: server ahead of phone
        assertEquals("just now", relativeTime(now - 30_000L, now, utc))
        assertEquals("5 min ago", relativeTime(now - 5 * min, now, utc))
        assertEquals("3 h ago", relativeTime(now - 180 * min, now, utc))
        assertEquals("Yesterday", relativeTime(now - 30 * 60 * min, now, utc))
        assertEquals("4 days ago", relativeTime(now - 4 * 1440 * min, now, utc))
        assertEquals("Dec 25", relativeTime(LocalDate.of(2026, 12, 25).atStartOfDay(utc).toInstant().toEpochMilli(), now, utc))
    }

    @Test fun createdAtOnPosts() {
        assertEquals(9L, PracticeDoc.from("p", mapOf("date" to "2026-12-12", "createdAt" to 9L))!!.createdAtMillis)
        assertEquals(Long.MAX_VALUE, GigDoc.from("g", mapOf("date" to "2026-12-12"))!!.createdAtMillis)
    }

    @Test fun calendarGrouping() {
        val d = LocalDate.of(2026, 12, 19)
        val d2 = LocalDate.of(2026, 12, 20)
        val p = PracticeDoc("p", "Weekly practice", d, "3:00 PM", "Gym", "")
        val p2 = PracticeDoc("q", "Extra", d2, "", "", "")
        val g = GigDoc("g", "Parade", "Fiesta", d, "Plaza", "8:00 AM", "")
        val m = calendarEntries(listOf(p, p2), listOf(g))
        assertEquals(setOf(d, d2), m.keys)
        assertEquals(
            listOf(CalEntry("Weekly practice", "3:00 PM · Gym", "practice"), CalEntry("Fiesta", "Parade · Call 8:00 AM · Plaza", "gigs")),
            m[d],
        )
        assertEquals(listOf(CalEntry("Extra", "", "practice")), m[d2])
    }

    @Test fun checkInEventsTodayAndPastNewestFirst() {
        val e = checkInEvents(listOf(pr("2026-12-10"), pr("2026-12-18")), listOf(gig("2026-12-17")), LocalDate.of(2026, 12, 17))
        assertEquals(listOf("gigs/g2026-12-17", "practices/p2026-12-10"), e.map { it.path })
    }

    @Test fun attendanceStatsPerMember() {
        val days = listOf("2026-12-17", "2026-12-12", "2026-12-05", "2026-11-28", "2025-12-20")
        val events = checkInEvents(days.map { pr(it) }, emptyList(), LocalDate.of(2026, 12, 17))
        fun p(d: String) = "practices/p$d"
        assertEquals(AttendanceStats(0, null, 0), attendanceStats(events, emptyMap(), 2026))
        // Unmarked Dec 12 neither breaks the streak nor counts in the percentage; last year's late isn't counted.
        val marks = mapOf(p(days[0]) to "late", p(days[2]) to "here", p(days[3]) to "absent", p(days[4]) to "late", "practices/deleted" to "late")
        assertEquals(AttendanceStats(2, 66, 1), attendanceStats(events, marks, 2026))
        assertEquals(0, attendanceStats(events, mapOf(p(days[0]) to "absent", p(days[1]) to "here"), 2026).streak)
    }

    @Test fun bellItemsNewestFirst() {
        val n = listOf(news("a", false, 10).copy(title = "Pads", authorName = "Kim"), news("b", false, 3))
        val p = listOf(PracticeDoc("p", "Weekly practice", LocalDate.of(2027, 1, 9), "", "", "", createdAtMillis = 6L))
        val g = listOf(GigDoc("g", "Parade", "Sinulog", LocalDate.of(2027, 1, 17), "", "", "", createdAtMillis = Long.MAX_VALUE))
        val items = bellItems(n, p, g, 5L)
        assertEquals(listOf("gigs", "news", "practice"), items.map { it.screen })
        assertEquals(BellItem("News: Pads", "Kim", "news", 10L), items[1])
        assertEquals("Practice: Weekly practice", items[2].title)
        assertEquals("Sat, Jan 9", items[2].sub)
        assertEquals("New gig: Sinulog", items[0].title)
        assertEquals(newSince(n, p.map { it to it.createdAtMillis }, g.map { it to it.createdAtMillis }, 5L), items.size)
    }

    @Test fun notificationTextOneOrMany() {
        val a = BellItem("News: Pads", "Kim", "news", 10L)
        val b = BellItem("New gig: Sinulog", "Sat, Jan 17", "gigs", 9L)
        assertEquals("News: Pads" to "Kim", notificationText(listOf(a)))
        assertEquals("2 new posts" to "News: Pads · New gig: Sinulog", notificationText(listOf(a, b)))
    }
}

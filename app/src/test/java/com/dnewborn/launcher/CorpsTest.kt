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
        assertEquals("u", u.uid)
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
}

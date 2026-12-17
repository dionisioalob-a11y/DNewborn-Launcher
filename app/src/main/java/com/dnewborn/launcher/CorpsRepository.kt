package com.dnewborn.launcher

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.Year
import java.util.concurrent.atomic.AtomicBoolean

// useEmulator may run only once per process, before any other call, even if the Activity is recreated.
private val emulatorWired = AtomicBoolean(false)

/** Auth and Firestore, wired to the local emulators in debug builds. Throws if Firebase is unavailable. */
fun firebaseInstances(): Pair<FirebaseAuth, FirebaseFirestore> {
    val a = FirebaseAuth.getInstance()
    val d = FirebaseFirestore.getInstance()
    if (BuildConfig.DEBUG && emulatorWired.compareAndSet(false, true)) {
        d.useEmulator("10.0.2.2", 8080)
        a.useEmulator("10.0.2.2", 9099)
    }
    return a to d
}

/**
 * Firestore + Auth for the corps screens. All state is Compose state, updated on the main thread by
 * snapshot listeners. Nothing here throws: failures land in [lastError] so the launcher never crashes.
 */
class CorpsRepository(context: Context) {
    var uid by mutableStateOf<String?>(null); private set
    var me by mutableStateOf<UserDoc?>(null); private set
    /** True once the first snapshot of [me] arrived (or signed out, or Firebase is unavailable). */
    var ready by mutableStateOf(false); private set
    val gate: Gate get() = gateFor(uid != null, me)

    var users by mutableStateOf<List<UserDoc>>(emptyList()); private set
    var practices by mutableStateOf<List<PracticeDoc>>(emptyList()); private set
    var gigs by mutableStateOf<List<GigDoc>>(emptyList()); private set
    var news by mutableStateOf<List<NewsDoc>>(emptyList()); private set
    var bookings by mutableStateOf<List<BookingDoc>>(emptyList()); private set
    /** "practices/{id}" or "gigs/{id}" -> uid -> going. */
    var rsvps by mutableStateOf<Map<String, Map<String, Boolean>>>(emptyMap()); private set

    /** My own attendance: "practices/{id}" or "gigs/{id}" -> "here", "late" or "absent". */
    var myMarks by mutableStateOf<Map<String, String>>(emptyMap()); private set

    /** Last listener or write failure; screens may show it as a Toast and reset it to null. */
    var lastError by mutableStateOf<String?>(null)

    // Writes outlive the screen that started them, so a server rejection still lands in lastError after navigating away.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Starts a write (e.g. `repo.launch { post(...) }`) that survives leaving the screen. */
    fun launch(block: suspend CorpsRepository.() -> Unit) { scope.launch { block() } }

    private val auth: FirebaseAuth?
    private val db: FirebaseFirestore?

    init {
        var a: FirebaseAuth? = null
        var d: FirebaseFirestore? = null
        try {
            val (fa, fd) = firebaseInstances()
            a = fa; d = fd
        } catch (e: Exception) {
            Log.e("CorpsRepository", "Firebase unavailable", e)
            lastError = e.message ?: e.toString()
            a = null; d = null
            ready = true
        }
        auth = a
        db = d
    }

    private val authListener = FirebaseAuth.AuthStateListener { onUid(it.currentUser?.uid) }
    private var meReg: ListenerRegistration? = null
    private var corpsRegs: List<ListenerRegistration> = emptyList()
    private var attachedGate: Gate? = null
    // Survives stop() (unlike attachedGate), so a stop/start with the same gate keeps lists on screen.
    private var lastGate: Gate? = null

    fun start() {
        try { auth?.addAuthStateListener(authListener) } catch (e: Exception) { fail(e) }
    }

    fun stop() {
        try { auth?.removeAuthStateListener(authListener) } catch (e: Exception) { fail(e) }
        meReg?.remove(); meReg = null
        detachCorps()
        attachedGate = null // keep the lists so screens don't flicker; start() re-attaches
    }

    private fun onUid(new: String?) {
        if (new != uid) {
            meReg?.remove(); meReg = null
            uid = new; me = null; ready = false
        }
        if (new == null) ready = true
        else if (meReg == null) meReg = attachMe(new)
        applyGate()
    }

    private fun attachMe(u: String): ListenerRegistration? = try {
        db?.document("users/$u")?.addSnapshotListener(MetadataChanges.INCLUDE) { snap, e ->
            if (e != null) { fail(e); ready = true; return@addSnapshotListener }
            if (snap == null) return@addSnapshotListener
            // A cache miss isn't "no doc": wait for the server so a member isn't briefly shown Joining.
            if (!snap.exists() && snap.metadata.isFromCache) return@addSnapshotListener
            me = snap.data?.let { UserDoc.from(snap.id, it) }
            ready = true
            applyGate()
        }
    } catch (e: Exception) { fail(e); ready = true; null }

    private fun applyGate() {
        val g = gate
        if (g == attachedGate) return
        detachCorps()
        attachedGate = g
        // Officer-only data (all users, all bookings) must vanish the moment the gate changes, e.g. on demotion.
        if (g != lastGate) { users = emptyList(); bookings = emptyList() }
        lastGate = g
        val d = db
        val u = uid
        if (d == null || u == null || (g != Gate.Member && g != Gate.Officer)) {
            users = emptyList(); practices = emptyList(); gigs = emptyList()
            news = emptyList(); bookings = emptyList(); rsvps = emptyMap(); myMarks = emptyMap()
            return
        }
        val officer = g == Gate.Officer
        try {
            val usersQ: Query = d.collection("users").let { if (officer) it else it.whereEqualTo("status", "approved") }
            val bookingsQ: Query = d.collection("bookings").let { if (officer) it else it.whereEqualTo("createdBy", u) }
            // shortcut: listeners are unbounded because Calendar (past months), Gigs "Past" (with going counts), News, the bell,
            // the roster and officer bookings all show full history; add date bounds or paging if Spark reads near 50k/day.
            corpsRegs = listOf(
                listen(usersQ) { s -> users = s.documents.mapNotNull { UserDoc.from(it.id, it.data ?: emptyMap()) } },
                listen(d.collection("practices")) { s -> practices = s.documents.mapNotNull { PracticeDoc.from(it.id, it.data ?: emptyMap()) } },
                listen(d.collection("gigs")) { s -> gigs = s.documents.mapNotNull { GigDoc.from(it.id, it.data ?: emptyMap()) } },
                listen(d.collection("news")) { s -> news = s.documents.map { NewsDoc.from(it.id, it.data ?: emptyMap()) } },
                listen(bookingsQ) { s -> bookings = s.documents.map { BookingDoc.from(it.id, it.data ?: emptyMap()) } },
                listen(d.collectionGroup("rsvps")) { s ->
                    rsvps = s.documents
                        .mapNotNull { doc -> doc.reference.parent.parent?.path?.let { Triple(it, doc.id, doc.get("going") as? Boolean ?: false) } }
                        .groupBy({ it.first }, { it.second to it.third })
                        .mapValues { it.value.toMap() }
                },
                // Needs the collection-group index on attendance.uid in firestore.indexes.json.
                listen(d.collectionGroup("attendance").whereEqualTo("uid", u)) { s ->
                    myMarks = s.documents.mapNotNull { doc -> doc.reference.parent.parent?.path?.let { it to (doc.getString("status") ?: "") } }.toMap()
                },
            )
        } catch (e: Exception) { fail(e) }
    }

    /**
     * Officers: everyone's marks (uid -> status) for one event, until the registration is removed.
     * The second value is false while the marks may be out of date (offline or still loading).
     */
    fun watchMarks(itemPath: String, onData: (Map<String, String>, Boolean) -> Unit): ListenerRegistration? = try {
        db?.let { d ->
            listen(d.collection("$itemPath/attendance"), MetadataChanges.INCLUDE) { s ->
                onData(s.documents.associate { it.id to (it.getString("status") ?: "") }, !s.metadata.isFromCache)
            }
        }
    } catch (e: Exception) { fail(e); null }

    private fun listen(q: Query, changes: MetadataChanges = MetadataChanges.EXCLUDE, onData: (QuerySnapshot) -> Unit): ListenerRegistration =
        q.addSnapshotListener(changes) { s, e ->
            // PERMISSION_DENIED is expected while the gate changes under a live listener; no Toast for it.
            if (e != null) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) Log.i("CorpsRepository", "listener denied", e) else fail(e)
            } else if (s != null) onData(s)
        }

    private fun detachCorps() {
        corpsRegs.forEach { it.remove() }
        corpsRegs = emptyList()
    }

    private fun fail(e: Exception) {
        Log.w("CorpsRepository", e)
        lastError = e.message ?: e.toString()
    }

    /** Runs a write with the signed-in uid; any failure goes to [lastError], never thrown. */
    private suspend fun write(block: suspend (FirebaseFirestore, String) -> Unit) {
        val d = db
        val u = uid
        if (d == null || u == null) { lastError = "Not signed in"; return }
        try { block(d, u) } catch (e: CancellationException) { throw e } catch (e: Exception) { fail(e) }
    }

    /** [section] is read after the server check, so a section picked during that round trip is the one saved. */
    suspend fun ensureMyDoc(name: String, email: String, section: () -> String) = write { d, u ->
        val ref = d.document("users/$u")
        if (ref.get().await().exists()) return@write
        ref.set(
            mapOf(
                "name" to name, "email" to email, "section" to section(), "role" to "Member",
                "officer" to false, "status" to "pending", "phone" to "", "since" to Year.now().toString(),
                "uniformSize" to "", "createdAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun updateMyProfile(name: String, section: String, phone: String) = write { d, u ->
        d.document("users/$u").update(mapOf("name" to name, "section" to section, "phone" to phone)).await()
    }

    suspend fun setStatus(uid: String, status: String) = write { d, _ ->
        d.document("users/$uid").update("status", status).await()
    }

    /** Remove or reject; also drops officer powers so approving again later restores a plain member. */
    suspend fun removeMember(uid: String) = write { d, _ ->
        d.document("users/$uid").update(mapOf("status" to "removed", "officer" to false, "role" to "Member")).await()
    }

    suspend fun setOfficer(uid: String, officer: Boolean, role: String) = write { d, _ ->
        d.document("users/$uid").update(mapOf("officer" to officer, "role" to role)).await()
    }

    /** [kind] is "practices", "gigs" or "news". */
    suspend fun post(kind: String, fields: Map<String, Any>) = write { d, u ->
        val extra = mutableMapOf<String, Any>("createdBy" to u, "createdAt" to FieldValue.serverTimestamp())
        if (kind == "news") { extra["authorUid"] = u; extra["authorName"] = me?.name ?: "" }
        // Same batch, same server time: phones' background checks read meta/lastPost and fetch posts only when it moved.
        val batch = d.batch()
        batch.set(d.collection(kind).document(), fields + extra)
        batch.set(d.document("meta/lastPost"), mapOf("at" to FieldValue.serverTimestamp(), "kind" to kind))
        batch.commit().await()
    }

    suspend fun update(path: String, fields: Map<String, Any>) = write { d, _ ->
        d.document(path).update(fields).await()
    }

    /** Deletes an item with its rsvps and attendance, so the listeners never keep reading orphans. */
    suspend fun delete(path: String) = write { d, _ ->
        val ref = d.document(path)
        val children = listOf("rsvps", "attendance").flatMap { ref.collection(it).get().await().documents }
        // shortcut: one batch holds 500 writes (an rsvp and a mark each for 249 members); chunk it if the roster ever nears that.
        val batch = d.batch()
        children.forEach { batch.delete(it.reference) }
        batch.delete(ref)
        batch.commit().await()
    }

    /** [itemPath] is "practices/{id}" or "gigs/{id}". */
    suspend fun rsvp(itemPath: String, going: Boolean) = write { d, u ->
        d.document("$itemPath/rsvps/$u").set(
            mapOf("going" to going, "name" to (me?.name ?: ""), "updatedAt" to FieldValue.serverTimestamp())
        ).await()
    }

    /** Marks [uids] with [status] ("here", "late", "absent") for [itemPath]; null clears the mark. */
    suspend fun mark(itemPath: String, uids: List<String>, status: String?) = write { d, u ->
        val batch = d.batch()
        uids.forEach {
            val ref = d.document("$itemPath/attendance/$it")
            if (status == null) batch.delete(ref)
            else batch.set(ref, mapOf("uid" to it, "status" to status, "markedBy" to u, "markedAt" to FieldValue.serverTimestamp()))
        }
        batch.commit().await()
    }

    suspend fun sendBooking(event: String, date: String, place: String, who: String, notes: String) = write { d, u ->
        d.collection("bookings").add(
            mapOf(
                "event" to event, "date" to date, "place" to place, "who" to who, "notes" to notes,
                "status" to "Pending", "createdBy" to u, "createdAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun setBookingStatus(id: String, status: String) = write { d, _ ->
        d.document("bookings/$id").update("status", status).await()
    }

    fun signOut() {
        try { auth?.signOut() } catch (e: Exception) { fail(e) }
    }
}

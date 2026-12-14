package com.dnewborn.launcher

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.firebase.Timestamp
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.concurrent.TimeUnit

/*
 * New-post notifications without a server (the free Spark plan has no Cloud Functions): every phone checks
 * Firestore about every 15 minutes in the background. Android may delay checks to save battery.
 */

private const val CHANNEL = "posts"

/** Starts the background check; keeps the existing schedule if there is one. */
fun scheduleNewPostChecks(context: Context) {
    val request = PeriodicWorkRequestBuilder<NewPostsWorker>(15, TimeUnit.MINUTES)
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .build()
    WorkManager.getInstance(context).enqueueUniquePeriodicWork("newPosts", ExistingPeriodicWorkPolicy.KEEP, request)
}

class NewPostsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("dnewborn", Context.MODE_PRIVATE)
        // First run starts from now, so old posts aren't announced.
        if (!prefs.contains("lastNotified")) {
            prefs.edit().putLong("lastNotified", System.currentTimeMillis()).apply()
            return Result.success()
        }
        try {
            val (auth, db) = firebaseInstances()
            val uid = auth.currentUser?.uid ?: return Result.success()
            // Anything already seen in the bell panel isn't announced again.
            val since = maxOf(prefs.getLong("lastNotified", 0L), prefs.getLong("lastSeen", 0L))
            // One read per check; pending or removed members are denied here, which ends the check.
            val last = db.document("meta/lastPost").get(Source.SERVER).await().getTimestamp("at")?.toDate()?.time ?: 0L
            if (last <= since) return Result.success()

            val after = Timestamp(Date(since))
            suspend fun fetch(c: String) = db.collection(c).whereGreaterThan("createdAt", after).get(Source.SERVER).await()
                .documents.filter { it.getString("createdBy") != uid } // not your own posts
            val items = bellItems(
                fetch("news").map { NewsDoc.from(it.id, it.data ?: emptyMap()) },
                fetch("practices").mapNotNull { PracticeDoc.from(it.id, it.data ?: emptyMap()) },
                fetch("gigs").mapNotNull { GigDoc.from(it.id, it.data ?: emptyMap()) },
                since,
            )
            if (items.isNotEmpty()) showNewPosts(applicationContext, items)
            prefs.edit().putLong("lastNotified", last).apply()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Signed out, not approved, offline or Firebase unavailable: try again at the next check.
            Log.i("NewPostsWorker", "check skipped", e)
        }
        return Result.success()
    }
}

/** One notification for [items] (newest first); tapping it opens the launcher. */
fun showNewPosts(context: Context, items: List<BellItem>) {
    if (Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return
    val nm = NotificationManagerCompat.from(context)
    nm.createNotificationChannel(
        NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT).setName("New posts").build()
    )
    val open = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE,
    )
    val (title, text) = notificationText(items)
    val style = NotificationCompat.InboxStyle().also { s -> items.take(5).forEach { s.addLine(it.title) } }
    val n = NotificationCompat.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(title)
        .setContentText(text)
        .setStyle(if (items.size > 1) style else null)
        .setContentIntent(open)
        .setAutoCancel(true)
        .build()
    try { nm.notify(1, n) } catch (e: SecurityException) { Log.w("NewPostsWorker", e) }
}

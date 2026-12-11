package com.dnewborn.launcher

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/** Like runCatching, but lets coroutine cancellation through. */
private inline fun attempt(block: () -> Unit): Result<Unit> = try {
    block(); Result.success(Unit)
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Log.w("SignIn", e); Result.failure(e)
}

/** Google account picker (Credential Manager), then Firebase Auth with the Google ID token. */
suspend fun signInWithGoogle(activity: Activity): Result<Unit> = attempt {
    val option = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(false)
        .setServerClientId(activity.getString(R.string.default_web_client_id))
        .build()
    val res = CredentialManager.create(activity)
        .getCredential(activity, GetCredentialRequest.Builder().addCredentialOption(option).build())
    val token = GoogleIdTokenCredential.createFrom(res.credential.data).idToken
    FirebaseAuth.getInstance().signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
}

/** Debug only: email/password account on the Auth emulator, created on first use. */
suspend fun signInTestUser(email: String): Result<Unit> = attempt {
    check(BuildConfig.DEBUG) { "Test sign-in is for debug builds only" }
    val auth = FirebaseAuth.getInstance()
    try {
        auth.createUserWithEmailAndPassword(email, "test1234").await()
    } catch (e: FirebaseAuthUserCollisionException) {
        auth.signInWithEmailAndPassword(email, "test1234").await()
    }
}

/** Signs out of Firebase and, in release, forgets the chosen Google account. Never throws. */
suspend fun signOutAll(context: Context, repo: CorpsRepository) {
    repo.signOut()
    if (!BuildConfig.DEBUG) {
        try { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) } catch (e: Exception) { Log.w("SignIn", e) }
    }
}

/** Name and email for a new user doc; name is the Google display name, else the email before "@". */
fun myNameAndEmail(): Pair<String, String> {
    val u = try { FirebaseAuth.getInstance().currentUser } catch (e: Exception) { null }
    val email = u?.email ?: ""
    return (u?.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore("@")) to email
}

/** Text shown instead of corps content for gates that can't see it. */
fun gateMessage(g: Gate): String = when (g) {
    Gate.SignedOut -> "Sign in to see practice and gigs"
    Gate.Joining, Gate.Pending -> "Waiting for an officer to approve you"
    Gate.Removed -> "Your access was removed. Ask an officer."
    Gate.Member -> "Officers only"
    Gate.Officer -> ""
}

/** Shown instead of a corps screen when the gate doesn't allow it; updates live with the gate. */
@Composable
fun CorpsGateScreen(repo: CorpsRepository, onBack: () -> Unit) {
    AppScreen("Corps", null, onBack) {
        Text(gateMessage(repo.gate), color = Ink, fontSize = 17.sp, lineHeight = 24.sp, modifier = Modifier.padding(24.dp))
    }
}

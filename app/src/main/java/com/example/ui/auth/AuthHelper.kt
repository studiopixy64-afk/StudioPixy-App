package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

internal sealed interface SignInFailure {
    data object Cancelled : SignInFailure
    data class Error(val message: String) : SignInFailure
}

fun isFirebaseInitialized(context: Context): Boolean {
    return try {
        val appContext = context.applicationContext ?: context
        FirebaseApp.getApps(appContext).isNotEmpty() || FirebaseApp.initializeApp(appContext) != null
    } catch (e: Exception) {
        Log.w("Auth", "Firebase initialization unavailable: ${e.message}")
        false
    }
}

fun safeFirebaseAuth(context: Context): FirebaseAuth? {
    return if (isFirebaseInitialized(context)) {
        try {
            Firebase.auth
        } catch (e: Exception) {
            Log.w("Auth", "FirebaseAuth unavailable: ${e.message}")
            null
        }
    } else {
        null
    }
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    val auth = safeFirebaseAuth(context)
    if (auth == null || auth.currentUser == null) {
        onUnauthenticated()
    } else {
        onAuthSuccess()
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val auth = safeFirebaseAuth(context)
    if (auth == null) {
        onAuthError("Firebase is not configured in this build.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id).takeIf { it.isNotBlank() }
    } catch (e: Exception) {
        Log.e("Auth", "Missing default_web_client_id resource", e)
        null
    } ?: run {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found.")
        return
    }

    val activityContext = context.findActivity() ?: context
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val credential = try {
                credentialManager.getCredential(activityContext, primaryRequest).credential
            } catch (noCred: NoCredentialException) {
                Log.w("Auth", "GetSignInWithGoogleOption returned NoCredentialException, retrying with GetGoogleIdOption", noCred)
                val fallbackOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(clientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(fallbackOption)
                    .build()
                credentialManager.getCredential(activityContext, fallbackRequest).credential
            }

            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                auth.signInWithCredential(firebaseCredential).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type received: ${credential.type}")
            }
        } catch (e: Throwable) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            when (val failure = classifySignInFailure(e)) {
                SignInFailure.Cancelled -> {
                    Log.w("Auth", "Google Sign-In cancelled by user: ${e.message}", e)
                    onAuthCancelled()
                }
                is SignInFailure.Error -> {
                    Log.e("Auth", "Google Sign-In failed: ${failure.message}", e)
                    onAuthError(failure.message)
                }
            }
        }
    }
}

internal fun classifySignInFailure(e: Throwable): SignInFailure {
    if (e is FirebaseAuthException) {
        val hint = when (e.errorCode) {
            "ERROR_OPERATION_NOT_ALLOWED" ->
                "Google Sign-In provider is disabled in Firebase Authentication for this project."
            "ERROR_INVALID_CREDENTIAL" ->
                "Invalid Google ID token or OAuth client mismatch (check default_web_client_id and SHA-1)."
            "ERROR_NETWORK_REQUEST_FAILED" ->
                "Network error communicating with Firebase Authentication."
            else -> e.localizedMessage ?: "Firebase Authentication error."
        }
        return SignInFailure.Error("Firebase Auth [${e.errorCode}]: $hint")
    }

    if (e is GetCredentialCancellationException) {
        val raw = (e.errorMessage?.toString() ?: e.message.orEmpty()).trim()
        val lower = raw.lowercase()
        val looksLikePlainUserCancel = raw.isBlank() ||
            lower == "activity is cancelled by the user." ||
            lower == "activity is cancelled by the user" ||
            lower == "the user canceled." ||
            lower == "the user canceled" ||
            lower == "user canceled" ||
            lower == "user cancelled"
        if (looksLikePlainUserCancel) {
            return SignInFailure.Cancelled
        }
        val extraHint = if (
            lower.contains("28444") ||
            lower.contains("developer") ||
            lower.contains("sha") ||
            lower.contains("blocked") ||
            lower.contains("16") ||
            lower.contains("10")
        ) {
            " Check that this APK's signing SHA-1/SHA-256 is registered in Firebase for com.studiopixy.app."
        } else {
            ""
        }
        return SignInFailure.Error("Google Sign-In error (${e.type}): $raw.$extraHint")
    }

    return when (e) {
        is NoCredentialException -> {
            val detail = (e.errorMessage?.toString() ?: e.message.orEmpty()).trim()
            SignInFailure.Error(
                "No Google credential available ($detail). Add a Google account on this device and ensure this APK's SHA-1 matches Firebase."
            )
        }
        is GetCredentialProviderConfigurationException -> {
            val detail = (e.errorMessage?.toString() ?: e.message.orEmpty()).trim()
            SignInFailure.Error(
                "Google Play Services / Credential Manager configuration error: $detail"
            )
        }
        is GetCredentialUnsupportedException -> {
            val detail = (e.errorMessage?.toString() ?: e.message.orEmpty()).trim()
            SignInFailure.Error(
                "Credential Manager is unsupported on this device or Play Services needs an update: $detail"
            )
        }
        is GetCredentialInterruptedException -> {
            val detail = (e.errorMessage?.toString() ?: e.message.orEmpty()).trim()
            SignInFailure.Error("Google Sign-In was interrupted: $detail. Please try again.")
        }
        is GetCredentialException -> {
            val detail = (e.errorMessage?.toString() ?: e.message.orEmpty()).trim()
            SignInFailure.Error("Google Sign-In failed (${e.type}): $detail")
        }
        else -> {
            SignInFailure.Error(e.localizedMessage ?: "Sign in failed. Please try again.")
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                try {
                    Firebase.auth.signOut()
                } catch (_: Exception) {
                    // Firebase not initialized
                }
                onSignOutComplete()
            }
        }
    }
}

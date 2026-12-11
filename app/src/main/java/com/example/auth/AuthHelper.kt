package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import android.util.Patterns
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    trySend(currentUser)
    val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    val idTokenListener = FirebaseAuth.IdTokenListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(authListener)
    addIdTokenListener(idTokenListener)
    awaitClose {
        removeAuthStateListener(authListener)
        removeIdTokenListener(idTokenListener)
    }
}

private fun safeCurrentUser(): FirebaseUser? = runCatching { Firebase.auth.currentUser }.getOrNull()

private fun ensureFirebaseInitialized(context: Context): Boolean {
    val appContext = context.applicationContext
    return try {
        if (FirebaseApp.getApps(appContext).isNotEmpty()) {
            true
        } else {
            FirebaseApp.initializeApp(appContext) != null || FirebaseApp.getApps(appContext).isNotEmpty()
        }
    } catch (t: Throwable) {
        Log.e("Auth", "FirebaseApp.initializeApp failed", t)
        false
    }
}

private fun buildFullAccountPickerRequest(clientId: String): GetCredentialRequest {
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(false)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(false)
        .build()
    return GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
}

private suspend fun exchangeGoogleCredentialForFirebaseUser(cred: Credential): FirebaseUser? {
    if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
        if (idToken.isBlank()) {
            throw IllegalStateException("Google Sign-In returned an empty ID token. Please try again.")
        }
        return withContext(NonCancellable) {
            val result = FirebaseAuth.getInstance()
                .signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
                .await()
            result.user ?: safeCurrentUser()
        }
    }
    throw IllegalStateException("Unexpected credential type (${cred.type}) returned by Google Sign-In.")
}

/**
 * Checks for an existing Google credential using the full account picker
 * (filterByAuthorizedAccounts = false, autoSelectEnabled = false) to avoid
 * stale "[16] Account reauth failed" token errors.
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager?,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    safeCurrentUser()?.let { existing ->
        onAuthSuccess(existing)
        return
    }
    if (credentialManager == null) {
        Log.w("Auth", "CredentialManager unavailable during auto sign-in")
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id).trim()
    } catch (t: Throwable) {
        Log.w("Auth", "default_web_client_id missing during auto sign-in", t)
        onUnauthenticated()
        return
    }
    if (clientId.isBlank()) {
        Log.w("Auth", "default_web_client_id blank during auto sign-in")
        onUnauthenticated()
        return
    }
    val activity = context.findActivity()
    if (activity == null) {
        Log.w("Auth", "No Activity context available for auto sign-in")
        onUnauthenticated()
        return
    }

    val request = try {
        buildFullAccountPickerRequest(clientId)
    } catch (t: Throwable) {
        Log.w("Auth", "Failed to build Google ID request: ${t.message}", t)
        onUnauthenticated()
        return
    }

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            val signedInUser = exchangeGoogleCredentialForFirebaseUser(cred)
            withContext(Dispatchers.Main.immediate) {
                if (signedInUser != null) {
                    onAuthSuccess(signedInUser)
                } else {
                    onUnauthenticated()
                }
            }
        } catch (e: CancellationException) {
            val activeUser = safeCurrentUser()
            if (activeUser != null) {
                withContext(NonCancellable + Dispatchers.Main.immediate) {
                    onAuthSuccess(activeUser)
                }
            }
            throw e
        } catch (e: NoCredentialException) {
            Log.d("Auth", "No Google credential selected: ${e.message}")
            withContext(Dispatchers.Main.immediate) { onUnauthenticated() }
        } catch (t: Throwable) {
            Log.w("Auth", "Auto sign-in skipped: ${t.message}", t)
            val activeUser = safeCurrentUser()
            withContext(Dispatchers.Main.immediate) {
                if (activeUser != null) {
                    onAuthSuccess(activeUser)
                } else {
                    onUnauthenticated()
                }
            }
        }
    }
}

/**
 * Interactive Google Sign-In:
 * Launches Credential Manager with a single option per GetCredentialRequest.
 * Uses GetGoogleIdOption(filterByAuthorizedAccounts = false, autoSelectEnabled = false)
 * so the full Google Account Picker is always shown (avoiding "[16] Account reauth failed"),
 * and falls back cleanly to GetSignInWithGoogleOption if the primary picker throws a
 * non-cancellation credential error.
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager?,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: (String?) -> Unit = {}
) {
    if (!ensureFirebaseInitialized(context)) {
        onAuthError("Firebase is not initialized in this APK. Ensure app/google-services.json is committed before building.")
        return
    }
    safeCurrentUser()?.let { existing ->
        onAuthSuccess(existing)
        return
    }
    if (credentialManager == null) {
        onAuthError("Google Sign-In is unavailable on this device (Credential Manager initialization failed).")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id).trim()
    } catch (t: Throwable) {
        Log.e("Auth", "Missing default_web_client_id", t)
        onAuthError("Google Sign-In config error: default_web_client_id missing (${t.localizedMessage ?: "check google-services.json"}).")
        return
    }
    if (clientId.isBlank()) {
        onAuthError("Google Sign-In config error: default_web_client_id is empty.")
        return
    }
    val activity = context.findActivity()
    if (activity == null) {
        onAuthError("Unable to launch Google Sign-In: host Activity unavailable.")
        return
    }

    val fullPickerRequest = try {
        buildFullAccountPickerRequest(clientId)
    } catch (t: Throwable) {
        Log.e("Auth", "Failed to build GetGoogleIdOption request", t)
        onAuthError("Google Sign-In setup error (${t.javaClass.simpleName}): ${t.localizedMessage ?: "invalid client ID"}")
        return
    }

    val buttonSignInRequest = try {
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
    } catch (t: Throwable) {
        Log.w("Auth", "Could not prebuild fallback GetSignInWithGoogleOption request: ${t.message}")
        null
    }

    scope.launch {
        try {
            val credential = try {
                credentialManager.getCredential(activity, fullPickerRequest).credential
            } catch (cancel: GetCredentialCancellationException) {
                throw cancel
            } catch (primaryErr: GetCredentialException) {
                Log.w(
                    "Auth",
                    "Primary Google Account Picker failed (${primaryErr.javaClass.simpleName}: ${primaryErr.message}); retrying with GetSignInWithGoogleOption",
                    primaryErr
                )
                if (buttonSignInRequest != null) {
                    credentialManager.getCredential(activity, buttonSignInRequest).credential
                } else {
                    throw primaryErr
                }
            }

            val signedInUser = exchangeGoogleCredentialForFirebaseUser(credential)
            withContext(NonCancellable + Dispatchers.Main.immediate) {
                if (signedInUser != null) {
                    Log.i("Auth", "Google Sign-In succeeded for uid=${signedInUser.uid}")
                    onAuthSuccess(signedInUser)
                } else {
                    onAuthError("Signed in with Google, but FirebaseAuth returned a null user. Please try again.")
                }
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            val activeUser = safeCurrentUser()
            withContext(Dispatchers.Main.immediate) {
                if (activeUser != null) {
                    onAuthSuccess(activeUser)
                } else {
                    onAuthCancelled(e.localizedMessage)
                }
            }
        } catch (e: CancellationException) {
            val activeUser = safeCurrentUser()
            if (activeUser != null) {
                withContext(NonCancellable + Dispatchers.Main.immediate) {
                    onAuthSuccess(activeUser)
                }
            }
            throw e
        } catch (t: Throwable) {
            Log.e("Auth", "Google Sign-In failed", t)
            val activeUser = safeCurrentUser()
            val detail = t.localizedMessage?.takeIf { it.isNotBlank() } ?: t.toString()
            val exactMessage = "Google Sign-In failed (${t.javaClass.simpleName}): $detail"
            withContext(Dispatchers.Main.immediate) {
                if (activeUser != null) {
                    onAuthSuccess(activeUser)
                } else {
                    onAuthError(exactMessage)
                }
            }
        }
    }
}

/**
 * Signs in an existing user using Firebase Email & Password authentication.
 */
fun onEmailSignInClicked(
    context: Context,
    email: String,
    password: String,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope
) {
    if (!ensureFirebaseInitialized(context)) {
        onAuthError("Firebase is not initialized in this APK. Ensure app/google-services.json is committed before building.")
        return
    }
    val cleanEmail = email.trim()
    if (cleanEmail.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
        onAuthError("Please enter a valid email address.")
        return
    }
    if (password.isBlank()) {
        onAuthError("Please enter your password.")
        return
    }

    scope.launch {
        try {
            val signedInUser = withContext(NonCancellable) {
                val result = FirebaseAuth.getInstance()
                    .signInWithEmailAndPassword(cleanEmail, password)
                    .await()
                result.user ?: safeCurrentUser()
            }
            withContext(NonCancellable + Dispatchers.Main.immediate) {
                if (signedInUser != null) {
                    Log.i("Auth", "Email Sign-In succeeded for uid=${signedInUser.uid}")
                    onAuthSuccess(signedInUser)
                } else {
                    onAuthError("Sign-in succeeded, but Firebase returned a null user. Please try again.")
                }
            }
        } catch (e: CancellationException) {
            val activeUser = safeCurrentUser()
            if (activeUser != null) {
                withContext(NonCancellable + Dispatchers.Main.immediate) {
                    onAuthSuccess(activeUser)
                }
            }
            throw e
        } catch (t: Throwable) {
            Log.e("Auth", "Email Sign-In failed", t)
            val detail = t.localizedMessage?.takeIf { it.isNotBlank() } ?: "Unable to sign in with email and password."
            withContext(Dispatchers.Main.immediate) {
                onAuthError(detail)
            }
        }
    }
}

/**
 * Creates a new user account using Firebase Email & Password authentication
 * and optionally sets the user's display name before navigating immediately.
 */
fun onEmailSignUpClicked(
    context: Context,
    displayName: String,
    email: String,
    password: String,
    confirmPassword: String,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope
) {
    if (!ensureFirebaseInitialized(context)) {
        onAuthError("Firebase is not initialized in this APK. Ensure app/google-services.json is committed before building.")
        return
    }
    val cleanName = displayName.trim()
    val cleanEmail = email.trim()
    if (cleanEmail.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
        onAuthError("Please enter a valid email address.")
        return
    }
    if (password.length < 6) {
        onAuthError("Password must be at least 6 characters long.")
        return
    }
    if (confirmPassword != password) {
        onAuthError("Passwords do not match.")
        return
    }

    scope.launch {
        try {
            val createdUser = withContext(NonCancellable) {
                val result = FirebaseAuth.getInstance()
                    .createUserWithEmailAndPassword(cleanEmail, password)
                    .await()
                val user = result.user ?: safeCurrentUser()
                if (user != null && cleanName.isNotBlank()) {
                    runCatching {
                        val profileUpdate = userProfileChangeRequest {
                            this.displayName = cleanName.take(60)
                        }
                        user.updateProfile(profileUpdate).await()
                    }.onFailure { err ->
                        Log.w("Auth", "Display name update warning after Sign Up: ${err.message}")
                    }
                }
                user
            }
            withContext(NonCancellable + Dispatchers.Main.immediate) {
                if (createdUser != null) {
                    Log.i("Auth", "Email Sign-Up succeeded for uid=${createdUser.uid}")
                    onAuthSuccess(createdUser)
                } else {
                    onAuthError("Account created, but Firebase returned a null user. Please try signing in.")
                }
            }
        } catch (e: CancellationException) {
            val activeUser = safeCurrentUser()
            if (activeUser != null) {
                withContext(NonCancellable + Dispatchers.Main.immediate) {
                    onAuthSuccess(activeUser)
                }
            }
            throw e
        } catch (t: Throwable) {
            Log.e("Auth", "Email Sign-Up failed", t)
            val detail = t.localizedMessage?.takeIf { it.isNotBlank() } ?: "Unable to create account."
            withContext(Dispatchers.Main.immediate) {
                onAuthError(detail)
            }
        }
    }
}

/**
 * Clean sign-out inside NonCancellable so Credential Manager cleanup completes
 * before Firebase signOut even when the UI unmounts.
 */
fun signOutUser(
    credentialManager: CredentialManager?,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager?.clearCredentialState(ClearCredentialStateRequest())
            } catch (t: Throwable) {
                Log.w("Auth", "Failed to clear credential state: ${t.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
                    .onFailure { Log.w("Auth", "Firebase signOut warning: ${it.message}") }
                withContext(Dispatchers.Main.immediate) {
                    onSignOutComplete()
                }
            }
        }
    }
}

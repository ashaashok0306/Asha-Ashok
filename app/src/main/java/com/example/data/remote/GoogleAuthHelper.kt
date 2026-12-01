package com.example.data.remote

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed class GoogleSignInOutcome {
    data class Success(val user: FirebaseUser) : GoogleSignInOutcome()
    data object Cancelled : GoogleSignInOutcome()
    data object NoGoogleAccount : GoogleSignInOutcome()
    data class Failed(val reason: String?) : GoogleSignInOutcome()
}

/**
 * Handles Google Sign-In via Jetpack Credential Manager + Firebase Auth.
 * Uses only R.string.default_web_client_id generated from google-services.json.
 */
object GoogleAuthHelper {
    private const val TAG = "GoogleAuthHelper"

    fun authStateFlow(auth: FirebaseAuth): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        trySend(auth.currentUser)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun attemptAutoSignIn(activityContext: Context, auth: FirebaseAuth): Result<FirebaseUser> {
        return try {
            val webClientId = activityContext.getString(R.string.default_web_client_id)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val credentialManager = CredentialManager.create(activityContext)
            val result = credentialManager.getCredential(activityContext, request)
            firebaseSignInFromCredential(result.credential, auth)
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.d(TAG, "No previously authorized Google credential for silent sign-in.")
            Result.failure(e)
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Auto sign-in cancelled by user", e)
            Result.failure(e)
        } catch (e: Exception) {
            Log.w(TAG, "Auto sign-in failed", e)
            Result.failure(e)
        }
    }

    suspend fun signInWithGoogleOutcome(activity: Activity, auth: FirebaseAuth): GoogleSignInOutcome {
        return try {
            val webClientId = activity.getString(R.string.default_web_client_id)
            val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInWithGoogleOption)
                .build()

            val credentialManager = CredentialManager.create(activity)
            val result = credentialManager.getCredential(activity, request)
            val firebaseResult = firebaseSignInFromCredential(result.credential, auth)
            firebaseResult.fold(
                onSuccess = { GoogleSignInOutcome.Success(it) },
                onFailure = { GoogleSignInOutcome.Failed(it.localizedMessage) }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "User cancelled Google sign-in dialog", e)
            GoogleSignInOutcome.Cancelled
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google account available on device", e)
            GoogleSignInOutcome.NoGoogleAccount
        } catch (e: Exception) {
            Log.e(TAG, "Google sign-in failed", e)
            GoogleSignInOutcome.Failed(e.localizedMessage)
        }
    }

    suspend fun signInWithGoogleButton(activity: Activity, auth: FirebaseAuth): Result<FirebaseUser> {
        return when (val outcome = signInWithGoogleOutcome(activity, auth)) {
            is GoogleSignInOutcome.Success -> Result.success(outcome.user)
            is GoogleSignInOutcome.Cancelled -> Result.failure(GetCredentialCancellationException("Cancelled"))
            is GoogleSignInOutcome.NoGoogleAccount -> Result.failure(NoCredentialException("No Google account"))
            is GoogleSignInOutcome.Failed -> Result.failure(IllegalStateException(outcome.reason ?: "Google sign-in failed"))
        }
    }

    private suspend fun firebaseSignInFromCredential(
        credential: androidx.credentials.Credential,
        auth: FirebaseAuth
    ): Result<FirebaseUser> {
        return try {
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCred).await()
                val user = authResult.user
                    ?: return Result.failure(IllegalStateException("Firebase user missing after Google sign-in"))
                Result.success(user)
            } else {
                Result.failure(IllegalStateException("Unexpected credential type: ${credential.type}"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase credential exchange failed", e)
            Result.failure(e)
        }
    }

    suspend fun signOut(context: Context, auth: FirebaseAuth) {
        withContext(NonCancellable) {
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Could not clear credential state during sign out", e)
            }
            auth.signOut()
        }
    }
}

package com.example.data.remote

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

data class ProviderInfoRecord(
    val providerId: String,
    val displayName: String?,
    val email: String?,
    val photoUrl: String?
)

data class AuthInfoRecord(
    val userId: String?,
    val email: String?,
    val emailVerified: Boolean?,
    val isAnonymous: Boolean?,
    val tenantId: String?,
    val providerInfo: List<ProviderInfoRecord>
)

data class FirestoreErrorInfo(
    val error: String,
    val operationType: String,
    val path: String?,
    val authInfo: AuthInfoRecord
)

/**
 * Logs structured Firestore permission/operation diagnostics to Logcat and rethrows
 * so callers surface errors cleanly instead of silently failing.
 */
fun handleFirestoreError(
    error: Exception,
    operationType: OperationType,
    path: String?,
    auth: FirebaseAuth? = null
): Nothing {
    val currentUser = runCatching { auth?.currentUser ?: FirebaseAuth.getInstance().currentUser }.getOrNull()
    val providersJson = JSONArray().apply {
        currentUser?.providerData?.forEach { info ->
            put(
                JSONObject().apply {
                    put("providerId", info.providerId)
                    put("displayName", info.displayName)
                    put("email", info.email)
                    put("photoUrl", info.photoUrl?.toString())
                }
            )
        }
    }
    val payload = JSONObject().apply {
        put("error", error.message ?: error::class.java.simpleName)
        put("operationType", operationType.value)
        put("path", path)
        put(
            "authInfo",
            JSONObject().apply {
                put("userId", currentUser?.uid)
                put("email", currentUser?.email)
                put("emailVerified", currentUser?.isEmailVerified)
                put("isAnonymous", currentUser?.isAnonymous)
                put("tenantId", currentUser?.tenantId)
                put("providerInfo", providersJson)
            }
        )
    }
    Log.e("FirestoreError", "Firestore Error: $payload", error)
    throw error
}

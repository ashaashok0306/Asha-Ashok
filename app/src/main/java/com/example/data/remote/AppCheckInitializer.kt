package com.example.data.remote

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/**
 * Configures Firebase App Check before any Firestore, Auth, or Cloud Functions calls run.
 * - Release builds use Play Integrity (`PlayIntegrityAppCheckProviderFactory`).
 * - Debug builds use `DebugAppCheckProviderFactory` (with optional `FIREBASE_APPCHECK_DEBUG_TOKEN` intent extra).
 */
object AppCheckInitializer {
    private const val TAG = "AppCheckInitializer"
    private const val DEBUG_APPCHECK_SECRET_KEY = "FIREBASE_APPCHECK_DEBUG_TOKEN"

    @Volatile
    private var initialized = false

    fun configureAppCheck(context: Context, intent: Intent? = null) {
        if (initialized) return
        val appContext = context.applicationContext
        runCatching {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
            val appCheck = FirebaseAppCheck.getInstance()
            if (BuildConfig.DEBUG) {
                val debugToken = intent?.getStringExtra(DEBUG_APPCHECK_SECRET_KEY)
                if (!debugToken.isNullOrBlank()) {
                    val pkgName = FirebaseApp.getInstance().persistenceKey
                    appContext
                        .getSharedPreferences(
                            "com.google.firebase.appcheck.debug.store.$pkgName",
                            Context.MODE_PRIVATE
                        )
                        .edit()
                        .putString("com.google.firebase.appcheck.debug.DEBUG_SECRET", debugToken)
                        .commit()
                }
                appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
            } else {
                appCheck.installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
            }
            initialized = true
        }.onFailure { err ->
            Log.w(TAG, "App Check setup skipped or deferred: ${err.message}")
        }
    }
}

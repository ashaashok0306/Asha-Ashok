package com.example.data.local

import java.util.UUID

/**
 * Provides non-sensitive digit normalization and client session token helpers.
 * All Owner/Admin authorization is verified server-side via Firebase Auth and Cloud Firestore.
 * No Owner passwords, secret activation codes, or financial credentials are stored in the APK.
 */
object OwnerAuthManager {

    /**
     * Normalizes ASCII and Urdu/Arabic-Indic decimal digits to ASCII '0'..'9'.
     */
    fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(ch)
            } else if (ch.isDigit()) {
                val value = Character.getNumericValue(ch)
                if (value in 0..9) {
                    sb.append(('0'.code + value).toChar())
                }
            }
        }
        return sb.toString()
    }

    fun newSessionToken(): String = UUID.randomUUID().toString()
}

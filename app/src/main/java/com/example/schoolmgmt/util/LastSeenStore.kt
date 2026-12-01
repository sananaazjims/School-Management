package com.example.schoolmgmt.util

import android.content.Context

/** Remembers, per logged-in user, when each screen was last opened. */
object LastSeenStore {
    private const val PREFS = "last_seen_prefs"

    private fun key(category: String): String {
        val uid = FirebaseHelper.studentUid ?: "none"
        return "${uid}_$category"
    }

    fun get(context: Context, category: String): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(key(category), 0L)

    fun markSeen(context: Context, category: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putLong(key(category), System.currentTimeMillis()).apply()
    }
}
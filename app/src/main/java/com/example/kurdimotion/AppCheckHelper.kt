package com.example.kurdimotion

import android.content.Context

object AppCheckHelper {
    fun initialize(context: Context, isDebug: Boolean = false) {
        // Firebase App Check removed; no-op fallback for offline/local builds.
    }

    fun getToken(forceRefresh: Boolean = false, onResult: (String?) -> Unit) {
        onResult(null)
    }
}

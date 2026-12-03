package com.example.data.auth

import android.content.Context
import com.google.firebase.auth.FirebaseAuth

/**
 * Firebase restores its own persisted session. A session marked temporary is discarded
 * before routing on the next process start, while Activity recreation keeps it active.
 */
internal object EmailSessionPreference {
    private const val PREFS = "familyfeast_auth"
    private const val TEMPORARY_SESSION = "temporary_email_session"
    private var initialized = false

    fun initialize(context: Context, auth: FirebaseAuth) {
        if (initialized) return
        if (context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(TEMPORARY_SESSION, false)) {
            auth.signOut()
            runCatching { setRemembered(context, true) }
        }
        initialized = true
    }

    fun setRemembered(context: Context, remembered: Boolean) {
        check(
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(TEMPORARY_SESSION, !remembered)
                .commit(),
        ) { "Unable to save the sign-in preference." }
    }
}

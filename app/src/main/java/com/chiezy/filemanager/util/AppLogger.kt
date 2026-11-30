package com.chiezy.filemanager.util

import android.util.Log
import kotlinx.coroutines.CancellationException

/**
 * Centralized application logger.
 * Verbose/debug logs are stripped in release builds by ProGuard rules.
 */
object AppLogger {
    private const val DEFAULT_TAG = "Filate"

    fun d(tag: String = DEFAULT_TAG, message: String) {
        Log.d(tag, message)
    }

    fun w(tag: String = DEFAULT_TAG, message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            Log.w(tag, message, throwable)
        } else {
            Log.w(tag, message)
        }
    }

    fun e(tag: String = DEFAULT_TAG, message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            Log.e(tag, message, throwable)
        } else {
            Log.e(tag, message)
        }
    }

    /**
     * Rethrows [CancellationException] so coroutine cancellation is never swallowed.
     */
    fun rethrowIfCancellation(t: Throwable) {
        if (t is CancellationException) throw t
    }
}

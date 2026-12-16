@file:Suppress("NOTHING_TO_INLINE")

package moe.shizuku.manager.ktx

import android.util.Log

inline fun logd(tag: String, message: String, throwable: Throwable? = null) =
    Log.d(tag, message, throwable)

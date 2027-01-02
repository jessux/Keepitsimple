package com.keepitsimple

import android.app.Activity
import android.content.Context

/** Version GitHub : tout est débloqué, rien à acheter. */
object Pro {
    fun unlocked(c: Context) = true
    fun start(c: Context, onChange: () -> Unit) {}
    fun offer(a: Activity, intro: String? = null, onClose: () -> Unit = {}) = onClose()
}

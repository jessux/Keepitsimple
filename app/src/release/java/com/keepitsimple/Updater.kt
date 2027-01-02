package com.keepitsimple

import android.content.Context

/** Version Google Play : les mises à jour passent par le Play Store. */
object Updater {
    enum class Result { UP_TO_DATE, AVAILABLE, INSTALLING, NEED_PERMISSION, SKIPPED }

    fun check(c: Context, force: Boolean = false, install: Boolean = true): Pair<Result, String?> = Result.SKIPPED to null
}

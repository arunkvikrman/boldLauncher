package com.spiderlauncher.model

import android.graphics.drawable.Drawable

/** A launchable activity discovered from Android's launcher intent query. */
data class LauncherApp(
    val packageName: String,
    val className: String,
    val label: String,
    val icon: Drawable
) {
    val stableId: String get() = "$packageName/$className"
}

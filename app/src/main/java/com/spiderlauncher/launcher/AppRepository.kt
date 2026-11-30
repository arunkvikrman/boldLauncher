package com.spiderlauncher.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.spiderlauncher.model.LauncherApp

class AppRepository(private val context: Context) {
    fun loadLaunchableApps(): List<LauncherApp> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val results = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.queryIntentActivities(intent, 0)
        }

        return results.asSequence()
            .filter { it.activityInfo != null && it.activityInfo.packageName != context.packageName }
            .mapNotNull { info ->
                val activity = info.activityInfo ?: return@mapNotNull null
                try {
                    LauncherApp(
                        packageName = activity.packageName,
                        className = activity.name,
                        label = info.loadLabel(context.packageManager)?.toString()
                            ?.ifBlank { activity.packageName } ?: activity.packageName,
                        icon = info.loadIcon(context.packageManager)
                    )
                } catch (_: Exception) {
                    null
                }
            }
            .distinctBy { it.stableId }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    fun launch(app: LauncherApp) {
        val launchIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(app.packageName, app.className)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(launchIntent) }
    }
}

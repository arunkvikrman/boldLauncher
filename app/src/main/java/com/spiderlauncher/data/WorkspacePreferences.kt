package com.spiderlauncher.data

import android.content.Context
import com.spiderlauncher.model.LauncherApp

/** Small local preference store for the first launcher milestone.
 * The production gameplay/event model will move to Room in a later milestone.
 */
class WorkspacePreferences(context: Context) {
    private val prefs = context.getSharedPreferences("spider_workspace", Context.MODE_PRIVATE)

    fun readColumns(): Int = prefs.getInt(KEY_COLUMNS, 4).coerceIn(3, 6)
    fun readSpacing(): Int = prefs.getInt(KEY_SPACING, 14).coerceIn(4, 28)

    fun saveColumns(value: Int) {
        prefs.edit().putInt(KEY_COLUMNS, value.coerceIn(3, 6)).apply()
    }

    fun saveSpacing(value: Int) {
        prefs.edit().putInt(KEY_SPACING, value.coerceIn(4, 28)).apply()
    }

    fun applySavedOrder(apps: List<LauncherApp>): List<LauncherApp> {
        val saved = prefs.getString(KEY_ORDER, null)?.split('\n')?.filter { it.isNotBlank() }
            ?: return apps
        val byId = apps.associateBy { it.stableId }
        val ordered = saved.mapNotNull(byId::get)
        val used = ordered.mapTo(mutableSetOf()) { it.stableId }
        return ordered + apps.filterNot { it.stableId in used }
    }

    fun saveOrder(apps: List<LauncherApp>) {
        prefs.edit().putString(KEY_ORDER, apps.joinToString("\n") { it.stableId }).apply()
    }

    companion object {
        private const val KEY_COLUMNS = "grid_columns"
        private const val KEY_SPACING = "grid_spacing"
        private const val KEY_ORDER = "app_order"
    }
}

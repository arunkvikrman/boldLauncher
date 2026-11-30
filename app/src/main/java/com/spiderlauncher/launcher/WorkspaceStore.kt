package com.spiderlauncher.launcher

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import com.spiderlauncher.model.LauncherApp

data class WorkspaceFolder(
    val id: String,
    val title: String,
    val appIds: List<String>
) {
    val key: String get() = "folder:$id"
}

data class WorkspaceLayout(
    val pages: List<List<String>> = listOf(emptyList()),
    val dockIds: List<String> = emptyList(),
    val folders: List<WorkspaceFolder> = emptyList(),
    val homeWidgetIds: List<Int> = emptyList(),
    val wallpaperUri: String? = null,
    val showLabels: Boolean = true,
    val iconScale: Float = 1f
) {
    fun folderForKey(key: String): WorkspaceFolder? =
        if (!key.startsWith("folder:")) null else folders.firstOrNull { it.key == key }
}

/**
 * Local workspace model for pages, folders, dock pins, widgets and wallpaper.
 * All writes are single SharedPreferences document updates; app/package records
 * are reconciled on every launcher resume so uninstalling an app cannot leave
 * a dead shortcut behind.
 */
class WorkspaceStore(context: Context) {
    private val prefs = context.getSharedPreferences("spider_workspace_layout", Context.MODE_PRIVATE)

    @Synchronized
    fun load(): WorkspaceLayout = decode(prefs.getString(KEY_LAYOUT, null))

    @Synchronized
    fun reconcile(apps: List<LauncherApp>, pageCapacity: Int = 20): WorkspaceLayout {
        val current = load()
        val installed = apps.mapTo(mutableSetOf()) { it.stableId }
        var folders = current.folders.mapNotNull { folder ->
            val members = folder.appIds.filter { it in installed }.distinct()
            if (members.isEmpty()) null else folder.copy(appIds = members)
        }
        val validFolders = folders.mapTo(mutableSetOf()) { it.key }
        val folderMemberIds = folders.flatMap { it.appIds }.toSet()
        val occupied = mutableSetOf<String>()
        var pages = current.pages.map { page ->
            page.filter { id ->
                val isFolder = id.startsWith("folder:")
                val valid = if (isFolder) id in validFolders else id in installed && id !in folderMemberIds
                valid && occupied.add(id)
            }.toMutableList()
        }.toMutableList()
        var dock = current.dockIds.filter { it in installed && it !in folderMemberIds }
            .distinct().take(5).filter { occupied.add(it) }.toMutableList()
        val missing = apps.map { it.stableId }.filter { it !in occupied && it !in folderMemberIds }
        if (pages.isEmpty()) pages.add(mutableListOf())
        missing.forEach { id ->
            val last = pages.last()
            if (last.size >= pageCapacity) pages.add(mutableListOf(id)) else last.add(id)
        }
        if (pages.none { it.isNotEmpty() } && dock.isEmpty() && folders.isEmpty()) {
            pages = mutableListOf(mutableListOf())
        }
        val result = current.copy(
            pages = pages.map { it.toList() },
            dockIds = dock,
            folders = folders
        )
        save(result)
        return result
    }

    @Synchronized
    fun reorder(pageIndex: Int, from: Int, to: Int): WorkspaceLayout = update { current ->
        if (pageIndex !in current.pages.indices) return@update current
        val page = current.pages[pageIndex]
        if (from !in page.indices || to !in page.indices || from == to) return@update current
        val newPage = page.toMutableList().apply {
            val item = removeAt(from)
            add(to, item)
        }
        current.copy(pages = current.pages.mapIndexed { index, values -> if (index == pageIndex) newPage else values })
    }

    @Synchronized
    fun addPage(): WorkspaceLayout = update { current -> current.copy(pages = current.pages + listOf(emptyList())) }

    @Synchronized
    fun moveToPage(itemId: String, destinationPage: Int): WorkspaceLayout = update { current ->
        if (destinationPage !in current.pages.indices) return@update current
        val pages = current.pages.map { it.filterNot { id -> id == itemId } }.map { it.toMutableList() }.toMutableList()
        pages[destinationPage].add(itemId)
        current.copy(pages = pages.map { it.toList() })
    }

    @Synchronized
    fun createFolder(title: String, appIds: List<String>): WorkspaceLayout = update { current ->
        val selected = appIds.distinct().filter { id ->
            !id.startsWith("folder:") &&
                current.pages.any { id in it } ||
                !id.startsWith("folder:") && current.dockIds.contains(id)
        }
        if (selected.size < 2) return@update current
        val folderId = UUID.randomUUID().toString()
        val folder = WorkspaceFolder(folderId, title.trim().ifBlank { "New folder" }, selected)
        var inserted = false
        val pages = current.pages.map { page ->
            val clean = page.filterNot { it in selected }
            if (!inserted && page.any { it in selected }) {
                inserted = true
                val firstIndex = page.indexOfFirst { it in selected }.coerceAtMost(clean.size)
                clean.toMutableList().apply { add(firstIndex, folder.key) }
            } else clean
        }.toMutableList()
        if (!inserted) {
            if (pages.isEmpty()) pages.add(mutableListOf(folder.key))
            else pages[0] = pages[0] + folder.key
        }
        current.copy(
            pages = pages.map { it.toList() },
            dockIds = current.dockIds.filterNot { it in selected },
            folders = current.folders + folder
        )
    }

    @Synchronized
    fun renameFolder(folderId: String, title: String): WorkspaceLayout = update { current ->
        current.copy(folders = current.folders.map { if (it.id == folderId) it.copy(title = title.trim().ifBlank { it.title }) else it })
    }

    @Synchronized
    fun removeFolder(folderId: String): WorkspaceLayout = update { current ->
        val folder = current.folders.firstOrNull { it.id == folderId } ?: return@update current
        var inserted = false
        val pages = current.pages.map { page ->
            val clean = page.filterNot { it == folder.key }
            if (!inserted && folder.key in page) {
                inserted = true
                clean.toMutableList().apply { addAll((page.indexOf(folder.key)).coerceAtMost(size), folder.appIds) }
            } else clean
        }.toMutableList()
        if (!inserted) {
            if (pages.isEmpty()) pages.add(folder.appIds.toMutableList()) else pages[0] = pages[0] + folder.appIds
        }
        current.copy(pages = pages.map { it.toList() }, folders = current.folders.filterNot { it.id == folderId })
    }

    @Synchronized
    fun addAppsToFolder(folderId: String, appIds: List<String>): WorkspaceLayout = update { current ->
        val folder = current.folders.firstOrNull { it.id == folderId } ?: return@update current
        val selected = appIds.filterNot { it.startsWith("folder:") }.distinct()
        val pages = current.pages.map { page -> page.filterNot { it in selected } }
        val updatedFolder = folder.copy(appIds = (folder.appIds + selected).distinct())
        current.copy(
            pages = pages.map { it.toList() },
            dockIds = current.dockIds.filterNot { it in selected },
            folders = current.folders.map { if (it.id == folderId) updatedFolder else it }
        )
    }

    @Synchronized
    fun removeAppFromFolder(folderId: String, appId: String): WorkspaceLayout = update { current ->
        val pages = current.pages.toMutableList()
        val folder = current.folders.firstOrNull { it.id == folderId } ?: return@update current
        val newMembers = folder.appIds - appId
        var updatedFolders = current.folders
        if (newMembers.isEmpty()) {
            updatedFolders = updatedFolders.filterNot { it.id == folderId }
            pages.forEachIndexed { i, page -> pages[i] = page.filterNot { it == folder.key } }
        } else {
            updatedFolders = updatedFolders.map { if (it.id == folderId) it.copy(appIds = newMembers) else it }
        }
        if (pages.isEmpty()) pages.add(listOf(appId)) else pages[0] = pages[0] + appId
        current.copy(pages = pages, folders = updatedFolders)
    }

    @Synchronized
    fun toggleDock(appId: String): WorkspaceLayout = update { current ->
        if (appId in current.dockIds) {
            current.copy(dockIds = current.dockIds - appId)
        } else if (current.dockIds.size < 5 && !appId.startsWith("folder:")) {
            val pages = current.pages.map { it.filterNot { id -> id == appId } }
            current.copy(pages = pages, dockIds = current.dockIds + appId)
        } else current
    }

    @Synchronized
    fun addAppsToHome(appIds: List<String>): WorkspaceLayout = update { current ->
        var pages = current.pages.map { it.toMutableList() }.toMutableList()
        if (pages.isEmpty()) pages.add(mutableListOf())
        val folderMemberIds = current.folders.flatMap { it.appIds }.toSet()
        appIds.distinct().filter { id ->
            !id.startsWith("folder:") && id !in folderMemberIds &&
                id !in current.dockIds && pages.none { id in it }
        }.forEach { id ->
            val last = pages.last()
            if (last.size >= 20) pages.add(mutableListOf(id)) else last.add(id)
        }
        current.copy(pages = pages.map { it.toList() })
    }

    @Synchronized
    fun addWidget(widgetId: Int): WorkspaceLayout = update { current ->
        if (widgetId in current.homeWidgetIds) current else current.copy(homeWidgetIds = current.homeWidgetIds + widgetId)
    }

    @Synchronized
    fun removeWidget(widgetId: Int): WorkspaceLayout = update { current ->
        current.copy(homeWidgetIds = current.homeWidgetIds - widgetId)
    }

    @Synchronized
    fun setWallpaper(uri: Uri?): WorkspaceLayout = update { it.copy(wallpaperUri = uri?.toString()) }

    @Synchronized
    fun setShowLabels(value: Boolean): WorkspaceLayout = update { it.copy(showLabels = value) }

    @Synchronized
    fun setIconScale(value: Float): WorkspaceLayout = update { it.copy(iconScale = value.coerceIn(0.75f, 1.35f)) }

    @Synchronized
    private fun update(transform: (WorkspaceLayout) -> WorkspaceLayout): WorkspaceLayout {
        val updated = transform(load())
        save(updated)
        return updated
    }

    @Synchronized
    private fun save(layout: WorkspaceLayout) {
        prefs.edit().putString(KEY_LAYOUT, encode(layout)).apply()
    }

    private fun encode(layout: WorkspaceLayout): String = JSONObject()
        .put("pages", JSONArray().apply { layout.pages.forEach { put(JSONArray(it)) } })
        .put("dockIds", JSONArray(layout.dockIds))
        .put("folders", JSONArray().apply {
            layout.folders.forEach { folder ->
                put(JSONObject()
                    .put("id", folder.id)
                    .put("title", folder.title)
                    .put("appIds", JSONArray(folder.appIds)))
            }
        })
        .put("widgets", JSONArray(layout.homeWidgetIds))
        .put("wallpaperUri", layout.wallpaperUri ?: JSONObject.NULL)
        .put("showLabels", layout.showLabels)
        .put("iconScale", layout.iconScale.toDouble())
        .toString()

    private fun decode(raw: String?): WorkspaceLayout {
        if (raw.isNullOrBlank()) return WorkspaceLayout()
        return runCatching {
            val json = JSONObject(raw)
            val pagesJson = json.optJSONArray("pages") ?: JSONArray()
            val pages = mutableListOf<List<String>>()
            for (i in 0 until pagesJson.length()) {
                val arr = pagesJson.optJSONArray(i) ?: JSONArray()
                pages.add(buildList {
                    for (j in 0 until arr.length()) arr.optString(j).takeIf { it.isNotBlank() }?.let(::add)
                })
            }
            val dockJson = json.optJSONArray("dockIds") ?: JSONArray()
            val dock = buildList {
                for (i in 0 until dockJson.length()) dockJson.optString(i).takeIf { it.isNotBlank() }?.let(::add)
            }
            val folderJson = json.optJSONArray("folders") ?: JSONArray()
            val folders = buildList {
                for (i in 0 until folderJson.length()) {
                    val item = folderJson.optJSONObject(i) ?: continue
                    val membersJson = item.optJSONArray("appIds") ?: JSONArray()
                    val members = buildList {
                        for (j in 0 until membersJson.length()) membersJson.optString(j).takeIf { it.isNotBlank() }?.let(::add)
                    }
                    val id = item.optString("id")
                    if (id.isNotBlank() && members.isNotEmpty()) add(WorkspaceFolder(id, item.optString("title", "Folder"), members))
                }
            }
            val widgetsJson = json.optJSONArray("widgets") ?: JSONArray()
            val widgets = buildList {
                for (i in 0 until widgetsJson.length()) widgetsJson.optInt(i, -1).takeIf { it >= 0 }?.let(::add)
            }
            val uri = if (json.isNull("wallpaperUri")) null else json.optString("wallpaperUri").takeIf { it.isNotBlank() }
            WorkspaceLayout(
                pages = pages.ifEmpty { listOf(emptyList()) },
                dockIds = dock,
                folders = folders,
                homeWidgetIds = widgets,
                wallpaperUri = uri,
                showLabels = json.optBoolean("showLabels", true),
                iconScale = json.optDouble("iconScale", 1.0).toFloat().coerceIn(0.75f, 1.35f)
            )
        }.getOrElse { WorkspaceLayout() }
    }

    companion object {
        private const val KEY_LAYOUT = "workspace_layout_v1"
    }
}

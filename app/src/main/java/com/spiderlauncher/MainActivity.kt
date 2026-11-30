package com.spiderlauncher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as lazyColumnItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.spiderlauncher.data.WorkspacePreferences
import com.spiderlauncher.gameplay.AppTheftCandidate
import com.spiderlauncher.gameplay.EncounterContext
import com.spiderlauncher.gameplay.EncounterScheduler
import com.spiderlauncher.gameplay.GameState
import com.spiderlauncher.gameplay.GameStore
import com.spiderlauncher.gameplay.HidingType
import com.spiderlauncher.gameplay.HuntResult
import com.spiderlauncher.gameplay.Progression
import com.spiderlauncher.gameplay.SpiderState
import com.spiderlauncher.gameplay.SpiderStateMachine
import com.spiderlauncher.gameplay.SpiderWorldOverlay
import com.spiderlauncher.gameplay.TheftPolicy
import com.spiderlauncher.launcher.AppRepository
import com.spiderlauncher.launcher.WorkspaceOrder
import com.spiderlauncher.launcher.WorkspaceStore
import com.spiderlauncher.model.LauncherApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.random.Random

private val Night = Color(0xFF0B0E14)
private val Panel = Color(0xFF151B25)
private val Panel2 = Color(0xFF1D2633)
private val Accent = Color(0xFF72D6B0)
private val Muted = Color(0xFF9BA8B8)
private val Danger = Color(0xFFFF7272)

class MainActivity : ComponentActivity() {
    private val launcherVisible = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(11, 14, 20)
        window.navigationBarColor = android.graphics.Color.rgb(11, 14, 20)
        setContent {
            androidx.compose.material3.MaterialTheme {
                SpiderLauncherApp(launcherVisible = launcherVisible.value)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        launcherVisible.value = true
    }

    override fun onPause() {
        launcherVisible.value = false
        super.onPause()
    }
}

private enum class LauncherTab { HOME, APPS, GAME, SETTINGS }

@Composable
private fun SpiderLauncherApp(launcherVisible: Boolean) {
    val context = LocalContext.current
    val repository = remember { AppRepository(context) }
    val preferences = remember { WorkspacePreferences(context) }
    val gameStore = remember { GameStore(context) }
    val workspaceStore = remember { WorkspaceStore(context) }
    var workspace by remember { mutableStateOf(workspaceStore.load()) }
    var currentPage by remember { mutableIntStateOf(0) }
    val apps = remember { mutableStateListOf<LauncherApp>() }
    var gameState by remember { mutableStateOf(gameStore.load()) }
    var spiderState by remember { mutableStateOf(SpiderState.REST) }
    var iconCarried by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var tab by remember { mutableStateOf(LauncherTab.HOME) }
    var columns by remember { mutableIntStateOf(preferences.readColumns()) }
    var spacing by remember { mutableIntStateOf(preferences.readSpacing()) }
    var search by remember { mutableStateOf("") }
    var draggedId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var dragStartCenter by remember { mutableStateOf(Offset.Zero) }
    val itemBounds = remember { mutableMapOf<String, androidx.compose.ui.geometry.Rect>() }

    LaunchedEffect(launcherVisible) {
        if (!launcherVisible) return@LaunchedEffect
        loading = true
        val discovered = withContext(Dispatchers.IO) { repository.loadLaunchableApps() }
        apps.clear()
        apps.addAll(preferences.applySavedOrder(discovered))
        workspace = workspaceStore.reconcile(apps.toList())
        currentPage = currentPage.coerceIn(0, (workspace.pages.size - 1).coerceAtLeast(0))
        gameState = gameStore.load()
        loading = false
    }

    val orderedApps = apps.toList()
    val activeHidden = gameState.activeHiddenApps
    val fetchingId = gameState.activeHuntTargetId
    val activeTargetRecord = activeHidden.firstOrNull { "${it.packageName}/${it.activityClassName}" == gameState.activeHuntTargetId }
    val hiddenHomeIds = remember(activeHidden, fetchingId, iconCarried) {
        activeHidden.filter {
            it.hidingType != HidingType.TEMPORARILY_REMOVED_FROM_APP_DRAWER &&
                ("${it.packageName}/${it.activityClassName}" != fetchingId || !iconCarried)
        }.mapTo(mutableSetOf()) { "${it.packageName}/${it.activityClassName}" }
    }
    val hiddenDrawerIds = remember(activeHidden, fetchingId, iconCarried) {
        activeHidden.filter {
            it.hidingType == HidingType.TEMPORARILY_REMOVED_FROM_APP_DRAWER &&
                ("${it.packageName}/${it.activityClassName}" != fetchingId || !iconCarried)
        }.mapTo(mutableSetOf()) { "${it.packageName}/${it.activityClassName}" }
    }
    val homeApps = remember(orderedApps, hiddenHomeIds) {
        orderedApps.filterNot { it.stableId in hiddenHomeIds }
    }
    val drawerApps = remember(orderedApps, hiddenDrawerIds) {
        orderedApps.filterNot { it.stableId in hiddenDrawerIds }
    }
    val currentHomeIds = workspace.pages.getOrNull(currentPage).orEmpty() + workspace.dockIds
    val currentHomeApps = currentHomeIds.distinct().mapNotNull { id ->
        homeApps.firstOrNull { it.stableId == id }
    }

    // fromDrawer selects from the installed-app catalogue; otherwise the spider
    // can only steal an icon currently visible on this Home page or in its dock.
    val startHunt: (Boolean, Boolean) -> Unit = { practice, fromDrawer ->
        val sourceApps = if (fromDrawer) {
            drawerApps.filter { search.isBlank() || it.label.contains(search, ignoreCase = true) }
        } else currentHomeApps
        val candidates = sourceApps.filter { app ->
            TheftPolicy.evaluate(
                AppTheftCandidate(
                    packageName = app.packageName,
                    hasLauncherEntry = true,
                    isCriticalSystemFunction = isCriticalAppLabel(app.label)
                ),
                gameState.protectedPackages
            ).eligible
        }
        if (candidates.isNotEmpty() && gameState.activeHiddenApps.isEmpty() && !gameState.profile.mischiefPaused) {
            val target = candidates.random()
            val position = sourceApps.indexOfFirst { it.stableId == target.stableId }.coerceAtLeast(0)
            gameStore.startHunt(
                target = target,
                distractors = candidates.filterNot { it.stableId == target.stableId },
                workspacePosition = position,
                nowEpochMillis = System.currentTimeMillis(),
                practice = practice,
                fromAppDrawer = fromDrawer,
                originalPage = if (fromDrawer) 0 else currentPage
            )?.let {
                gameState = it
                spiderState = SpiderState.IDLE
            }
        }
    }

    // Drive a short, foreground-only spider movement sequence whenever a hunt starts.
    // The FSM rejects invalid state transitions and the animation is disposable.
    LaunchedEffect(gameState.activeHuntTargetId, launcherVisible) {
        if (!launcherVisible || gameState.activeHuntTargetId == null) {
            spiderState = SpiderState.REST
            return@LaunchedEffect
        }
        val machine = SpiderStateMachine()
        val sequence = listOf(
            SpiderState.IDLE to 250L,
            SpiderState.OBSERVE to 450L,
            SpiderState.SELECT_TARGET to 300L,
            SpiderState.APPROACH to 450L,
            SpiderState.STEAL to 450L,
            SpiderState.HIDE to 400L,
            SpiderState.ESCAPE to 500L
        )
        sequence.forEach { (next, duration) ->
            val transition = machine.transitionTo(next)
            if (transition.accepted) spiderState = transition.current
            delay(duration)
        }
        spiderState = SpiderState.REST
    }

    // Encounters are evaluated only while this Home activity is resumed, Home is
    // selected, the user is not dragging, and the user has not paused mischief.
    LaunchedEffect(
        launcherVisible,
        tab,
        gameState.profile.mischiefPaused,
        gameState.profile.lastEncounterAtEpochMillis,
        gameState.profile.lastTheftAtEpochMillis,
        gameState.profile.chaosPreference,
        gameState.profile.consecutiveSuccessfulHunts,
        gameState.profile.consecutiveFailedHunts,
        gameState.profile.ignoredEncounters,
        gameState.activeHiddenApps.size,
        draggedId,
        search
    ) {
        if (!launcherVisible || (tab != LauncherTab.HOME && tab != LauncherTab.APPS) ||
            gameState.profile.mischiefPaused || gameState.activeHiddenApps.isNotEmpty() ||
            search.isNotBlank()
        ) return@LaunchedEffect

        while (true) {
            delay(60_000L)
            if (!launcherVisible || draggedId != null) continue
            val now = System.currentTimeMillis()
            val profile = gameState.profile
            fun elapsedMinutes(timestamp: Long): Int =
                if (timestamp <= 0L) Int.MAX_VALUE
                else ((now - timestamp).coerceAtLeast(0L) / 60_000L).toInt()

            val contextForScheduler = EncounterContext(
                launcherVisible = true,
                mischiefPaused = profile.mischiefPaused,
                userBusy = draggedId != null || search.isNotBlank(),
                minutesSinceLastEncounter = elapsedMinutes(profile.lastEncounterAtEpochMillis),
                minutesSinceLastTheft = elapsedMinutes(profile.lastTheftAtEpochMillis),
                consecutiveSuccessfulHunts = profile.consecutiveSuccessfulHunts,
                consecutiveFailedHunts = profile.consecutiveFailedHunts,
                ignoredEncounters = profile.ignoredEncounters,
                recentThefts = gameState.hiddenApps.count { now - it.hiddenAtEpochMillis < 24L * 60L * 60L * 1000L },
                chaosPreference = profile.chaosPreference
            )
            val decision = EncounterScheduler.evaluate(contextForScheduler, Random.nextDouble())
            if (decision.eligible) startHunt(false, tab == LauncherTab.APPS)
        }
    }

    val targetApp = apps.firstOrNull { it.stableId == fetchingId }
    val targetBounds = fetchingId?.let { itemBounds[it] }
    val targetBitmap = remember(targetApp?.stableId) {
        targetApp?.let { app -> runCatching { app.icon.toBitmap(112, 112).asImageBitmap() }.getOrNull() }
    }
    Surface(modifier = Modifier.fillMaxSize(), color = Night) {
        Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Header(appCount = apps.size, level = gameState.profile.level, coins = gameState.profile.coins)
            when (tab) {
                LauncherTab.HOME -> {
                    if (gameState.activeHuntTargetId != null) {
                        HuntPanel(
                            apps = apps,
                            state = gameState,
                            spiderState = spiderState,
                            onRevealClue = { gameState = gameStore.revealClue() },
                            onChoose = { id ->
                                gameStore.resolveHunt(id, System.currentTimeMillis())
                                gameState = gameStore.load()
                            },
                            onOpenDrawer = { tab = LauncherTab.APPS }
                        )
                    } else {
                        StatusPanel(
                            state = gameState,
                            spiderState = spiderState,
                            onPractice = { startHunt(true, false) },
                            onOpenGame = { tab = LauncherTab.GAME }
                        )
                    }
                    WorkspacePageControls(page = currentPage, pageCount = workspace.pages.size, onPrevious = { currentPage = (currentPage - 1).coerceAtLeast(0) }, onNext = { currentPage = (currentPage + 1).coerceAtMost(workspace.pages.lastIndex) }, onAddPage = { workspace = workspaceStore.addPage(); currentPage = workspace.pages.lastIndex })
                    val pageIds = workspace.pages.getOrNull(currentPage).orEmpty()
                    val pageApps = pageIds.filterNot { it.startsWith("folder:") }.mapNotNull { id -> homeApps.firstOrNull { it.stableId == id } }
                    AppGrid(
                        apps = pageApps,
                        columns = columns,
                        fetchingId = fetchingId,
                        spiderState = spiderState,
                        spacing = spacing,
                        search = "",
                        draggedId = draggedId,
                        dragOffset = dragOffset,
                        hiddenIds = emptySet(),
                        onRecover = {},
                        onBounds = { id, bounds -> itemBounds[id] = bounds },
                        onDragStart = { id ->
                            draggedId = id
                            dragOffset = Offset.Zero
                            dragStartCenter = itemBounds[id]?.center ?: Offset.Zero
                        },
                        onDrag = { delta -> dragOffset += delta },
                        onDragEnd = {
                            val target = itemBounds.entries.firstOrNull { (id, rect) ->
                                id != draggedId && rect.contains(dragStartCenter + dragOffset)
                            }?.key
                            val from = apps.indexOfFirst { it.stableId == draggedId }
                            val to = apps.indexOfFirst { it.stableId == target }
                            if (from >= 0 && to >= 0) {
                                val reordered = WorkspaceOrder.move(apps.map { it.stableId }, from, to)
                                val lookup = apps.associateBy { it.stableId }
                                val orderedApps = reordered.mapNotNull(lookup::get)
                                apps.clear()
                                apps.addAll(orderedApps)
                                preferences.saveOrder(apps)
                            }
                            draggedId = null
                            dragOffset = Offset.Zero
                        },
                        onLaunch = repository::launch,
                        loading = loading,
                        enableDrag = true
                    )
                    Spacer(Modifier.weight(1f))
                    Dock(
                        apps = workspace.dockIds.mapNotNull { id -> homeApps.firstOrNull { it.stableId == id } }.ifEmpty { homeApps.take(4) },
                        fetchingId = fetchingId,
                        spiderState = spiderState,
                        onBounds = { id, bounds -> itemBounds[id] = bounds },
                        onLaunch = repository::launch
                    )
                }
                LauncherTab.APPS -> {
                    SearchField(value = search, onValueChange = { search = it })
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Installed apps", color = Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        Button(
                            onClick = { startHunt(true, true) },
                            enabled = !gameState.profile.mischiefPaused && gameState.activeHiddenApps.isEmpty() &&
                                drawerApps.any { search.isBlank() || it.label.contains(search, ignoreCase = true) },
                            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Night),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) { Text("Let spider hunt this drawer", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    }
                    if (gameState.activeHuntTargetId != null) {
                        HuntPanel(
                            apps = apps,
                            state = gameState,
                            spiderState = spiderState,
                            onRevealClue = { gameState = gameStore.revealClue() },
                            onChoose = { id ->
                                gameStore.resolveHunt(id, System.currentTimeMillis())
                                gameState = gameStore.load()
                            },
                            onOpenDrawer = {}
                        )
                    }
                    val stolenRecords = gameState.activeHiddenApps
                    if (stolenRecords.isNotEmpty()) {
                        DrawerRecoveryPanel(
                            records = stolenRecords,
                            apps = apps,
                            onRecover = { id -> gameState = gameStore.recoverFromAppDrawer(id, System.currentTimeMillis()) },
                            onLaunch = { app -> repository.launch(app) }
                        )
                    }
                    AppGrid(
                        apps = drawerApps,
                        columns = columns,
                        fetchingId = fetchingId,
                        spiderState = spiderState,
                        spacing = spacing,
                        search = search,
                        draggedId = null,
                        dragOffset = Offset.Zero,
                        hiddenIds = emptySet(),
                        onRecover = {},
                        onBounds = { id, bounds -> itemBounds[id] = bounds },
                        onDragStart = {},
                        onDrag = {},
                        onDragEnd = {},
                        onLaunch = repository::launch,
                        loading = loading,
                        enableDrag = false
                    )
                }
                LauncherTab.GAME -> {
                    GameDashboard(
                        state = gameState,
                        spiderState = spiderState,
                        apps = apps,
                        onPractice = { startHunt(true, false) },
                        onRevealClue = { gameState = gameStore.revealClue() },
                        onChoose = { id ->
                            gameStore.resolveHunt(id, System.currentTimeMillis())
                            gameState = gameStore.load()
                        },
                        onRecoverAll = {
                            gameState = gameStore.restoreAllHiddenApps(System.currentTimeMillis())
                        },
                        onOpenApps = { tab = LauncherTab.APPS }
                    )
                }
                LauncherTab.SETTINGS -> {
                    SettingsPanel(
                        columns = columns,
                        spacing = spacing,
                        apps = apps,
                        state = gameState,
                        onColumns = { columns = it; preferences.saveColumns(it) },
                        onSpacing = { spacing = it; preferences.saveSpacing(it) },
                        onPause = {
                            gameState = gameStore.setMischiefPaused(it)
                        },
                        onChaos = {
                            gameState = gameStore.setChaosPreference(it)
                        },
                        onToggleProtected = { packageName ->
                            gameState = gameStore.toggleProtected(packageName)
                        },
                        onRestoreAll = {
                            gameState = gameStore.restoreAllHiddenApps(System.currentTimeMillis())
                        }
                    )
                }
            }
            BottomBar(tab = tab, onSelect = { tab = it; search = "" })
        }
        SpiderWorldOverlay(
            modifier = Modifier.fillMaxSize(),
            enabled = launcherVisible,
            targetId = fetchingId,
            targetBounds = targetBounds,
            targetIcon = targetBitmap,
            onSpiderState = { spiderState = it },
            onIconCarried = { iconCarried = it },
            onTapStash = {
                fetchingId?.let { id ->
                    gameStore.resolveHunt(id, System.currentTimeMillis())
                    gameState = gameStore.load()
                }
            }
        )
        }
    }
}

private fun isCriticalAppLabel(label: String): Boolean {
    val value = label.lowercase()
    return listOf("emergency", "sos", "phone", "dialer", "settings", "system ui").any(value::contains)
}

@Composable
private fun Header(appCount: Int, level: Int, coins: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 22.dp, end = 16.dp, top = 18.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("SPIDER", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
            Text("LAUNCHER  /  YOUR LITTLE HUNTER", color = Muted, fontSize = 9.sp, letterSpacing = 1.5.sp)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("LV $level  •  $coins COINS", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("$appCount APPS", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
        }
    }
}

@Composable
private fun SpiderMascot(modifier: Modifier = Modifier, state: SpiderState = SpiderState.REST) {
    val motion = rememberInfiniteTransition(label = "spider-idle")
    val bob by motion.animateFloat(0f, -4f, infiniteRepeatable(tween(1250, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
    val sway by motion.animateFloat(-2f, 2f, infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "sway")
    val poseShift = when (state) {
        SpiderState.EXPLORE -> -5f
        SpiderState.APPROACH -> 6f
        SpiderState.STEAL -> -11f
        SpiderState.HIDE -> 8f
        SpiderState.ESCAPE -> -14f
        SpiderState.CAPTURED -> 0f
        else -> 0f
    }
    val poseTilt = when (state) {
        SpiderState.APPROACH, SpiderState.STEAL -> -4f
        SpiderState.ESCAPE -> 5f
        SpiderState.CAPTURED -> 0f
        else -> 0f
    }
    Canvas(modifier.graphicsLayer { translationY = bob + poseShift; rotationZ = sway + poseTilt }) {
        val sx = size.width / 160f
        val sy = size.height / 120f
        val unit = minOf(sx, sy)
        fun p(x: Float, y: Float) = Offset(x * sx, y * sy)
        drawCircle(
            Brush.radialGradient(listOf(Color(0x3348CFA5), Color(0x0048CFA5)), center = p(80f, 65f), radius = 62f * unit),
            radius = 62f * unit, center = p(80f, 65f)
        )
        val legs = listOf(
            listOf(p(62f, 52f), p(42f, 28f), p(12f, 19f)),
            listOf(p(60f, 60f), p(29f, 48f), p(3f, 52f)),
            listOf(p(62f, 68f), p(32f, 79f), p(9f, 99f)),
            listOf(p(69f, 74f), p(51f, 94f), p(39f, 112f))
        )
        legs.forEach { leg ->
            val (root, knee, toe) = leg
            drawLine(Color(0xFF211A1A), root, knee, 7.2f * unit, cap = StrokeCap.Round)
            drawLine(Color(0xFF211A1A), knee, toe, 6.2f * unit, cap = StrokeCap.Round)
            drawLine(Color(0xFFB77750), root, knee, 2.1f * unit, cap = StrokeCap.Round)
            drawLine(Color(0xFF9B684C), knee, toe, 1.7f * unit, cap = StrokeCap.Round)
            drawCircle(Color(0xFFD19A6C), 3.3f * unit, knee)
            val mirrorRoot = Offset(size.width - root.x, root.y)
            val mirrorKnee = Offset(size.width - knee.x, knee.y)
            val mirrorToe = Offset(size.width - toe.x, toe.y)
            drawLine(Color(0xFF211A1A), mirrorRoot, mirrorKnee, 7.2f * unit, cap = StrokeCap.Round)
            drawLine(Color(0xFF211A1A), mirrorKnee, mirrorToe, 6.2f * unit, cap = StrokeCap.Round)
            drawLine(Color(0xFFB77750), mirrorRoot, mirrorKnee, 2.1f * unit, cap = StrokeCap.Round)
            drawLine(Color(0xFF9B684C), mirrorKnee, mirrorToe, 1.7f * unit, cap = StrokeCap.Round)
            drawCircle(Color(0xFFD19A6C), 3.3f * unit, mirrorKnee)
        }
        drawOval(
            Brush.radialGradient(listOf(Color(0xFFB77A55), Color(0xFF654332), Color(0xFF241D1B)), center = p(82f, 76f), radius = 31f * unit),
            topLeft = p(59f, 61f), size = Size(46f * sx, 33f * sy)
        )
        drawOval(
            Brush.radialGradient(listOf(Color(0xFFD39A6E), Color(0xFF87563D), Color(0xFF33241F)), center = p(80f, 49f), radius = 26f * unit),
            topLeft = p(57f, 34f), size = Size(46f * sx, 36f * sy)
        )
        for (i in 0..10) {
            val x = 66f + i * 3.1f
            val y = if (i % 2 == 0) 68f else 76f
            drawLine(Color(0x99E0B18A), p(x, y), p(x - 3f, y + 5f), 1f * unit)
        }
        for (i in 0..7) {
            val x = 64f + i * 4.4f
            drawLine(Color(0xAAE2B994), p(x, 42f), p(x - 3f, 37f), 1.1f * unit)
        }
        listOf(Offset(69f, 45f), Offset(91f, 45f)).forEach { eye ->
            drawCircle(Color(0xFF120F12), 11.4f * unit, p(eye.x, eye.y))
            drawCircle(Color(0xFF33404A), 8.8f * unit, p(eye.x, eye.y))
            drawCircle(Color(0xFF05070A), 7f * unit, p(eye.x, eye.y))
            drawCircle(Color(0xFFE9F5F4), 2.1f * unit, p(eye.x - 2.5f, eye.y - 3f))
        }
        drawCircle(Color(0xFF21191A), 4.5f * unit, p(57f, 39f))
        drawCircle(Color(0xFF21191A), 4.5f * unit, p(103f, 39f))
        drawCircle(Color(0xFFB7DAD5), 1.1f * unit, p(56f, 38f))
        drawCircle(Color(0xFFB7DAD5), 1.1f * unit, p(102f, 38f))
        drawLine(Color(0xFFD5A17C), p(70f, 59f), p(63f, 65f), 3.2f * unit, cap = StrokeCap.Round)
        drawLine(Color(0xFFD5A17C), p(90f, 59f), p(97f, 65f), 3.2f * unit, cap = StrokeCap.Round)
    }
}

@Composable
private fun StatusPanel(state: GameState, spiderState: SpiderState, onPractice: () -> Unit, onOpenGame: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = Panel),
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            SpiderMascot(Modifier.size(width = 102.dp, height = 82.dp), spiderState)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(if (state.profile.mischiefPaused) "SPIDER IS RESTING" else "YOUR SPIDER IS STALKING", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(state.lastMessage, color = Muted, fontSize = 10.sp, maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Button(
                        onClick = onPractice,
                        enabled = !state.profile.mischiefPaused && state.activeHiddenApps.isEmpty(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Night)
                    ) { Text("Practice hunt", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = onOpenGame,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Panel2)
                    ) { Text("My spider", fontSize = 10.sp) }
                }
            }
        }
    }
}

@Composable
private fun HuntPanel(
    apps: List<LauncherApp>,
    state: GameState,
    spiderState: SpiderState,
    onRevealClue: () -> Unit,
    onChoose: (String) -> Unit,
    onOpenDrawer: () -> Unit
) {
    val appById = remember(apps) { apps.associateBy { it.stableId } }
    val choices = state.huntChoiceIds.mapNotNull(appById::get)
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = Panel),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SpiderMascot(Modifier.size(width = 86.dp, height = 66.dp), spiderState)
                Column(Modifier.weight(1f)) {
                    Text("THE SPIDER STOLE AN ICON!", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                    Text("Which app did it hide?", color = Muted, fontSize = 11.sp)
                }
                Text("HUNT", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            if (state.clueRevealed) {
                val target = state.activeHiddenApps.firstOrNull()
                Text(
                    target?.let { "CLUE  •  The app begins with “${it.appLabel.firstOrNull()?.uppercaseChar() ?: '?'}”." } ?: "No clue available.",
                    color = Accent,
                    fontSize = 11.sp
                )
            } else {
                Text("Catch the spider to earn XP and coins. A free clue is available.", color = Muted, fontSize = 11.sp)
            }
            choices.forEach { app ->
                Button(
                    onClick = { onChoose(app.stableId) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Panel2),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(app.label, color = Color.White, modifier = Modifier.weight(1f), textAlign = TextAlign.Start)
                    Text("Choose", color = Accent, fontSize = 10.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onRevealClue, enabled = !state.clueRevealed, colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Night)) {
                    Text("Reveal free clue")
                }
                Button(onClick = onOpenDrawer, colors = ButtonDefaults.buttonColors(containerColor = Panel2)) {
                    Text("Open app drawer")
                }
            }
            Text(state.lastMessage, color = Muted, fontSize = 10.sp)
        }
    }
}


@Composable
private fun DrawerRecoveryPanel(
    records: List<com.spiderlauncher.gameplay.HiddenAppRecord>,
    apps: List<LauncherApp>,
    onRecover: (String) -> Unit,
    onLaunch: (LauncherApp) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = Panel),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("THE SPIDER'S STASH", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
            Text("Every stolen icon is listed here. Restore it for free, or open the installed app directly.", color = Muted, fontSize = 10.sp)
            records.forEach { record ->
                val app = apps.firstOrNull { it.stableId == "${record.packageName}/${record.activityClassName}" }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(record.appLabel, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (record.hidingType == HidingType.TEMPORARILY_REMOVED_FROM_APP_DRAWER) "Taken from app drawer" else "Taken from Home screen",
                            color = Muted, fontSize = 9.sp
                        )
                    }
                    if (app != null) {
                        Button(
                            onClick = { onLaunch(app) },
                            colors = ButtonDefaults.buttonColors(containerColor = Panel2),
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
                        ) { Text("Open", fontSize = 9.sp) }
                    }
                    Button(
                        onClick = { onRecover("${record.packageName}/${record.activityClassName}") },
                        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Night),
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
                    ) { Text("Restore", fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun WorkspacePageControls(page: Int, pageCount: Int, onPrevious: () -> Unit, onNext: () -> Unit, onAddPage: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Button(onClick = onPrevious, enabled = page > 0, colors = ButtonDefaults.buttonColors(containerColor = Panel2)) { Text("‹") }
        Text("PAGE ${page + 1} / ${pageCount.coerceAtLeast(1)}", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(onClick = onNext, enabled = page < pageCount - 1, colors = ButtonDefaults.buttonColors(containerColor = Panel2)) { Text("›") }
            Button(onClick = onAddPage, colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Night)) { Text("+ Page") }
        }
    }
}
@Composable
private fun AppGrid(
    apps: List<LauncherApp>,
    columns: Int,
    spacing: Int,
    search: String,
    fetchingId: String? = null,
    spiderState: SpiderState = SpiderState.REST,
    draggedId: String?,
    dragOffset: Offset,
    hiddenIds: Set<String>,
    onRecover: (LauncherApp) -> Unit,
    onBounds: (String, androidx.compose.ui.geometry.Rect) -> Unit,
    onDragStart: (String) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onLaunch: (LauncherApp) -> Unit,
    loading: Boolean,
    enableDrag: Boolean
) {
    val visibleApps = remember(apps, search) {
        if (search.isBlank()) apps else apps.filter { it.label.contains(search, ignoreCase = true) }
    }
    when {
        loading -> Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
            Text("Discovering applications…", color = Muted)
        }
        visibleApps.isEmpty() -> Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
            Text("No matching applications", color = Muted)
        }
        else -> LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.dp),
            horizontalArrangement = Arrangement.spacedBy(spacing.dp),
            verticalArrangement = Arrangement.spacedBy((spacing + 8).dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 18.dp)
        ) {
            items(visibleApps, key = { it.stableId }) { app ->
                val isDragged = draggedId == app.stableId
                AppTile(
                    app = app,
                    isHidden = app.stableId in hiddenIds,
                    beingFetched = app.stableId == fetchingId && spiderState != SpiderState.REST,
                    spiderState = spiderState,
                    onRecover = { onRecover(app) },
                    modifier = Modifier
                        .onGloballyPositioned { onBounds(app.stableId, it.boundsInRoot()) }
                        .graphicsLayer {
                            if (isDragged) {
                                translationX = dragOffset.x
                                translationY = dragOffset.y
                                scaleX = 1.08f
                                scaleY = 1.08f
                            }
                        }
                        .pointerInput(app.stableId, search, enableDrag) {
                            if (enableDrag && search.isBlank()) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { onDragStart(app.stableId) },
                                    onDrag = { change, amount -> change.consume(); onDrag(amount) },
                                    onDragEnd = onDragEnd,
                                    onDragCancel = onDragEnd
                                )
                            }
                        },
                    onClick = { onLaunch(app) }
                )
            }
        }
    }
}

@Composable
private fun AppTile(
    app: LauncherApp,
    isHidden: Boolean,
    beingFetched: Boolean = false,
    spiderState: SpiderState = SpiderState.REST,
    onRecover: () -> Unit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bitmap = remember(app.stableId) { runCatching { app.icon.toBitmap(112, 112).asImageBitmap() }.getOrNull() }
    Column(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).padding(vertical = 5.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(54.dp).shadow(8.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp))
                .background(Panel2).clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) Image(
                bitmap,
                contentDescription = app.label,
                modifier = Modifier.fillMaxSize().padding(5.dp).graphicsLayer {
                    alpha = if (beingFetched && spiderState == SpiderState.STEAL) 0.62f else 1f
                    scaleX = if (beingFetched) 0.88f else 1f
                    scaleY = if (beingFetched) 0.88f else 1f
                }
            ) else Text(app.label.take(1), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (beingFetched && spiderState == SpiderState.APPROACH) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(
                        Color(0xCC72D6B0),
                        radius = size.minDimension * 0.46f,
                        style = Stroke(width = 1.8.dp.toPx())
                    )
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(app.label, color = Color(0xFFE7ECF2), fontSize = 10.sp, maxLines = 1, textAlign = TextAlign.Center, fontWeight = FontWeight.Medium)
        if (isHidden) {
            Button(
                onClick = onRecover,
                modifier = Modifier.padding(top = 3.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Night)
            ) { Text("Recover", fontSize = 9.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun Dock(
    apps: List<LauncherApp>,
    fetchingId: String? = null,
    spiderState: SpiderState = SpiderState.REST,
    onBounds: (String, androidx.compose.ui.geometry.Rect) -> Unit = { _, _ -> },
    onLaunch: (LauncherApp) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(22.dp)).background(Panel).padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        apps.forEach { app ->
            val bitmap = remember(app.stableId) { runCatching { app.icon.toBitmap(96, 96).asImageBitmap() }.getOrNull() }
            Box(Modifier.size(48.dp).onGloballyPositioned { onBounds(app.stableId, it.boundsInRoot()) }.clip(RoundedCornerShape(14.dp)).clickable { onLaunch(app) }, contentAlignment = Alignment.Center) {
                if (bitmap != null) Image(
                    bitmap, app.label,
                    Modifier.fillMaxSize().padding(4.dp).graphicsLayer {
                        alpha = if (app.stableId == fetchingId) 0.45f else 1f
                        scaleX = if (app.stableId == fetchingId) 0.88f else 1f
                        scaleY = if (app.stableId == fetchingId) 0.88f else 1f
                    }
                ) else Text(app.label.take(1), color = Color.White)
                if (app.stableId == fetchingId && spiderState != SpiderState.REST) {
                    SpiderMascot(Modifier.size(34.dp).align(Alignment.BottomEnd), spiderState)
                }
            }
        }
    }
}

@Composable
private fun SearchField(value: String, onValueChange: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(14.dp)).background(Panel).padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Apps, contentDescription = null, tint = Accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 14.sp),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text("Search applications", color = Muted, fontSize = 14.sp)
                    inner()
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun GameDashboard(
    state: GameState,
    spiderState: SpiderState,
    apps: List<LauncherApp>,
    onPractice: () -> Unit,
    onRevealClue: () -> Unit,
    onChoose: (String) -> Unit,
    onRecoverAll: () -> Unit,
    onOpenApps: () -> Unit
) {
    val profile = state.profile
    val choices = remember(apps, state.huntChoiceIds) {
        val byId = apps.associateBy { it.stableId }
        state.huntChoiceIds.mapNotNull(byId::get)
    }
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SpiderMascot(Modifier.size(width = 105.dp, height = 82.dp), spiderState)
                    Column(Modifier.weight(1f)) {
                        Text("LEVEL ${profile.level}", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(profile.evolution, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                        Text("${profile.experience} XP  •  ${profile.coins} coins", color = Muted, fontSize = 11.sp)
                    }
                }
                val progress = (profile.experience % Progression.XP_PER_LEVEL) / Progression.XP_PER_LEVEL.toFloat()
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                    color = Accent,
                    trackColor = Panel2
                )
                Text("${Progression.experienceToNextLevel(profile.experience)} XP to next level", color = Muted, fontSize = 10.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard("Hunts won", profile.successfulHunts.toString(), Modifier.weight(1f))
            StatCard("Hunts missed", profile.failedHunts.toString(), Modifier.weight(1f))
            StatCard("Hidden now", state.activeHiddenApps.size.toString(), Modifier.weight(1f))
        }
        if (state.activeHuntTargetId != null) {
            HuntPanel(
                apps = apps,
                state = state,
                spiderState = spiderState,
                onRevealClue = onRevealClue,
                onChoose = onChoose,
                onOpenDrawer = onOpenApps
            )
        } else {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("TRAIN YOUR SPIDER", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                    Text("Start a practice hunt to learn the recovery loop and earn progression rewards.", color = Muted, fontSize = 12.sp)
                    Button(
                        onClick = onPractice,
                        enabled = !profile.mischiefPaused && state.activeHiddenApps.isEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Night)
                    ) { Text("Start practice hunt") }
                }
            }
        }
        if (state.activeHiddenApps.isNotEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("HIDDEN APPS", color = Danger, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    state.activeHiddenApps.forEach { record ->
                        Text("${record.appLabel}  •  always recoverable in Apps", color = Color.White, fontSize = 12.sp)
                    }
                    Button(onClick = onRecoverAll, colors = ButtonDefaults.buttonColors(containerColor = Panel2)) {
                        Text("Restore every hidden app")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(value, color = Accent, fontSize = 20.sp, fontWeight = FontWeight.Black)
            Text(label, color = Muted, fontSize = 9.sp)
        }
    }
}

@Composable
private fun SettingsPanel(
    columns: Int,
    spacing: Int,
    apps: List<LauncherApp>,
    state: GameState,
    onColumns: (Int) -> Unit,
    onSpacing: (Int) -> Unit,
    onPause: (Boolean) -> Unit,
    onChaos: (Int) -> Unit,
    onToggleProtected: (String) -> Unit,
    onRestoreAll: () -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("WORKSPACE", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Grid columns", color = Color.White, modifier = Modifier.weight(1f))
                    Text("$columns", color = Accent, fontWeight = FontWeight.Bold)
                }
                Slider(value = columns.toFloat(), onValueChange = { onColumns(it.toInt().coerceIn(3, 6)) }, valueRange = 3f..6f, steps = 2)
                HorizontalDivider(color = Panel2)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Icon spacing", color = Color.White, modifier = Modifier.weight(1f))
                    Text("${spacing}dp", color = Accent, fontWeight = FontWeight.Bold)
                }
                Slider(value = spacing.toFloat(), onValueChange = { onSpacing(it.toInt().coerceIn(4, 28)) }, valueRange = 4f..28f, steps = 5)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SPIDER BEHAVIOUR", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Pause all mischief", color = Color.White, fontSize = 13.sp)
                        Text("Stops automatic encounters and thefts.", color = Muted, fontSize = 10.sp)
                    }
                    Switch(checked = state.profile.mischiefPaused, onCheckedChange = onPause)
                }
                HorizontalDivider(color = Panel2)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Mischief intensity", color = Color.White, modifier = Modifier.weight(1f))
                    Text(state.profile.chaosPreference.toString(), color = Accent, fontWeight = FontWeight.Bold)
                }
                Slider(value = state.profile.chaosPreference.toFloat(), onValueChange = { onChaos(it.toInt().coerceIn(1, 5)) }, valueRange = 1f..5f, steps = 3)
                Text("Higher intensity makes encounters more likely. Cooldowns still apply.", color = Muted, fontSize = 10.sp)
                Button(onClick = onRestoreAll, colors = ButtonDefaults.buttonColors(containerColor = Panel2)) {
                    Text("Restore all hidden apps")
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("PROTECTED APPS", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Text("Protected apps are never eligible for spider theft. Apps remain launchable from the drawer.", color = Muted, fontSize = 10.sp)
                LazyColumn(modifier = Modifier.fillMaxWidth().height(260.dp)) {
                    lazyColumnItems(apps, key = { it.stableId }) { app ->
                        val isDefault = app.packageName in TheftPolicy.defaultProtectedPackages || isCriticalAppLabel(app.label)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(app.label, color = Color.White, fontSize = 11.sp, modifier = Modifier.weight(1f))
                            Checkbox(
                                checked = isDefault || app.packageName in state.protectedPackages,
                                enabled = !isDefault,
                                onCheckedChange = { onToggleProtected(app.packageName) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomBar(tab: LauncherTab, onSelect: (LauncherTab) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().background(Color(0xFF10151D)).padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BottomItem("Home", Icons.Default.Home, tab == LauncherTab.HOME) { onSelect(LauncherTab.HOME) }
        BottomItem("Apps", Icons.Default.Apps, tab == LauncherTab.APPS) { onSelect(LauncherTab.APPS) }
        BottomItem("Spider", Icons.Default.Star, tab == LauncherTab.GAME) { onSelect(LauncherTab.GAME) }
        BottomItem("Settings", Icons.Default.Settings, tab == LauncherTab.SETTINGS) { onSelect(LauncherTab.SETTINGS) }
    }
}

@Composable
private fun BottomItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 15.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) Accent else Muted, modifier = Modifier.size(20.dp))
        Text(label, color = if (selected) Accent else Muted, fontSize = 9.sp)
    }
}

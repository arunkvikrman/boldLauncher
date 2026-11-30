package com.spiderlauncher

import android.os.Bundle
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.spiderlauncher.data.WorkspacePreferences
import com.spiderlauncher.launcher.AppRepository
import com.spiderlauncher.model.LauncherApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val Night = Color(0xFF0B0E14)
private val Panel = Color(0xFF151B25)
private val Panel2 = Color(0xFF1D2633)
private val Accent = Color(0xFF72D6B0)
private val Muted = Color(0xFF9BA8B8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(11, 14, 20)
        window.navigationBarColor = android.graphics.Color.rgb(11, 14, 20)
        setContent {
            MaterialTheme {
                SpiderLauncherApp()
            }
        }
    }
}

private enum class LauncherTab { HOME, APPS, SETTINGS }

@Composable
private fun SpiderLauncherApp() {
    val context = LocalContext.current
    val repository = remember { AppRepository(context) }
    val preferences = remember { WorkspacePreferences(context) }
    val apps = remember { mutableStateListOf<LauncherApp>() }
    var loading by remember { mutableStateOf(true) }
    var tab by remember { mutableStateOf(LauncherTab.HOME) }
    var columns by remember { mutableIntStateOf(preferences.readColumns()) }
    var spacing by remember { mutableIntStateOf(preferences.readSpacing()) }
    var search by remember { mutableStateOf("") }
    var draggedId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var dragStartCenter by remember { mutableStateOf(Offset.Zero) }
    val itemBounds = remember { mutableMapOf<String, androidx.compose.ui.geometry.Rect>() }

    LaunchedEffect(Unit) {
        val discovered = withContext(Dispatchers.IO) { repository.loadLaunchableApps() }
        apps.clear()
        apps.addAll(preferences.applySavedOrder(discovered))
        loading = false
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Night) {
        Column(modifier = Modifier.fillMaxSize()) {
            Header(appCount = apps.size)
            when (tab) {
                LauncherTab.HOME -> {
                    StatusPanel()
                    AppGrid(
                        apps = apps.take(16),
                        columns = columns,
                        spacing = spacing,
                        search = "",
                        draggedId = draggedId,
                        dragOffset = dragOffset,
                        onBounds = { id, bounds -> itemBounds[id] = bounds },
                        onDragStart = { id ->
                            draggedId = id
                            dragOffset = Offset.Zero
                            dragStartCenter = itemBounds[id]?.center ?: Offset.Zero
                        },
                        onDrag = { delta -> dragOffset += delta },
                        onDragEnd = {
                            val from = apps.indexOfFirst { it.stableId == draggedId }
                            val center = dragStartCenter + dragOffset
                            val target = itemBounds.entries.firstOrNull { (id, rect) ->
                                id != draggedId && rect.contains(center)
                            }?.key
                            val to = apps.indexOfFirst { it.stableId == target }
                            if (from >= 0 && to >= 0) {
                                val item = apps.removeAt(from)
                                apps.add(to, item)
                                preferences.saveOrder(apps)
                            }
                            draggedId = null
                            dragOffset = Offset.Zero
                        },
                        onLaunch = repository::launch,
                        loading = loading
                    )
                    Spacer(Modifier.weight(1f))
                    Dock(apps = apps.take(4), onLaunch = repository::launch)
                }
                LauncherTab.APPS -> {
                    SearchField(value = search, onValueChange = { search = it })
                    AppGrid(
                        apps = apps,
                        columns = columns,
                        spacing = spacing,
                        search = search,
                        draggedId = null,
                        dragOffset = Offset.Zero,
                        onBounds = { _, _ -> },
                        onDragStart = {},
                        onDrag = {},
                        onDragEnd = {},
                        onLaunch = repository::launch,
                        loading = loading
                    )
                }
                LauncherTab.SETTINGS -> {
                    SettingsPanel(
                        columns = columns,
                        spacing = spacing,
                        onColumns = { columns = it; preferences.saveColumns(it) },
                        onSpacing = { spacing = it; preferences.saveSpacing(it) }
                    )
                }
            }
            BottomBar(tab = tab, onSelect = { tab = it; search = "" })
        }
    }
}

@Composable
private fun Header(appCount: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 22.dp, end = 16.dp, top = 22.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("SPIDER", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
            Text("LAUNCHER  /  ANDROID MVP", color = Muted, fontSize = 9.sp, letterSpacing = 1.8.sp)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("$appCount APPS", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("LOCAL MODE", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
        }
    }
}


@Composable
private fun SpiderMascot(modifier: Modifier = Modifier) {
    val motion = rememberInfiniteTransition(label = "spider-idle")
    val bob by motion.animateFloat(
        initialValue = 0f,
        targetValue = -3.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "spider-bob"
    )
    val sway by motion.animateFloat(
        initialValue = -1.8f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "spider-sway"
    )

    Canvas(
        modifier = modifier.graphicsLayer {
            translationY = bob
            rotationZ = sway
        }
    ) {
        val sx = size.width / 160f
        val sy = size.height / 120f
        val unit = minOf(sx, sy)
        fun p(x: Float, y: Float) = Offset(x * sx, y * sy)

        // Soft halo makes the silhouette readable on the dark launcher surface.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x3348CFA5), Color(0x0048CFA5)),
                center = p(80f, 65f),
                radius = 62f * unit
            ),
            radius = 62f * unit,
            center = p(80f, 65f)
        )

        // Eight articulated legs: dark chitin base, warm edge highlight and joints.
        val leftLegs = listOf(
            listOf(p(62f, 52f), p(42f, 28f), p(12f, 19f)),
            listOf(p(60f, 60f), p(29f, 48f), p(3f, 52f)),
            listOf(p(62f, 68f), p(32f, 79f), p(9f, 99f)),
            listOf(p(69f, 74f), p(51f, 94f), p(39f, 112f))
        )
        leftLegs.forEach { leg ->
            val (root, knee, toe) = leg
            drawLine(Color(0xFF211A1A), root, knee, strokeWidth = 7.2f * unit, cap = StrokeCap.Round)
            drawLine(Color(0xFF211A1A), knee, toe, strokeWidth = 6.2f * unit, cap = StrokeCap.Round)
            drawLine(Color(0xFFB77750), root, knee, strokeWidth = 2.1f * unit, cap = StrokeCap.Round)
            drawLine(Color(0xFF9B684C), knee, toe, strokeWidth = 1.7f * unit, cap = StrokeCap.Round)
            drawCircle(Color(0xFFD19A6C), radius = 3.3f * unit, center = knee)
        }
        leftLegs.forEach { leg ->
            val mirrored = leg.map { point -> Offset(size.width - point.x, point.y) }
            drawLine(Color(0xFF211A1A), mirrored[0], mirrored[1], strokeWidth = 7.2f * unit, cap = StrokeCap.Round)
            drawLine(Color(0xFF211A1A), mirrored[1], mirrored[2], strokeWidth = 6.2f * unit, cap = StrokeCap.Round)
            drawLine(Color(0xFFB77750), mirrored[0], mirrored[1], strokeWidth = 2.1f * unit, cap = StrokeCap.Round)
            drawLine(Color(0xFF9B684C), mirrored[1], mirrored[2], strokeWidth = 1.7f * unit, cap = StrokeCap.Round)
            drawCircle(Color(0xFFD19A6C), radius = 3.3f * unit, center = mirrored[1])
        }

        // Rear abdomen, then the compact head/thorax.
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFB77A55), Color(0xFF654332), Color(0xFF241D1B)),
                center = p(82f, 76f),
                radius = 31f * unit
            ),
            topLeft = p(59f, 61f),
            size = Size(46f * sx, 33f * sy)
        )
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFD39A6E), Color(0xFF87563D), Color(0xFF33241F)),
                center = p(80f, 49f),
                radius = 26f * unit
            ),
            topLeft = p(57f, 34f),
            size = Size(46f * sx, 36f * sy)
        )

        // Fine body hairs and abdomen markings.
        for (i in 0..10) {
            val x = 66f + i * 3.1f
            val y = if (i % 2 == 0) 68f else 76f
            drawLine(Color(0x99E0B18A), p(x, y), p(x - 3f, y + 5f), strokeWidth = 1.0f * unit)
        }
        for (i in 0..7) {
            val x = 64f + i * 4.4f
            drawLine(Color(0xAAE2B994), p(x, 42f), p(x - 3f, 37f), strokeWidth = 1.1f * unit)
        }

        // Large forward-facing principal eyes plus smaller secondary eyes.
        listOf(Offset(69f, 45f), Offset(91f, 45f)).forEach { eye ->
            drawCircle(Color(0xFF120F12), radius = 11.4f * unit, center = p(eye.x, eye.y))
            drawCircle(Color(0xFF33404A), radius = 8.8f * unit, center = p(eye.x, eye.y))
            drawCircle(Color(0xFF05070A), radius = 7.0f * unit, center = p(eye.x, eye.y))
            drawCircle(Color(0xFFE9F5F4), radius = 2.1f * unit, center = p(eye.x - 2.5f, eye.y - 3f))
        }
        drawCircle(Color(0xFF21191A), radius = 4.5f * unit, center = p(57f, 39f))
        drawCircle(Color(0xFF21191A), radius = 4.5f * unit, center = p(103f, 39f))
        drawCircle(Color(0xFFB7DAD5), radius = 1.1f * unit, center = p(56f, 38f))
        drawCircle(Color(0xFFB7DAD5), radius = 1.1f * unit, center = p(102f, 38f))

        // Small pedipalps at the front of the cephalothorax.
        drawLine(Color(0xFFD5A17C), p(70f, 59f), p(63f, 65f), strokeWidth = 3.2f * unit, cap = StrokeCap.Round)
        drawLine(Color(0xFFD5A17C), p(90f, 59f), p(97f, 65f), strokeWidth = 3.2f * unit, cap = StrokeCap.Round)
    }
}

@Composable
private fun StatusPanel() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(18.dp)).background(Panel).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SpiderMascot(modifier = Modifier.size(width = 112.dp, height = 88.dp))
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("YOUR SPIDER IS RESTING", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("A little hunter is getting ready.", color = Muted, fontSize = 10.sp)
        }
        Text("LV 01", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AppGrid(
    apps: List<LauncherApp>,
    columns: Int,
    spacing: Int,
    search: String,
    draggedId: String?,
    dragOffset: Offset,
    onBounds: (String, androidx.compose.ui.geometry.Rect) -> Unit,
    onDragStart: (String) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onLaunch: (LauncherApp) -> Unit,
    loading: Boolean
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
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 12.dp, bottom = 18.dp)
        ) {
            items(visibleApps, key = { it.stableId }) { app ->
                val isDragged = draggedId == app.stableId
                AppTile(
                    app = app,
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
                        .pointerInput(app.stableId, search) {
                            if (search.isBlank()) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { onDragStart(app.stableId) },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        onDrag(amount)
                                    },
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
private fun AppTile(app: LauncherApp, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val bitmap = remember(app.stableId) {
        runCatching { app.icon.toBitmap(112, 112).asImageBitmap() }.getOrNull()
    }
    Column(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)
            .padding(vertical = 5.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(54.dp).shadow(8.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp))
                .background(Panel2),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                androidx.compose.foundation.Image(bitmap, contentDescription = app.label, modifier = Modifier.fillMaxSize().padding(5.dp))
            } else {
                Text(app.label.take(1), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            app.label,
            color = Color(0xFFE7ECF2),
            fontSize = 10.sp,
            maxLines = 1,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun Dock(apps: List<LauncherApp>, onLaunch: (LauncherApp) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(22.dp)).background(Panel).padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        apps.forEach { app ->
            val bitmap = remember(app.stableId) { runCatching { app.icon.toBitmap(96, 96).asImageBitmap() }.getOrNull() }
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).clickable { onLaunch(app) }, contentAlignment = Alignment.Center) {
                if (bitmap != null) androidx.compose.foundation.Image(bitmap, app.label, Modifier.fillMaxSize().padding(4.dp))
                else Text(app.label.take(1), color = Color.White)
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
private fun SettingsPanel(columns: Int, spacing: Int, onColumns: (Int) -> Unit, onSpacing: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text("WORKSPACE", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Grid columns", color = Color.White, modifier = Modifier.weight(1f))
                    Text("$columns", color = Accent, fontWeight = FontWeight.Bold)
                }
                Slider(value = columns.toFloat(), onValueChange = { onColumns(it.roundToInt().coerceIn(3, 6)) }, valueRange = 3f..6f, steps = 2)
                HorizontalDivider(color = Panel2)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Icon spacing", color = Color.White, modifier = Modifier.weight(1f))
                    Text("${spacing}dp", color = Accent, fontWeight = FontWeight.Bold)
                }
                Slider(value = spacing.toFloat(), onValueChange = { onSpacing(it.roundToInt().coerceIn(4, 28)) }, valueRange = 4f..28f, steps = 5)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("GAMEPLAY", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("Spider behaviour is not active in this foundation build.", color = Color.White, fontSize = 13.sp)
                Text("Adaptive theft, hunt recovery and spider progression will be added in later milestones.", color = Muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun BottomBar(tab: LauncherTab, onSelect: (LauncherTab) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().background(Color(0xFF10151D)).padding(horizontal = 22.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BottomItem("Home", Icons.Default.Home, tab == LauncherTab.HOME) { onSelect(LauncherTab.HOME) }
        BottomItem("Apps", Icons.Default.Apps, tab == LauncherTab.APPS) { onSelect(LauncherTab.APPS) }
        BottomItem("Settings", Icons.Default.Settings, tab == LauncherTab.SETTINGS) { onSelect(LauncherTab.SETTINGS) }
    }
}

@Composable
private fun BottomItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) Accent else Muted, modifier = Modifier.size(20.dp))
        Text(label, color = if (selected) Accent else Muted, fontSize = 9.sp)
    }
}

package com.spiderlauncher.gameplay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private enum class MotionPhase { ROAM, APPROACH, GRAB, CARRY, THROW, HIDE, ESCAPE, DONE }

private data class MovingSpider(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val angle: Float,
    val seed: Float,
    val scale: Float = 1f
)

private data class SpiderFrame(
    val spiders: List<MovingSpider> = emptyList(),
    val phase: MotionPhase = MotionPhase.ROAM,
    val iconX: Float = 0f,
    val iconY: Float = 0f,
    val showIcon: Boolean = false,
    val showSilk: Boolean = false,
    val time: Float = 0f
)

/**
 * Full-screen, foreground-only spider world.
 *
 * Spiders roam continuously while the launcher is visible. During a theft one
 * spider approaches the real app tile, grabs its icon, carries it on a silk
 * tether to a random screen location, throws it with bounce physics, then hides
 * and escapes. This overlay draws only; it never consumes taps or gestures.
 */
@Composable
fun SpiderWorldOverlay(
    modifier: Modifier = Modifier,
    enabled: Boolean,
    targetId: String?,
    targetBounds: Rect?,
    targetIcon: ImageBitmap?,
    onSpiderState: (SpiderState) -> Unit,
    onIconCarried: (Boolean) -> Unit,
    onTapStash: () -> Unit
) {
    var frame by remember { mutableStateOf(SpiderFrame()) }
    var viewport by remember { mutableStateOf(Size.Zero) }
    val density = LocalDensity.current.density

    LaunchedEffect(enabled, targetId, targetBounds, targetIcon, viewport) {
        if (!enabled) {
            frame = SpiderFrame()
            onSpiderState(SpiderState.REST)
            onIconCarried(false)
            return@LaunchedEffect
        }

        var width = viewport.width
        var height = viewport.height
        var lastNanos = 0L
        var phase = if (targetId != null && targetBounds != null) MotionPhase.APPROACH else MotionPhase.ROAM
        var phaseStarted = 0f
        var elapsedTotal = 0f
        var carried = false
        var iconX = 0f
        var iconY = 0f
        var iconVx = 0f
        var iconVy = 0f
        var bounceCount = 0
        var destination = Offset.Zero
        var lastReportedState = SpiderState.REST
        var lastReportedCarry = false
        val margin = 42f * density
        val spiderRadius = 22f * density
        val iconSize = 46f * density
        val random = Random(System.nanoTime())
        var spiders = emptyList<MovingSpider>()

        fun reportState(next: SpiderState) {
            if (next != lastReportedState) {
                lastReportedState = next
                onSpiderState(next)
            }
        }
        fun reportCarry(next: Boolean) {
            if (next != lastReportedCarry) {
                lastReportedCarry = next
                onIconCarried(next)
            }
        }
        fun randomPoint(): Offset = Offset(
            random.nextFloat() * max(1f, width - margin * 2f) + margin,
            random.nextFloat() * max(1f, height - margin * 2f) + margin
        )
        fun moveToward(spider: MovingSpider, point: Offset, speed: Float, dt: Float): MovingSpider {
            val dx = point.x - spider.x
            val dy = point.y - spider.y
            val d = hypot(dx, dy).coerceAtLeast(0.001f)
            val vx = dx / d * speed
            val vy = dy / d * speed
            val nx = spider.x + vx * dt
            val ny = spider.y + vy * dt
            return spider.copy(x = nx, y = ny, vx = vx, vy = vy, angle = Math.toDegrees(kotlin.math.atan2(vy, vx).toDouble()).toFloat())
        }

        while (isActive) {
            val nanos = withFrameNanos { it }
            val dt = if (lastNanos == 0L) 0f else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.04f)
            lastNanos = nanos
            elapsedTotal += dt
            width = viewport.width
            height = viewport.height
            val canvasWidth = width
            val canvasHeight = height

            if (canvasWidth <= 0f || canvasHeight <= 0f) {
                // Canvas size is obtained from the first draw callback below.
                frame = frame.copy(time = elapsedTotal)
                continue
            }

            if (spiders.isEmpty()) {
                spiders = (0 until 3).map { i ->
                    val p = randomPoint()
                    MovingSpider(p.x, p.y, random.nextFloat() * 90f - 45f, random.nextFloat() * 90f - 45f, random.nextFloat() * 360f, i * 1.7f, if (i == 0) 1f else 0.78f)
                }
            }

            val lead = spiders.first()
            val targetPoint = targetBounds?.let {
                Offset(it.center.x, (it.top + 35f * density).coerceAtMost(it.bottom))
            }

            when (phase) {
                MotionPhase.ROAM -> {
                    val roaming = spiders.map { spider ->
                        val t = elapsedTotal * 1.2f + spider.seed
                        var vx = spider.vx + sin(t * 1.7f) * 10f * dt
                        var vy = spider.vy + cos(t * 1.3f) * 10f * dt
                        val speed = hypot(vx, vy).coerceAtLeast(1f)
                        vx = vx / speed * 54f * density
                        vy = vy / speed * 54f * density
                        var x = spider.x + vx * dt
                        var y = spider.y + vy * dt
                        if (x < spiderRadius || x > width - spiderRadius) vx = -vx
                        if (y < spiderRadius || y > height - spiderRadius) vy = -vy
                        x = (spider.x + vx * dt).coerceIn(spiderRadius, max(spiderRadius, width - spiderRadius))
                        y = (spider.y + vy * dt).coerceIn(spiderRadius, max(spiderRadius, height - spiderRadius))
                        spider.copy(x = x, y = y, vx = vx, vy = vy, angle = Math.toDegrees(kotlin.math.atan2(vy.toDouble(), vx.toDouble())).toFloat())
                    }
                    spiders = roaming
                    reportState(SpiderState.REST)
                    if (targetId != null && targetPoint != null) {
                        phase = MotionPhase.APPROACH
                        phaseStarted = elapsedTotal
                        reportState(SpiderState.APPROACH)
                    }
                }
                MotionPhase.APPROACH -> {
                    if (targetPoint == null) {
                        phase = MotionPhase.ROAM
                    } else {
                        val next = moveToward(lead, targetPoint, 235f * density, dt)
                        spiders = listOf(next) + spiders.drop(1)
                        if (hypot(targetPoint.x - next.x, targetPoint.y - next.y) <= 28f * density) {
                            phase = MotionPhase.GRAB
                            phaseStarted = elapsedTotal
                            reportState(SpiderState.STEAL)
                        }
                    }
                }
                MotionPhase.GRAB -> {
                    val spider = lead.copy(
                        angle = lead.angle + sin(elapsedTotal * 28f) * 4f
                    )
                    spiders = listOf(spider) + spiders.drop(1)
                    if (elapsedTotal - phaseStarted >= 0.32f) {
                        carried = true
                        reportCarry(true)
                        iconX = targetPoint?.x ?: spider.x
                        iconY = targetPoint?.y ?: spider.y
                        destination = randomPoint()
                        phase = MotionPhase.CARRY
                        phaseStarted = elapsedTotal
                        reportState(SpiderState.HIDE)
                    }
                }
                MotionPhase.CARRY -> {
                    val next = moveToward(lead, destination, 205f * density, dt)
                    spiders = listOf(next) + spiders.drop(1)
                    val dx = next.x - (next.vx / hypot(next.vx, next.vy).coerceAtLeast(1f)) * (spiderRadius + iconSize * 0.55f)
                    val dy = next.y - (next.vy / hypot(next.vx, next.vy).coerceAtLeast(1f)) * (spiderRadius + iconSize * 0.55f)
                    val sway = sin(elapsedTotal * 8f) * 5f * density
                    iconX = dx - (next.vy / hypot(next.vx, next.vy).coerceAtLeast(1f)) * sway
                    iconY = dy + (next.vx / hypot(next.vx, next.vy).coerceAtLeast(1f)) * sway
                    if (hypot(destination.x - next.x, destination.y - next.y) <= 34f * density || elapsedTotal - phaseStarted > 4.8f) {
                        val speed = hypot(next.vx, next.vy).coerceAtLeast(1f)
                        iconVx = next.vx / speed * 265f * density
                        iconVy = next.vy / speed * 265f * density - 260f * density
                        bounceCount = 0
                        phase = MotionPhase.THROW
                        phaseStarted = elapsedTotal
                        reportState(SpiderState.HIDE)
                    }
                }
                MotionPhase.THROW -> {
                    iconVy += 900f * density * dt
                    iconX += iconVx * dt
                    iconY += iconVy * dt
                    val half = iconSize / 2f
                    if (iconX < half || iconX > width - half) {
                        iconX = iconX.coerceIn(half, width - half)
                        iconVx = -iconVx * 0.72f
                    }
                    val floor = height - half - 10f * density
                    if (iconY >= floor) {
                        iconY = floor
                        if (bounceCount < 3 && abs(iconVy) > 70f * density) {
                            iconVy = -abs(iconVy) * 0.50f
                            iconVx *= 0.75f
                            bounceCount++
                        } else {
                            iconVy = 0f
                            iconVx *= 0.88f
                        }
                    }
                    if (abs(iconVx) < 12f * density && iconVy == 0f && bounceCount >= 2 || elapsedTotal - phaseStarted > 3.2f) {
                        phase = MotionPhase.HIDE
                        phaseStarted = elapsedTotal
                    }
                }
                MotionPhase.HIDE -> {
                    if (elapsedTotal - phaseStarted >= 0.48f) {
                        phase = MotionPhase.ESCAPE
                        phaseStarted = elapsedTotal
                        reportState(SpiderState.ESCAPE)
                    }
                }
                MotionPhase.ESCAPE -> {
                    val escapeTarget = Offset(
                        if (lead.x < width / 2f) -spiderRadius * 2f else width + spiderRadius * 2f,
                        (lead.y + sin(elapsedTotal * 4f) * 25f * density).coerceIn(spiderRadius, height - spiderRadius)
                    )
                    val next = moveToward(lead, escapeTarget, 260f * density, dt)
                    spiders = listOf(next) + spiders.drop(1)
                    if (elapsedTotal - phaseStarted >= 0.85f) {
                        phase = MotionPhase.DONE
                        reportState(SpiderState.REST)
                    }
                }
                MotionPhase.DONE -> {
                    // Keep the other spiders roaming; the stolen icon is now in the stash.
                    val roaming = spiders.map { spider ->
                        val t = elapsedTotal + spider.seed
                        val vx = cos(t) * 40f * density
                        val vy = sin(t * 0.8f) * 40f * density
                        spider.copy(x = (spider.x + vx * dt).coerceIn(spiderRadius, width - spiderRadius), y = (spider.y + vy * dt).coerceIn(spiderRadius, height - spiderRadius), vx = vx, vy = vy)
                    }
                    spiders = roaming
                }
            }

            val visibleSpiders = if (phase == MotionPhase.DONE) spiders.drop(1) else spiders
            frame = SpiderFrame(
                spiders = visibleSpiders,
                phase = phase,
                iconX = iconX,
                iconY = iconY,
                showIcon = carried && phase in setOf(MotionPhase.CARRY, MotionPhase.THROW, MotionPhase.HIDE, MotionPhase.ESCAPE, MotionPhase.DONE),
                showSilk = carried && phase == MotionPhase.CARRY,
                time = elapsedTotal
            )
        }
    }

    Box(modifier = modifier) {
        Canvas(Modifier.fillMaxSize().onSizeChanged { viewport = Size(it.width.toFloat(), it.height.toFloat()) }) {
            drawSpiderWorld(frame, targetIcon, 46.dp.toPx())
        }
        if (frame.showIcon) {
            Box(
                Modifier.offset(
                    x = (frame.iconX / density - 23f).dp,
                    y = (frame.iconY / density - 23f).dp
                ).size(46.dp).clickable(onClick = onTapStash)
            )
        }
    }
}

private fun DrawScope.drawSpiderWorld(frame: SpiderFrame, targetIcon: ImageBitmap?, iconSize: Float) {
    frame.spiders.forEach { spider -> drawJumpingSpider(spider, frame.time, size.minDimension) }
    if (frame.showSilk && frame.spiders.isNotEmpty()) {
        val spider = frame.spiders.first()
        val path = Path().apply {
            moveTo(spider.x, spider.y)
            quadraticTo((spider.x + frame.iconX) / 2f, (spider.y + frame.iconY) / 2f + 8f, frame.iconX, frame.iconY)
        }
        drawPath(path, Color(0xDDE8F5F0), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.8f))
        drawPath(path, Color(0x6672D6B0), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4.2f))
    }
    if (frame.showIcon && targetIcon != null) {
        val topLeft = Offset(frame.iconX - iconSize / 2f, frame.iconY - iconSize / 2f)
        drawRoundRect(Color(0x88000000), topLeft = topLeft + Offset(1f, 4f), size = androidx.compose.ui.geometry.Size(iconSize, iconSize), cornerRadius = androidx.compose.ui.geometry.CornerRadius(11f))
        drawImage(targetIcon, dstOffset = IntOffset(topLeft.x.toInt(), topLeft.y.toInt()), dstSize = IntSize(iconSize.toInt(), iconSize.toInt()))
    }
}

private fun DrawScope.drawJumpingSpider(spider: MovingSpider, time: Float, minDimension: Float) {
    val scale = (minDimension / 420f).coerceIn(0.75f, 1.25f) * spider.scale
    val legMotion = sin(time * 17f + spider.seed)
    val body = Color(0xFF33251F)
    val legDark = Color(0xFF211A18)
    val legLight = Color(0xFFB77B56)
    rotate(spider.angle + 90f, pivot = Offset(spider.x, spider.y)) {
        val roots = listOf(-11f to -7f, -12f to -2f, -12f to 5f, -9f to 10f)
        roots.forEachIndexed { index, pair ->
            val (rx, ry) = pair
            for (side in listOf(-1f, 1f)) {
                val stride = legMotion * (if (index % 2 == 0) 1f else -1f) * 3.8f
                val root = Offset(spider.x + rx * scale, spider.y + ry * scale)
                val knee = Offset(spider.x + side * (17f + index * 2.1f + stride) * scale, spider.y + (ry + (index - 1.5f) * 7f) * scale)
                val toe = Offset(spider.x + side * (30f + index * 1.4f + stride * 1.4f) * scale, spider.y + (ry + (index - 1.5f) * 13f + cos(time * 17f + index) * 2.5f) * scale)
                drawLine(legDark, root, knee, 4.5f * scale, cap = StrokeCap.Round)
                drawLine(legLight, root, knee, 1.35f * scale, cap = StrokeCap.Round)
                drawLine(legDark, knee, toe, 3.7f * scale, cap = StrokeCap.Round)
                drawLine(Color(0xFF956448), knee, toe, 1.15f * scale, cap = StrokeCap.Round)
                drawCircle(Color(0xFFD2A17B), 1.8f * scale, knee)
            }
        }
        drawOval(Color(0xFF241A17), topLeft = Offset(spider.x - 15f * scale, spider.y - 1f * scale), size = androidx.compose.ui.geometry.Size(30f * scale, 25f * scale))
        drawOval(Color(0xFF89583F), topLeft = Offset(spider.x - 12f * scale, spider.y + 1f * scale), size = androidx.compose.ui.geometry.Size(24f * scale, 19f * scale))
        drawOval(Color(0xFF211917), topLeft = Offset(spider.x - 11f * scale, spider.y - 15f * scale), size = androidx.compose.ui.geometry.Size(22f * scale, 21f * scale))
        drawOval(Color(0xFFB87953), topLeft = Offset(spider.x - 9f * scale, spider.y - 13f * scale), size = androidx.compose.ui.geometry.Size(18f * scale, 16f * scale))
        // Large forward-facing principal eyes and smaller lateral eyes.
        drawCircle(Color(0xFF090909), 4.3f * scale, Offset(spider.x - 4.2f * scale, spider.y - 8f * scale))
        drawCircle(Color(0xFF090909), 4.3f * scale, Offset(spider.x + 4.2f * scale, spider.y - 8f * scale))
        drawCircle(Color.White, 1.2f * scale, Offset(spider.x - 5.2f * scale, spider.y - 9.1f * scale))
        drawCircle(Color.White, 1.2f * scale, Offset(spider.x + 3.2f * scale, spider.y - 9.1f * scale))
        drawCircle(Color(0xFF100D0C), 2.1f * scale, Offset(spider.x - 11f * scale, spider.y - 3f * scale))
        drawCircle(Color(0xFF100D0C), 2.1f * scale, Offset(spider.x + 11f * scale, spider.y - 3f * scale))
    }
}

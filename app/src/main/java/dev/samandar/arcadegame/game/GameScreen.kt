package dev.samandar.arcadegame.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.samandar.arcadegame.R
import kotlinx.coroutines.isActive
import kotlin.math.max
import kotlin.math.sin

private val Ink = Color(0xFF24180E)
private val Gold = Color(0xFFFFC746)
private val Danger = Color(0xFFFF6158)
private val BandDark = Color(0xFF352018)

private data class HudState(
    val hp: Int,
    val score: Int,
    val isGameOver: Boolean,
    val showHint: Boolean,
)

@Composable
fun GameScreen() {
    val engine = remember { GameEngine() }
    val density = LocalDensity.current.density
    val background = ImageBitmap.imageResource(R.drawable.game_background)
    val slingshot = ImageBitmap.imageResource(R.drawable.slingshot)
    val zombie = ImageBitmap.imageResource(R.drawable.zombie)

    // Observed only in Canvas' draw phase: frames redraw without recomposing the HUD tree.
    var renderPulse by remember { mutableLongStateOf(0L) }
    var hud by remember { mutableStateOf(HudState(100, 0, false, true)) }

    LaunchedEffect(engine) {
        var previousFrame = 0L
        while (isActive) {
            withFrameNanos { frameTime ->
                if (previousFrame != 0L) engine.update((frameTime - previousFrame) / 1_000_000_000f)
                previousFrame = frameTime
                renderPulse = frameTime
                val nextHud = HudState(
                    hp = engine.defenseHp,
                    score = engine.score,
                    isGameOver = engine.isGameOver,
                    showHint = engine.projectile == null && engine.aimPosition == null && !engine.isGameOver,
                )
                if (nextHud != hud) hud = nextHud
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF9DDCF7))) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(engine) {
                    detectDragGestures(
                        onDragStart = { point ->
                            if (engine.startAiming(Vec2(point.x, point.y))) renderPulse++
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            engine.updateAim(Vec2(change.position.x, change.position.y))
                            renderPulse++
                        },
                        onDragEnd = { engine.releaseAim(); renderPulse++ },
                        onDragCancel = { engine.cancelAim(); renderPulse++ },
                    )
                },
        ) {
            @Suppress("UNUSED_VARIABLE") val frame = renderPulse
            engine.resize(size.width, size.height, density)
            drawGame(engine, background, slingshot, zombie, renderPulse)
        }

        GameHud(hud)

        if (hud.showHint) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
                    .background(Color(0xB31C160F), RoundedCornerShape(20.dp))
                    .padding(horizontal = 18.dp, vertical = 7.dp),
            ) {
                Text(
                    text = "TOSHNI USHLANG  •  ORQAGA TORTING  •  OTING",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                )
            }
        }

        if (hud.isGameOver) {
            GameOverOverlay(hud.score) {
                engine.restart()
                hud = HudState(engine.defenseHp, engine.score, engine.isGameOver, true)
                renderPulse++
            }
        }
    }
}

@Composable
private fun GameHud(state: HudState) {
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        HudCard("BAZA", "${state.hp} HP", if (state.hp <= 30) Danger else Color(0xFF77E58C))
        HudCard("HISOB", state.score.toString().padStart(4, '0'), Gold)
    }
}

@Composable
private fun HudCard(eyebrow: String, value: String, accent: Color) {
    Row(
        modifier = Modifier.background(Color(0xD91B211E), RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.background(accent, RoundedCornerShape(6.dp)).padding(horizontal = 5.dp, vertical = 12.dp))
        Column(modifier = Modifier.padding(start = 10.dp)) {
            Text(eyebrow, color = Color.White.copy(alpha = 0.65f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text(value, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun GameOverOverlay(score: Int, onRestart: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(Color(0xC414100C)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("BAZA QULADI", color = Danger, fontSize = 15.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            Text("GAME OVER", color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.Black)
            Text("Natija: $score", color = Gold, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Button(
                onClick = onRestart,
                modifier = Modifier.padding(top = 18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Gold),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("QAYTA BOSHLASH", color = Ink, fontWeight = FontWeight.Black)
            }
        }
    }
}

private fun DrawScope.drawGame(
    engine: GameEngine,
    background: ImageBitmap,
    slingshot: ImageBitmap,
    zombieImage: ImageBitmap,
    frameNanos: Long,
) {
    drawCover(background)
    drawRect(Color(0x18000000), Offset(0f, engine.groundY), Size(size.width, size.height - engine.groundY))
    drawDefense(engine)
    engine.zombies.forEachIndexed { index, zombie -> drawZombie(engine, zombie, zombieImage, index, frameNanos) }
    drawTrajectory(engine)
    drawSlingshot(engine, slingshot)
}

private fun DrawScope.drawCover(image: ImageBitmap) {
    val scale = max(size.width / image.width, size.height / image.height)
    val sourceWidth = (size.width / scale).toInt().coerceAtMost(image.width)
    val sourceHeight = (size.height / scale).toInt().coerceAtMost(image.height)
    drawImage(
        image = image,
        srcOffset = IntOffset((image.width - sourceWidth) / 2, (image.height - sourceHeight) / 2),
        srcSize = IntSize(sourceWidth, sourceHeight),
        dstSize = IntSize(size.width.toInt(), size.height.toInt()),
        filterQuality = FilterQuality.Medium,
    )
}

private fun DrawScope.drawDefense(engine: GameEngine) {
    val d = engine.density
    val ground = engine.groundY
    drawOval(Color(0x55000000), Offset(4f * d, ground - 10f * d), Size(96f * d, 22f * d))
    val bunker = Path().apply {
        moveTo(8f * d, ground)
        lineTo(16f * d, ground - 82f * d)
        lineTo(52f * d, ground - 118f * d)
        lineTo(86f * d, ground - 82f * d)
        lineTo(96f * d, ground)
        close()
    }
    drawPath(bunker, Color(0xFF344B5F))
    drawPath(bunker, Color(0xFF172734), style = Stroke(4f * d, cap = StrokeCap.Round))
    drawRoundRect(Color(0xFF1C3142), Offset(27f * d, ground - 70f * d), Size(54f * d, 70f * d), CornerRadius(8f * d))
    drawCircle(Color(0xFF5FE1FF), 20f * d, Offset(54f * d, ground - 84f * d))
    drawCircle(Color.White.copy(alpha = 0.72f), 7f * d, Offset(48f * d, ground - 91f * d))
    drawCircle(Color(0x665FE1FF), 28f * d, Offset(54f * d, ground - 84f * d), style = Stroke(3f * d))
}

private fun DrawScope.drawTrajectory(engine: GameEngine) {
    val points = engine.trajectoryPoints()
    points.forEachIndexed { index, point ->
        val progress = index / points.size.coerceAtLeast(1).toFloat()
        val radius = (5.8f - progress * 2.6f) * engine.density
        drawCircle(Color(0x55000000), radius + 1.5f * engine.density, point.toOffset() + Offset(1f, 2f) * engine.density)
        drawCircle(Color.White.copy(alpha = 0.98f - progress * 0.35f), radius, point.toOffset())
        drawCircle(Gold.copy(alpha = 0.8f), radius * 0.36f, point.toOffset())
    }
}

private fun DrawScope.drawSlingshot(engine: GameEngine, image: ImageBitmap) {
    val d = engine.density
    val anchor = engine.slingAnchor.toOffset()
    val imageHeight = 224f * d
    val imageWidth = imageHeight * image.width / image.height
    val imageTop = engine.groundY - imageHeight
    val imageLeft = anchor.x - imageWidth * 0.5f
    val leftProng = Offset(anchor.x - 43f * d, imageTop + 24f * d)
    val rightProng = Offset(anchor.x + 43f * d, imageTop + 24f * d)
    val pouch = engine.aimPosition?.toOffset() ?: anchor

    drawOval(Color(0x55000000), Offset(imageLeft + 12f * d, engine.groundY - 11f * d), Size(imageWidth - 24f * d, 22f * d))
    if (engine.aimPosition != null) {
        drawLine(BandDark, leftProng, pouch, 7f * d, StrokeCap.Round)
        drawLine(Color(0xFF8D5134), leftProng, pouch, 2.2f * d, StrokeCap.Round)
    }
    drawImage(
        image = image,
        dstOffset = IntOffset(imageLeft.toInt(), imageTop.toInt()),
        dstSize = IntSize(imageWidth.toInt(), imageHeight.toInt()),
        filterQuality = FilterQuality.High,
    )
    if (engine.aimPosition != null) {
        drawLine(BandDark, rightProng, pouch, 7f * d, StrokeCap.Round)
        drawLine(Color(0xFFB86E43), rightProng, pouch, 2.2f * d, StrokeCap.Round)
        val power = engine.aimPosition!!.distanceTo(engine.slingAnchor) / engine.maxPull
        drawArc(
            color = Gold.copy(alpha = 0.9f),
            startAngle = 135f,
            sweepAngle = 270f * power,
            useCenter = false,
            topLeft = pouch - Offset(23f, 23f) * d,
            size = Size(46f * d, 46f * d),
            style = Stroke(3f * d, cap = StrokeCap.Round),
        )
    }
    val stonePosition = engine.aimPosition ?: engine.projectile?.position ?: engine.slingAnchor.takeUnless { engine.isGameOver }
    stonePosition?.let { stone ->
        drawCircle(Color(0x55000000), engine.projectileRadius + 2f * d, stone.toOffset() + Offset(2f, 3f) * d)
        drawCircle(Color(0xFF424952), engine.projectileRadius, stone.toOffset())
        drawCircle(Color(0xFF87909A), engine.projectileRadius * 0.42f, stone.toOffset() - Offset(4f, 5f) * d)
        drawCircle(Color.White.copy(alpha = 0.55f), engine.projectileRadius * 0.16f, stone.toOffset() - Offset(6f, 7f) * d)
    }
}

private fun DrawScope.drawZombie(
    engine: GameEngine,
    zombie: Zombie,
    image: ImageBitmap,
    index: Int,
    frameNanos: Long,
) {
    val d = engine.density
    val walkTime = frameNanos / 1_000_000_000f
    val walk = if (zombie.isAttacking) sin(walkTime * 11f + index) * 0.45f else sin(walkTime * 9f + index * 1.7f)
    val bob = if (zombie.isAttacking) 0f else -kotlin.math.abs(walk) * 3.2f * d
    val imageHeight = 148f * d
    val imageWidth = imageHeight * image.width / image.height
    val left = zombie.x - imageWidth * 0.48f
    val top = engine.groundY - imageHeight + bob

    drawOval(Color(0x55000000), Offset(zombie.x - 39f * d, engine.groundY - 8f * d), Size(78f * d, 18f * d))
    rotate(degrees = walk * 1.7f, pivot = Offset(zombie.x, engine.groundY)) {
        drawImage(
            image = image,
            dstOffset = IntOffset(left.toInt(), top.toInt()),
            dstSize = IntSize(imageWidth.toInt(), imageHeight.toInt()),
            alpha = if (zombie.hp < GameEngine.ZOMBIE_MAX_HP) 0.82f else 1f,
            filterQuality = FilterQuality.High,
        )
    }
    if (zombie.hp < GameEngine.ZOMBIE_MAX_HP) {
        val barWidth = 54f * d
        val barLeft = zombie.x - barWidth / 2f
        val barTop = top - 10f * d
        drawRoundRect(Color(0x990F1211), Offset(barLeft, barTop), Size(barWidth, 7f * d), CornerRadius(4f * d))
        drawRoundRect(Gold, Offset(barLeft + d, barTop + d), Size((barWidth - 2f * d) * zombie.hp / 100f, 5f * d), CornerRadius(3f * d))
    }
}

private fun Vec2.toOffset() = Offset(x, y)
private operator fun Offset.times(scale: Float) = Offset(x * scale, y * scale)

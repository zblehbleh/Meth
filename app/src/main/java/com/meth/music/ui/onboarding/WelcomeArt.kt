package com.meth.music.ui.onboarding

import android.graphics.BlurMaskFilter
import android.graphics.PathMeasure
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.meth.music.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** The welcome's one easing, the mock's `--smooth`. */
internal val WelcomeSmooth = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/** The mock's `--spring`: a small overshoot. */
internal val WelcomeSpring = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

/**
 * The METH logo's own shapes, read from `ic_logo` (one source; nothing copied), in the logo's
 * drawing units. The welcome frames them like the mock: x 115…895, y 175…835.
 */
private class LogoShape(val path: Path, val length: Float)

@Composable
private fun rememberLogoShapes(): List<LogoShape> {
    val vector = ImageVector.vectorResource(R.drawable.ic_logo)
    return remember(vector) {
        val out = mutableListOf<LogoShape>()
        fun collect(group: VectorGroup) {
            for (node in group) {
                when (node) {
                    is VectorGroup -> collect(node)
                    is VectorPath -> {
                        val path = node.pathData.toPath().apply { fillType = node.pathFillType }
                        val measure = PathMeasure(path.asAndroidPath(), false)
                        var length = 0f
                        do length = maxOf(length, measure.length) while (measure.nextContour())
                        out += LogoShape(path, length)
                    }
                }
            }
        }
        collect(vector.root)
        out
    }
}

private const val LOGO_X = 115f
private const val LOGO_Y = 175f
private const val LOGO_W = 780f
private const val LOGO_H = 660f

/**
 * The logo, drawn as the mock does it: a white line traces every shape ([draw] 0→1), the shapes
 * fill in as the line thins away ([fill] 0→1), and [glow] puts a soft white light behind it.
 * Light to run: the trace is a dash slid along each shape (no path cut every frame), and the glow
 * is blurred once into a picture and kept, not blurred again on each frame.
 */
@Composable
internal fun LogoMark(
    modifier: Modifier = Modifier,
    draw: Float = 1f,
    fill: Float = 1f,
    glow: Float = 0f,
    color: Color = Color.White,
) {
    val shapes = rememberLogoShapes()
    Spacer(
        modifier.drawWithCache {
            val unit = min(size.width / LOGO_W, size.height / LOGO_H)
            val dx = (size.width - LOGO_W * unit) / 2f
            val dy = (size.height - LOGO_H * unit) / 2f
            // The glow, made once for this size: the filled logo blurred (18 dp, the mock's
            // drop-shadow) into a picture with room around it for the light to spread.
            val glowPad = 18.dp.toPx() * 2
            val glowPicture by lazy {
                val width = (size.width + glowPad * 2).toInt().coerceAtLeast(1)
                val height = (size.height + glowPad * 2).toInt().coerceAtLeast(1)
                val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bitmap)
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = android.graphics.Color.argb((0.28f * 255).toInt(), 255, 255, 255)
                }
                canvas.translate(glowPad + dx, glowPad + dy)
                canvas.scale(unit, unit)
                canvas.translate(-LOGO_X, -LOGO_Y)
                // The blur is set in pixels, so it is drawn at pixel scale: undo the shape scale.
                paint.maskFilter = BlurMaskFilter(18.dp.toPx() / unit, BlurMaskFilter.Blur.NORMAL)
                shapes.forEach { canvas.drawPath(it.path.asAndroidPath(), paint) }
                bitmap.asImageBitmap()
            }
            onDrawBehind {
                if (glow > 0f) drawImage(glowPicture, Offset(-glowPad, -glowPad), alpha = glow)
                withTransform({
                    translate(dx, dy)
                    scale(unit, unit, Offset.Zero)
                    translate(-LOGO_X, -LOGO_Y)
                }) {
                    if (fill > 0f) shapes.forEach { drawPath(it.path, color.copy(alpha = color.alpha * fill)) }
                    val strokeWidth = 6f * (1f - fill)
                    if (draw > 0f && strokeWidth > 0.05f) {
                        shapes.forEach { shape ->
                            val length = shape.length
                            val effect = if (draw >= 1f) {
                                null
                            } else {
                                PathEffect.dashPathEffect(floatArrayOf(length, length), length * (1f - draw))
                            }
                            drawPath(shape.path, color, style = Stroke(width = strokeWidth, pathEffect = effect))
                        }
                    }
                }
            }
        },
    )
}

/**
 * The logo moment of the first and last page: it draws (0.25 s → 1.85 s), fills (from 1.55 s),
 * then beats with a soft glow and two rings rippling out. [beatAt] is when the beat starts;
 * [onBeat] runs then (the first page shows its buttons and the video at that moment).
 */
@Composable
internal fun DrawnLogo(
    logoWidth: Dp,
    logoHeight: Dp,
    ringSize: Dp,
    beatAt: Long,
    modifier: Modifier = Modifier,
    onBeat: () -> Unit = {},
) {
    val draw = remember { Animatable(0f) }
    val fill = remember { Animatable(0f) }
    var beating by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        launch {
            delay(250)
            draw.animateTo(1f, tween(1600, easing = WelcomeSmooth))
        }
        launch {
            delay(1550)
            fill.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
        }
        delay(beatAt)
        beating = true
        onBeat()
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        if (beating) {
            val rings = rememberInfiniteTransition(label = "rings")
            repeat(2) { index ->
                val progress by rings.animateFloat(
                    0f, 1f,
                    infiniteRepeatable(
                        tween(1800, easing = WelcomeSmooth),
                        RepeatMode.Restart,
                        StartOffset(index * 900),
                    ),
                    label = "ring$index",
                )
                Box(
                    Modifier
                        .size(ringSize)
                        .graphicsLayer {
                            val scale = 0.7f + 1.6f * progress
                            scaleX = scale
                            scaleY = scale
                            alpha = 0.4f * (1f - progress)
                        }
                        .border(1.5.dp, Color.White, CircleShape),
                )
            }
        }
        val beat = rememberInfiniteTransition(label = "beat")
        val pulse by beat.animateFloat(
            1f, 1f,
            infiniteRepeatable(
                keyframes {
                    durationMillis = 900
                    1f at 0 using FastOutSlowInEasing
                    1.07f at 108 using FastOutSlowInEasing
                    0.99f at 270 using FastOutSlowInEasing
                },
            ),
            label = "pulse",
        )
        LogoMark(
            draw = draw.value,
            fill = fill.value,
            glow = if (beating) 1f else 0f,
            modifier = Modifier
                .size(logoWidth, logoHeight)
                .graphicsLayer {
                    val scale = if (beating) pulse else 1f
                    scaleX = scale
                    scaleY = scale
                },
        )
    }
}

/** One confetti piece; positions and sizes in dp, speeds in dp per 60 Hz frame. */
private class Piece(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val w: Float,
    val h: Float,
    var r: Float,
    val vr: Float,
    val color: Color,
)

private val ConfettiColors = listOf(
    Color(0xFFFFFFFF), Color(0xFFE5E5EA), Color(0xFFC7C7CC), Color(0xFF8E8E93), Color(0xFFFA2D48),
)

/**
 * The burst from "Take me home": 140 pieces thrown up from [origin] (the button's top middle, in
 * px), spread over [spread] px, falling and flipping for 150 frames. Starts each time [burst] grows.
 */
@Composable
internal fun Confetti(burst: Int, origin: Offset, spread: Float, modifier: Modifier = Modifier) {
    if (burst == 0) return
    var frame by remember(burst) { mutableIntStateOf(0) }
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val pieces = remember(burst) {
        val px = Offset(origin.x / density, origin.y / density)
        val wide = spread / density
        List(140) {
            val angle = -Math.PI.toFloat() / 2 + (Random.nextFloat() - 0.5f) * 1.9f
            val speed = 9f + Random.nextFloat() * 13f
            Piece(
                x = px.x + (Random.nextFloat() - 0.5f) * wide * 1.4f,
                y = px.y,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed,
                w = 4f + Random.nextFloat() * 5f,
                h = 2.5f + Random.nextFloat() * 3.5f,
                r = Random.nextFloat() * 6f,
                vr = (Random.nextFloat() - 0.5f) * 0.4f,
                color = ConfettiColors.random(),
            )
        }
    }
    LaunchedEffect(burst) {
        var last = 0L
        while (frame < 150) {
            withFrameNanos { now ->
                if (last == 0L) last = now
                // Steps at 60 Hz whatever the screen's rate, like the mock's frames.
                val steps = ((now - last) / 16_666_667L).toInt()
                if (steps > 0) last += steps * 16_666_667L
                repeat(steps.coerceAtMost(4)) {
                    pieces.forEach {
                        it.vy += 0.45f
                        it.vx *= 0.985f
                        it.vy *= 0.985f
                        it.x += it.vx
                        it.y += it.vy
                        it.r += it.vr
                    }
                    frame++
                }
            }
        }
    }
    if (frame >= 150) return
    Canvas(modifier) {
        val f = frame
        pieces.forEach { p ->
            val cx = p.x * density
            val cy = p.y * density
            withTransform({
                translate(cx, cy)
                rotate(Math.toDegrees(p.r.toDouble()).toFloat(), Offset.Zero)
                scale(1f, cos(f * 0.12f + p.r), Offset.Zero)
            }) {
                val w = p.w * density
                val h = p.h * density
                drawRect(p.color, Offset(-w / 2, -h / 2), Size(w, h))
            }
        }
    }
}

/** The film grain over the video: a 120 px noise tile at 5 %, nudged four times a second. */
@Composable
internal fun Grain(modifier: Modifier = Modifier) {
    val tile = remember { noiseTile() }
    val brush = remember(tile) { ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated)) }
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(125)
            step = (step + 1) % 4
        }
    }
    Canvas(modifier) {
        val shift = when (step) {
            1 -> Offset(0.03f, -0.02f)
            2 -> Offset(-0.02f, 0.03f)
            3 -> Offset(0.02f, 0.02f)
            else -> Offset.Zero
        }
        translate(shift.x * size.width, shift.y * size.height) {
            drawRect(brush, topLeft = Offset(-size.width, -size.height), size = Size(size.width * 3, size.height * 3), alpha = 0.05f)
        }
    }
}

private fun noiseTile(): ImageBitmap {
    val side = 120
    val pixels = IntArray(side * side) {
        val v = Random.nextInt(256)
        android.graphics.Color.argb(255, v, v, v)
    }
    return android.graphics.Bitmap.createBitmap(pixels, side, side, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** The mock's yellow "tick": a light tap, and a stronger double one for "success". */
internal fun View.welcomeTick(success: Boolean = false) {
    val kind = when {
        !success -> HapticFeedbackConstants.KEYBOARD_TAP
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> HapticFeedbackConstants.CONFIRM
        else -> HapticFeedbackConstants.LONG_PRESS
    }
    performHapticFeedback(kind)
}

/** A small iPhone-style battery for the phone frame's status bar, 75 % full. */
@Composable
internal fun FrameBattery(modifier: Modifier = Modifier) {
    Canvas(modifier.size(width = 22.dp, height = 11.dp)) {
        val bodyWidth = size.width - 2.dp.toPx()
        val corner = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
        drawRoundRect(
            Color.White.copy(alpha = 0.45f),
            size = Size(bodyWidth, size.height),
            cornerRadius = corner,
            style = Stroke(1.dp.toPx()),
        )
        val inset = 2.dp.toPx()
        drawRoundRect(
            Color.White,
            topLeft = Offset(inset, inset),
            size = Size((bodyWidth - inset * 2) * 0.75f, size.height - inset * 2),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.5.dp.toPx()),
        )
        drawRoundRect(
            Color.White.copy(alpha = 0.45f),
            topLeft = Offset(bodyWidth + 0.5.dp.toPx(), size.height * 0.32f),
            size = Size(1.5.dp.toPx(), size.height * 0.36f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.dp.toPx()),
        )
    }
}

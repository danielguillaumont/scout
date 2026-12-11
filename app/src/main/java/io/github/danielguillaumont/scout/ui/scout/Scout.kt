package io.github.danielguillaumont.scout.ui.scout

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.danielguillaumont.scout.R
import io.github.danielguillaumont.scout.ui.theme.Motion
import io.github.danielguillaumont.scout.ui.theme.ScoutTheme

/** Scout's poses from BRAND.md section 3. */
enum class ScoutPose(val descriptionRes: Int) {
    SIT(R.string.pose_sit),
    SNIFF(R.string.pose_sniff),
    GROWL(R.string.pose_growl),
    TILT(R.string.pose_tilt),
    WAG(R.string.pose_wag),
    POINT(R.string.pose_point),
    PROUD(R.string.pose_proud),
    ALERT(R.string.pose_alert),
    NAP(R.string.pose_nap),
    COMFORT(R.string.pose_comfort),
}

private enum class Eyes { OPEN, HAPPY, CLOSED, SOFT, FOCUSED }
private enum class Mouth { SMILE, OPEN, GROWL, SNIFF, FLAT }

/** Target values for one pose. Floats animate between poses; enums switch at the midpoint. */
private data class Look(
    val earLeft: Float = 0f,
    val earRight: Float = 0f,
    val headTilt: Float = 0f,
    val headDrop: Float = 0f,
    val headShiftX: Float = 0f,
    val brows: Float = 0f,
    val tailBase: Float = 0f,
    val wagAmp: Float = 6f,
    val wagSpeed: Int = 1400,
    val eyes: Eyes = Eyes.OPEN,
    val mouth: Mouth = Mouth.SMILE,
    val hackles: Float = 0f,
    val pawLift: Float = 0f,
    val sparkle: Float = 0f,
    val sniffPuffs: Boolean = false,
)

private fun lookFor(pose: ScoutPose) = when (pose) {
    ScoutPose.SIT -> Look()
    ScoutPose.SNIFF -> Look(headDrop = 9f, headTilt = 0f, earLeft = 8f, eyes = Eyes.FOCUSED, mouth = Mouth.SNIFF, wagAmp = 4f, sniffPuffs = true)
    ScoutPose.GROWL -> Look(earLeft = -28f, earRight = -30f, brows = 1f, headDrop = 4f, eyes = Eyes.FOCUSED, mouth = Mouth.GROWL, tailBase = -25f, wagAmp = 0f, hackles = 1f)
    ScoutPose.TILT -> Look(headTilt = -16f, earRight = 10f, earLeft = -6f, eyes = Eyes.OPEN, mouth = Mouth.FLAT, wagAmp = 3f, wagSpeed = 2200)
    ScoutPose.WAG -> Look(earLeft = 10f, eyes = Eyes.HAPPY, mouth = Mouth.OPEN, wagAmp = 24f, wagSpeed = 360, tailBase = 10f)
    ScoutPose.POINT -> Look(headShiftX = 7f, headTilt = 6f, earRight = 8f, eyes = Eyes.FOCUSED, mouth = Mouth.FLAT, pawLift = 1f, tailBase = -45f, wagAmp = 0f)
    ScoutPose.PROUD -> Look(headDrop = -4f, eyes = Eyes.HAPPY, mouth = Mouth.SMILE, sparkle = 1f, wagAmp = 14f, wagSpeed = 600)
    ScoutPose.ALERT -> Look(earLeft = -14f, earRight = 6f, headDrop = -3f, eyes = Eyes.OPEN, mouth = Mouth.FLAT, wagAmp = 0f, tailBase = -20f)
    ScoutPose.NAP -> Look(headDrop = 16f, headTilt = 10f, earLeft = 14f, earRight = 18f, eyes = Eyes.CLOSED, mouth = Mouth.FLAT, wagAmp = 0f, tailBase = 40f)
    ScoutPose.COMFORT -> Look(headDrop = 11f, headTilt = 6f, earLeft = 12f, earRight = 14f, eyes = Eyes.SOFT, mouth = Mouth.SMILE, wagAmp = 2f, wagSpeed = 2600, tailBase = 25f)
}

/**
 * Scout, drawn from simple shapes so every part can animate. The drawing space is 120 x 120
 * units and scales to whatever size the caller gives.
 */
@Composable
fun Scout(pose: ScoutPose, modifier: Modifier = Modifier, animate: Boolean = true) {
    val context = LocalContext.current
    val reduce = remember { Motion.reduceMotion(context) } || !animate
    val target = lookFor(pose)
    val dur = if (reduce) 0 else Motion.POSE_MS * 2
    val spec = tween<Float>(dur, easing = FastOutSlowInEasing)

    val earLeft by animateFloatAsState(target.earLeft, spec, label = "earL")
    val earRight by animateFloatAsState(target.earRight, spec, label = "earR")
    val tilt by animateFloatAsState(target.headTilt, spec, label = "tilt")
    val drop by animateFloatAsState(target.headDrop, spec, label = "drop")
    val shiftX by animateFloatAsState(target.headShiftX, spec, label = "shift")
    val brows by animateFloatAsState(target.brows, spec, label = "brows")
    val tailBase by animateFloatAsState(target.tailBase, spec, label = "tail")
    val wagAmp by animateFloatAsState(target.wagAmp, spec, label = "wagAmp")
    val hackles by animateFloatAsState(target.hackles, spec, label = "hackles")
    val paw by animateFloatAsState(target.pawLift, spec, label = "paw")
    val sparkle by animateFloatAsState(target.sparkle, spec, label = "sparkle")

    val loops = rememberInfiniteTransition(label = "scout-loops")
    val wag by loops.animateFloat(
        initialValue = -1f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(target.wagSpeed, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "wag",
    )
    val blink by loops.animateFloat(
        initialValue = 0f, targetValue = 0f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = 4200
                0f at 0
                0f at 3900
                1f at 4000
                0f at 4150
            },
        ),
        label = "blink",
    )
    val sniffBob by loops.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Restart),
        label = "sniff",
    )

    val colors = ScoutTheme.colors
    val description = stringResource(pose.descriptionRes)

    Canvas(
        modifier
            .aspectRatio(1f)
            .semantics { contentDescription = description },
    ) {
        val u = size.minDimension / 120f
        scale(u, u, pivot = Offset.Zero) {
            drawScout(
                colors = colors,
                look = target,
                earLeft = earLeft,
                earRight = earRight,
                tilt = tilt,
                drop = drop + if (target.sniffPuffs && !reduce) sniffBob * 1.5f else 0f,
                shiftX = shiftX + if (target.sniffPuffs && !reduce) (sniffBob - 0.5f) * 4f else 0f,
                brows = brows,
                tail = tailBase + if (reduce) 0f else wag * wagAmp,
                blink = if (reduce || target.eyes != Eyes.OPEN) 0f else blink,
                hackles = hackles,
                paw = paw,
                sparkle = sparkle,
                sniffPhase = if (reduce) -1f else sniffBob,
            )
        }
    }
}

private fun DrawScope.drawScout(
    colors: io.github.danielguillaumont.scout.ui.theme.ScoutColors,
    look: Look,
    earLeft: Float,
    earRight: Float,
    tilt: Float,
    drop: Float,
    shiftX: Float,
    brows: Float,
    tail: Float,
    blink: Float,
    hackles: Float,
    paw: Float,
    sparkle: Float,
    sniffPhase: Float,
) {
    val fur = colors.furTan
    val patch = colors.patchBrown
    val muzzle = colors.muzzle
    val ink = colors.ink

    // Tail (behind the body)
    rotate(tail, pivot = Offset(84f, 100f)) {
        val p = Path().apply {
            moveTo(84f, 100f)
            quadraticTo(104f, 96f, 104f, 76f)
        }
        drawPath(p, fur, style = Stroke(width = 9f, cap = StrokeCap.Round))
        drawCircle(patch, radius = 4.6f, center = Offset(104f, 76f))
    }

    // Body and chest
    drawOval(fur, topLeft = Offset(30f, 70f), size = Size(60f, 48f))
    drawOval(muzzle, topLeft = Offset(45f, 80f), size = Size(30f, 32f))

    // Paws (the left one lifts when pointing)
    drawOval(fur, topLeft = Offset(40f, 108f - paw * 10f), size = Size(16f, 10f))
    drawOval(fur, topLeft = Offset(64f, 108f), size = Size(16f, 10f))
    drawOval(muzzle, topLeft = Offset(43f, 111f - paw * 10f), size = Size(10f, 6f))
    drawOval(muzzle, topLeft = Offset(67f, 111f), size = Size(10f, 6f))

    // Collar and tag
    drawRoundRect(colors.collar, topLeft = Offset(40f, 70f), size = Size(40f, 7f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.5f))
    drawCircle(colors.tagGold, radius = 5f, center = Offset(60f, 81f))
    if (sparkle > 0f) {
        val s = 5f * sparkle
        val c = Offset(68f, 76f)
        drawLine(colors.tagGold, Offset(c.x - s, c.y), Offset(c.x + s, c.y), strokeWidth = 1.6f, cap = StrokeCap.Round)
        drawLine(colors.tagGold, Offset(c.x, c.y - s), Offset(c.x, c.y + s), strokeWidth = 1.6f, cap = StrokeCap.Round)
    }

    // Head group
    translate(left = shiftX, top = drop) {
        rotate(tilt, pivot = Offset(60f, 70f)) {
            // Hackles (spiky fur behind the head when growling)
            if (hackles > 0f) {
                val h = Path().apply {
                    moveTo(34f, 40f)
                    lineTo(30f - 4f * hackles, 32f)
                    lineTo(38f, 30f)
                    lineTo(36f, 22f - 4f * hackles)
                    lineTo(44f, 24f)
                    lineTo(46f, 16f - 3f * hackles)
                    lineTo(52f, 22f)
                    close()
                }
                drawPath(h, patch)
            }

            // Floppy left ear (behind head)
            rotate(20f + earLeft, pivot = Offset(41f, 26f)) {
                drawOval(patch, topLeft = Offset(28f, 24f), size = Size(17f, 34f))
            }
            // Perky right ear
            rotate(earRight, pivot = Offset(80f, 34f)) {
                val ear = Path().apply {
                    moveTo(70f, 30f)
                    lineTo(86f, 6f)
                    lineTo(91f, 38f)
                    close()
                }
                drawPath(ear, fur)
                val tip = Path().apply {
                    moveTo(82f, 12f)
                    lineTo(86f, 6f)
                    lineTo(87.5f, 15f)
                    close()
                }
                drawPath(tip, patch)
            }

            // Head
            drawCircle(fur, radius = 28f, center = Offset(60f, 48f))
            // Eye patch (the signature)
            drawOval(patch, topLeft = Offset(37f, 34f), size = Size(21f, 19f))
            // Muzzle and nose
            drawOval(muzzle, topLeft = Offset(46f, 50f), size = Size(28f, 21f))
            drawOval(ink, topLeft = Offset(55f, 51.5f), size = Size(10f, 7f))

            drawEyes(look.eyes, ink, muzzle, blink)

            if (brows > 0f) {
                drawLine(ink, Offset(40f, 33f), Offset(53f, 33f + 5f * brows), strokeWidth = 2.6f, cap = StrokeCap.Round)
                drawLine(ink, Offset(80f, 33f), Offset(67f, 33f + 5f * brows), strokeWidth = 2.6f, cap = StrokeCap.Round)
            }

            drawMouth(look.mouth, ink, colors.tongue)

            if (look.sniffPuffs && sniffPhase >= 0f) {
                val a = 1f - sniffPhase
                drawCircle(ink.copy(alpha = 0.25f * a), radius = 2f + 2f * sniffPhase, center = Offset(50f - 8f * sniffPhase, 62f + 6f * sniffPhase))
                drawCircle(ink.copy(alpha = 0.25f * a), radius = 1.5f + 2f * sniffPhase, center = Offset(70f + 8f * sniffPhase, 62f + 6f * sniffPhase))
            }
        }
    }
}

private fun DrawScope.drawEyes(eyes: Eyes, ink: Color, @Suppress("UNUSED_PARAMETER") muzzle: Color, blink: Float) {
    val left = Offset(48f, 44f)
    val right = Offset(72f, 44f)
    val stroke = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (eyes) {
        Eyes.OPEN, Eyes.FOCUSED -> {
            if (blink > 0.5f) {
                drawLine(ink, Offset(left.x - 3.5f, left.y), Offset(left.x + 3.5f, left.y), strokeWidth = 2.4f, cap = StrokeCap.Round)
                drawLine(ink, Offset(right.x - 3.5f, right.y), Offset(right.x + 3.5f, right.y), strokeWidth = 2.4f, cap = StrokeCap.Round)
            } else {
                val r = if (eyes == Eyes.FOCUSED) 3.2f else 3.8f
                drawCircle(ink, radius = r, center = left)
                drawCircle(ink, radius = r, center = right)
                drawCircle(Color.White, radius = 1.1f, center = Offset(left.x + 1.2f, left.y - 1.2f))
                drawCircle(Color.White, radius = 1.1f, center = Offset(right.x + 1.2f, right.y - 1.2f))
            }
        }
        Eyes.HAPPY -> {
            for (c in listOf(left, right)) {
                val p = Path().apply {
                    moveTo(c.x - 4f, c.y + 1.5f)
                    quadraticTo(c.x, c.y - 4.5f, c.x + 4f, c.y + 1.5f)
                }
                drawPath(p, ink, style = stroke)
            }
        }
        Eyes.CLOSED -> {
            for (c in listOf(left, right)) {
                val p = Path().apply {
                    moveTo(c.x - 4f, c.y)
                    quadraticTo(c.x, c.y + 3.5f, c.x + 4f, c.y)
                }
                drawPath(p, ink, style = stroke)
            }
        }
        Eyes.SOFT -> {
            // Gentle, half-closed eyes: a pupil with a soft lid arc above it.
            for (c in listOf(left, right)) {
                drawCircle(ink, radius = 3f, center = Offset(c.x, c.y + 1.2f))
                val lid = Path().apply {
                    moveTo(c.x - 4.4f, c.y)
                    quadraticTo(c.x, c.y - 3.2f, c.x + 4.4f, c.y)
                }
                drawPath(lid, ink, style = stroke)
            }
        }
    }
}

private fun DrawScope.drawMouth(mouth: Mouth, ink: Color, tongue: Color) {
    val stroke = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (mouth) {
        Mouth.SMILE -> {
            val p = Path().apply {
                moveTo(53f, 63f)
                quadraticTo(60f, 69f, 67f, 63f)
            }
            drawPath(p, ink, style = stroke)
        }
        Mouth.OPEN -> {
            val p = Path().apply {
                moveTo(52f, 62f)
                quadraticTo(60f, 74f, 68f, 62f)
                close()
            }
            drawPath(p, ink)
            drawOval(tongue, topLeft = Offset(56f, 65f), size = Size(8f, 8f))
        }
        Mouth.GROWL -> {
            val p = Path().apply {
                moveTo(51f, 66f)
                lineTo(54f, 63f)
                lineTo(57f, 66f)
                lineTo(60f, 63f)
                lineTo(63f, 66f)
                lineTo(66f, 63f)
                lineTo(69f, 66f)
            }
            drawPath(p, ink, style = stroke)
        }
        Mouth.SNIFF -> drawCircle(ink, radius = 1.8f, center = Offset(60f, 65f))
        Mouth.FLAT -> drawLine(ink, Offset(55f, 64.5f), Offset(65f, 64.5f), strokeWidth = 2.2f, cap = StrokeCap.Round)
    }
}

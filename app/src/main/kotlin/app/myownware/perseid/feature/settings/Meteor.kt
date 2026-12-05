package app.myownware.perseid.feature.settings

import android.provider.Settings
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.sqrt

/** Where a meteor is, in fractions of the strip, and how visible it is. */
internal data class Meteor(
    val x: Float,
    val y: Float,
    val alpha: Float,
)

/** The shower repeats every few seconds; each meteor crosses the strip once per cycle from a varying start. */
internal fun meteorAt(
    timeMs: Long,
    index: Int,
): Meteor? {
    val local = timeMs + index * METEOR_GAP_MS
    val cycle = local / METEOR_CYCLE_MS
    return meteorFlight((local % METEOR_CYCLE_MS) / METEOR_FLIGHT_MS.toFloat(), startOf(cycle * METEORS + index))
}

/** One meteor at [progress] of its flight, from 0 to 1, starting at [startX]; null outside its flight. */
internal fun meteorFlight(
    progress: Float,
    startX: Float,
): Meteor? {
    if (progress < 0f || progress >= 1f) return null
    val travel = 1f - (1f - progress) * (1f - progress)
    val alpha = if (progress < FADE_FROM) 1f else (1f - progress) / (1f - FADE_FROM)
    return Meteor(startX - DRIFT * travel, START_Y + FALL * travel, alpha)
}

private fun startOf(seed: Long): Float {
    val mixed = (seed * HASH_MULTIPLIER) ushr HASH_SHIFT and HASH_MASK
    return MIN_START + (1f - MIN_START) * mixed / HASH_MASK.toFloat()
}

@Composable
internal fun MeteorShower(
    bursts: Int,
    tail: Color,
    head: Color,
    modifier: Modifier = Modifier,
) {
    val resolver = LocalContext.current.contentResolver
    val moving = remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
    val now by produceState(STILL_TIME_MS, moving) {
        if (!moving) return@produceState
        while (true) withInfiniteAnimationFrameMillis { value = it }
    }
    var burstAt by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(bursts) {
        if (bursts > 0) burstAt = withFrameMillis { it }
    }
    Canvas(modifier) {
        val meteors =
            if (moving) {
                val burst = burstAt?.let { meteorFlight((now - it) / METEOR_FLIGHT_MS.toFloat(), BURST_X) }
                List(METEORS) { meteorAt(now, it) } + burst
            } else {
                List(METEORS) { meteorFlight(STILL_PROGRESS, startOf(it.toLong())) }
            }
        meteors.filterNotNull().forEach { drawMeteor(it, tail, head) }
    }
}

private fun DrawScope.drawMeteor(
    meteor: Meteor,
    tail: Color,
    head: Color,
) {
    val tip = Offset(meteor.x * size.width, meteor.y * size.height)
    val length = sqrt(DRIFT * DRIFT * size.width * size.width + FALL * FALL * size.height * size.height)
    val back = Offset(DRIFT * size.width, -FALL * size.height) / length * TAIL.toPx()
    val stroke = STROKE.toPx()
    // The tail fades in steps toward its end.
    repeat(TAIL_STEPS) { step ->
        val near = step / TAIL_STEPS.toFloat()
        val far = (step + 1) / TAIL_STEPS.toFloat()
        val alpha = TAIL_ALPHA * (1f - near) * (1f - near) * meteor.alpha
        drawLine(tail.copy(alpha = alpha), tip + back * near, tip + back * far, stroke, StrokeCap.Round)
    }
    drawCircle(head.copy(alpha = meteor.alpha), stroke, tip)
}

private const val METEORS = 3
private const val METEOR_CYCLE_MS = 5_200L
private const val METEOR_GAP_MS = 1_900L
private const val METEOR_FLIGHT_MS = 1_100L
private const val FADE_FROM = 0.7f
private const val DRIFT = 0.3f
private const val FALL = 1.15f
private const val START_Y = -0.1f
private const val MIN_START = 0.3f
private const val BURST_X = 0.62f
private const val STILL_PROGRESS = 0.45f
private const val STILL_TIME_MS = 0L
private const val HASH_MULTIPLIER = 2_654_435_761L
private const val HASH_SHIFT = 8
private const val HASH_MASK = 0xFFFFL
private const val TAIL_STEPS = 4
private const val TAIL_ALPHA = 0.7f
private val TAIL = 44.dp
private val STROKE = 2.dp

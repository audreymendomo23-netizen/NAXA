package cm.naxa.app

import android.animation.ValueAnimator
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Projects Material's Float arithmetic back to an exact whole-number detent. */
internal fun nearestMotionDetent(value: Float, minimum: Int, maximum: Int): Int =
    value.roundToInt().coerceIn(minimum, maximum)

@Composable
internal fun VelocityTiltSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) = NaxaTiltedDetent(
    value, 1..50, "$value km", enabled, modifier, label = "Rayon de livraison", onValueChange = onValueChange
)

/** Decorative value bubble; native Slider still owns all input and range semantics. */
@Composable
internal fun NaxaTiltedDetent(
    value: Int,
    detents: IntRange,
    valueLabel: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    label: String,
    onValueChange: (Int) -> Unit,
) {
    val min = detents.first
    val max = detents.last
    require(max > min)
    var angle by remember { mutableFloatStateOf(0f) }
    var lastMove by remember { mutableLongStateOf(0L) }
    val motion = ValueAnimator.areAnimatorsEnabled()
    val smoothed by animateFloatAsState(if (motion) angle else 0f, spring(dampingRatio = .76f, stiffness = 540f), label = "inclinaisonRayon")
    LaunchedEffect(lastMove, enabled) {
        if (!enabled) angle = 0f
        else if (lastMove != 0L) {
            delay(115)
            angle = 0f
        }
    }
    Column(modifier.fillMaxWidth().pointerInput(enabled, motion) {
        if (enabled && motion) awaitPointerEventScope {
            while (true) {
                val point = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.pressed && it.previousPressed }
                if (point == null) {
                    angle = 0f
                } else {
                    val dt = (point.uptimeMillis - point.previousUptimeMillis).coerceAtLeast(8L).toFloat()
                    val velocityDp = (point.position.x - point.previousPosition.x) / density / dt
                    val instant = (velocityDp * 24f).coerceIn(-25f, 25f)
                    angle = (angle * .65f + instant * .35f).coerceIn(-25f, 25f)
                    lastMove = point.uptimeMillis
                }
            }
        }
    }) {
        val bubbleColor = MaterialTheme.colorScheme.inverseSurface
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val width = minOf(maxWidth, if (valueLabel.length <= 6) 64.dp else 100.dp)
            val available = (maxWidth - width).coerceAtLeast(0.dp)
            val fraction = (value.coerceIn(min, max) - min).toFloat() / (max - min)
            Box(Modifier.offset(x = available * fraction).size(width, 34.dp)
                .clearAndSetSemantics {}
                .graphicsLayer {
                    rotationZ = if (motion) smoothed else 0f
                    transformOrigin = TransformOrigin(.5f, 1f)
                }, contentAlignment = Alignment.TopCenter) {
                Surface(color = bubbleColor, shape = MaterialTheme.shapes.small) {
                    Text(valueLabel, Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.inverseOnSurface, style = MaterialTheme.typography.labelMedium)
                }
                Canvas(Modifier.align(Alignment.BottomCenter).size(10.dp, 7.dp)) {
                    drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2, size.height); close() }, bubbleColor)
                }
            }
        }
        val range = min.toFloat()..max.toFloat()
        val steps = max - min - 1
        // Export label, range and action as one node. Preserve Material's
        // physical thumb, gestures and keyboard handling in the child.
        Box(Modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = label
            progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), range, steps)
            if (!enabled) disabled()
            setProgress { target ->
                val selected = nearestMotionDetent(target, min, max)
                if (!enabled || selected == value) false else {
                    onValueChange(selected)
                    true
                }
            }
        }) {
            Slider(
                value = value.toFloat(),
                onValueChange = { onValueChange(nearestMotionDetent(it, min, max)) },
                valueRange = range, steps = steps, enabled = enabled,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

package cm.naxa.app

import android.animation.ValueAnimator
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** Only the painted indicator moves. Tab bounds and native selection stay stable. */
@Composable
internal fun NaxaBinarySegmentedControl(
    secondSelected: Boolean,
    firstLabel: String,
    secondLabel: String,
    onSelect: (Boolean) -> Unit
) {
    val target = if (secondSelected) 1f else 0f
    val motion = ValueAnimator.areAnimatorsEnabled()
    val start = animateFloatAsState(target, tween(
        durationMillis = if (!motion) 0 else if (secondSelected) 270 else 200,
        delayMillis = if (motion && secondSelected) 50 else 0,
        easing = FastOutSlowInEasing
    ), label = "binarySegmentStart")
    val end = animateFloatAsState(target, tween(
        durationMillis = if (!motion) 0 else if (secondSelected) 200 else 270,
        delayMillis = if (motion && !secondSelected) 50 else 0,
        easing = FastOutSlowInEasing
    ), label = "binarySegmentEnd")
    val indicator = MaterialTheme.colorScheme.surface
    val shadow = MaterialTheme.colorScheme.scrim.copy(alpha = 0.08f)
    Row(
        Modifier.fillMaxWidth().selectableGroup().clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(3.dp)
            .drawBehind {
                val half = size.width / 2f
                val logicalLeft = half * start.value
                val logicalRight = half * (1f + end.value)
                val x = if (layoutDirection == LayoutDirection.Rtl) size.width - logicalRight else logicalLeft
                val pill = Size((logicalRight - logicalLeft).coerceAtLeast(0f), size.height)
                val corners = CornerRadius(size.height / 2f)
                drawRoundRect(shadow, Offset(x, 1.dp.toPx()), pill, corners)
                drawRoundRect(indicator, Offset(x, 0f), pill, corners)
            }
    ) {
        listOf(false to firstLabel, true to secondLabel).forEach { (unread, label) ->
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(CircleShape)
                    .selectable(selected = secondSelected == unread, role = Role.Tab, onClick = { onSelect(unread) })
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

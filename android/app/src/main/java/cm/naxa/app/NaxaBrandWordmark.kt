package cm.naxa.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun NaxaBrandWordmark() {
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
            pulse.animateTo(1.045f, tween(380))
            pulse.animateTo(1f, tween(380))
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.background(Color(0xFF07372D), RoundedCornerShape(13.dp)).padding(horizontal = 12.dp, vertical = 7.dp).semantics(mergeDescendants = true) { contentDescription = "NAXA+" }) {
        Image(painterResource(R.drawable.naxa_brand_word), contentDescription = null,
            modifier = Modifier.size(81.dp, 25.dp), colorFilter = ColorFilter.tint(Color(0xFFFFD600)))
        Image(painterResource(R.drawable.naxa_brand_plus), contentDescription = null, modifier = Modifier.size(20.dp, 25.dp).graphicsLayer { scaleX = pulse.value; scaleY = pulse.value },
            colorFilter = ColorFilter.tint(Color(0xFF4AE692)))
    }
}

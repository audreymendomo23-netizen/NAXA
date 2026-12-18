package cm.naxa.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun AccountBanner(image:Int, title:String) {
    val base=MaterialTheme.colorScheme.surface
    Box(Modifier.fillMaxWidth().heightIn(min=166.dp).clip(RoundedCornerShape(28.dp))) {
        val photo=editorialPhoto(image)
        val ready=if(photo is BitmapPainter) Modifier.testTag("account_banner_ready") else Modifier
        Image(photo,null,Modifier.matchParentSize().then(ready),contentScale=ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to base.copy(alpha=0f),
            .48f to base.copy(alpha=.13f),.82f to base.copy(alpha=.96f),1f to base)))
        Text(title,Modifier.align(Alignment.BottomStart).padding(horizontal=12.dp,vertical=8.dp).semantics { heading() },
            style=MaterialTheme.typography.headlineMedium,color=MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
internal fun AccountHeading(title:String, icon:ImageVector, detail:String="") {
    Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth().padding(vertical=8.dp),
        horizontalArrangement=Arrangement.spacedBy(14.dp)) {
        Surface(color=MaterialTheme.colorScheme.primaryContainer,shape=RoundedCornerShape(18.dp)) {
            Icon(icon,null,Modifier.size(52.dp).padding(12.dp),tint=MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Column(Modifier.weight(1f)) {
            if(detail.isNotBlank()) Text(detail,color=NaxaGreen,style=MaterialTheme.typography.labelLarge)
            Text(title,Modifier.semantics{ heading() },style=MaterialTheme.typography.headlineSmall)
        }
    }
}

@Composable
internal fun AccountStages(position:Int, total:Int) {
    Row(Modifier.fillMaxWidth().semantics { stateDescription="Étape $position sur $total" },
        horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        repeat(total) { i ->
            val color by animateColorAsState(if (i < position) NaxaGreen else MaterialTheme.colorScheme.outlineVariant,
                tween(200),label="Étape")
            Spacer(Modifier.weight(1f).height(5.dp).background(color,CircleShape))
        }
    }
}

@Composable
internal fun AccountOtp(code:String,busy:Boolean,failed:Boolean,change:(String)->Unit) {
    val haptic=LocalHapticFeedback.current
    val motion=android.animation.ValueAnimator.areAnimatorsEnabled()
    val verifying = busy && code.length == 6 && motion
    val collapse by animateFloatAsState(if (verifying) 1f else 0f,tween(280),label="Vérification")
    val turn = remember { Animatable(0f) }
    LaunchedEffect(verifying) {
        if (verifying) turn.animateTo(1f,tween(860,easing=FastOutSlowInEasing))
        else turn.snapTo(0f)
    }
    BasicTextField(value=code,onValueChange={ input ->
        val clean=input.filter { it in '0'..'9' }.take(6)
        if(clean.length!=code.length) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        change(clean)
    },enabled=!busy,modifier=Modifier.fillMaxWidth().semantics {
        contentDescription="Code de vérification"
        stateDescription=if(busy)"Vérification en cours" else "${code.length} chiffres sur 6"
        if(failed) error("Échec de la vérification du code")
        password()
    },singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.NumberPassword),
        visualTransformation=PasswordVisualTransformation(),decorationBox={ inner ->
            BoxWithConstraints(Modifier.fillMaxWidth().height(92.dp),contentAlignment=Alignment.Center) {
                Box(Modifier.fillMaxWidth().alpha(0f)) { inner() }
                val slot = maxWidth / 6
                repeat(6) { index ->
                    val entered=index<code.length
                    val edge by animateColorAsState(when {
                        failed -> MaterialTheme.colorScheme.error
                        index==code.length || entered -> NaxaGreen
                        else -> MaterialTheme.colorScheme.outlineVariant
                    },tween(140), label="Saisie")
                    val scale by animateFloatAsState(if(entered)1f else .95f,spring(.8f),label="Chiffre")
                    Box(Modifier.width((slot-5.dp).coerceIn(10.dp,56.dp)).height(58.dp)
                        .graphicsLayer {
                            val phase=turn.value
                            val theta=phase*2.5f*kotlin.math.PI.toFloat()+index*1.0471976f
                            val radius=(31f-12f*phase).dp.toPx()
                            val progress=collapse
                            translationX=slot.toPx()*(index-2.5f)*(1f-progress)+radius*cos(theta)*progress
                            translationY=radius*sin(theta)*progress
                            scaleX=scale*(1f-progress*.68f)
                            scaleY=scaleX
                        }
                        .background(if(entered) MaterialTheme.colorScheme.primaryContainer else NaxaCard,RoundedCornerShape(16.dp))
                        .border(if(index==code.length)2.dp else 1.dp,edge,RoundedCornerShape(16.dp)),contentAlignment=Alignment.Center){
                        if(entered) Spacer(Modifier.size(11.dp).background(NaxaInk,CircleShape))
                        else if(index==code.length) Spacer(Modifier.width(2.dp).height(21.dp).background(NaxaGreen))
                    }
                }
            }
        })
}

@Composable
internal fun AccountResult() {
    val haptic=LocalHapticFeedback.current
    val scale=remember { Animatable(.7f) }
    LaunchedEffect(Unit) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        scale.animateTo(1f,spring(.8f,Spring.StiffnessMediumLow))
    }
    Box(Modifier.fillMaxWidth().padding(vertical=16.dp),contentAlignment=Alignment.Center) {
        Icon(Icons.Rounded.CheckCircle,"Opération réussie",Modifier.size(84.dp)
            .graphicsLayer { scaleX=scale.value;scaleY=scale.value },tint=NaxaGreen)
    }
}

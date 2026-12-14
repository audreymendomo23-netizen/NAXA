package cm.naxa.app

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

/** Editorial photographs describe the service, never a specific offer. */
@Composable internal fun ServiceStrip(open:(Market)->Unit) {
    val haptic=LocalHapticFeedback.current
    val scroll=rememberScrollState()
    val width=(LocalConfiguration.current.screenWidthDp*.62f).coerceIn(182f,284f).dp
    Row(Modifier.fillMaxWidth().horizontalScroll(scroll),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
        listOf(Market.DUTY,Market.EXAMS,Market.HOME,Market.BABY,Market.PARA,Market.HISTORY).forEachIndexed { index, market ->
            val (photo,icon)=when(market) {
                Market.DUTY -> R.drawable.naxa_duty to Icons.Rounded.LocalPharmacy
                Market.EXAMS -> R.drawable.naxa_record to Icons.Rounded.Science
                Market.HOME -> R.drawable.naxa_welcome to Icons.Rounded.Home
                Market.BABY -> R.drawable.naxa_cart to Icons.Rounded.ChildCare
                Market.PARA -> R.drawable.naxa_market to Icons.Rounded.Spa
                Market.HISTORY -> R.drawable.naxa_orders to Icons.Rounded.ReceiptLong
            }
            val motion=android.animation.ValueAnimator.areAnimatorsEnabled()
            Surface(onClick={
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                open(market)
            },shape=RoundedCornerShape(26.dp),modifier=Modifier.width(width)) {
                Box {
                    Image(painterResource(photo),null,Modifier.matchParentSize().graphicsLayer {
                        if(motion) {
                            scaleX=1.16f
                            scaleY=1.16f
                            translationX=((scroll.value-index*(size.width+14.dp.toPx()))*.07f)
                                .coerceIn(-size.width*.075f,size.width*.075f)
                        }
                    },contentScale=ContentScale.Crop)
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(
                        Color.Transparent,Color(0x55021910),Color(0xFF021910)))))
                    Column(Modifier.padding(16.dp)) {
                        Icon(icon,null,Modifier.background(NaxaPalette.white,CircleShape).padding(8.dp),tint=NaxaPalette.forest)
                        Spacer(Modifier.height(64.dp))
                        Text(market.label,color=Color.White,style=MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }
    }
}

@Composable internal fun DecisionMark(verified:Boolean) {
    val progress = remember(verified) { Animatable(if(verified && android.animation.ValueAnimator.areAnimatorsEnabled()) 0f else 1f) }
    LaunchedEffect(verified) { if(verified) progress.animateTo(1f,tween(340)) }
    if (!verified) Icon(Icons.Rounded.Schedule,null)
    else {
        val ink=LocalContentColor.current
        Canvas(Modifier.size(28.dp)) {
            val f=progress.value
            val w=size.minDimension
            drawArc(ink,-90f,360f*(f*1.6f).coerceAtMost(1f),false,
                topLeft=Offset(w*.06f,w*.06f),size=androidx.compose.ui.geometry.Size(w*.88f,w*.88f),
                style=Stroke(w*.08f,cap=StrokeCap.Round))
            fun segment(a:Offset,b:Offset,t:Float) {
                if(t>0) drawLine(ink,a,a+(b-a)*t.coerceAtMost(1f),w*.09f,StrokeCap.Round)
            }
            val mid=Offset(w*.44f,w*.65f)
            segment(Offset(w*.27f,w*.49f),mid,(f-.4f)*5)
            segment(mid,Offset(w*.74f,w*.34f),(f-.6f)*2.5f)
        }
    }
}

@Composable internal fun ReadingSummary(read:Int,total:Int) {
    if(total<=0 || read !in 0..total) return
    val fill by animateFloatAsState(read.toFloat()/total,tween(280),label="Lecture")
    Row(Modifier.fillMaxWidth().padding(vertical=12.dp).semantics(mergeDescendants=true){},
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(18.dp)) {
        Box(contentAlignment=Alignment.Center) {
            CircularProgressIndicator(progress={fill},modifier=Modifier.size(64.dp).clearAndSetSemantics {},
                color=NaxaGreen,trackColor=MaterialTheme.colorScheme.outlineVariant,strokeWidth=6.dp)
            Icon(Icons.Rounded.Drafts,null,tint=NaxaGreen)
        }
        Column {
            Text(if(read==total)"Tout est lu" else if(total-read==1)"1 message à lire" else "${total-read} messages à lire",
                style=MaterialTheme.typography.titleLarge)
            Text("$read sur $total lus",color=NaxaMuted,style=MaterialTheme.typography.bodyMedium)
        }
    }
}

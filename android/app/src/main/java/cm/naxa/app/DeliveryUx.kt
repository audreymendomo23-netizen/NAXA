package cm.naxa.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import java.util.Locale

// Only advance on an explicit courier mission state. Never infer an arrival from a GPS fix.
internal fun deliveryMilestone(status:String?):Int? = when(status) {
    "available" -> 0
    "accepted" -> 1
    "picked_up" -> 2
    "arrived" -> 3
    "delivered" -> 4
    else -> null
}

@Composable
internal fun MissionMilestones(status:String?,label:String) {
    val scheme=MaterialTheme.colorScheme
    val step=deliveryMilestone(status)
    val problem=status=="failed" || status=="cancelled"
    val colour=when {
        problem -> scheme.error
        step==null -> scheme.onSurfaceVariant
        else -> scheme.primary
    }
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants=true) {
        liveRegion=LiveRegionMode.Polite
    },verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            Icon(when {
                problem -> Icons.Rounded.ErrorOutline
                status=="delivered" -> Icons.Rounded.CheckCircle
                step==null || step==0 -> Icons.Rounded.Schedule
                else -> Icons.Rounded.LocalShipping
            },null,tint=colour)
            AnimatedContent(label,modifier=Modifier.weight(1f),label="État de la course") {
                Text(it,style=MaterialTheme.typography.titleMedium,color=colour)
            }
            if(step!=null) Text("${step+1} / 5",style=MaterialTheme.typography.labelLarge,color=scheme.onSurfaceVariant)
        }
        if(step!=null) {
            val position=animateFloatAsState(step.toFloat(),tween(300),label="Étape de livraison")
            Canvas(Modifier.fillMaxWidth().height(20.dp)) {
                val inset=10.dp.toPx()
                val stride=(size.width-2*inset)/4
                val active=position.value.coerceIn(0f,4f)
                fun node(i:Float)=Offset(inset+stride*i,center.y)
                drawLine(scheme.outlineVariant,node(0f),node(4f),3.dp.toPx())
                drawLine(colour,node(0f),node(active),3.dp.toPx())
                for(i in 0..4) drawCircle(if(i<=active) colour else scheme.outline,4.dp.toPx(),node(i.toFloat()))
                drawCircle(colour.copy(alpha=.18f),inset,node(active))
                drawCircle(colour,7.dp.toPx(),node(active))
                drawCircle(scheme.surface,3.dp.toPx(),node(active))
            }
        }
    }
}

@Composable
internal fun DeliveryHistoryLine(title:String,time:String,current:Boolean,last:Boolean) {
    val colour=if(current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).semantics(mergeDescendants=true) {},
        horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        Canvas(Modifier.width(18.dp).fillMaxHeight()) {
            val mark=Offset(center.x,10.dp.toPx())
            if(!current) drawLine(colour.copy(alpha=.45f),Offset(center.x,0f),mark,2.dp.toPx())
            if(!last) drawLine(colour.copy(alpha=.45f),mark,Offset(center.x,size.height),2.dp.toPx())
            if(current) drawCircle(colour.copy(alpha=.18f),9.dp.toPx(),mark)
            drawCircle(colour,5.dp.toPx(),mark)
        }
        Column(Modifier.weight(1f).padding(bottom=12.dp)) {
            Text(title,style=MaterialTheme.typography.titleSmall)
            Text(time,style=MaterialTheme.typography.bodySmall,color=NaxaMuted)
        }
    }
}

internal fun acceptancePercent(total:Long?,rate:Double?):Double? =
    rate?.takeIf { total!=null && total>0 && it.isFinite() && it in 0.0..100.0 }

@Composable
internal fun CourierAcceptance(total:Long?,rate:Double?) {
    val pct=acceptancePercent(total,rate)
    val text=pct?.let { java.text.NumberFormat.getNumberInstance(Locale.FRANCE).format(it)+" %" } ?: "—"
    val scheme=MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(18.dp)) {
        if (pct!=null) {
            val fill=remember { androidx.compose.animation.core.Animatable(0f) }
            LaunchedEffect(pct) { fill.animateTo(pct.toFloat()/100,tween(380)) }
            Canvas(Modifier.size(78.dp)) {
                val style=Stroke(width=8.dp.toPx(),cap=StrokeCap.Round)
                val inset=Offset(style.width,style.width)
                val bounds=androidx.compose.ui.geometry.Size(size.width-2*inset.x,size.height-2*inset.y)
                drawArc(scheme.outlineVariant,-90f,360f,false,inset,bounds,style=style)
                drawArc(scheme.primary,-90f,360f*fill.value,false,inset,bounds,style=style)
            }
        }
        Column(Modifier.weight(1f)) {
            Text("Missions acceptées",style=MaterialTheme.typography.bodyMedium)
            Text(text,style=MaterialTheme.typography.headlineMedium)
            Text("Missions au total · ${total ?: "—"}",style=MaterialTheme.typography.bodyMedium)
        }
    }
}

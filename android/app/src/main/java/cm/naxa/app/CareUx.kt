package cm.naxa.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

/** Editorial scene, never used in a product or a pharmacy identity slot. */
@Composable
internal fun CareHero(photo:Int, title:String, eyebrow:String, offset:()->Int={0}) {
    val height = (LocalConfiguration.current.screenHeightDp * .31f).coerceIn(146f,310f)
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))) {
        Image(painterResource(photo),null,Modifier.matchParentSize().graphicsLayer {
            translationY = (offset()*.26f).coerceIn(0f,size.height*.06f)
            scaleX = 1.13f
            scaleY = 1.13f
        }, contentScale=ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(
            Color.Transparent,Color(0x5F021E12),Color(0xFF061E13)))))
        Column(Modifier.fillMaxWidth().heightIn(min=height.dp).padding(20.dp),
            verticalArrangement=Arrangement.Bottom) {
            Surface(color=MaterialTheme.colorScheme.tertiary,contentColor=MaterialTheme.colorScheme.onTertiary,shape=CircleShape) {
                Text(eyebrow,Modifier.padding(horizontal=12.dp,vertical=5.dp),style=MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(6.dp))
            Text(title,Modifier.semantics { heading() },color=Color.White,style=MaterialTheme.typography.headlineMedium)
        }
    }
}

@Composable
internal fun CareNotice(text:String,icon:ImageVector=Icons.Rounded.Info) {
    if(text.isEmpty()) return
    Surface(shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surfaceVariant,
        modifier=Modifier.fillMaxWidth().semantics(mergeDescendants=true) { liveRegion=LiveRegionMode.Polite }) {
        Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Icon(icon,null,tint=NaxaGreen)
            Text(text,color=NaxaInk,style=MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun CareTrend(points:List<Float>, low:Float, high:Float, unit:String) {
    if(points.isEmpty()) { WorkEmpty("Aucune mesure"); return }
    if(points.size==1) { Text("${points.first()} $unit",style=MaterialTheme.typography.headlineMedium); return }
    val color=MaterialTheme.colorScheme.primary
    val progress=remember(points) { Animatable(0f) }
    LaunchedEffect(progress) { progress.animateTo(1f,tween(380)) }
    var choice by remember(points) { mutableIntStateOf(points.lastIndex) }
    Surface(shape=RoundedCornerShape(22.dp),color=NaxaCard) {
        Column(Modifier.padding(16.dp)) {
            Text("Mesure ${choice+1} sur ${points.size}",style=MaterialTheme.typography.labelLarge)
            Text("${points[choice]} $unit",Modifier.semantics {liveRegion=LiveRegionMode.Polite},
                style=MaterialTheme.typography.headlineMedium)
            Canvas(Modifier.fillMaxWidth().height(104.dp).padding(8.dp)) {
                fun point(i:Int)=Offset(size.width*i/(points.size-1),
                    size.height * (if(high==low) .5f else (high-points[i])/(high-low)))
                val path=Path().apply {
                    moveTo(0f,size.height)
                    points.indices.forEach { val p=point(it); lineTo(p.x,p.y) }
                    lineTo(size.width,size.height)
                    close()
                }
                clipRect(right=size.width*progress.value) {
                    drawPath(path,Brush.verticalGradient(listOf(color.copy(alpha=.28f),Color.Transparent)))
                    for(i in 1 until points.size) drawLine(color,point(i-1),point(i),3.dp.toPx(),StrokeCap.Round)
                }
                drawCircle(color,6.dp.toPx(),point(choice))
                drawCircle(Color.White,3.dp.toPx(),point(choice))
            }
            NaxaTiltedDetent(
                value = choice,
                detents = points.indices,
                valueLabel = "${points[choice]} $unit",
                enabled = true,
                label = "Explorer les mesures, de la plus ancienne à la plus récente",
                onValueChange = { choice = it }
            )
        }
    }
}

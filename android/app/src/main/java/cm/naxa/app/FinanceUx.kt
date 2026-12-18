package cm.naxa.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale

@Composable
private fun reveal():State<Float> {
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { show=true }
    return animateFloatAsState(if(show) 1f else 0f,tween(360),label="Apparition des données")
}

@Composable
internal fun FinanceTotals(title:String, amount:String, caption:String) {
    val colors=MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(colors.primaryContainer,colors.surfaceContainer)),
        MaterialTheme.shapes.extraLarge).padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)) {
            Box(Modifier.size(width=24.dp,height=6.dp).background(NaxaPalette.sun,MaterialTheme.shapes.large))
            Text(title,style=MaterialTheme.typography.labelLarge,color=colors.onPrimaryContainer)
        }
        // Only one value may be visible, including while updating the amount.
        Text(amount,Modifier.animateContentSize(),
            style=if(amount.length>15) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,color=NaxaInk)
        if(caption.isNotBlank()) Text(caption,style=MaterialTheme.typography.bodyMedium,color=NaxaInk)
    }
}

@Composable
internal fun FinanceStockPulse(s:AdminDashboardSummary) {
    val value=s.stockProgressPercent?.takeIf { it in 0..100 }
    val fill by reveal()
    val green=NaxaGreen
    val bg=MaterialTheme.colorScheme.primaryContainer
    val fontScale=LocalDensity.current.fontScale
    Surface(Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.extraLarge,color=NaxaCard) {
        Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text("Actualisation des stocks",style=MaterialTheme.typography.titleLarge)
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(15.dp)) {
                if(value!=null && fontScale<1.45f) {
                    Box(Modifier.size(104.dp),contentAlignment=Alignment.Center) {
                        Canvas(Modifier.fillMaxSize().padding(6.dp)) {
                            val pen=androidx.compose.ui.graphics.drawscope.Stroke(9.dp.toPx(),cap=StrokeCap.Round)
                            drawArc(bg,-90f,360f,false,style=pen)
                            if(value>0) drawArc(green,-90f,3.6f*value*fill,false,style=pen)
                        }
                        Text("$value %",style=MaterialTheme.typography.titleMedium)
                    }
                }
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    if(value==null) Text("Taux indisponible",style=MaterialTheme.typography.labelLarge)
                    else if(fontScale>=1.45f) Text("$value %",style=MaterialTheme.typography.titleLarge)
                    Text("${s.stockTimestamped ?: "—"} horodatés",style=MaterialTheme.typography.titleMedium)
                    Text("${s.stockNeedsUpdate ?: "—"} sans date de stock",style=MaterialTheme.typography.bodyMedium)
                }
            }
            Text(s.lastStockUpdate?.let { "Dernière mise à jour · $it" } ?: "Date de mise à jour indisponible",
                style=MaterialTheme.typography.bodySmall,color=NaxaMuted)
        }
    }
}

@Composable
internal fun FinanceRow(title:String,value:String,detail:String?=null) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants=true){}.padding(vertical=10.dp)) {
        if(LocalDensity.current.fontScale>1.35f || value.length>14) {
            Text(title,style=MaterialTheme.typography.bodyMedium)
            Text(value,style=MaterialTheme.typography.titleLarge)
        } else {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                Text(title,Modifier.weight(1f),style=MaterialTheme.typography.bodyLarge)
                Text(value,style=MaterialTheme.typography.titleMedium)
            }
        }
        detail?.let { Text(it,color=NaxaMuted,style=MaterialTheme.typography.bodySmall) }
    }
    HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
}

@Composable
internal fun FinanceSeries(series:List<JSONObject>) {
    val counts=remember(series) { series.map { it.pilotValue("reservations").toLongOrNull()?.takeIf { n -> n>=0 } } }
    val peak=counts.filterNotNull().maxOrNull()?.coerceAtLeast(1L) ?: 1L
    val dates=remember(series) { series.map { it.pilotValue("jour") } }
    var selected by remember(series){ mutableIntStateOf(series.lastIndex) }
    val amount=counts[selected]?.let { NumberFormat.getIntegerInstance(Locale.FRANCE).format(it) } ?: "Indisponible"
    val fill by reveal()
    val haptic=LocalHapticFeedback.current
    val ink=NaxaGreen
    val neutral=NaxaMuted
    val scroll=rememberScrollState()
    LaunchedEffect(selected,scroll.maxValue) {
        val cap=scroll.maxValue
        if(cap!=Int.MAX_VALUE && cap>0) {
            val point=((selected+0.5f)/counts.size*(cap+scroll.viewportSize)).toInt()
            if(point !in scroll.value..(scroll.value+scroll.viewportSize)) {
                scroll.animateScrollTo((point-scroll.viewportSize/2).coerceIn(0,cap),tween(180))
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(vertical=10.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        Text("Réservations quotidiennes",style=MaterialTheme.typography.titleMedium)
        AnimatedContent(dates[selected]+" · "+amount,label="Détail de la journée") { label ->
            Text(label,style=MaterialTheme.typography.titleLarge,modifier=Modifier.semantics { liveRegion=LiveRegionMode.Polite })
        }
        // Reuse a single canvas even for 365 days. No placeholder values for unavailable dates.
        val width=(counts.size*13).coerceAtLeast(1)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val plotWidth=maxOf(maxWidth,width.dp)
            Row(Modifier.horizontalScroll(scroll)) {
                Canvas(Modifier.width(plotWidth).height(92.dp).financeBarInput(counts.size) { index ->
                    if(selected!=index) {
                        selected=index
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }) {
                    val span=size.width/counts.size
                    val thickness=(span*0.58f).coerceAtMost(14.dp.toPx())
                    counts.forEachIndexed { index,count ->
                        val x=(index+0.5f)*span
                        if(index==selected) drawLine(ink.copy(alpha=.14f),Offset(x,0f),Offset(x,size.height),span)
                        if(count!=null && count>0) {
                            val top=size.height*(1f-fill*(count.toFloat()/peak))
                            drawLine(if(index==selected) ink else neutral,Offset(x,size.height),Offset(x,top),thickness)
                        } else if(count==null) drawCircle(neutral,2.dp.toPx(),Offset(x,size.height-4.dp.toPx()))
                    }
                }
            }
        }
        if(counts.any { it==null }) Text("Point gris · donnée indisponible",style=MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
            IconButton({ selected=(selected-1).coerceAtLeast(0) },enabled=selected>0) { Icon(Icons.Rounded.ChevronLeft,"Jour précédent") }
            Text("Jour ${selected+1} sur ${counts.size}",style=MaterialTheme.typography.labelLarge)
            IconButton({ selected=(selected+1).coerceAtMost(counts.lastIndex) },enabled=selected<counts.lastIndex) { Icon(Icons.Rounded.ChevronRight,"Jour suivant") }
        }
    }
}

@Composable
internal fun FinanceActions(entries:List<Pair<String,ImageVector>>, onClick:(Int)->Unit) {
    val haptic=LocalHapticFeedback.current
    val fontScale=LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns=when {
            maxWidth<320.dp || fontScale>1.3f -> 1
            maxWidth>640.dp -> 3
            else -> 2
        }
        Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
            entries.chunked(columns).forEachIndexed { i,row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    row.forEachIndexed { j,(title,image) ->
                        Surface(onClick={
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClick(i*columns+j)
                        },modifier=Modifier.weight(1f).fillMaxHeight(),color=NaxaCard,shape=MaterialTheme.shapes.large) {
                            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                                Icon(image,null,tint=NaxaGreen)
                                Text(title,style=MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                    repeat(columns-row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
internal fun FinanceStatus(label:String,verified:Boolean=false) {
    val colors=MaterialTheme.colorScheme
    Surface(color=if(verified) colors.primaryContainer else NaxaAmber,
        contentColor=if(verified) colors.onPrimaryContainer else NaxaOnAmber,shape=MaterialTheme.shapes.medium) {
        Row(Modifier.fillMaxWidth().animateContentSize().padding(16.dp).semantics(mergeDescendants=true){
            liveRegion=LiveRegionMode.Polite
        },verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            DecisionMark(verified)
            Text(label,style=MaterialTheme.typography.titleMedium)
        }
    }
}

private fun Modifier.financeBarInput(count:Int, select:(Int)->Unit) = pointerInput(count,select) {
    detectTapGestures { p ->
        if(size.width>0 && count>0) select((p.x/size.width*count).toInt().coerceIn(0,count-1))
    }
}

@Composable
internal fun FinanceProvider(channel:String,label:String) {
    Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        val badge=when(channel){
            "mtn_momo" -> androidx.compose.ui.graphics.Color(0xFFFFCB05)
            "orange_money" -> androidx.compose.ui.graphics.Color(0xFFFF7900)
            else -> MaterialTheme.colorScheme.outline
        }
        Box(Modifier.size(14.dp).background(badge,MaterialTheme.shapes.extraSmall))
        Text(label,style=MaterialTheme.typography.labelLarge)
    }
}

@Composable
internal fun NetworkAlerts(promoters: String, pharmacies: String) {
    @Composable fun Indicator(title: String, count: String, note: String, modifier: Modifier, icon: ImageVector) {
        Surface(modifier,shape=MaterialTheme.shapes.large,color=NaxaCard) {
            Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                Icon(icon,null,tint=NaxaGreen)
                Text(title,style=MaterialTheme.typography.titleSmall)
                Text(count,style=MaterialTheme.typography.headlineSmall)
                Text(note,style=MaterialTheme.typography.bodySmall,color=NaxaMuted)
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val paired=maxWidth>=330.dp && LocalDensity.current.fontScale<=1.2f
        if(paired) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                Indicator("Échéances promoteurs",promoters,"Impayés ou échéances dépassées",Modifier.weight(1f).fillMaxHeight(),Icons.Rounded.Schedule)
                Indicator("Pharmacies indisponibles",pharmacies,"Inactives ou masquées",Modifier.weight(1f).fillMaxHeight(),Icons.Rounded.LocalPharmacy)
            }
        } else {
            Column {
                FinanceRow("Échéances promoteurs",promoters,"Impayés ou échéances dépassées")
                FinanceRow("Pharmacies indisponibles",pharmacies,"Inactives ou masquées")
            }
        }
    }
}

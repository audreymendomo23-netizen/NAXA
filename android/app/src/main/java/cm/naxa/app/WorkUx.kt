package cm.naxa.app

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val douala = ZoneId.of("Africa/Douala")
private val momentFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm")
private val dayFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy")

internal fun workDate(raw:String) = runCatching {
    if (raw.length == 10) LocalDate.parse(raw).format(dayFormat)
    else java.time.OffsetDateTime.parse(raw).atZoneSameInstant(douala).format(momentFormat)
}.getOrDefault(raw)

internal fun NativeStockItem.stockLabel(day:LocalDate) = when {
    expiry?.isBefore(day) == true -> "Date dépassée"
    quantity <= 0 -> "Rupture"
    quantity <= 5 -> "Stock faible"
    else -> "Disponible"
}

internal fun workLabel(row:JSONObject):String {
    val code = sequenceOf("statut","status","state").map { row.valueOfField(it) }.firstOrNull { it.isNotBlank() }
    return when(code) {
        null -> ""
        "en_attente" -> "En attente"
        "en_cours" -> "En cours"
        "booked" -> "Réservé"
        "confirmee" -> "Confirmée"
        "confirme" -> "Confirmé"
        "annulee" -> "Annulée"
        "payee" -> "Payée"
        "retiree" -> "Retirée"
        "refusee" -> "Refusée"
        else -> readableStatus(code).replaceFirstChar { it.uppercase() }
    }
}

@Composable
private fun distributionColor(label:String):Color = when(label) {
    "Rupture", "Date dépassée", "Refusé", "Refusée", "Expiré" -> NaxaCoral
    "Stock faible", "En attente", "Vérification en cours", "Paiement attendu" -> NaxaStockAmber
    "Disponible", "Confirmée", "Confirmé", "Réglé", "Actif", "Payée", "Terminé" -> NaxaGreen
    else -> NaxaMuted
}

/** Only a distribution of the loaded page. Never infer inventory targets from stock volume. */
@Composable
internal fun WorkDistribution(labels:List<String>, selected:String?, choose:(String?)->Unit) {
    if (labels.isEmpty() || labels.all { it.isBlank() }) return
    val counts = remember(labels) { labels.groupingBy { it.ifBlank { "Sans état" } }.eachCount() }
    val haptic = LocalHapticFeedback.current
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val groups = listOf<Pair<String?,Int>>(null to labels.size) + counts.entries.map { it.key to it.value }
        groups.forEach { (key,count) ->
            val tint = key?.let { distributionColor(it) } ?: NaxaGreen
            FilterChip(
                selected = selected == key,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    choose(if (key==selected) null else key)
                },
                label = { Text((key ?: "Cette page")+" · "+count) },
                shape = CircleShape,
                leadingIcon = { Box(Modifier.size(9.dp).background(tint,CircleShape)) },
                modifier = Modifier.heightIn(min=48.dp)
            )
        }
    }
}

@Composable
internal fun WorkStockOverview(labels:List<String>,selected:String?,choose:(String?)->Unit) {
    if (labels.isEmpty()) return
    val counts = remember(labels) { labels.groupingBy { it }.eachCount() }
    val segments = counts.map { distributionColor(it.key) to it.value }
    val anim = remember { Animatable(0f) }
    LaunchedEffect(counts) { anim.snapTo(0f); anim.animateTo(1f,tween(350)) }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().background(NaxaCard,MaterialTheme.shapes.large).padding(16.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(20.dp)) {
            val largeType = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f
            if (!largeType && labels.size < 10000) Box(Modifier.size(84.dp),contentAlignment=Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val width = 9.dp.toPx()
                    val pos = Offset(width/2,width/2)
                    val bounds = Size(size.width-width,size.height-width)
                    var angle = -90f
                    segments.forEach { (tint,count) ->
                        val arc = 360f*count/labels.size
                        drawArc(tint,angle,arc*anim.value,false,pos,bounds,style=Stroke(width))
                        angle+=arc
                    }
                }
                Text(labels.size.toString(),style=MaterialTheme.typography.titleLarge)
            }
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                Text(if(largeType || labels.size>=10000) "Sur cette page · "+labels.size else "Sur cette page",
                    style=MaterialTheme.typography.labelLarge,color=NaxaMuted)
                counts.forEach { (status,count) ->
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).background(distributionColor(status),CircleShape))
                        Text(status,style=MaterialTheme.typography.bodyMedium,modifier=Modifier.weight(1f).padding(horizontal=8.dp))
                        Text(count.toString(),style=MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
        WorkDistribution(labels,selected,choose)
    }
}

@Composable
internal fun WorkHeadline(title:String,caption:String) {
    Column(Modifier.semantics { heading() }.animateContentSize().padding(vertical=4.dp)) {
        Text(caption,style=MaterialTheme.typography.labelLarge,color=NaxaGreen)
        Text(title,style=MaterialTheme.typography.headlineMedium)
    }
}

@Composable
internal fun WorkRecordLine(title:String,fields:List<Pair<String,String>>,status:String,open:()->Unit) {
    val haptic=LocalHapticFeedback.current
    val amount=fields.firstOrNull { it.second.endsWith(" FCFA") }
    val headline=fields.firstOrNull { it!=amount && it.first !in setOf("Statut","État") }
    val secondary=fields.asSequence().filter { it!=amount && it!=headline && it.first !in setOf("Statut","État") }
        .take(2).joinToString(" · ") { it.second }
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(
        role=Role.Button, onClickLabel="Consulter le détail") {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        open()
    }.padding(horizontal=6.dp,vertical=10.dp), verticalArrangement=Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Text(headline?.second ?: title,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,
                maxLines=2,overflow=TextOverflow.Ellipsis)
            Icon(Icons.Rounded.ChevronRight,null,tint=NaxaGreen)
        }
        if (secondary.isNotBlank()) Text(secondary,style=MaterialTheme.typography.bodyMedium,color=NaxaMuted,
            maxLines=2,overflow=TextOverflow.Ellipsis)
        if (status.isNotBlank()) {
            val accent = distributionColor(status)
            Row(Modifier.background(accent.copy(alpha=.13f),CircleShape).padding(horizontal=12.dp,vertical=6.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(8.dp).background(accent,CircleShape))
                Text(status,style=MaterialTheme.typography.labelLarge,color=NaxaInk)
            }
        }
        if (amount!=null) {
            Column(Modifier.semantics(mergeDescendants=true) {}) {
                Text(amount.first,style=MaterialTheme.typography.labelMedium,color=NaxaMuted)
                Text(amount.second,style=MaterialTheme.typography.titleLarge)
            }
        }
    }
    HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
}

@Composable
internal fun WorkEmpty(label:String) {
    Column(Modifier.fillMaxWidth().padding(vertical=24.dp),horizontalAlignment=Alignment.CenterHorizontally,
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Rounded.Inbox,null,Modifier.size(40.dp),tint=NaxaMuted)
        Text(label,style=MaterialTheme.typography.titleMedium)
    }
}

@Composable
internal fun WorkProgress(label:String,count:Int,total:Int) {
    if (total<=0 || count !in 0..total) return
    val fraction by androidx.compose.animation.core.animateFloatAsState(count.toFloat()/total, label="Progression")
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("$label · $count sur $total",style=MaterialTheme.typography.titleMedium)
        LinearProgressIndicator(progress={fraction},modifier=Modifier.fillMaxWidth().height(7.dp).clip(CircleShape))
    }
}

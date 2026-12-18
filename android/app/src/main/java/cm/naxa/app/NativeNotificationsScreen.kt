package cm.naxa.app

import android.animation.ValueAnimator
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val alertFormat=DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm",Locale.FRENCH).withZone(ZoneId.systemDefault())

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun NativeNotificationsScreen(
    repository: NativeNotificationsRepository,
    currentUserId: String,
    push: FcmRegistrationRepository? = null,
    onBack: () -> Unit
) = key(currentUserId) {
    var settings by rememberSaveable { mutableStateOf(false) }
    if (settings && push != null) {
        ModalBottomSheet(onDismissRequest={settings=false}) {
            Column(Modifier.padding(horizontal=20.dp).padding(bottom=24.dp).verticalScroll(rememberScrollState())) {
                NativeNotificationSettings(push,currentUserId)
            }
        }
    }
    var messages by remember { mutableStateOf<List<NaxaNotificationItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var marking by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var unreadOnly by rememberSaveable { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val haptic=LocalHapticFeedback.current
    var attendance by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var attendanceBusy by remember { mutableStateOf(false) }
    var reportId by remember { mutableStateOf<String?>(null) }
    reportId?.let { id -> NativeServiceReportDialog(repository,id) { reportId=null } }
    val unread=messages.filter { it.readAt==null }
    var query by remember(currentUserId) { mutableStateOf("") }
    val filtered=if(unreadOnly) unread else messages
    val visible=if(query.isBlank()) filtered else filtered.filter {
        it.title.matchesNaxaQuery(query) || it.body.matchesNaxaQuery(query)
    }

    suspend fun refresh() {
        loading = true
        error = null
        try { messages = repository.load(); attendance=try { repository.attendanceState() } catch(e:CancellationException){throw e} catch(_:Exception){null} }
        catch(e:CancellationException){ throw e }
        catch (_:Exception){ error="Notifications indisponibles. Actualisez pour réessayer." }
        finally { loading=false }
    }
    LaunchedEffect(repository) { refresh() }
    Column(Modifier.fillMaxSize().navigationBarsPadding().padding(horizontal=18.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick=onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack,"Retour") }
            Text("Notifications",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
            if (push != null) IconButton({ settings=true }) {
                Icon(Icons.Rounded.Settings,"Régler les notifications")
            }
            IconButton({scope.launch { refresh() }},enabled=!loading && marking==null) {
                Icon(Icons.Rounded.Refresh,"Actualiser")
            }
        }
        if (loading && messages.isNotEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let {
            if(!loading && marking==null && !attendanceBusy) RecoveryNotice(it) { scope.launch { refresh() } }
            else RecoveryNotice(it)
        }
        LazyColumn(contentPadding=PaddingValues(bottom=24.dp)) {
            attendance?.let { state -> item {
                val openId=state.optString("open_id").takeIf { isNaxaUuid(it) }
                Card(Modifier.fillMaxWidth().padding(vertical=8.dp)) {
                    Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text("Mon pointage individuel",style=MaterialTheme.typography.titleMedium)
                        Text(if(openId==null)"Aucun service ouvert" else if(state.optBoolean("pause_active"))"En pause" else "Service en cours")
                        Button(enabled=!attendanceBusy&&(openId!=null||state.optBoolean("eligible")),onClick={
                            attendanceBusy=true
                            scope.launch { try { repository.attendanceChange(openId);refresh() }
                                catch(e:CancellationException){throw e} catch(_:Exception){error="Pointage refusé ou indisponible."}
                                finally {attendanceBusy=false} }
                        }) { Text(if(openId==null)"Prendre mon service" else "Terminer mon service") }
                        if(openId!=null) OutlinedButton(enabled=!attendanceBusy&&(state.optBoolean("eligible")||state.optBoolean("pause_active")),onClick={
                            attendanceBusy=true
                            scope.launch {try {check(repository.attendancePause(openId,state.optBoolean("pause_active")));refresh()}
                                catch(e:CancellationException){throw e} catch(_:Exception){error="Pause non enregistrée."}
                                finally{attendanceBusy=false}}
                        }) {Text(if(state.optBoolean("pause_active"))"Reprendre mon service" else "Prendre une pause")}
                    }
                }
            } }
            if (messages.isNotEmpty()) item {
                ReadingSummary(messages.size-unread.size,messages.size)
                if(messages.size>4 || query.isNotEmpty()) {
                    LocalSearch("Rechercher une notification",query) { query=it }
                    if(query.isNotBlank()) ResultCount(visible.size,messages.size) { query="";unreadOnly=false }
                }
            }
            item {
                NotificationReadFilter(
                    unreadOnly = unreadOnly,
                    unreadLabel = if (loading && messages.isEmpty()) "Non lues" else "Non lues · ${unread.size}",
                    onSelect = { unreadOnly = it }
                )
            }
            if (loading && messages.isEmpty()) item { NaxaLoadingRows() }
            else if(visible.isEmpty() && error==null && query.isNotBlank() && messages.isNotEmpty()) item {
                WorkEmpty("Aucun message pour cette recherche.")
            }
            else if (visible.isEmpty() && error==null) item {
                AccountBanner(R.drawable.naxa_alerts,if (unreadOnly) "Tout est lu" else "Aucune notification")
                if(unreadOnly) TextButton({ unreadOnly=false }) { Text("Voir tous les messages") }
            }
            items(visible,key={it.id}) { item ->
                val opened=expanded==item.id
                val fresh=item.readAt==null
                val date=remember(item.createdAt) { runCatching { alertFormat.format(Instant.parse(item.createdAt)) }.getOrDefault(item.createdAt) }
                HorizontalDivider()
                Surface(onClick={expanded=if(opened)null else item.id},
                    modifier=Modifier.fillMaxWidth().semantics { stateDescription=if(opened)"Ouvert" else "Replié" }) {
                    Row(Modifier.padding(vertical=16.dp).animateContentSize(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        Icon(if(fresh)Icons.Rounded.MarkEmailUnread else Icons.Rounded.Drafts,
                            if(fresh)"Non lue" else "Lue",tint=if(fresh)NaxaGreen else NaxaMuted)
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                            Text(date,style=MaterialTheme.typography.labelMedium,color=NaxaMuted)
                            Text(item.title,style=MaterialTheme.typography.titleMedium,
                                fontWeight=if(fresh)FontWeight.ExtraBold else FontWeight.Medium)
                            Text(item.body,style=MaterialTheme.typography.bodyMedium,
                                maxLines=if(opened) Int.MAX_VALUE else 2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            if(opened && item.type in setOf("naxa_service_opening","naxa_service_closing")) {
                                item.relatedEntityId?.takeIf { isNaxaUuid(it) }?.let { id ->
                                    TextButton(onClick={reportId=id}) {Text("Consulter le rapport")}
                                }
                            }
                            if (fresh && item.userId == currentUserId) {
                                TextButton(enabled=marking==null && !loading,onClick={
                                    if(marking==null && !loading) {
                                        marking=item.id
                                        scope.launch {
                                            try {
                                                if(repository.markRead(item.id)) {
                                                    messages=messages.map { if(it.id==item.id) it.copy(readAt="lu") else it }
                                                    error=null
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                } else error="Lecture non enregistrée. Actualisez les messages."
                                            } catch(e:CancellationException) { throw e }
                                            catch(_:Exception) { error="Impossible de mettre à jour ce message." }
                                            finally { marking=null }
                                        }
                                    }
                                }) { Text(if(marking==item.id)"Enregistrement…" else "Marquer comme lue") }
                            } else if(fresh) Text("À traiter dans l’espace professionnel.",style=MaterialTheme.typography.labelMedium,color=NaxaMuted)
                        }
                        Icon(if(opened)Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,null)
                    }
                }
            }
        }
    }
}

@Composable
private fun NativeServiceReportDialog(repository:NativeNotificationsRepository,id:String,onDismiss:()->Unit)=key(id) {
    var data by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var result by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var analysing by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope=rememberCoroutineScope()
    var acknowledged by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }
    LaunchedEffect(id,reload) { error=null; try { val report=repository.serviceReport(id);data=report;result=report.optJSONObject("analysis");acknowledged=!report.isNull("acknowledged_at") } catch(e:CancellationException){throw e} catch(_:Exception){error="Rapport inaccessible."} }

    AlertDialog(onDismissRequest=onDismiss,title={Text("Rapport de service")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            error?.let { if(data==null) RecoveryNotice(it){reload++} else RecoveryNotice(it) }
            if(data==null&&error==null)CircularProgressIndicator()
            data?.let { report ->
                ServiceReportSummary(report)
                if(acknowledged)Text("Lecture confirmée.")
                else TextButton(enabled=!busy,onClick={busy=true;error=null;scope.launch {try { check(repository.acknowledgeServiceReport(id));acknowledged=true } catch(e:CancellationException){throw e} catch(_:Exception){error="Confirmation non enregistrée."} finally{busy=false} }}) {Text(if(busy && !analysing) "Confirmation en cours…" else "Confirmer la lecture")}
                Button(enabled=!busy,onClick={if(!busy) {busy=true;analysing=true;result=null;error=null;scope.launch {try { result=repository.serviceAnalysis(id) }
                    catch(_:NativeNotificationsRepository.ServiceReportDenied){data=null;result=null;error="Accès au rapport interrompu. Vérifiez votre session."}
                    catch(e:CancellationException){throw e} catch(_:Exception){error="Analyse indisponible. Le rapport reste accessible."}
                    finally {analysing=false;busy=false} }} }) {Text(if(analysing)"Analyse…" else "Analyser avec J’IA")}
                result?.let { ServiceAnalysisPanel(it) }
            }
        }
    },confirmButton={TextButton(onClick=onDismiss){Text("Fermer")}})
}

@Composable
internal fun ServiceAnalysisPanel(analysis:org.json.JSONObject) {
    fun lines(key:String):List<String> {
        val list=analysis.optJSONArray(key) ?: return emptyList()
        return (0 until list.length()).mapNotNull { (list.opt(it) as? String)?.trim()?.takeIf { line->line.isNotEmpty() } }.distinct()
    }
    val remote=analysis.optString("status")=="disponible"
    val checks=lines("actions")
    val facts=if(remote) lines("points") else emptyList()
    Text(if(facts.isEmpty()) "Conseils locaux" else "J’IA · Observations à vérifier",
        Modifier.semantics { heading(); liveRegion=LiveRegionMode.Polite },style=MaterialTheme.typography.titleMedium)
    facts.forEach { Text("• $it") }
    if(checks.isNotEmpty()) {
        Text("Actions à vérifier",fontWeight=FontWeight.Bold)
        checks.forEach { Text("• $it") }
    }
    if(facts.isEmpty() && checks.isEmpty()) Text("Aucun conseil disponible pour ce rapport.")
}

@Composable
internal fun ServiceReportSummary(report:org.json.JSONObject) {
    val labels=mapOf("duree_minutes" to "Durée (minutes)","fond_initial_fcfa" to "Fond initial (FCFA)","total_theorique_fcfa" to "Total théorique (FCFA)","total_compte_fcfa" to "Total compté (FCFA)","ecart_fcfa" to "Écart (FCFA)","references_comptees" to "Références comptées","references_en_ecart" to "Références en écart","references_non_comptees" to "Références non comptées","inventaire_ouverture" to "Inventaire d’ouverture","poste" to "Poste","pauses_count" to "Nombre de pauses","pauses_minutes" to "Durée des pauses (minutes)","security_signals_site" to "Signaux techniques du site","security_pending_site" to "Signaux à vérifier sur le site")
    fun field(key:String)=if(report.isNull(key)) "" else report.optString(key).trim()
    Text(field("pharmacie").ifBlank { "Rapport de service" },style=MaterialTheme.typography.titleMedium)
    field("personnel").takeIf { it.isNotEmpty() }?.let { Text(it) }
    val event=field("occurred_at")
    if(event.isNotEmpty()) Text(runCatching{alertFormat.format(Instant.parse(event))}.getOrDefault(event))
    Text(when {
        field("source_kind")=="stock_inventory" -> "Inventaire de prise de service terminé"
        field("phase")=="opening" -> "Prise de service"
        field("phase")=="closing" -> "Fin de service"
        else -> "Indicateurs du service"
    })
    if(field("source_kind")=="caisse") Text("Session de tiroir, pas pointage individuel.")
    val metrics=report.optJSONObject("metrics")
    val fields=labels.mapNotNull { (key,label) ->
        if(metrics==null || metrics.isNull(key)) return@mapNotNull null
        val value=metrics.optString(key).trim()
        if(value.isEmpty()) return@mapNotNull null
        label to when(value) { "a_realiser" -> "À réaliser"; "termine" -> "Terminé"; else -> "État à vérifier" }
    }
    if(fields.isEmpty()) Text("Aucun indicateur disponible.") else DetailFields(fields)
}

/** Only the painted indicator moves. Tab bounds and native selection stay stable. */
@Composable
internal fun NotificationReadFilter(
    unreadOnly: Boolean,
    unreadLabel: String,
    onSelect: (Boolean) -> Unit
) {
    val target = if (unreadOnly) 1f else 0f
    val motion = ValueAnimator.areAnimatorsEnabled()
    val start = animateFloatAsState(target, tween(
        durationMillis = if (!motion) 0 else if (unreadOnly) 270 else 200,
        delayMillis = if (motion && unreadOnly) 50 else 0,
        easing = FastOutSlowInEasing
    ), label = "notificationFilterStart")
    val end = animateFloatAsState(target, tween(
        durationMillis = if (!motion) 0 else if (unreadOnly) 200 else 270,
        delayMillis = if (motion && !unreadOnly) 50 else 0,
        easing = FastOutSlowInEasing
    ), label = "notificationFilterEnd")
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
        listOf(false to "Toutes", true to unreadLabel).forEach { (unread, label) ->
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(CircleShape)
                    .selectable(selected = unreadOnly == unread, role = Role.Tab, onClick = { onSelect(unread) })
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

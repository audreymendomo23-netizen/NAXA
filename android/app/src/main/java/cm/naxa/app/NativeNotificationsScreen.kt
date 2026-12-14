package cm.naxa.app

import androidx.compose.animation.animateContentSize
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
    val unread=messages.filter { it.readAt==null }
    val visible=if(unreadOnly) unread else messages

    suspend fun refresh() {
        loading = true
        error = null
        try { messages = repository.load() }
        catch(e:CancellationException){ throw e }
        catch (_:Exception){ error="Notifications indisponibles. Actualisez pour réessayer." }
        finally { loading=false }
    }
    LaunchedEffect(repository) { refresh() }
    Column(Modifier.fillMaxSize().navigationBarsPadding().padding(horizontal=18.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick=onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack,"Retour") }
            Text("Notifications",style=MaterialTheme.typography.titleLarge)
            if (push != null) IconButton({ settings=true }) {
                Icon(Icons.Rounded.Settings,"Régler les notifications")
            }
            IconButton({scope.launch { refresh() }},enabled=!loading && marking==null) {
                Icon(Icons.Rounded.Refresh,"Actualiser")
            }
        }
        if (loading && messages.isNotEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let {
            Text(it,Modifier.semantics{liveRegion=LiveRegionMode.Polite},color=MaterialTheme.colorScheme.error)
        }
        LazyColumn(contentPadding=PaddingValues(bottom=24.dp)) {
            if (messages.isNotEmpty()) item { ReadingSummary(messages.size-unread.size,messages.size) }
            item {
                Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    FilterChip(!unreadOnly,{unreadOnly=false},label={Text("Toutes")})
                    FilterChip(unreadOnly,{unreadOnly=true},label={
                        Text(if (loading && messages.isEmpty()) "Non lues" else "Non lues · ${unread.size}")})
                }
            }
            if (loading && messages.isEmpty()) item { NaxaLoadingRows() }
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

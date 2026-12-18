package cm.naxa.app

import android.Manifest
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.width
import androidx.compose.animation.animateContentSize
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID

private val TerminalCallStates = setOf("completed", "cancelled", "declined", "failed", "missed")

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun NativeSupportScreen(
    profile: NaxaProfile,
    authRepository: AuthRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember(context, authRepository) { NativeSupportRepository(context, authRepository) }

    var tickets by remember { mutableStateOf<List<NativeSupportTicket>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var creating by remember { mutableStateOf(false) }
    var openingTicket by remember { mutableStateOf(false) }
    var ticketError by remember { mutableStateOf<String?>(null) }
    var callError by remember { mutableStateOf<String?>(null) }
    var newTicketVisible by remember { mutableStateOf(false) }
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var currentCall by remember { mutableStateOf<NativeSupportCall?>(null) }
    var lastCallMessage by remember { mutableStateOf<String?>(null) }
    var rtcState by remember { mutableStateOf<NativeSupportRtcClient?>(null) }
    var realtimeState by remember { mutableStateOf<NaxaSupportRealtime?>(null) }
    var rtcStatus by remember { mutableStateOf("idle") }
    var attemptedRtcCallId by remember { mutableStateOf<String?>(null) }
    var rtcRetryNonce by remember { mutableIntStateOf(0) }
    var screenShareConsent by remember { mutableStateOf(false) }
    var screenShareActive by remember { mutableStateOf(false) }
    var screenShareStopped by remember { mutableStateOf(false) }
    var pendingShareSessionId by remember { mutableStateOf<String?>(null) }
    var shareBusy by remember { mutableStateOf(false) }
    var pendingMicrophoneTicketId by remember { mutableStateOf<String?>(null) }

    fun closeMediaSession() {
        realtimeState?.close()
        realtimeState = null
        rtcState?.close()
        rtcState = null
        screenShareActive = false
        screenShareConsent = false
        rtcStatus = "idle"
    }

    suspend fun startCall(ticketId: String) {
        openingTicket = true
        callError = null
        try {
            val call = repository.requestCall(ticketId)
            android.util.Log.i("NaxaSupportStage","CALL_REQUEST_OK "+call.status)
            currentCall = call
            lastCallMessage = null
            screenShareStopped = false
            attemptedRtcCallId = null
            rtcStatus = "connecting"
        } catch (error: Exception) {
            android.util.Log.i("NaxaSupportStage", "CALL_REQUEST_FAILED "+(if(error is NativeSupportApiException) error.statusCode.toString() else error.javaClass.simpleName))
            callError = error.message ?: "La demande d’appel audio n’a pas été créée."
        } finally {
            openingTicket = false
        }
    }

    val microphonePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val ticketId = pendingMicrophoneTicketId
        pendingMicrophoneTicketId = null
        if (granted && ticketId != null) {
            scope.launch { startCall(ticketId) }
        } else if (!granted) {
            callError = "L’accès au microphone est nécessaire pour démarrer l’assistance audio."
        }
    }

    fun requestCall(ticketId: String) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            == PackageManager.PERMISSION_GRANTED
        ) {
            scope.launch { startCall(ticketId) }
        } else {
            pendingMicrophoneTicketId = ticketId
            microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val mediaProjectionPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callId = currentCall?.id
        val sessionId = pendingShareSessionId
        pendingShareSessionId = null
        if (callId == null || sessionId == null) return@rememberLauncherForActivityResult

        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            scope.launch {
                shareBusy = true
                callError = null
                try {
                    val rtc = rtcState ?: throw IllegalStateException("La connexion audio n’est pas prête.")
                    rtc.startScreenShare(result.data!!, sessionId)
                    screenShareStopped = false
                    screenShareActive = true
                } catch (error: Exception) {
                    callError = error.message ?: "Le partage d’écran n’a pas pu démarrer."
                    screenShareConsent = false
                } finally {
                    shareBusy = false
                }
            }
        } else {
            scope.launch {
                runCatching {
                    repository.screenShareEvent(callId, sessionId, "denied", "user_cancelled")
                }.onFailure { callError = it.message ?: "Le refus du sélecteur n’a pas pu être journalisé." }
                screenShareConsent = false
            }
        }
    }

    fun requestScreenShare() {
        val call = currentCall
        if (!screenShareConsent) {
            callError = "Cochez d’abord votre consentement explicite au partage d’écran."
            return
        }
        if (call?.status != "accepted" || rtcState == null || rtcStatus != "connected") {
            callError = "L’appel audio doit être connecté avant le partage d’écran."
            return
        }
        if (shareBusy || screenShareActive || pendingShareSessionId != null) return
        val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        pendingShareSessionId = UUID.randomUUID().toString()
        mediaProjectionPermission.launch(manager.createScreenCaptureIntent())
    }

    fun stopScreenShare() {
        val rtc = rtcState ?: return
        scope.launch {
            shareBusy = true
            try {
                rtc.stopScreenShare("user_stopped", audit = true)
                screenShareActive = false
                screenShareConsent = false
                screenShareStopped = true
            } catch (error: Exception) {
                callError = error.message ?: "L’arrêt du partage d’écran n’a pas été confirmé."
            } finally {
                shareBusy = false
            }
        }
    }

    fun finishCall() {
        val call = currentCall ?: return
        scope.launch {
            openingTicket = true
            try {
                val action = if (call.status == "accepted") "end" else "cancel"
                val terminal = repository.transition(call.id, action)
                currentCall = terminal
                if (terminal.status in TerminalCallStates) lastCallMessage = supportCallStatus(terminal.status)
                // The server trigger records call_ended when an active share is
                // open. Do not write a competing manual stop event here.
                rtcState?.close()
                realtimeState?.close()
                rtcState = null
                realtimeState = null
                screenShareActive = false
                screenShareConsent = false
                rtcStatus = "idle"
            } catch (error: Exception) {
                callError = error.message ?: "La clôture de l’appel n’a pas été confirmée."
            } finally {
                openingTicket = false
            }
        }
    }

    BackHandler(enabled = true) {
        val active = currentCall
        if (active != null && active.status !in TerminalCallStates) finishCall()
        else {
            closeMediaSession()
            onBack()
        }
    }

    LaunchedEffect(profile.userId) {
        loading = true
        ticketError = null
        try {
            tickets = repository.listTickets(profile.userId)
        } catch (error: Exception) {
            ticketError = error.message ?: "Impossible de charger les dossiers Support."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(currentCall?.id, rtcRetryNonce) {
        val callId = currentCall?.id ?: return@LaunchedEffect
        if (currentCall?.status?.let { it in TerminalCallStates } == true) return@LaunchedEffect

        try {
            kotlinx.coroutines.coroutineScope {
                val heartbeatJob = launch {
                    while (isActive) {
                        try {
                            repository.heartbeat(callId)
                            realtimeState?.updateAccessToken(repository.accessToken())
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            callError = error.message ?: "Le maintien de l’appel a échoué."
                            if (error is NativeSupportApiException && error.statusCode in setOf(401, 403)) {
                                closeMediaSession()
                                lastCallMessage = "La session d’assistance a été fermée après révocation ou suspension du compte."
                                currentCall = null
                                break
                            }
                        }
                        delay(15_000)
                    }
                }
                try {
                    while (isActive) {
                        try {
                            val latest = repository.getCall(callId)
                            currentCall = latest

                            if (latest.status == "accepted" && attemptedRtcCallId != callId) {
                                android.util.Log.i("NaxaSupportStage","CALL_ACCEPTED")
                            attemptedRtcCallId = callId
                            try {
                                val iceServers = repository.iceServers(callId)
                                lateinit var rtc: NativeSupportRtcClient
                                rtc = NativeSupportRtcClient(context, repository) { status ->
                                    scope.launch(Dispatchers.Main) {
                                        if (status == "screen_stopped") {
                                            screenShareActive = false
                                            screenShareConsent = false
                                            screenShareStopped = true
                                        } else if (status != "screen_sharing") {
                                            rtcStatus = status
                                        }
                                    }
                                }
                                val realtime = NaxaSupportRealtime(
                                    supabaseUrl = BuildConfig.SUPABASE_URL,
                                    anonKey = BuildConfig.SUPABASE_ANON_KEY,
                                    onSignal = { signal -> rtc.handleSignal(signal) },
                                    onStatus = { status ->
                                        scope.launch(Dispatchers.Main) {
                                            if (status != "connected") rtcStatus = status
                                        }
                                    }
                                )
                                rtcState = rtc
                                realtimeState = realtime
                                rtcStatus = "connecting"
                                rtc.prepare(callId, iceServers, realtime)
                                android.util.Log.i("NaxaSupportStage","RTC_PREPARED")
                                realtime.connect(callId, repository.accessToken())
                                android.util.Log.i("NaxaSupportStage","REALTIME_JOINED")
                                realtime.broadcastSignal(JSONObject().put("kind", "ready"))
                                android.util.Log.i("NaxaSupportStage","READY_SENT")
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                android.util.Log.i("NaxaSupportStage","RTC_SETUP_FAILED "+error.javaClass.simpleName)
                                closeMediaSession()
                                attemptedRtcCallId = callId
                                callError = error.message ?: "La connexion audio sécurisée n’a pas abouti."
                            }
                        }

                            if (latest.status in TerminalCallStates) {
                                lastCallMessage = supportCallStatus(latest.status)
                                closeMediaSession()
                                currentCall = null
                                break
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            callError = error.message ?: "Le suivi de l’appel est momentanément indisponible."
                            if (error is NativeSupportApiException && error.statusCode in setOf(401, 403)) {
                                closeMediaSession()
                                lastCallMessage = "La session d’assistance a été fermée après révocation ou suspension du compte."
                                currentCall = null
                                break
                            }
                            // Keep the independent requester heartbeat alive during
                            // transient API/network failures. The call reaper remains
                            // the server-side final safety net if the device is offline.
                        }
                        delay(2_500)
                    }
                } finally {
                    heartbeatJob.cancel()
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            callError = error.message ?: "Le suivi de l’appel est interrompu."
            if (error is NativeSupportApiException && error.statusCode in setOf(401, 403)) {
                closeMediaSession()
                lastCallMessage = "La session d’assistance a été fermée après révocation ou suspension du compte."
                currentCall = null
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            realtimeState?.close()
            rtcState?.close()
        }
    }

    Surface(Modifier.fillMaxSize(), color = NaxaBackground) {
        Column(
            Modifier.fillMaxSize().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Assistance",Modifier.weight(1f),style=MaterialTheme.typography.headlineMedium)
                OutlinedButton(onClick = {
                    val active = currentCall
                    if (active != null && active.status !in TerminalCallStates) finishCall()
                    else { closeMediaSession(); onBack() }
                }) { Text("Retour") }
            }

            if(currentCall==null) {
                Button(onClick={ newTicketVisible=true }, enabled=!creating,
                    modifier=Modifier.fillMaxWidth().heightIn(min=56.dp)) {
                    Icon(Icons.Rounded.AddComment,null)
                    Spacer(Modifier.width(10.dp))
                    Text("Nouveau dossier")
                }
                Text("Un agent pourra vous proposer un appel audio. Le partage d’écran est facultatif.",
                    style=MaterialTheme.typography.bodyMedium,color=NaxaMuted)
            }

            if (ticketError != null) {
                SupportErrorCard(ticketError!!)
            }
            if (callError != null) {
                SupportErrorCard(callError!!)
            }

            lastCallMessage?.let { SupportInfoCard("Dernier appel", it) }

            currentCall?.let { call ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = NaxaCard),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(15.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Appel Support", color = NaxaGreen, fontWeight = FontWeight.Bold)
                        Text(supportCallStatus(call.status), color = NaxaInk, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        if (call.status == "accepted") {
                            Text(
                                when (rtcStatus) {
                                    "connected" -> "Audio connecté via le canal sécurisé."
                                    "connecting" -> "Connexion audio sécurisée en cours…"
                                    "reconnecting" -> "Reconnexion audio en cours."
                                    else -> "L’appel est accepté ; préparation du canal audio."
                                },
                                color = NaxaInk.copy(alpha = .72f),
                                fontSize = 12.sp
                            )
                            if (screenShareActive) Text("Votre écran est partagé avec l’Agent.", color = NaxaInk, fontSize = 12.sp)
                            if (screenShareStopped && !screenShareActive) Text("Le partage d’écran a été arrêté.", color = NaxaInk, fontSize = 12.sp)
                            if (rtcState == null || rtcStatus in setOf("disconnected", "reconnecting", "error")) {
                                OutlinedButton(
                                    onClick = {
                                        closeMediaSession()
                                        attemptedRtcCallId = null
                                        rtcRetryNonce += 1
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Réessayer la connexion audio") }
                            }
                            if (screenShareActive) {
                                Button(
                                    onClick = ::stopScreenShare,
                                    enabled = !shareBusy,
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text(if (shareBusy) "Arrêt…" else "Arrêter le partage d’écran") }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = screenShareConsent,
                                        onCheckedChange = { screenShareConsent = it },
                                        enabled = !shareBusy,
                                        modifier = Modifier.semantics {
                                            contentDescription = "NAXA consentement partage écran"
                                        }
                                    )
                                    Text(
                                        "J’accepte de partager mon écran avec l’Agent NAXA. Seule la capture système que je confirme sera transmise. Aucun enregistrement ni contrôle à distance.",
                                        color = NaxaInk,
                                        fontSize = 11.sp
                                    )
                                }
                                Button(
                                    onClick = ::requestScreenShare,
                                    enabled = screenShareConsent && rtcStatus == "connected" && !shareBusy,
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text(if (shareBusy) "Ouverture du sélecteur…" else "Partager mon écran") }
                            }
                        }
                        if (call.status !in TerminalCallStates) {
                            OutlinedButton(
                                onClick = ::finishCall,
                                enabled = !openingTicket,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(if (call.status == "accepted") "Raccrocher" else "Annuler la demande") }
                        }
                    }
                }
            }

            AccountHeading("Mes dossiers",Icons.Rounded.FolderOpen,
                if(loading && tickets.isEmpty()) "" else "${tickets.size} demande"+if(tickets.size>1)"s" else "")

            if (loading && tickets.isEmpty()) {
                NaxaLoadingRows()
            } else if (tickets.isEmpty() && ticketError == null) {
                SupportInfoCard("Aucun dossier", "Vous n’avez pas encore envoyé de demande d’assistance.")
            }

            tickets.forEach { ticket ->
                HorizontalDivider()
                androidx.compose.runtime.key(ticket.id) {
                    var open by remember { mutableStateOf(false) }
                    Column(
                        Modifier.fillMaxWidth().animateContentSize().padding(vertical=8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(ticket.reference, color = NaxaGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(ticket.status.replace("_"," "),color=NaxaMuted,style=MaterialTheme.typography.labelMedium)
                        }
                        TextButton({open=!open},Modifier.fillMaxWidth()) {
                            Text(ticket.subject, Modifier.weight(1f), color=NaxaInk,style=MaterialTheme.typography.titleMedium)
                            Icon(if(open)Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, if(open)"Réduire" else "Détails")
                        }
                        if(open) Text("Catégorie · "+ticket.category.replace("_"," "),color=NaxaMuted,style=MaterialTheme.typography.bodyMedium)
                        if (ticket.status !in setOf("resolu","ferme")) OutlinedButton(
                            onClick = { requestCall(ticket.id) },
                            enabled = !openingTicket && currentCall == null && ticket.status !in setOf("resolu", "ferme"),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (openingTicket) "Demande…" else "Demander un appel audio") }
                    }
                }
            }

            Text(
                "Votre accord est requis avant chaque partage d’écran.",
                color = NaxaMuted,
                fontSize = 13.sp
            )
        }
    }

    if (newTicketVisible) {
        ModalBottomSheet(
            onDismissRequest = { if (!creating) newTicketVisible = false },
            sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true,
                confirmValueChange={ !creating || it!=androidx.compose.material3.SheetValue.Hidden })
        ) {
            Column(Modifier.imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AccountHeading("Nouvelle demande",Icons.Rounded.SupportAgent)
                    OutlinedTextField(
                        value = subject,enabled=!creating,
                        onValueChange = { subject = it },
                        label = { Text("Sujet (5–100 caractères)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = message,enabled=!creating,
                        onValueChange = { message = it },
                        label = { Text("Décrivez votre demande") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                ticketError?.let { SupportErrorCard(it) }
                Button(
                    modifier=Modifier.fillMaxWidth().heightIn(min=52.dp),
                    enabled = !creating && subject.trim().length in 5..100 && message.trim().isNotEmpty(),
                    onClick = {
                        if (!creating) {
                            creating = true
                            scope.launch {
                            ticketError = null
                            try {
                                val created = repository.createTicket("technique", subject, message)
                                tickets = listOf(created) + tickets
                                subject = ""
                                message = ""
                                newTicketVisible = false
                            } catch (error: Exception) {
                                ticketError = error.message ?: "La demande n’a pas été créée."
                            } finally {
                                creating = false
                            }
                            }
                        }
                    }
                ) { Text(if (creating) "Création…" else "Envoyer la demande") }
                TextButton(onClick = { newTicketVisible = false }, enabled = !creating) { Text("Annuler") }
            }
        }
    }
}

@Composable
private fun SupportErrorCard(message: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer), shape = RoundedCornerShape(13.dp)) {
        Text(message, Modifier.fillMaxWidth().padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 12.sp)
    }
}

@Composable
private fun SupportInfoCard(title: String, message: String) {
    Card(colors = CardDefaults.cardColors(containerColor = NaxaCard), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(15.dp)) {
            Text(title, color = NaxaInk, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp))
            Text(message, color = NaxaInk.copy(alpha = .7f), fontSize = 12.sp)
        }
    }
}

private fun supportCallStatus(status: String) = when (status) {
    "queued" -> "Demande en file d’attente"
    "ringing" -> "Un Agent est appelé"
    "accepted" -> "Appel en cours"
    "completed" -> "Appel terminé"
    "cancelled" -> "Demande annulée"
    "failed" -> "Appel interrompu"
    "missed" -> "Aucun Agent n’a pu prendre l’appel"
    "declined" -> "Demande refusée"
    else -> status
}

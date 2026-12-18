package cm.naxa.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

@Composable
internal fun NativeCourierWorkspaceScreen(
    repository: CourierRepository,
    onOpenNotifications: () -> Unit,
    onOpenSupport: () -> Unit,
    onProfile: () -> Unit = {},
    onLogout: () -> Unit
) {
    var missions by remember { mutableStateOf<List<CourierMission>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var busyMission by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var includeHistory by rememberSaveable { mutableStateOf(false) }
    var missionFilter by remember(includeHistory) { mutableStateOf<String?>(null) }
    val labels=missions.map { courierStatus(it.status) }
    val activeFilter=missionFilter?.takeIf { it in labels }
    val shown=missions.filter { activeFilter==null || courierStatus(it.status)==activeFilter }
    var handoverId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    suspend fun refresh() {
        loading = true
        error = null
        try {
            missions = repository.missions(includeHistory)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Impossible de charger les missions."
        } finally {
            loading = false
        }
    }

    fun changeMission(id: String, action: suspend () -> Unit) {
        if (busyMission != null || loading) return
        busyMission = id
        scope.launch {
            try {
                action()
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Impossible de mettre à jour la course."
            } finally {
                busyMission = null
            }
        }
    }

    LaunchedEffect(includeHistory) { refresh() }

    NaxaWorkspaceScaffold(
        title = "Livraisons",
        destinations = listOf(
            WorkspaceDestination("Courses", Icons.Outlined.LocalShipping, Icons.Rounded.LocalShipping),
            WorkspaceDestination("Historique", Icons.Outlined.History, Icons.Rounded.History),
            WorkspaceDestination("Alertes", Icons.Outlined.Notifications, Icons.Rounded.Notifications),
            WorkspaceDestination("Profil", Icons.Outlined.Person, Icons.Rounded.Person)
        ),
        selected = if (includeHistory) 1 else 0,
        onSelect = {
            if (it==2 && busyMission==null) onOpenNotifications()
            else if(it==3 && busyMission==null) onProfile()
            else if (busyMission == null && includeHistory != (it == 1)) {
                missions = emptyList()
                loading = true
                includeHistory = it == 1
            }
        },
        drawerActions = listOf(WorkspaceAction("Assistance", onOpenSupport)),
        menuActions = listOf(
            WorkspaceAction("Mon profil",onProfile),
            WorkspaceAction("Notifications", onOpenNotifications),
            WorkspaceAction("Actualiser") { if (!loading && busyMission == null) scope.launch { refresh() } },
            WorkspaceAction("Se déconnecter", onLogout)
        )
    ) { insets ->
        NaxaReadingPane(Modifier.fillMaxSize().padding(insets)) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(
                        if (includeHistory) "Mon activité" else if (loading || error!=null) "Mes courses" else "Mes courses · ${missions.size}",
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
                error?.let { message ->
                    item {
                        Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium) {
                            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                Text(message, color = MaterialTheme.colorScheme.onErrorContainer)
                                TextButton(onClick = { scope.launch { refresh() } }, enabled = !loading) {
                                    Text("Actualiser les courses")
                                }
                            }
                        }
                    }
                }
                if (includeHistory) item { CourierPerformance(repository) }
                if (loading) item { NaxaLoadingRows(Modifier.fillMaxWidth()) }
                if (!loading && missions.isEmpty() && error == null) {
                    item { WorkEmpty(if (includeHistory) "Aucune course dans l’historique." else "Aucune course disponible.") }
                }
                if(labels.distinct().size>1) item {
                    TaskFilters(labels,activeFilter) { if(!loading && busyMission==null) missionFilter=it }
                }
                items(shown, key = { it.id }) { mission ->
                    CourierMissionCard(
                        mission = mission,
                        enabled = busyMission == null && !loading,
                        onAccept = { changeMission(mission.id) { repository.accept(mission.id) } },
                        onPickup = { changeMission(mission.id) { repository.pickup(mission.id) } },
                        onArrive = { changeMission(mission.id) { repository.arrive(mission.id) } },
                        onRequestHandover = { handoverId = mission.id },
                        onDeclareCash = { received ->
                            changeMission(mission.id) { repository.declareCash(mission.id, received) }
                        },
                        onIntentError = { error = it }
                    )
                    if (mission.status in setOf("accepted", "picked_up", "arrived")) {
                        DeliveryConversation(mission.reservationId, mission.id, repository::conversation)
                    }
                }
            }
        }
    }

    val handover = missions.firstOrNull { it.id == handoverId && it.status == "arrived" && !it.courierConfirmed }
    if (handover != null) {
        AlertDialog(
            onDismissRequest = { handoverId = null },
            title = { Text("Confirmer la remise") },
            text = { Text("Validez uniquement après avoir remis le colis au client.") },
            confirmButton = {
                Button(enabled = !loading && busyMission == null, onClick = {
                    handoverId = null
                    changeMission(handover.id) { repository.confirmHandover(handover.id) }
                }) { Text("Confirmer la remise") }
            },
            dismissButton = { TextButton(onClick = { handoverId = null }) { Text("Annuler") } }
        )
    }
}

@Composable
private fun CourierMissionCard(
    mission: CourierMission,
    enabled: Boolean,
    onAccept: () -> Unit,
    onPickup: () -> Unit,
    onArrive: () -> Unit,
    onRequestHandover: () -> Unit,
    onDeclareCash: (Long) -> Unit,
    onIntentError: (String) -> Unit
) {
    val context = LocalContext.current
    val canContact = mission.status in setOf("accepted", "picked_up", "arrived")
    val destination = when (mission.status) {
        "accepted" -> mission.pharmacyDestination
        "picked_up", "arrived" -> mission.clientDestination
        else -> null
    }
    Card(colors = CardDefaults.cardColors(containerColor = NaxaCard), shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MissionMilestones(mission.status,courierStatus(mission.status))
            Text("Commande n° ${mission.reservationId.take(8)}", color = NaxaMuted)
            val place = listOfNotNull(mission.address, mission.district, mission.city).joinToString(" · ")
            Text(
                place.ifBlank { "Adresse disponible après acceptation" },
                style = MaterialTheme.typography.titleLarge,
                fontSize = 20.sp
            )
            mission.landmark?.let { Text("Repère · $it", color = NaxaMuted) }
            HorizontalDivider()
            mission.paymentStatus?.let { Text("Paiement · ${courierPaymentStatus(it)}", color = NaxaMuted) }
            mission.orderTotal?.let { Text("Commande · ${money(it)}", style = MaterialTheme.typography.titleMedium) }
            mission.deliveryFee?.let { Text("Livraison · ${money(it)}") }

            val phone = mission.phone?.filter { it.isDigit() || it == '+' }?.takeIf { it.length in 7..16 }
            if (canContact && phone != null) {
                OutlinedButton(
                    onClick = { openCourierIntent(context, Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null)), onIntentError) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                ) { Icon(Icons.Rounded.Call,null); Spacer(Modifier.width(10.dp)); Text("Appeler le client") }
            }
            if (destination != null) {
                val map = Uri.parse("https://www.google.com/maps/dir/").buildUpon()
                    .appendQueryParameter("api", "1")
                    .appendQueryParameter("destination", "${destination.latitude},${destination.longitude}")
                    .appendQueryParameter("travelmode", "driving").build()
                Button(
                    onClick = { openCourierIntent(context, Intent(Intent.ACTION_VIEW, map), onIntentError) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    )
                ) {
                    Icon(Icons.Rounded.Directions,null)
                    Spacer(Modifier.width(10.dp))
                    Text(if (mission.status == "accepted") "Itinéraire vers la pharmacie" else "Itinéraire vers le client")
                }
            }

            when (mission.status) {
                "available" -> CourierAction("Accepter cette livraison", enabled, onAccept)
                "accepted" -> CourierAction("Confirmer le retrait du colis", enabled, onPickup)
                "picked_up" -> CourierAction("Signaler mon arrivée", enabled, onArrive)
                "arrived" -> {
                    Text(if (mission.customerConfirmed) "Le client a confirmé la réception." else "Confirmation du client en attente.")
                    val cashDue = mission.cashDue
                    if (mission.paymentMode == "especes_livraison" && mission.paymentStatus != "effectue") {
                        if (mission.cashDeclared) Text("Espèces déclarées. Validation en caisse en attente.")
                        else if (cashDue != null) {
                            CourierCashForm(cashDue, enabled, onDeclareCash)
                        }
                    }
                    if (mission.courierConfirmed) {
                        Text("Remise confirmée par le livreur.", color = NaxaGreen)
                    } else {
                        CourierHandover(enabled, onRequestHandover)
                    }
                }
            }
        }
    }
}

@Composable
private fun CourierCashForm(due: Long, enabled: Boolean, onDeclare: (Long) -> Unit) {
    var received by rememberSaveable(due) { mutableStateOf(due.toString()) }
    val amount = received.toLongOrNull()?.takeIf { it >= due }
    OutlinedTextField(
        value = received,
        onValueChange = { received = it.filter(Char::isDigit).take(15) },
        label = { Text("Espèces reçues · ${money(due)} à encaisser") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    if(amount!=null) Text("Monnaie à rendre · ${money(amount-due)}",style=MaterialTheme.typography.titleMedium)
    else if(received.isNotBlank()) Text("Montant insuffisant pour cette remise.",color=MaterialTheme.colorScheme.error)
    else Text("Indiquez le montant reçu.",style=MaterialTheme.typography.bodySmall,color=NaxaMuted)
    CourierAction("Déclarer les espèces reçues", enabled && amount != null) {
        amount?.let(onDeclare)
    }
}

@Composable
private fun CourierHandover(enabled: Boolean, onRequest: () -> Unit) {
    var position by remember { mutableFloatStateOf(0f) }
    Text("Glisser pour confirmer la remise", style = MaterialTheme.typography.labelLarge)
    Slider(
        value = position,
        onValueChange = { position = it },
        enabled = enabled,
        onValueChangeFinished = {
            if (position >= 0.96f) onRequest()
            position = 0f
        },
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Glisser pour confirmer la remise" }
    )
    OutlinedButton(
        onClick = onRequest, enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
    ) { Text("Confirmer la remise") }
}

@Composable
private fun CourierAction(label: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
    ) { Text(label) }
}

private fun openCourierIntent(context: Context, intent: Intent, onError: (String) -> Unit) {
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        onError("Aucune application ne peut ouvrir cette action.")
    }
}

private fun courierStatus(status: String): String = when (status) {
    "available" -> "À accepter"
    "accepted" -> "Retrait à la pharmacie"
    "picked_up" -> "En cours de livraison"
    "arrived" -> "Remise au client"
    "delivered" -> "Livrée"
    "failed" -> "Incident signalé"
    "cancelled" -> "Annulée"
    else -> "Statut indisponible"
}

private fun courierPaymentStatus(status: String): String = when (status) {
    "effectue" -> "effectué"
    "annule" -> "annulé"
    "en_attente" -> "en attente"
    else -> "à vérifier"
}

private fun money(value: Long): String = NumberFormat.getIntegerInstance(Locale.FRANCE).format(value) + " FCFA"

@Composable
private fun CourierPerformance(repository: CourierRepository) {
    var data by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(retry) {
        failed = false
        try { data = repository.performance() }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { failed = true }
    }
    val report = data
    if (failed) TextButton({ retry++ }) { Text("Recharger mes performances") }
    else if (report == null) LinearProgressIndicator()
    else {
        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Mes 30 derniers jours", style = MaterialTheme.typography.titleLarge)
                CourierAcceptance(report.valueOfField("total").toLongOrNull(),report.valueOfField("acceptance_rate").toDoubleOrNull())
                listOf("delivered" to "Livrées", "in_progress" to "En cours",
                    "avg_accept_minutes" to "Prise en charge (min)", "avg_delivery_minutes" to "Livraison (min)").forEach { (key, label) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(label,Modifier.weight(1f))
                        Text(if (report.isNull(key)) "—" else report.getString(key), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

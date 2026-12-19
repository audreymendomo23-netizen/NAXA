package cm.naxa.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.key
import androidx.compose.material3.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CancellationException
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun NativeClientHistoryScreen(
    repository: ClientHistoryRepository,
    clientId: String,
    onOpenOrder: (String) -> Unit
) {
    var snapshot by remember(clientId) { mutableStateOf<ClientHistorySnapshot?>(null) }
    var loading by remember(clientId) { mutableStateOf(true) }
    var error by remember(clientId) { mutableStateOf<String?>(null) }
    var showPurchases by rememberSaveable(clientId) { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var search by remember(clientId,showPurchases) { mutableStateOf("") }
    var orderLimit by rememberSaveable(clientId) { mutableIntStateOf(6) }
    var paidLimit by rememberSaveable(clientId) { mutableIntStateOf(8) }

    LaunchedEffect(clientId,retry) {
        loading = true
        error = null
        try {
            snapshot = repository.load(clientId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            error = exception.message ?: "Historique indisponible. Réessayez."
        } finally {
            loading = false
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Text("Mon activité",style=MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        NaxaBinarySegmentedControl(
            secondSelected = showPurchases,
            firstLabel = "Commandes",
            secondLabel = "Achats confirmés",
            onSelect = { showPurchases = it }
        )
        if (loading) {
            Spacer(Modifier.height(20.dp))
            NaxaLoadingRows(label="Recherche de vos opérations")
        } else if (error != null) {
            Spacer(Modifier.height(12.dp))
            RecoveryNotice(error!!) { retry++ }
        } else {
            val data = snapshot ?: ClientHistorySnapshot(emptyList(), emptyList(), false)
            if (!showPurchases) {
                val matching=data.reservations.filter { order ->
                    search.isBlank() || listOf(order.pharmacy,shortId(order.id),order.paymentReference.orEmpty(),
                        statusLabel(order.orderStatus ?: order.status),formatDate(order.createdAt)).any { it.matchesNaxaQuery(search) }
                }
                if(data.reservations.size>1 || search.isNotBlank()) {
                    LocalSearch("Pharmacie, référence, date ou statut",search) { search=it;orderLimit=6 }
                    if(search.isNotBlank()) ResultCount(matching.size,data.reservations.size) { search="" }
                }
                val visible = matching.take(orderLimit)
                if (visible.isEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(if(search.isNotBlank()) "Aucun résultat pour cette recherche." else "Aucune commande ou réservation enregistrée.", color = NaxaMuted, fontSize = 13.sp)
                }
                visible.forEach { order ->
                    key(order.id) {
                        ReservationHistoryCard(order, if (order.mode == "commande") ({ onOpenOrder(order.id) }) else null)
                        if (order.mode != "commande") ClientAssuranceProposalPanel(repository.assurance, clientId, order.id)
                    }
                }
                if (matching.size > visible.size) {
                    TextButton({orderLimit+=6}) { Text("Voir les commandes précédentes · ${visible.size}/${matching.size}") }
                }
            } else if (data.purchasesUnavailable) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Achats indisponibles. Vos réservations restent dans Commandes.",
                    color = NaxaOnAmber, fontSize = 12.sp
                )
            } else {
                val paid = data.purchases.filter { it.status == "payee" || it.status == "retiree" }
                val matching=paid.filter { entry ->
                    search.isBlank() || listOfNotNull(entry.medicine,entry.pharmacy,entry.dosage,entry.form,
                        entry.paymentReference,formatDate(entry.purchasedAt ?: entry.createdAt)).any { it.matchesNaxaQuery(search) }
                }
                if(paid.size>1 || search.isNotBlank()) {
                    LocalSearch("Produit, pharmacie, date ou référence",search) { search=it;paidLimit=8 }
                    if(search.isNotBlank()) ResultCount(matching.size,paid.size) { search="" }
                }
                val visible = matching.take(paidLimit)
                if (visible.isEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(if(search.isNotBlank()) "Aucun achat pour cette recherche." else "Aucun achat payé ou retiré n'est enregistré.", color = NaxaMuted, fontSize = 13.sp)
                }
                visible.forEach { PurchaseHistoryCard(it) }
                if (matching.size > visible.size) {
                    TextButton({paidLimit+=8}) { Text("Voir les achats précédents · ${visible.size}/${matching.size}") }
                }
            }
        }
    }
}

@Composable
private fun ReservationHistoryCard(item: ClientReservationHistory, onOpen: (() -> Unit)? = null, eventLimit: Int = 5) {
    var expanded by rememberSaveable(item.id) { mutableStateOf(false) }
    val state=item.orderStatus ?: item.status
    val colour=when(state.lowercase(Locale.ROOT)) {
        "annulee","annule","cancelled","expiree","expired","failed","refusee" -> MaterialTheme.colorScheme.error
        "livree","retiree","payee","confirmee","acceptee" -> NaxaGreen
        else -> NaxaMuted
    }
    Column(Modifier.fillMaxWidth().padding(vertical=14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
        Text("${if(item.mode=="commande") "Commande" else "Réservation"} · ${shortId(item.id)}",
            style=MaterialTheme.typography.labelLarge,color=NaxaMuted)
        Text(item.pharmacy,style=MaterialTheme.typography.titleLarge)
        Text(statusLabel(state),style=MaterialTheme.typography.titleMedium,color=colour)
        Text(formatDate(item.createdAt),style=MaterialTheme.typography.bodySmall,color=NaxaMuted)
        Text(money(item.total),style=MaterialTheme.typography.headlineSmall)
        Text("Paiement · ${statusLabel(item.paymentStatus)}",style=MaterialTheme.typography.bodyMedium)
        item.paymentReference?.takeIf { it.isNotBlank() }?.let {
            Text("Référence · $it",color=NaxaMuted,style=MaterialTheme.typography.bodySmall)
        }
        if(onOpen!=null) FilledTonalButton(onOpen,Modifier.fillMaxWidth().heightIn(min=48.dp)) { Text("Suivre la commande") }
        if(item.events.isNotEmpty()) {
            TextButton({expanded=!expanded}) {
                Text(if(expanded)"Masquer les étapes" else "Voir la chronologie")
            }
            AnimatedVisibility(expanded) {
                Column {
                    val events=item.events.take(eventLimit)
                    events.forEachIndexed { index,event ->
                        DeliveryHistoryLine(eventLabel(event.eventType)+(event.toStatus?.let { " · ${statusLabel(it)}" } ?: ""),
                            formatDate(event.occurredAt),index==0,index==events.lastIndex)
                    }
                }
            }
        }
    }
    HorizontalDivider()
}

@Composable
internal fun NativeClientOrderDetailScreen(
    repository: ClientHistoryRepository,
    clientId: String,
    orderId: String,
    auth: AuthRepository,
    onBack: () -> Unit
) {
    val actionsRepository = remember(auth) { NativePatientOrderActionsRepository(auth) }
    var request by remember(clientId, orderId) { mutableIntStateOf(0) }
    var order by remember(clientId, orderId) { mutableStateOf<ClientReservationHistory?>(null) }
    var loading by remember(clientId, orderId) { mutableStateOf(true) }
    var error by remember(clientId, orderId) { mutableStateOf<String?>(null) }
    LaunchedEffect(clientId, orderId, request) {
        loading = true
        error = null
        try {
            order = repository.loadOrder(clientId, orderId)
            if (order == null) error = "Cette commande est indisponible."
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            error = "Le suivi n’a pas pu être actualisé."
        } finally {
            loading = false
        }
    }

    NaxaReadingPane(Modifier.fillMaxSize().navigationBarsPadding()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Retour") }
                Text("Suivi de commande", style = MaterialTheme.typography.headlineSmall)
            }
            if (loading) NaxaLoadingRows(label="Actualisation du suivi")
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            order?.let { current ->
                ReservationHistoryCard(current, eventLimit = 25)
                if (!loading && error == null) {
                    androidx.compose.runtime.key(clientId, orderId, request) {
                        ClientAssuranceProposalPanel(repository.assurance, clientId, current.id)
                        ClientReceipt(actionsRepository,current)
                        NativePatientOrderActions(current, actionsRepository, clientId, refreshOrder = { request++ })
                    }
                }
            }
            OutlinedButton(onClick = { request++ }, enabled = !loading) { Text("Actualiser le suivi") }
        }
    }
}

@Composable
private fun PurchaseHistoryCard(item: ClientPurchaseLine) {
    Column(Modifier.fillMaxWidth().padding(vertical=14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
        Text(item.pharmacy,style=MaterialTheme.typography.labelLarge,color=NaxaMuted)
        Text(listOfNotNull(item.medicine,item.dosage,item.form).joinToString(" · "),style=MaterialTheme.typography.titleMedium)
        Text("Quantité ${item.quantity} · ${money(item.lineTotal)}",style=MaterialTheme.typography.titleSmall)
        Text("${formatDate(item.purchasedAt ?: item.createdAt)} · ${statusLabel(item.status)}",style=MaterialTheme.typography.bodySmall,color=NaxaMuted)
        item.paymentReference?.takeIf { it.isNotBlank() }?.let {
            Text("Référence · $it",style=MaterialTheme.typography.bodySmall,color=NaxaMuted)
        }
    }
    HorizontalDivider()
}

private fun money(value: Long): String = NumberFormat.getIntegerInstance(Locale.FRANCE).format(value) + " FCFA"
private fun shortId(value: String): String = value.take(8).uppercase(Locale.ROOT)
private fun statusLabel(value: String): String = when (value.lowercase(Locale.ROOT)) {
    "en_attente" -> "En attente"
    "en_attente_pharmacie" -> "En attente de la pharmacie"
    "acceptee" -> "Acceptée par la pharmacie"
    "livreur_assigne" -> "Livreur attribué"
    "en_livraison" -> "En cours de livraison"
    "livree" -> "Livrée"
    "confirmee" -> "Confirmée"
    "payee", "effectue" -> "Payée"
    "retiree" -> "Retirée"
    "annulee", "annule", "cancelled" -> "Annulée"
    "expiree", "expired" -> "Expirée"
    "preparation" -> "En préparation"
    "prete" -> "Prête au retrait"
    "a_verifier", "pending" -> "À vérifier"
    else -> "État à vérifier"
}
private fun eventLabel(value: String): String = when (value) {
    "reservation_created" -> "Réservation créée"
    "status_changed" -> "Statut modifié"
    "payment_declared" -> "Paiement signalé"
    "payment_verified" -> "Paiement vérifié"
    "delivery_status_changed" -> "Commande mise à jour"
    else -> statusLabel(value)
}
private fun formatDate(value: String): String {
    if (value.isBlank()) return "Date non renseignée"
    return try {
        val instant = runCatching { Instant.parse(value) }.getOrElse { java.time.OffsetDateTime.parse(value).toInstant() }
        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.FRANCE)
            .withZone(ZoneId.systemDefault()).format(instant)
    } catch (_: Exception) {
        value.take(16).replace('T', ' ')
    }
}

@Composable
private fun ClientAssuranceProposalPanel(service: ClientAssuranceProposals, owner: String, reservation: String) {
    var expanded by remember(owner, reservation) { mutableStateOf(false) }
    var revision by remember(owner, reservation) { mutableIntStateOf(0) }
    var rows by remember(owner, reservation) { mutableStateOf<List<ClientAssuranceProposal>?>(null) }
    var readFailed by remember(owner, reservation) { mutableStateOf(false) }
    var submitError by remember(owner, reservation) { mutableStateOf<String?>(null) }
    var busy by remember(owner, reservation) { mutableStateOf(false) }
    var selection by remember(owner, reservation) { mutableStateOf<Pair<ClientAssuranceProposal, Boolean>?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(service, owner, reservation, expanded, revision) {
        if (expanded) {
            rows = null
            readFailed = false
            try {
                rows = service.read(owner, reservation)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                readFailed = true
            }
        }
    }

    TextButton(
        onClick = { if (expanded) rows = null; expanded = !expanded },
        enabled = !busy,
        modifier = Modifier.heightIn(min = 48.dp)
    ) { Text(if (expanded) "Masquer les propositions d’assurance" else "Voir les propositions d’assurance") }

    if (expanded) {
        if (readFailed) RecoveryNotice("Vos propositions sont indisponibles.") { revision++ }
        else if (rows == null) NaxaLoadingRows(label = "Recherche de vos propositions")
        else if (rows?.isEmpty() == true) Text("Aucune proposition d’assurance pour ce dossier.")
        submitError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        val pending = rows.orEmpty().filter { it.status == "proposee" }.singleOrNull()
        rows.orEmpty().forEach { proposal ->
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(when (proposal.status) {
                    "proposee" -> "Proposition de la pharmacie"
                    "acceptee" -> "Proposition acceptée"
                    "refusee" -> "Proposition refusée"
                    else -> "Proposition remplacée"
                }, style = MaterialTheme.typography.titleSmall)
                Text("Part assureur : ${money(proposal.insurerAmount)}")
                Text("À votre charge : ${money(proposal.clientAmount)}")
                if (proposal.reason.isNotBlank()) Text(proposal.reason, style = MaterialTheme.typography.bodySmall)
                if (pending?.id == proposal.id) {
                    Button(onClick = { selection = proposal to true }, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Accepter la proposition")
                    }
                    OutlinedButton(onClick = { selection = proposal to false }, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Refuser la proposition")
                    }
                }
            }
        }
    }

    selection?.let { (proposal, accept) ->
        AlertDialog(
            onDismissRequest = { selection = null },
            title = { Text(if (accept) "Accepter cette proposition ?" else "Refuser cette proposition ?") },
            text = {
                Text(if (accept) "Votre part sera de ${money(proposal.clientAmount)}. Aucun paiement ne sera effectué."
                    else "Votre refus sera enregistré. Aucun paiement ne sera effectué.")
            },
            dismissButton = { TextButton(onClick = { selection = null }) { Text("Annuler") } },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    if (!busy) {
                        selection = null
                        busy = true
                        submitError = null
                        scope.launch {
                            try {
                                service.decide(proposal.id, accept)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                submitError = "La décision n’a pas pu être confirmée. Vérifiez l’état affiché avant de réessayer."
                            } finally {
                                rows = null
                                revision++
                                busy = false
                            }
                        }
                    }
                }) { Text(if (accept) "Accepter" else "Refuser") }
            }
        )
    }
}

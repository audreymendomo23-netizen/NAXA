package cm.naxa.app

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
    var showPurchases by remember(clientId) { mutableStateOf(false) }

    LaunchedEffect(clientId) {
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
        Text("Mes achats et commandes", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = NaxaInk)
        Spacer(Modifier.height(5.dp))
        Text(
            "Données de votre compte NAXA. Les états reflètent les informations enregistrées par la pharmacie.",
            fontSize = 12.sp, color = NaxaMuted
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !showPurchases, onClick = { showPurchases = false }, label = { Text("Commandes") })
            FilterChip(selected = showPurchases, onClick = { showPurchases = true }, label = { Text("Achats confirmés") })
        }
        if (loading) {
            Spacer(Modifier.height(20.dp))
            CircularProgressIndicator()
        } else if (error != null) {
            Spacer(Modifier.height(12.dp))
            Text(error!!, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
        } else {
            val data = snapshot ?: ClientHistorySnapshot(emptyList(), emptyList(), false)
            if (!showPurchases) {
                val visible = data.reservations.take(50)
                if (visible.isEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Aucune commande ou réservation enregistrée.", color = NaxaMuted, fontSize = 13.sp)
                }
                visible.forEach { order ->
                    ReservationHistoryCard(order, if (order.mode == "commande") ({ onOpenOrder(order.id) }) else null)
                }
                if (data.reservations.size > visible.size) {
                    Text("50 dernières commandes affichées sur ${data.reservations.size}.", color = NaxaMuted, fontSize = 11.sp)
                }
            } else if (data.purchasesUnavailable) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Le détail des achats n'est pas disponible dans cet environnement. Les réservations restent consultables dans l'onglet Commandes.",
                    color = NaxaOnAmber, fontSize = 12.sp
                )
            } else {
                val visible = data.purchases.filter { it.status == "payee" || it.status == "retiree" }.take(60)
                if (visible.isEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Aucun achat payé ou retiré n'est enregistré.", color = NaxaMuted, fontSize = 13.sp)
                }
                visible.forEach { PurchaseHistoryCard(it) }
                if (data.purchases.size > visible.size) {
                    Text("Les 60 dernières lignes d'achat sont affichées.", color = NaxaMuted, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun ReservationHistoryCard(item: ClientReservationHistory, onOpen: (() -> Unit)? = null, eventLimit: Int = 5) {
    Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), colors = CardDefaults.cardColors(containerColor = NaxaCard)) {
        Column(Modifier.padding(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(item.pharmacy, color = NaxaInk, fontWeight = FontWeight.Bold)
                    Text("${if (item.mode == "commande") "Commande" else "Réservation"} · ${shortId(item.id)}", color = NaxaMuted, fontSize = 11.sp)
                }
                Text(statusLabel(item.orderStatus ?: item.status), color = NaxaGreen, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
            }
            Spacer(Modifier.height(6.dp))
            Text("${formatDate(item.createdAt)} · ${money(item.total)}", color = NaxaMuted, fontSize = 12.sp)
            Text("Paiement : ${statusLabel(item.paymentStatus)}", color = NaxaMuted, fontSize = 12.sp)
            item.paymentReference?.takeIf { it.isNotBlank() }?.let {
                Text("Référence : $it", color = NaxaMuted, fontSize = 11.sp)
            }
            if (item.events.isNotEmpty()) {
                Spacer(Modifier.height(9.dp))
                Text("Chronologie", color = NaxaInk, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                item.events.take(eventLimit).forEach { event ->
                    Text(
                        "• ${eventLabel(event.eventType)} · ${formatDate(event.occurredAt)}" +
                            (event.toStatus?.let { " · ${statusLabel(it)}" } ?: ""),
                        color = NaxaMuted, fontSize = 11.sp
                    )
                }
            }
            onOpen?.let { OutlinedButton(onClick = it) { Text("Suivre la commande") } }
        }
    }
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
            if (loading) CircularProgressIndicator()
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            order?.let { current ->
                ReservationHistoryCard(current, eventLimit = 25)
                if (!loading && error == null) {
                    androidx.compose.runtime.key(clientId, orderId, request) {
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
    Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), colors = CardDefaults.cardColors(containerColor = NaxaCard)) {
        Column(Modifier.padding(14.dp)) {
            Text(item.pharmacy, color = NaxaInk, fontWeight = FontWeight.Bold)
            Text("${item.medicine}${item.dosage?.let { " · $it" } ?: ""}${item.form?.let { " · $it" } ?: ""}", color = NaxaInk, fontSize = 14.sp)
            Text("Quantité : ${item.quantity} · ${money(item.lineTotal)}", color = NaxaMuted, fontSize = 12.sp)
            Text("${formatDate(item.purchasedAt ?: item.createdAt)} · ${statusLabel(item.status)}", color = NaxaMuted, fontSize = 11.sp)
            item.paymentReference?.takeIf { it.isNotBlank() }?.let {
                Text("Référence paiement : $it", color = NaxaMuted, fontSize = 11.sp)
            }
        }
    }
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
    else -> value.replace('_', ' ').replaceFirstChar { it.uppercase(Locale.FRENCH) }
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

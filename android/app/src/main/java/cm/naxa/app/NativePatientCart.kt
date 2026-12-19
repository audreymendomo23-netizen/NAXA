package cm.naxa.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID

internal const val NativeCartLimit = 10

data class NativePartnerOffer(
    val pharmacyId: String,
    val pharmacyName: String,
    val maxQuantity: Int,
    val unitPrice: Long?
)

@Serializable
internal data class NativeCartLine(
    val productId: String,
    val productName: String,
    val pharmacyId: String,
    val pharmacyName: String,
    val maxQuantity: Int,
    val unitPrice: Long?,
    val quantity: Int
) {
    internal fun isValid(): Boolean =
        isNaxaUuid(productId) && isNaxaUuid(pharmacyId) &&
            productName.isNotBlank() && pharmacyName.isNotBlank() &&
            maxQuantity in 1..NativeCartLimit && quantity in 1..maxQuantity &&
            (unitPrice == null || unitPrice in 0..Int.MAX_VALUE.toLong())
}

@Serializable
private data class NativeCartSnapshot(
    val lines: List<NativeCartLine>,
    val drafts: List<NativeReservationDraft>,
    val deliveryDrafts: Map<String, String> = emptyMap(),
    val creditDrafts: Map<String, String> = emptyMap()
)

internal class NativeCartState(
    initial: List<NativeCartLine> = emptyList(),
    restoredDrafts: List<NativeReservationDraft> = emptyList(),
    restoredDeliveryDrafts: Map<String, String> = emptyMap(),
    restoredCreditDrafts: Map<String, String> = emptyMap()
) {
    var lines by mutableStateOf(
        initial.filter { it.isValid() }.distinctBy { it.pharmacyId to it.productId }.take(NativeCartLimit)
    )
        private set

    var drafts by mutableStateOf(restoredDrafts.associateBy { it.pharmacyId })
        private set

    var deliveryDrafts by mutableStateOf(restoredDeliveryDrafts.filter { (pharmacy, quote) ->
        isNaxaUuid(pharmacy) && isNaxaUuid(quote) && pharmacy !in drafts && lines.any { it.pharmacyId == pharmacy }
    })
        private set

    var creditDrafts by mutableStateOf(restoredCreditDrafts.filter { (pharmacy, path) ->
        isNaxaUuid(pharmacy) && NativeCreditPolicy.validProofPath(path) &&
            pharmacy !in drafts && pharmacy !in deliveryDrafts && lines.any { it.pharmacyId == pharmacy }
    })
        private set

    fun hasPending(pharmacyId: String): Boolean =
        pharmacyId in drafts || pharmacyId in deliveryDrafts || pharmacyId in creditDrafts

    fun prepareCredit(pharmacyId: String, proofPath: String): List<NativeCartLine> {
        if (hasPending(pharmacyId) || creditDrafts.isNotEmpty() || !NativeCreditPolicy.validProofPath(proofPath)) return emptyList()
        val group = lines.filter { it.pharmacyId == pharmacyId }
        if (group.isNotEmpty()) creditDrafts = creditDrafts + (pharmacyId to proofPath)
        return group
    }

    fun finishCredit(pharmacyId: String, proofPath: String, requestId: String?) {
        if (creditDrafts[pharmacyId] != proofPath || (requestId != null && !isNaxaUuid(requestId))) return
        creditDrafts = creditDrafts - pharmacyId
        if (requestId != null) lines = lines.filterNot { it.pharmacyId == pharmacyId }
    }

    fun prepareDelivery(pharmacyId: String, quoteId: String): List<NativeCartLine> {
        if (hasPending(pharmacyId) || !isNaxaUuid(quoteId)) return emptyList()
        val group = lines.filter { it.pharmacyId == pharmacyId }
        if (group.isNotEmpty()) deliveryDrafts = deliveryDrafts + (pharmacyId to quoteId)
        return group
    }

    fun finishDelivery(pharmacyId: String, quoteId: String, orderId: String?) {
        if (deliveryDrafts[pharmacyId] != quoteId) return
        deliveryDrafts = deliveryDrafts - pharmacyId
        if (orderId != null) lines = lines.filterNot { it.pharmacyId == pharmacyId }
    }

    fun prepareReservation(pharmacyId: String): NativeReservationDraft? {
        if (pharmacyId in deliveryDrafts || pharmacyId in creditDrafts) return null
        drafts[pharmacyId]?.let { return it }
        val group = lines.filter { it.pharmacyId == pharmacyId }
        if (group.isEmpty()) return null
        return NativeReservationDraft(UUID.randomUUID().toString(), pharmacyId, group).also { draft ->
            drafts = drafts + (pharmacyId to draft)
        }
    }

    fun finishReservation(draft: NativeReservationDraft) {
        if (drafts[draft.pharmacyId] != draft) return
        drafts = drafts - draft.pharmacyId
        lines = lines.filterNot { it.pharmacyId == draft.pharmacyId }
    }

    fun releaseAfterStockRejection(draft: NativeReservationDraft) {
        if (drafts[draft.pharmacyId] == draft) drafts = drafts - draft.pharmacyId
    }

    fun add(medicine: NativeMedicine, offer: NativePartnerOffer): Boolean {
        val id = medicine.localProductId ?: return false
        if (hasPending(offer.pharmacyId)) return false
        if (medicine.availability != "disponible" || offer !in medicine.partnerOffers) return false
        val existing = lines.firstOrNull { it.pharmacyId == offer.pharmacyId && it.productId == id }
        if (existing == null && lines.size >= NativeCartLimit) return false
        if (existing != null && existing.quantity > offer.maxQuantity) return false
        val line = NativeCartLine(
            id, medicine.name.take(160), offer.pharmacyId, offer.pharmacyName.take(160),
            offer.maxQuantity, offer.unitPrice, existing?.quantity ?: 1
        )
        if (!line.isValid()) return false
        lines = if (existing == null) lines + line else lines.map { if (it == existing) line else it }
        return true
    }

    fun changeQuantity(line: NativeCartLine, quantity: Int) {
        if (hasPending(line.pharmacyId)) return
        lines = lines.map {
            if (it.pharmacyId == line.pharmacyId && it.productId == line.productId && quantity in 1..it.maxQuantity) {
                it.copy(quantity = quantity)
            } else it
        }
    }

    fun remove(line: NativeCartLine) {
        if (hasPending(line.pharmacyId)) return
        lines = lines.filterNot { it.pharmacyId == line.pharmacyId && it.productId == line.productId }
    }

    companion object {
        val saver = Saver<NativeCartState, String>(
            save = { Json.encodeToString(NativeCartSnapshot(it.lines, it.drafts.values.toList(), it.deliveryDrafts, it.creditDrafts)) },
            restore = { serialized ->
                runCatching { Json.decodeFromString<NativeCartSnapshot>(serialized) }
                    .map { NativeCartState(it.lines, it.drafts, it.deliveryDrafts, it.creditDrafts) }
                    .getOrElse {
                        NativeCartState(runCatching { Json.decodeFromString<List<NativeCartLine>>(serialized) }.getOrDefault(emptyList()))
                    }
            }
        )
    }
}

@Composable
internal fun NativePatientCartScreen(
    cart: NativeCartState,
    repository: NativePatientReservationRepository,
    deliveryQuotes: NativePatientDeliveryQuoteRepository,
    pharmacies: PharmacyRepository,
    creditRepository: NativePatientCreditRepository,
    clientId: String,
    basketSearch: suspend (List<NativeCartLine>, Double, Double) -> List<CompleteBasketPharmacy>,
    onOpenOrder: (String) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var quotePharmacy by remember { mutableStateOf<Pair<String, String>?>(null) }
    var selectedPharmacy by remember { mutableStateOf<String?>(null) }
    var creditPharmacy by remember(clientId) { mutableStateOf<Pair<String, String>?>(null) }
    var sending by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var latestOrder by remember { mutableStateOf<String?>(null) }

    fun sendDelivery(pharmacyId: String, quoteId: String, operation: suspend () -> String?) {
        sending = true
        status = null
        latestOrder = null
        scope.launch {
            try {
                val receipt = operation()
                latestOrder = receipt
                cart.finishDelivery(pharmacyId, quoteId, receipt)
                status = if (receipt == null) "Aucune commande enregistrée. Demandez un nouveau devis."
                    else "Demande de livraison envoyée · $receipt"
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                status = "Statut indisponible. Vérifiez la demande avant de la renouveler."
            } finally {
                sending = false
            }
        }
    }

    fun sendCredit(pharmacyId: String, path: String, operation: suspend () -> String?) {
        if (sending) return
        sending = true
        status = null
        latestOrder = null
        scope.launch {
            try {
                val receipt = operation()
                cart.finishCredit(pharmacyId, path, receipt)
                status = if (receipt == null) "Aucune demande enregistrée. Cette tentative est clôturée."
                    else "Demande de crédit transmise · $receipt. En attente de décision."
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { status = "Résultat non confirmé. Vérifiez cette demande de crédit avant tout nouvel essai." }
            finally { sending = false }
        }
    }

    creditPharmacy?.let { (id, name) ->
        NativeCreditDialog(name, creditRepository, onSubmit = { proof, phone, date ->
            val path = creditRepository.newProofPath(clientId, proof.mime)
            val group = cart.prepareCredit(id, path)
            creditPharmacy = null
            if (group.isNotEmpty()) sendCredit(id, path) {
                creditRepository.submit(id, path, proof, group, phone, date)
            }
        }, onClose = { creditPharmacy = null })
    }

    quotePharmacy?.let { (id, name) ->
        NativePatientDeliveryQuoteDialog(
            id, name, deliveryQuotes, pharmacies,
            onSubmit = { quote, address ->
                val lines = cart.prepareDelivery(id, quote.id)
                quotePharmacy = null
                if (lines.isNotEmpty()) sendDelivery(id, quote.id) {
                    deliveryQuotes.submit(id, quote.id, lines, address)
                }
            },
            onClose = { quotePharmacy = null }
        )
    }

    val confirmation = selectedPharmacy?.let { pharmacy -> cart.lines.filter { it.pharmacyId == pharmacy } }
    if (!confirmation.isNullOrEmpty()) {
        AlertDialog(
            onDismissRequest = { selectedPharmacy = null },
            title = { Text("Réserver à ${confirmation.first().pharmacyName} ?") },
            text = { Text("Le stock est vérifié à la confirmation. Le paiement est à convenir avec la pharmacie.") },
            confirmButton = {
                Button(enabled = !sending, onClick = {
                    val draft = cart.prepareReservation(confirmation.first().pharmacyId)
                    selectedPharmacy = null
                    if (draft != null) {
                        sending = true
                        status = null
                        scope.launch {
                            try {
                                val receipt = repository.reserve(draft)
                                cart.finishReservation(draft)
                                status = "Réservation confirmée · ${receipt.id}"
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: NativeReservationStockUnavailable) {
                                cart.releaseAfterStockRejection(draft)
                                status = "Le stock a changé. Vérifiez les offres puis ajustez le panier."
                            } catch (_: Exception) {
                                status = "Confirmation indisponible. Reprenez la même demande."
                            } finally {
                                sending = false
                            }
                        }
                    }
                }) { Text("Confirmer la réservation") }
            },
            dismissButton = { TextButton(onClick = { selectedPharmacy = null }) { Text("Retour") } }
        )
    }
    val haptics = LocalHapticFeedback.current
    val groups = cart.lines.groupBy { it.pharmacyId }
    var activeOffice by rememberSaveable { mutableStateOf<String?>(null) }
    val currentOffice = activeOffice?.takeIf { it in groups } ?: groups.keys.firstOrNull()
    var removing by remember { mutableStateOf<NativeCartLine?>(null) }
    removing?.let { line ->
        AlertDialog(onDismissRequest={ removing=null },
            title={Text("Retirer du panier ?")},
            text={Text(line.productName+" × "+line.quantity+" · "+line.pharmacyName)},
            dismissButton={TextButton({ removing=null }) { Text("Conserver") }},
            confirmButton={ TextButton({
                removing=null
                if (line in cart.lines && !cart.hasPending(line.pharmacyId)) {
                    cart.remove(line)
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            },enabled=!sending && !cart.hasPending(line.pharmacyId)) { Text("Retirer",color=MaterialTheme.colorScheme.error) } })
    }
    val scroll=rememberScrollState()
    NaxaReadingPane(Modifier.fillMaxSize().navigationBarsPadding()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Retour") }
                Text("Mon panier", style = MaterialTheme.typography.headlineMedium)
            }
            status?.let { CareNotice(it) }
            latestOrder?.let { id ->
                OutlinedButton(onClick = { onOpenOrder(id) }) { Text("Suivre la commande") }
            }
            if (cart.lines.isEmpty()) {
                CareHero(R.drawable.naxa_cart,"Votre panier est vide","Mes achats")
                OutlinedButton(onClick = onBack) { Text("Revenir au catalogue") }
            }
            if (cart.lines.isNotEmpty()) {
                Text("Les quantités et prix sont à confirmer avant la commande.")
                key(cart.lines) { CompleteBasketSearch(cart.lines,basketSearch) }
            }
            if (groups.size>1) {
                Text("Choisir une pharmacie",style=MaterialTheme.typography.titleLarge)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    groups.forEach { (office,lines) ->
                        FilterChip(office==currentOffice,{
                            activeOffice=office
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },label={Text(lines.first().pharmacyName+" · "+lines.sumOf { it.quantity })},enabled=!sending)
                    }
                }
            }
            groups.filterKeys { it==currentOffice }.forEach { (pharmacyId, items) ->
                val pending = cart.hasPending(pharmacyId)
                val deliveryDraft = cart.deliveryDrafts[pharmacyId]
                val creditDraft = cart.creditDrafts[pharmacyId]
                Card(modifier=Modifier.animateContentSize(),colors = CardDefaults.cardColors(containerColor = NaxaCard)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(items.first().pharmacyName, style = MaterialTheme.typography.titleLarge)
                        items.forEach { line -> key(line.pharmacyId,line.productId) {
                            HorizontalDivider()
                            Text(line.productName, style = MaterialTheme.typography.titleMedium)
                            Text(line.unitPrice?.let { "${nativeCartMoney(it)} l’unité" } ?: "Prix à confirmer")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        cart.changeQuantity(line, line.quantity - 1)
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    },
                                    enabled = !sending && !pending && line.quantity > 1, modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("−", modifier = Modifier.cartActionLabel("Réduire la quantité de ${line.productName}")) }
                                Box(Modifier.padding(top = 12.dp)) { AnimatedContent(line.quantity,label="Quantité") {
                                    Text(it.toString(),style=MaterialTheme.typography.titleLarge)
                                } }
                                OutlinedButton(
                                    onClick = {
                                        cart.changeQuantity(line, line.quantity + 1)
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    },
                                    enabled = !sending && !pending && line.quantity < line.maxQuantity, modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("+", modifier = Modifier.cartActionLabel("Augmenter la quantité de ${line.productName}")) }
                                CartRemovalButton("Retirer "+line.productName,enabled=!pending && !sending) { removing=line }
                            }
                        }
                        }
                        HorizontalDivider()
                        val knownTotal = items.sumOf { (it.unitPrice ?: 0) * it.quantity }
                        Text(
                            if (items.any { it.unitPrice == null }) {
                                "Sous-total connu ${nativeCartMoney(knownTotal)} · Certains prix restent à confirmer"
                            } else "Sous-total ${nativeCartMoney(knownTotal)}",
                            style = MaterialTheme.typography.titleLarge, color=NaxaGreen
                        )
                        if (creditDraft != null) {
                            Button(enabled = !sending, onClick = {
                                sendCredit(pharmacyId, creditDraft) { creditRepository.recover(pharmacyId, creditDraft) }
                            }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Vérifier ma demande de crédit") }
                        } else if (deliveryDraft != null) {
                            Button(
                                enabled = !sending,
                                onClick = {
                                    sendDelivery(pharmacyId, deliveryDraft) {
                                        deliveryQuotes.recover(pharmacyId, deliveryDraft)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) { Text("Vérifier la demande de livraison") }
                        } else {
                            Button(
                                onClick = { selectedPharmacy = pharmacyId }, enabled = !sending,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) { Text(if (pending) "Reprendre la réservation" else "Réserver dans cette pharmacie") }
                            OutlinedButton(
                                onClick = { quotePharmacy = pharmacyId to items.first().pharmacyName },
                                enabled = !pending && !sending,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) { Text("Estimer la livraison") }
                            OutlinedButton(enabled = !pending && !sending && cart.creditDrafts.isEmpty(),
                                onClick = { creditPharmacy = pharmacyId to items.first().pharmacyName },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Demander un achat à crédit") }
                        }
                    }
                }
            }
        }
    }
}

internal fun nativeCartMoney(amount: Long): String =
    NumberFormat.getIntegerInstance(Locale.forLanguageTag("fr-CM")).format(amount) + " FCFA"

private fun Modifier.cartActionLabel(description: String): Modifier =
    this.semantics { contentDescription = description }

@Composable
internal fun NativeProductOfferActions(
    medicine: NativeMedicine,
    cart: NativeCartState?,
    onOpenCart: () -> Unit,
    onSignIn: () -> Unit,
    canSignIn: Boolean,
    ops: NativeOperations? = null
) {
    if (medicine.partnerOffers.isEmpty()) return
    var message by remember(medicine.id) { mutableStateOf<String?>(null) }
    var visibleOffers by remember(medicine.id) { mutableIntStateOf(8) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Offres des pharmacies", style = MaterialTheme.typography.titleMedium)
        medicine.partnerOffers.take(visibleOffers).forEach { offer ->
            Card(colors = CardDefaults.cardColors(containerColor = NaxaCard), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(offer.pharmacyName, style = MaterialTheme.typography.titleSmall)
                    Text(offer.unitPrice?.let(::nativeCartMoney) ?: "Prix à confirmer",style=MaterialTheme.typography.titleLarge,color=NaxaGreen)
                    var blocked by remember(medicine,offer) { mutableStateOf(false) }
                    if (ops != null) OfferDetails(ops,medicine,offer) { blocked=it }
                    if (cart != null) {
                        val line = cart.lines.firstOrNull { it.productId == medicine.localProductId && it.pharmacyId == offer.pharmacyId }
                        val pending = cart.hasPending(offer.pharmacyId)
                        val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                        val aligned = line != null && line.unitPrice == offer.unitPrice && line.maxQuantity == offer.maxQuantity
                        AnimatedContent(aligned, label="Quantité par officine") { adjusting ->
                            if (adjusting && line != null) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceEvenly,
                                    verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                                    fun change(delta:Int) {
                                        if (blocked || pending || line !in cart.lines) return
                                        cart.changeQuantity(line,line.quantity+delta)
                                        message=null
                                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    }
                                    IconButton(onClick={ change(-1) },enabled=!blocked && !pending && line.quantity>1) {
                                        Icon(Icons.Rounded.Remove,"Réduire la quantité")
                                    }
                                    AnimatedContent(line.quantity,label="Articles") { Text(it.toString(),style=MaterialTheme.typography.titleLarge) }
                                    IconButton(onClick={ change(1) },enabled=!blocked && !pending && line.quantity<line.maxQuantity) {
                                        Icon(Icons.Rounded.Add,"Augmenter la quantité")
                                    }
                                }
                            } else {
                                Button(modifier=Modifier.fillMaxWidth().heightIn(min=50.dp),
                                    enabled=!blocked && !pending && !aligned,
                                    onClick={
                                        message=if (!blocked && cart.add(medicine,offer)) {
                                            if (line==null) "Article ajouté au panier." else "Offre actualisée."
                                        } else "Vérifiez la quantité ou libérez une place dans le panier."
                                    }) { Text(if (line==null) "Ajouter au panier" else "Actualiser dans le panier") }
                            }
                        }
                    }
                }
            }
        }
        if (visibleOffers < medicine.partnerOffers.size) {
            TextButton(onClick = { visibleOffers += 8 }) { Text("Voir d’autres pharmacies") }
        }
        if (canSignIn) TextButton(onClick = onSignIn) { Text("Se connecter pour ajouter au panier") }
        if (cart != null) TextButton(onClick = onOpenCart) {
            Text("Voir mon panier (${cart.lines.sumOf { it.quantity }})")
        }
        message?.let { Text(it, modifier = Modifier.semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }) }
    }
}

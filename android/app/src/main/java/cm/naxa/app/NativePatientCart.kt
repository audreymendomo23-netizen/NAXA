package cm.naxa.app

import androidx.compose.foundation.layout.Arrangement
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
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.text.NumberFormat
import java.util.Locale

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

internal class NativeCartState(initial: List<NativeCartLine> = emptyList()) {
    var lines by mutableStateOf(
        initial.filter { it.isValid() }.distinctBy { it.pharmacyId to it.productId }.take(NativeCartLimit)
    )
        private set

    fun add(medicine: NativeMedicine, offer: NativePartnerOffer): Boolean {
        val id = medicine.localProductId ?: return false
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
        lines = lines.map {
            if (it.pharmacyId == line.pharmacyId && it.productId == line.productId && quantity in 1..it.maxQuantity) {
                it.copy(quantity = quantity)
            } else it
        }
    }

    fun remove(line: NativeCartLine) {
        lines = lines.filterNot { it.pharmacyId == line.pharmacyId && it.productId == line.productId }
    }

    companion object {
        val saver = Saver<NativeCartState, String>(
            save = { Json.encodeToString(it.lines) },
            restore = { serialized ->
                NativeCartState(runCatching { Json.decodeFromString<List<NativeCartLine>>(serialized) }.getOrDefault(emptyList()))
            }
        )
    }
}

@Composable
internal fun NativePatientCartScreen(cart: NativeCartState, onBack: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    NaxaReadingPane(Modifier.fillMaxSize().navigationBarsPadding()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Retour") }
                Text("Mon panier", style = MaterialTheme.typography.headlineMedium)
            }
            if (cart.lines.isEmpty()) {
                Text("Votre panier est vide.", style = MaterialTheme.typography.bodyLarge)
                OutlinedButton(onClick = onBack) { Text("Revenir au catalogue") }
            }
            if (cart.lines.isNotEmpty()) Text("Les quantités et prix sont à confirmer avant la commande.")
            cart.lines.groupBy { it.pharmacyId }.values.forEach { items ->
                Card(colors = CardDefaults.cardColors(containerColor = NaxaCard)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(items.first().pharmacyName, style = MaterialTheme.typography.titleLarge)
                        items.forEach { line ->
                            HorizontalDivider()
                            Text(line.productName, style = MaterialTheme.typography.titleMedium)
                            Text(line.unitPrice?.let { "${nativeCartMoney(it)} l’unité" } ?: "Prix à confirmer")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        cart.changeQuantity(line, line.quantity - 1)
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    },
                                    enabled = line.quantity > 1, modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("−", modifier = Modifier.cartActionLabel("Réduire la quantité de ${line.productName}")) }
                                Box(Modifier.padding(top = 15.dp)) { Text("${line.quantity}") }
                                OutlinedButton(
                                    onClick = {
                                        cart.changeQuantity(line, line.quantity + 1)
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    },
                                    enabled = line.quantity < line.maxQuantity, modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("+", modifier = Modifier.cartActionLabel("Augmenter la quantité de ${line.productName}")) }
                            }
                            TextButton(onClick = { cart.remove(line) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Retirer ${line.productName}")
                            }
                        }
                        HorizontalDivider()
                        val knownTotal = items.sumOf { (it.unitPrice ?: 0) * it.quantity }
                        Text(
                            if (items.any { it.unitPrice == null }) {
                                "Sous-total connu ${nativeCartMoney(knownTotal)} · Certains prix restent à confirmer"
                            } else "Sous-total ${nativeCartMoney(knownTotal)}",
                            style = MaterialTheme.typography.titleMedium
                        )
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
    canSignIn: Boolean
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
                    Text(offer.unitPrice?.let(::nativeCartMoney) ?: "Prix à confirmer")
                    if (cart != null) {
                        val exists = cart.lines.any { it.productId == medicine.localProductId && it.pharmacyId == offer.pharmacyId }
                        OutlinedButton(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            onClick = {
                                message = if (cart.add(medicine, offer)) {
                                    "Article ajouté au panier."
                                } else {
                                    "Vérifiez la quantité ou libérez une place dans le panier."
                                }
                            }
                        ) { Text(if (exists) "Actualiser dans le panier" else "Ajouter au panier") }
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

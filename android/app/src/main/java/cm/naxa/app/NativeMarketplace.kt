package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.text.Normalizer

internal class ClosedMarket : IllegalStateException()

internal enum class Market(val label: String, val slug: String = "") {
    PARA("Parapharmacie", "parapharmacie"), BABY("Bébé & Maman", "bebe-maman"),
    EXAMS("Examens"), HOME("Soins à domicile"), DUTY("Pharmacies de garde"),
    HISTORY("Mes réservations partenaires")
}

internal fun JSONArray.marketRecords() = List(length()) { getJSONObject(it) }
internal fun JSONObject.valueOfField(key: String) = if (isNull(key)) "" else optString(key)
private fun dateText(value: String) = runCatching {
    DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm").withZone(ZoneId.systemDefault()).format(Instant.parse(value))
}.getOrDefault(value)

internal fun JSONObject.eligible(market: Market): Boolean {
    if (market.slug.isEmpty() || optString("universe_slug") != market.slug ||
        optString("owner_type") !in setOf("pharmacie", "parapharmacie") ||
        !isNaxaUuid(optString("owner_id")) || !isNaxaUuid(optString("product_id")) ||
        optInt("available_quantity") <= 0 || optLong("price_fcfa", -1) < 0) return false
    val text = Normalizer.normalize(listOf("name","category","description","brand").joinToString(" ") {
        valueOfField(it)
    }, Normalizer.Form.NFD).replace(Regex("[\\u0300-\\u036f]"), "").lowercase()
    return !(if (market == Market.BABY) babyRule else medicineRule).containsMatchIn(text)
}

internal fun JSONObject.itemKey() = listOf("owner_type","owner_id","product_id").joinToString("/") { getString(it) }

internal fun reservationBody(market: Market, rows: List<JSONObject>, cart: Map<String,Int>): JSONObject {
    val first = rows.first()
    val pharmacy = first.getString("owner_type") == "pharmacie"
    require(rows.size == cart.size && rows.size <= (if (pharmacy) 10 else 20))
    require(rows.distinctBy { it.getString("product_id") }.size == rows.size)
    val items = JSONArray()
    for (row in rows) {
        require(row.eligible(market) && row.getString("owner_id") == first.getString("owner_id") &&
            row.getString("owner_type") == first.getString("owner_type"))
        val count = cart.getValue(row.itemKey())
        require(count in 1..minOf(10, row.getInt("available_quantity")))
        items.put(JSONObject().put("product_id",row.getString("product_id")).put("quantity",count))
    }
    val args = JSONObject().put("p_items",items).put("p_universe_slug",market.slug)
    return if (pharmacy) args.put("p_pharmacie",first.getString("owner_id"))
    else args.put("p_partner_id",first.getString("owner_id")).put("p_note",JSONObject.NULL)
}

internal fun JSONObject.canCancelPartner(now: Instant) =
    optString("status") in setOf("requested","confirmed") &&
    (isNull("payment_mode") || optString("payment_status") == "awaiting_payment") &&
    runCatching { Instant.parse(getString("expires_at")).isAfter(now) }.getOrDefault(false)

private fun JSONObject.headline() = listOf("name","nom","partner_name","pickup_code").firstNotNullOfOrNull {
    valueOfField(it).takeIf(String::isNotBlank)
}.orEmpty()

internal fun readableStatus(raw: String) = when(raw) {
    "requested" -> "En attente de confirmation"
    "confirmed" -> "Confirmé"
    "awaiting_payment" -> "Paiement attendu"
    "pending" -> "En attente"
    "manual_review" -> "Vérification en cours"
    "ready" -> "Prêt pour le retrait"
    "completed" -> "Terminé"
    "picked_up" -> "Retiré"
    "cancelled" -> "Annulé"
    "expired" -> "Expiré"
    "active" -> "Actif"
    "refused" -> "Refusé"
    "closed" -> "Clôturé"
    "open" -> "Ouvert"
    "draft" -> "Brouillon"
    "submitted" -> "Transmis"
    "published" -> "Publié"
    "unpaid" -> "Non réglé"
    "paid" -> "Réglé"
    else -> raw.replace('_',' ')
}

private fun JSONObject.subtitle() = listOf("partner_name","category","brand","city","ville","quartier","service_area_label","address_label","adresse","pickup_code","status","payment_status")
    .map { if (it.endsWith("status")) readableStatus(valueOfField(it)) else valueOfField(it) }.filter { it.isNotBlank() && it != headline() }.joinToString(" · ")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MarketPage(ops: NativeOperations, market: Market, back: () -> Unit, order: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var reload by remember { mutableIntStateOf(0) }
    var receipt by rememberSaveable { mutableStateOf("") }
    var rows by remember(ops,market,reload,receipt) { mutableStateOf<List<JSONObject>?>(null) }
    var closed by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var cart by rememberSaveable { mutableStateOf(hashMapOf<String,Int>()) }
    var checkout by rememberSaveable { mutableStateOf(false) }
    var exam by rememberSaveable { mutableStateOf("") }
    var slot by rememberSaveable { mutableStateOf("") }
    var cancel by remember(receipt) { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(reload, receipt) {
        closed = false
        failure = false
        rows = null
        try { rows = ops.marketRows(market, receipt) }
        catch (e: CancellationException) { throw e }
        catch (_: ClosedMarket) { closed = true }
        catch (_: Exception) { failure = true }
    }
    fun submit(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        notice = ""
        scope.launch {
            try { block(); haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                notice = "Confirmation indisponible. Consultez vos réservations avant de réessayer."
                checkout = false
                cancel = false
            } finally { busy = false }
        }
    }
    fun close() {
        if (receipt.isNotEmpty()) { receipt = ""; notice = "" } else back()
    }
    androidx.activity.compose.BackHandler(enabled = receipt.isNotEmpty() || busy) { if (!busy) close() }
    val data = rows.orEmpty()
    val basket = if (receipt.isEmpty() && market.slug.isNotEmpty()) data.filter { it.itemKey() in cart } else emptyList()
    val total = basket.sumOf { it.getLong("price_fcfa") * cart.getValue(it.itemKey()) }
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = ::close, enabled = !busy) { Icon(Icons.AutoMirrored.Rounded.ArrowBack,"Retour") }
            Text(if (receipt.isBlank()) market.label else "Ma réservation", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            IconButton(onClick = { reload++ }, enabled = !busy) { Icon(Icons.Rounded.Refresh,"Actualiser") }
        }
        if (notice.isNotEmpty()) Text(notice, Modifier.padding(8.dp))
        if (closed) Text("Cet espace est actuellement fermé.", Modifier.padding(16.dp))
        else if (failure) OutlinedButton(onClick = { reload++ }) { Text("Chargement impossible · Réessayer") }
        else if (rows == null) NaxaLoadingRows(Modifier.fillMaxWidth())
        else if (receipt.isNotBlank()) {
            val r = data.single()
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Text(r.headline(), style = MaterialTheme.typography.headlineMedium)
                    Text(r.subtitle())
                    Text("Échéance · " + dateText(r.optString("expires_at")))
                }
                items(r.getJSONArray("items").marketRecords()) {
                    Text(it.getString("product_name") + " × " + it.getInt("quantity") + " · " + it.getLong("line_total_fcfa") + " FCFA")
                }
                item {
                    Text("Total · " + r.getLong("total_fcfa") + " FCFA", style = MaterialTheme.typography.titleLarge)
                }
                item { PartnerPayment(ops,r) { reload++ } }
                item {
                    if (r.canCancelPartner(Instant.now())) OutlinedButton(onClick = { cancel = true }, enabled = !busy) { Text("Annuler la réservation") }
                }
            }
        } else {
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search,null) }, label = { Text("Rechercher") }, shape = RoundedCornerShape(24.dp))
            val visible = data.filter { (it.headline()+" "+it.subtitle()).contains(query.trim(),true) }
            val list = rememberLazyListState()
            LaunchedEffect(query) { if (query.isNotEmpty()) list.scrollToItem(0) }
            LazyColumn(Modifier.weight(1f), state = list, contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (visible.isEmpty()) item { Text("Aucune disponibilité pour cette recherche.") }
                items(visible, key = { when (market) { Market.PARA, Market.BABY -> it.itemKey(); Market.HOME -> it.getString("offer_id"); else -> it.getString("id") } }) { row ->
                    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = NaxaCard)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(row.headline(), style = MaterialTheme.typography.titleLarge)
                            Text(row.subtitle(), color = NaxaMuted)
                            if (!row.isNull("description")) Text(row.getString("description"))
                            for (key in listOf("price_fcfa","total_fcfa")) if (!row.isNull(key))
                                Text(row.getLong(key).toString()+" FCFA", color = NaxaGreen, style = MaterialTheme.typography.titleMedium)
                            when (market) {
                                Market.DUTY -> Text("De garde jusqu’au " + dateText(row.getString("garde_fin")))
                                Market.HOME -> {
                                    Text(if (row.optBoolean("available_now")) "Disponible maintenant" else "Sur rendez-vous")
                                    CareForm(row,busy) { area,address,phone,note ->
                                        submit {
                                            ops.requestCare(row.getString("offer_id"),area,address,phone,note)
                                            notice = "Demande envoyée · Consultez Mes soins à domicile dans votre profil."
                                            reload++
                                        }
                                    }
                                }
                                Market.HISTORY -> Button(onClick = { receipt = row.getString("id") }) { Text("Voir le reçu") }
                                Market.EXAMS -> {
                                    val id = row.getString("id")
                                    if (exam != id) OutlinedButton(onClick = { exam = id; slot = "" }, enabled = !busy) { Text("Choisir un créneau") }
                                    else {
                                        val slots = row.getJSONArray("slots").marketRecords()
                                        if (slots.isEmpty()) Text("Aucun créneau libre")
                                        slots.forEach { s ->
                                            FilterChip(selected = slot == s.getString("id"), onClick = { slot = s.getString("id") },
                                                label = { Text(dateText(s.getString("starts_at"))) })
                                        }
                                        Button(enabled = !busy && slots.any { it.getString("id") == slot }, onClick = {
                                            submit {
                                                ops.bookExam(row,slot)
                                                notice = "Rendez-vous enregistré"
                                                slot = ""; exam = ""; reload++
                                            }
                                        }) { Text("Confirmer le rendez-vous") }
                                    }
                                }
                                else -> {
                                    val key = row.itemKey()
                                    val qty = cart[key] ?: 0
                                    val same = cart.keys.all { it.substringBeforeLast("/") == key.substringBeforeLast("/") }
                                    fun change(n: Int) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        cart = HashMap(cart).apply { if (n == 0) remove(key) else put(key,n) }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (qty > 0) {
                                            IconButton(onClick = { change(qty-1) }) { Icon(Icons.Rounded.Remove,"Retirer") }
                                            androidx.compose.animation.AnimatedContent(qty,label="Quantité") { Text(it.toString()) }
                                        }
                                        FilledTonalButton(onClick = { change(qty+1) }, enabled = same && qty < minOf(10,row.getInt("available_quantity")) &&
                                            (qty > 0 || cart.size < if (row.getString("owner_type")=="pharmacie") 10 else 20)) {
                                            Text(if (qty == 0) "Ajouter" else "+")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (cart.isNotEmpty()) {
                Text("Une réservation par établissement")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { cart = hashMapOf() }) { Text("Vider") }
                    Button(onClick = { checkout = true }, enabled = basket.size == cart.size, modifier = Modifier.weight(1f)) {
                        Text(if (basket.size == cart.size) "Panier · $total FCFA" else "Disponibilité modifiée")
                    }
                }
            }
        }
    }
    if (checkout && basket.isNotEmpty()) ModalBottomSheet(onDismissRequest = { if (!busy) checkout = false }) {
        LazyColumn(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Text(basket.first().getString("partner_name"),style=MaterialTheme.typography.titleLarge) }
            items(basket) { Text(it.headline()+" × "+cart.getValue(it.itemKey())) }
            item {
                Text("Total · $total FCFA")
                Text("Le professionnel doit confirmer la disponibilité avant le paiement.")
                Button(enabled = !busy && basket.size == cart.size, onClick = {
                    submit {
                        val result = ops.reserve(market,basket,cart)
                        cart = hashMapOf(); checkout = false
                        if (result.first) order(result.second) else receipt = result.second
                    }
                }) { Text("Envoyer la réservation") }
            }
        }
    }
    if (cancel) AlertDialog(onDismissRequest = { if (!busy) cancel = false },
        title = { Text("Annuler cette réservation ?") },
        confirmButton = { TextButton(enabled = !busy, onClick = { submit {
            ops.cancelPartner(receipt); cancel = false; reload++
        } }) { Text("Confirmer l’annulation") } },
        dismissButton = { TextButton(onClick = { cancel = false }) { Text("Conserver") } })
}

private val babyRule = Regex("""\b(?:laits?\s+(?:infantiles?|de croissance|pour nourrissons?|maternel|(?:1er|premier|2e|deuxieme|second)\s+age)|preparations?\s+infantiles?|substituts?\s+(?:du\s+)?lait\s+maternel|cereales?\s+infantiles?|farines?\s+infantiles?|biberons?|tetines?|sucettes?|infant\s+formula|baby\s+formula|baby\s+milks?|follow[- ]on\s+(?:milk|formulas?)|growing[- ]up\s+milks?|baby\s+bottles?|feeding\s+bottles?|bottles?|teats?|pacifiers?|dummies?|baby\s+cereals?|infant\s+(?:cereals?|flours?))\b""")

private val medicineRule = Regex("""\b(?:medicaments?|medicinal products?|pharmaceuticals?|drugs?|antibiotiques?|antipaludiques?|antitussifs?|antalgiques?|anti[- ]inflammatoires?|antihistaminiques?|antipyretiques?|antidiarrheiques?|paracetamol|acetaminophen|doliprane|efferalgan|dafalgan|panadol|calpol|ibuprofen|ibuprofene|aspirin|aspirine|amoxicillin|amoxicilline|amoxil|augmentin|coartem|nivaquine|artemether|lumefantrine|quinine|chloroquine|hydroxychloroquine|metronidazole|flagyl|ciprofloxacin|ciprofloxacine|azithromycin|azithromycine|ceftriaxone|doxycycline|metformin|metformine|diclofenac|voltaren|brufen|nurofen|omeprazole|maalox|gaviscon|smecta|cetirizine|zyrtec|loratadine|aerius|ventoline|prednisolone|prednisone|dexamethasone|tramadol|suppositoires?|sirop medicamenteux|medicinal syrup)\b""")

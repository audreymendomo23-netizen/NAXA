package cm.naxa.app

import android.content.Context
import kotlinx.coroutines.sync.withLock
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

internal class NativePatientOrderActionsRepository internal constructor(private val accessToken: suspend () -> String) {
    constructor(auth: AuthRepository) : this({ auth.currentAccessToken() })
    private val http = OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false).build()
    private suspend fun call(path: String, body: JSONObject?, rpc: Boolean): String {
        val token = accessToken()
        return withContext(Dispatchers.IO) {
            val base = if (rpc) BuildConfig.SUPABASE_URL else BuildConfig.NAXA_BASE_URL
            if (base.isBlank() || (rpc && BuildConfig.SUPABASE_ANON_KEY.isBlank()))
                throw IOException("Service indisponible.")
            val request = Request.Builder().url(base.trimEnd('/') + path)
                .header("Authorization", "Bearer $token").header("Cache-Control", "no-store")
                .header("Accept", "application/json")
            if (rpc) request.header("apikey", BuildConfig.SUPABASE_ANON_KEY)
            if (body != null) request.post(body.toString().toRequestBody("application/json".toMediaType()))
            else request.get()
            http.newCall(request.build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException(
                    if (response.code == 401 || response.code == 403) "Session ou autorisation invalide."
                    else "Opération non confirmée. Actualisez avant de réessayer."
                )
                response.body?.string().orEmpty()
            }
        }
    }
    private fun checked(id: String): String {
        require(isNaxaUuid(id))
        return id
    }
    suspend fun conversation(name: String, args: JSONObject): JSONObject {
        require(name in setOf("naxa_delivery_list_messages", "naxa_delivery_send_message", "naxa_delivery_send_location"))
        val result = call("/rest/v1/rpc/" + name, args, true)
        check(result != "false")
        return if (result.startsWith("{")) JSONObject(result) else JSONObject()
    }

    suspend fun tracking(orderId: String): JSONObject? {
        val raw = call("/rest/v1/rpc/naxa_delivery_tracking", JSONObject().put("p_reservation", checked(orderId)), true)
        return if (raw.trim() == "null") null else JSONObject(raw)
    }
    suspend fun confirmReceipt(missionId: String, note: String) {
        val result = call("/rest/v1/rpc/naxa_delivery_confirm_received",
            JSONObject().put("p_mission", checked(missionId)).put("p_note", note.trim().take(300).takeIf { it.isNotBlank() } ?: JSONObject.NULL), true)
        if (result.trim() != "true") throw IOException("Réception non confirmée.")
    }
    suspend fun chooseMode(orderId: String, mode: String) {
        require(mode in setOf("mtn_marchand", "orange_money"))
        val result = call("/rest/v1/rpc/naxa_client_set_delivery_payment_mode",
            JSONObject().put("p_reservation", checked(orderId)).put("p_mode", mode), true)
        if (result.trim() != "true") throw IOException("Mode de paiement non confirmé.")
    }
    suspend fun receipt(id: String) = JSONObject(call("/rest/v1/rpc/get_client_reservation_ticket",
        JSONObject().put("p_reservation_id",checked(id)),true))

    suspend fun partnerState(id: String) =
        JSONObject(call("/api/client/paiements/univers/confirmation/"+checked(id),null,false))

    suspend fun partnerDetails(id: String, channel: String): JSONObject {
        require(channel in setOf("mtn_momo","orange_money"))
        return JSONObject(call("/api/pay/universe/"+checked(id)+"?canal="+channel,null,false))
    }

    suspend fun cancelPartnerMode(id: String) {
        check(JSONObject(call("/api/client/paiements/univers/cancel",
            JSONObject().put("reservationId",checked(id)),false)).optBoolean("cancelled"))
    }

    suspend fun partnerProof(id: String, channel: String, amount: Long, reference: String, paidAt: Instant) {
        require(channel in setOf("mtn_momo","orange_money") && amount > 0 && reference.trim().length in 5..120)
        val fields = JSONObject().put("amount","manual_entry").put("reference","manual_entry")
            .put("paidAt","manual_entry").put("payerNumber","not_provided")
        val args = JSONObject().put("reservationId",checked(id)).put("canal",channel).put("amount",amount)
            .put("reference",reference.trim()).put("paidAt",paidAt.toString()).put("fieldSources",fields)
        check(JSONObject(call("/api/client/paiements/univers/share",args,false)).optBoolean("received"))
    }

    suspend fun paymentDetails(orderId: String): JSONObject =
        JSONObject(call("/api/pay/" + checked(orderId), null, false))
    suspend fun confirmation(orderId: String): JSONObject =
        JSONObject(call("/api/client/paiements/livraison/confirmation/" + checked(orderId), null, false))
    suspend fun sharePayerSms(orderId: String, channel: String, sms: String) {
        require(channel in setOf("mtn_momo", "orange_money") && sms.isNotBlank() && sms.length <= 8000)
        val result = call("/api/client/paiements/livraison/share", JSONObject().put("reservationId", checked(orderId))
            .put("canal", channel).put("smsText", sms.trim()), false)
        if (!JSONObject(result).optBoolean("received", false)) throw IOException("Déclaration SMS non confirmée.")
    }
    suspend fun declare(orderId: String, channel: String, amount: Long, reference: String, payer: String, paidAt: String) {
        require(channel in setOf("mtn_momo", "orange_money") && amount > 0 && reference.trim().length in 5..120)
        val fields = JSONObject().put("amount", "manual_entry").put("paidAt", "manual_entry")
            .put("reference", "manual_entry").put("payerNumber", if (payer.isBlank()) "not_provided" else "manual_entry")
        val result = call("/api/client/paiements/livraison/share", JSONObject().put("reservationId", checked(orderId))
            .put("canal", channel).put("smsText", "").put("amount", amount).put("reference", reference.trim())
            .put("payerNumber", payer.trim()).put("paidAt", paidAt).put("fieldSources", fields), false)
        if (!JSONObject(result).optBoolean("received", false)) throw IOException("Déclaration non confirmée.")
    }
}

private fun JSONObject.present(key: String): String? =
    if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() && it != "null" }

private fun lifecycleOwner(context: Context): LifecycleOwner? {
    if (context is LifecycleOwner) return context
    return if (context is ContextWrapper && context.baseContext !== context) lifecycleOwner(context.baseContext) else null
}

@Composable
internal fun NativePatientOrderActions(
    order: ClientReservationHistory,
    repository: NativePatientOrderActionsRepository,
    clientId: String,
    refreshOrder: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val owner = remember(context) { lifecycleOwner(context) }
    var tracking by remember(order.id) { mutableStateOf<JSONObject?>(null) }
    var details by remember(order.id, order.paymentMode, order.paymentStatus) { mutableStateOf<JSONObject?>(null) }
    var confirmation by remember(order.id,order.paymentMode,order.paymentStatus,order.stockConfirmedAt) { mutableStateOf<JSONObject?>(null) }
    var busy by remember(order.id) { mutableStateOf(false) }
    var uncertain by remember(order.id) { mutableStateOf(false) }
    var error by remember(order.id) { mutableStateOf<String?>(null) }
    var trackingError by remember(order.id) { mutableStateOf(false) }
    var reference by remember(order.id) { mutableStateOf("") }
    var payerSms by remember(order.id) { mutableStateOf("") }
    var amount by remember(order.id, order.total, order.deliveryFee) { mutableStateOf((order.total + order.deliveryFee).toString()) }
    val dateFormat = remember { DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(java.time.format.ResolverStyle.STRICT) }
    var paidAt by remember(order.id) { mutableStateOf(LocalDateTime.now(ZoneId.of("Africa/Douala")).format(dateFormat)) }
    val channel = when (order.paymentMode) {
        "mtn_marchand" -> "mtn_momo"
        "orange_money" -> "orange_money"
        else -> null
    }
    var payer by remember(order.id, clientId, channel) { mutableStateOf("") }
    LaunchedEffect(clientId, order.id, channel) {
        val saved = loadPayment(context, clientId)
        if (channel != null && saved.method == channel && payer.isBlank()) payer = saved.number(channel)
    }
    val eligible = PatientOrderPolicy.isPaymentEligible(order.orderStatus, order.status, order.paymentStatus, order.stockConfirmedAt)
    val canPay = PatientOrderPolicy.canStartPayment(eligible, confirmation?.present("status"))
    val payable = order.total + order.deliveryFee
    val trackingLock = remember(order.id) { kotlinx.coroutines.sync.Mutex() }
    var trackingLoaded by remember(order.id) { mutableStateOf(false) }
    var financeLoaded by remember(order.id) { mutableStateOf(false) }
    suspend fun refreshTracking() = trackingLock.withLock {
        try {
            tracking = repository.tracking(order.id)
            trackingError = false
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { tracking = null; trackingError = true }
        finally { trackingLoaded=true }
    }
    LaunchedEffect(order.id, owner) {
        if (owner != null) owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                refreshTracking()
                delay(15_000)
            }
        } else refreshTracking()
    }
    // Initial a_verifier does not mean a payment declaration already exists.
    // The financial endpoint must establish not_submitted before a new payment.
    LaunchedEffect(order.id, order.paymentMode, order.paymentStatus, order.stockConfirmedAt, eligible, owner) {
        confirmation = null
        if (eligible || order.paymentStatus == "effectue") {
            suspend fun refreshFinancialState() {
                try { confirmation = repository.confirmation(order.id) }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { confirmation = null }
                finally { financeLoaded=true }
            }
            if (owner != null) owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                refreshFinancialState()
                if (eligible) while (true) { delay(15_000); refreshFinancialState() }
            } else refreshFinancialState()
        }
    }
    LaunchedEffect(order.id, order.paymentMode, canPay, owner) {
        details = null
        if (canPay && channel != null) {
            suspend fun loadDetails() {
                details = null
                try { details = repository.paymentDetails(order.id) }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { error = "Coordonnées marchandes indisponibles. Ne payez pas sans vérification." }
            }
            if (owner != null) owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { loadDetails() }
            else loadDetails()
        }
    }
    fun action(block: suspend () -> Unit) {
        if (busy || uncertain) return
        busy = true
        error = null
        scope.launch {
            try { block(); refreshOrder() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                uncertain = true
                details = null
                error = "Résultat non confirmé. Actualisez la commande avant toute nouvelle action."
            } finally { busy = false }
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Paiement", style = MaterialTheme.typography.titleLarge)
        when {
            order.paymentStatus == "effectue" -> FinanceStatus("Paiement confirmé par la pharmacie.",verified=true)
            eligible && confirmation != null && confirmation?.present("status") != "not_submitted" -> {
                val receipt = confirmation?.optJSONObject("confirmation")
                if (confirmation?.optString("status") == "financially_confirmed_waiting_pos" && receipt != null) {
                    FinanceStatus("Rapprochement confirmé. Ticket de caisse attendu.")
                    receipt.present("receiptNumber")?.let { Text("Reçu : $it") }
                    receipt.present("transactionReference")?.let { Text("Référence : $it") }
                    if (!receipt.isNull("amount")) Text("Montant confirmé : ${receipt.optLong("amount")} FCFA")
                } else FinanceStatus(when (confirmation?.present("status")) {
                    "manual_review" -> "Déclaration en revue manuelle. Ne payez pas de nouveau."
                    "awaiting_merchant_sms" -> "Déclaration enregistrée. SMS de crédit marchand attendu."
                    "awaiting_pair" -> "Déclaration transmise. Le rapprochement reste à vérifier."
                    else -> "État financier à vérifier. Ne payez pas de nouveau."
                })
            }
            eligible && !financeLoaded -> LinearProgressIndicator(Modifier.fillMaxWidth())
            eligible && confirmation == null -> Text("État financier indisponible. Aucun nouveau paiement proposé.")
            !canPay -> FinanceStatus("Le paiement nécessite l’accord de l’officine et une commande éligible.")
            else -> {
                Text("Articles et livraison",style=MaterialTheme.typography.labelLarge,color=NaxaMuted)
                Text(java.text.NumberFormat.getIntegerInstance(java.util.Locale.FRANCE).format(payable)+" FCFA",style=MaterialTheme.typography.headlineMedium)
                if (order.paymentMode == "especes_livraison") {
                    Text("Espèces à la remise : le règlement sera rapproché par la Caisse.")
                } else {
                    if (PatientOrderPolicy.canChooseMode(order.orderStatus, order.paymentMode)) {
                        OutlinedButton(onClick = { action { repository.chooseMode(order.id, "mtn_marchand") } }, enabled = !busy && !uncertain) { Text("MTN Mobile Money") }
                        OutlinedButton(onClick = { action { repository.chooseMode(order.id, "orange_money") } }, enabled = !busy && !uncertain) { Text("Orange Money") }
                    }
                    val d = details
                    val code = d?.present("merchant_code")
                    val ussd = d?.present("ussd")
                    val expiry = d?.present("intent_expires_at")?.let { runCatching { Instant.parse(it) }.getOrNull() }
                    val valid = d != null && channel != null && code != null && ussd != null &&
                        d.present("canal") == channel && !d.present("merchant_name").isNullOrBlank() &&
                        expiry != null && expiry.isAfter(Instant.now()) &&
                        PatientOrderPolicy.validMerchant(channel, code, d.optLong("total", -1), payable, ussd)
                    if (valid && d != null && ussd != null && channel != null) {
                        Text("Bénéficiaire : ${d.present("merchant_name")}")
                        Text("Code marchand : $code")
                        Text("Téléphone : ${d.present("merchant_phone") ?: "Non renseigné"}")
                        Button(enabled = !busy && !uncertain, onClick = {
                            if (expiry?.isAfter(Instant.now()) != true) {
                                details = null
                                error = "Coordonnées expirées. Actualisez avant de payer."
                            } else try {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", ussd, null)))
                            } catch (_: Exception) { error = "Composeur indisponible." }
                        }) { Text("Ouvrir le composeur") }
                    } else if (channel != null) Text("Coordonnées marchandes indisponibles ou expirées. Actualisez avant tout paiement.")
                    if (channel != null) {
                        Text("Si vous avez déjà payé, transmettez votre déclaration sans payer de nouveau. NAXA ne demande jamais votre code secret.")
                        Text("Vous pouvez transmettre volontairement le SMS de débit reçu de votre opérateur. Ne partagez jamais de code secret.")
                        OutlinedTextField(value = payerSms, onValueChange = { payerSms = it.take(8000) },
                            label = { Text("Coller le SMS de paiement") }, maxLines = 6, modifier = Modifier.fillMaxWidth())
                        Button(enabled = !busy && !uncertain && payerSms.isNotBlank(),
                            onClick = { action { repository.sharePayerSms(order.id, channel, payerSms); payerSms = "" } }) {
                            Text("Transmettre le SMS de débit")
                        }
                        HorizontalDivider()
                        Text("Ou déclarer manuellement")
                        OutlinedTextField(value = reference, onValueChange = { reference = it.take(120) }, label = { Text("Référence opérateur") }, singleLine = true)
                        OutlinedTextField(value = payer, onValueChange = { payer = it.take(40) }, label = { Text("Numéro payeur (facultatif)") }, singleLine = true)
                        OutlinedTextField(value = amount, onValueChange = { amount = it.take(14) }, label = { Text("Montant déclaré (FCFA)") }, singleLine = true)
                        OutlinedTextField(value = paidAt, onValueChange = { paidAt = it.take(16) }, label = { Text("Date et heure (AAAA-MM-JJ HH:mm)") }, singleLine = true)
                        val numeric = amount.toLongOrNull()
                        val instant = runCatching { LocalDateTime.parse(paidAt, dateFormat).atZone(ZoneId.of("Africa/Douala")).toInstant() }.getOrNull()
                        Button(enabled = !busy && !uncertain && reference.trim().length >= 5 && numeric != null && numeric > 0 && instant != null,
                            onClick = { action { repository.declare(order.id, channel, requireNotNull(numeric), reference, payer, requireNotNull(instant).toString()) } }) {
                            Text("Transmettre la déclaration")
                        }
                    }
                }
            }
        }
        HorizontalDivider()
        Text("Suivi du livreur", style = MaterialTheme.typography.titleLarge)
        if (trackingError) Text("Suivi momentanément indisponible.", color = MaterialTheme.colorScheme.error)
        val t = tracking
        if (!trackingLoaded) NaxaLoadingRows(label="Recherche de votre livraison")
        else if (t == null && !trackingError) Text("Aucune mission attribuée ou disponible.")
        if (t != null) {
            val status = t.present("statut")
            val events = t.optJSONArray("events")
            val position = if (events == null) null else (0 until events.length()).mapNotNull { events.optJSONObject(it) }
                .filter { it.optString("event_type") == "location" && PatientOrderPolicy.validPosition(it.optDouble("latitude"), it.optDouble("longitude")) }
                .mapNotNull { item -> runCatching { Instant.parse(item.getString("created_at")) }.getOrNull()?.let { it to item } }
                .maxByOrNull { it.first }
            if (position != null && status in setOf("accepted", "picked_up", "arrived")) {
                val lat = position.second.optDouble("latitude")
                val lng = position.second.optDouble("longitude")
                Text("Dernière position · ${position.first.atZone(ZoneId.of("Africa/Douala")).format(dateFormat)} · Douala",style=MaterialTheme.typography.bodySmall,color=NaxaMuted)
                NativePatientDeliveryMap(lat, lng, order.id)
                OutlinedButton(onClick = {
                    try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$lat,$lng"))) }
                    catch (_: Exception) { error = "Aucune application de cartographie disponible." }
                }) { Text("Voir la position sur la carte") }
            }
            Surface(Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.extraLarge,color=NaxaCard) {
                Column(Modifier.padding(18.dp)) {
                    MissionMilestones(status,when (status) {
                        "available" -> "Recherche d’un livreur"
                        "accepted" -> "Livreur attribué"
                        "picked_up" -> "En route"
                        "arrived" -> "Livreur arrivé"
                        "delivered" -> "Livraison confirmée"
                        "failed" -> "Difficulté signalée"
                        "cancelled" -> "Livraison annulée"
                        else -> "État en cours de vérification"
                    })
                }
            }
            if (status in setOf("accepted", "picked_up", "arrived")) {
                DeliveryConversation(order.id, null, repository::conversation)
            }
            val mission = t.present("mission_id")
            val received = t.present("client_confirme_at")
            if (status == "arrived") {
                Text("Votre confirmation : ${if (received == null) "en attente" else "enregistrée"}")
                Text("Confirmation du livreur : ${if (t.present("livreur_confirme_at") == null) "en attente" else "enregistrée"}")
                if (mission != null && isNaxaUuid(mission) && PatientOrderPolicy.canConfirmReceipt(status, received)) {
                    var note by remember(mission) { mutableStateOf("") }
                    var askingReceipt by remember(mission) { mutableStateOf(false) }
                    OutlinedTextField(value = note, onValueChange = { note = it.take(300) }, label = { Text("Commentaire facultatif") })
                    Button(enabled = !busy && !uncertain, onClick = { askingReceipt=true },
                        modifier=Modifier.fillMaxWidth()) { Text("Confirmer la réception") }
                    if (askingReceipt) AlertDialog(onDismissRequest={askingReceipt=false},
                        title={Text("Colis reçu ?")},
                        text={Text("Confirmez uniquement si le livreur vous a remis la commande de ${order.pharmacy}.")},
                        dismissButton={TextButton({askingReceipt=false}) {Text("Pas encore")}},
                        confirmButton={Button(enabled=!busy && !uncertain,onClick={
                            askingReceipt=false
                            val comment = note
                            action {
                                repository.confirmReceipt(mission, comment)
                                note = ""
                                refreshTracking()
                            }
                        }) {Text("J’ai reçu la commande")}})

                }
            }
        }
        if (busy) CircularProgressIndicator()
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        OutlinedButton(enabled = !busy, onClick = { refreshOrder() }) { Text("Actualiser le paiement et la livraison") }
    }
}

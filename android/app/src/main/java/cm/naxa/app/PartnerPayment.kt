package cm.naxa.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.Instant

internal fun JSONObject.partnerPayable(now: Instant) =
    optString("status") in setOf("confirmed","ready") && optLong("total_fcfa") > 0 &&
    optString("payment_status") != "confirmed" && runCatching { Instant.parse(getString("expires_at")).isAfter(now) }.getOrDefault(false)

internal fun JSONObject.validIntent(channel: String, expected: Long, now: Instant) =
    optString("status") == "active" && optString("canal") == channel &&
    isNaxaUuid(optString("paymentIntentId")) && valueOfField("merchant_name").isNotBlank() &&
    runCatching { Instant.parse(getString("expires_at")).isAfter(now) }.getOrDefault(false) &&
    PatientOrderPolicy.validMerchant(channel,optString("merchant_code"),optLong("total",-1),expected,optString("ussd"))

@Composable
internal fun PartnerPayment(ops: NativeOperations, receipt: JSONObject, refresh: () -> Unit) {
    val id=receipt.getString("reservation_id")
    val total=receipt.getLong("total_fcfa")
    if (total<=0 || receipt.optString("status")=="requested") return
    val api=remember(ops) { ops.partnerPayments() }
    val context=LocalContext.current
    val owner=androidx.lifecycle.compose.LocalLifecycleOwner.current
    val scope=rememberCoroutineScope()
    var state by remember(id) { mutableStateOf<JSONObject?>(null) }
    var details by remember(id) { mutableStateOf<JSONObject?>(null) }
    var reference by remember(id) { mutableStateOf("") }
    var date by remember(id) { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var retry by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf(false) }
    LaunchedEffect(id,retry,busy) {
        if (busy) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                try {
                    state=api.partnerState(id)
                    if (state?.optString("status")=="financially_confirmed") break
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { state=null; notice="État du paiement indisponible."; break }
                delay(10000)
            }
        }
    }
    fun runAction(action: suspend () -> Unit) {
        if (busy) return
        busy=true
        notice=""
        scope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                state=null; details=null
                notice="Action non confirmée. Vérifiez le statut avant de réessayer."
            } finally { busy=false }
        }
    }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("Paiement",style=MaterialTheme.typography.titleLarge)
        if (notice.isNotBlank()) Text(notice)
        val status=state?.optString("status")
        when (status) {
            "financially_confirmed" -> {
                val proof=state?.optJSONObject("confirmation")
                if (proof!=null && proof.optLong("amount")==total && proof.valueOfField("receiptNumber").isNotBlank()) {
                    FinanceStatus("Paiement confirmé · "+proof.getString("receiptNumber"),verified=true)
                    Text(proof.valueOfField("merchantName")+" · "+proof.valueOfField("confirmedAt"))
                } else Text("Reçu à vérifier auprès du partenaire")
            }
            "manual_review" -> FinanceStatus("Déclaration en vérification")
            "awaiting_pair" -> FinanceStatus("En attente du rapprochement marchand")
            "not_submitted","intent_active" -> if (receipt.partnerPayable(Instant.now())) {
                val d=details
                val channel=state?.valueOfField("intentChannel").orEmpty()
                if (status=="intent_active" && d!=null && d.validIntent(channel,total,Instant.now())) {
                    FinanceTotals("Montant à régler", "$total FCFA", d.getString("merchant_name")+" · Code "+d.getString("merchant_code"))
                    Button(enabled=!busy,onClick={
                        if (receipt.partnerPayable(Instant.now()) && d.validIntent(channel,total,Instant.now()))
                            runCatching { context.startActivity(Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",d.getString("ussd"),null))) }
                                .onFailure { notice="Composeur téléphonique indisponible." }
                        else refresh()
                    }) { Text("Ouvrir le paiement sur ce téléphone") }
                    OutlinedTextField(reference,{ reference=it.take(120) },label={ Text("Référence de transaction") },enabled=!busy)
                    OutlinedTextField(date,{ date=it.take(16) },label={ Text("JJ/MM/AAAA HH:MM · Douala") },enabled=!busy)
                    val paidAt=appointmentInstant(date)
                    Button(enabled=!busy && reference.trim().length>=5 && paidAt!=null,onClick={
                        runAction {
                            check(d.validIntent(channel,total,Instant.now()) && receipt.partnerPayable(Instant.now()))
                            api.partnerProof(id,channel,total,reference,requireNotNull(paidAt))
                            details=null; state=null; notice="Déclaration transmise."
                        }
                    }) { Text("Déclarer mon règlement") }
                } else {
                    for ((mode,label) in listOf("orange_money" to "Orange Money","mtn_momo" to "MTN MoMo")) {
                        if (status=="intent_active" && channel!=mode) continue
                        OutlinedButton(modifier=Modifier.fillMaxWidth().heightIn(min=52.dp),enabled=!busy,onClick={ runAction {
                            check(receipt.partnerPayable(Instant.now()))
                            val result=api.partnerDetails(id,mode)
                            check(result.validIntent(mode,total,Instant.now()))
                            details=result
                            state=api.partnerState(id)
                        } }) { FinanceProvider(mode,label) }
                    }
                }
                if (status=="intent_active") TextButton(enabled=!busy,onClick={ confirm=true }) { Text("Annuler le choix électronique") }
            }
            else -> TextButton(enabled=!busy,onClick={ retry++ }) { Text("Actualiser le paiement") }
        }
    }
    if (confirm) AlertDialog(onDismissRequest={ confirm=false },title={ Text("Annuler le choix électronique ?") },
        confirmButton={ Button(onClick={ confirm=false; runAction { api.cancelPartnerMode(id); refresh() } }) { Text("Confirmer") } },
        dismissButton={ TextButton(onClick={ confirm=false }) { Text("Retour") } })
}

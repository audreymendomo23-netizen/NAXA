package cm.naxa.app

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.time.Instant
import java.util.UUID

internal fun validOfficeIntent(row:JSONObject,channel:String,now:Instant):Boolean = runCatching {
    val destination=row.getJSONObject("destination_snapshot")
    channel in setOf("mtn_momo","orange_money") && row.getString("canal")==channel &&
        row.getString("currency")=="FCFA" && row.getString("status")=="awaiting_payment" &&
        isNaxaUuid(row.getString("id")) && row.valueOfField("expected_amount").toLong()>0 &&
        Instant.parse(row.getString("expires_at")).isAfter(now) && destination.getString("canal")==channel &&
        destination.valueOfField("beneficiaire").isNotBlank() && destination.valueOfField("reference_destination").isNotBlank()
}.getOrDefault(false)

private suspend fun NativeOperations.promoterPost(path:String,data:JSONObject,device:JSONObject?=null):JSONObject {
    require(OfficeSection.PAYMENT.allows(profile))
    val base=BuildConfig.NAXA_BASE_URL.trimEnd('/')
    require(base.startsWith("https://"))
    val request=Request.Builder().url("$base/api/promoteur/paiements/$path")
    if(device!=null) request.header("x-naxa-device-id",device.getString("deviceId"))
        .header("x-naxa-device-token",device.getString("deviceToken"))
    return JSONObject(execute(request.post(data.toString().toRequestBody("application/json".toMediaType()))))
}

@Composable
internal fun OfficePayment(ops:NativeOperations) {
    if (!OfficeSection.PAYMENT.allows(ops.profile) || !isNaxaUuid(ops.profile.userId)) return
    key(ops.profile.userId) { OfficePaymentForm(ops) }
}

@Composable
private fun OfficePaymentForm(ops:NativeOperations) {
    val context=LocalContext.current.applicationContext
    val recovery=remember { OfficeRecoveryStore(SecureTokenStore(context),ops.profile.userId) }
    var restoring by remember { mutableStateOf(true) }
    var restoreFailure by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var uncertain by remember { mutableStateOf(false) }
    var resumed by remember { mutableStateOf(false) }
    val scope=rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var device by remember { mutableStateOf<JSONObject?>(null) }
    var intent by remember { mutableStateOf<JSONObject?>(null) }
    var phone by remember { mutableStateOf("") }
    var reference by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }
    var sent by remember { mutableStateOf(false) }
    LaunchedEffect(retry) {
        restoring=true
        restoreFailure=false
        try {
            recovery.read()?.let {
                intent=it.row
                device=it.device
                uncertain=it.submitted
                resumed=true
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { restoreFailure=true }
        finally { restoring=false }
    }
    if (restoring) {
        NaxaLoadingRows(label="Recherche du règlement en cours")
        return
    }
    if (restoreFailure) {
        Text("Règlement précédent inaccessible. Vérifiez son état avant de payer.")
        TextButton(onClick={retry++}) { Text("Réessayer") }
        return
    }
    fun submit(action:suspend ()->Unit) {
        if(busy) return
        busy=true; notice=""
        scope.launch {
            try { action() }
            catch(e:CancellationException) { throw e }
            catch(_:Exception) { notice="Opération non confirmée. Vérifiez les règlements en attente avant toute nouvelle tentative." }
            finally { busy=false }
        }
    }
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        if (intent==null && !sent) Text("La préparation enregistre ce téléphone et réserve le canal pendant 30 minutes. Aucun débit automatique.")
        if(busy) LinearProgressIndicator()
        if(sent) FinanceStatus("Déclaration transmise · En attente de vérification")
        if(notice.isNotBlank()) Text(notice)
        val row=intent
        if(row==null && !sent) {
            for((channel,label) in listOf("orange_money" to "Orange Money","mtn_momo" to "MTN MoMo")) {
                OutlinedButton(modifier=Modifier.fillMaxWidth().heightIn(min=52.dp),enabled=!busy,onClick={ submit {
                    val installation=withContext(Dispatchers.IO) {
                        val prefs=context.getSharedPreferences("office_installation",Context.MODE_PRIVATE)
                        prefs.getString("id",null) ?: UUID.randomUUID().toString().also {
                            check(prefs.edit().putString("id",it).commit())
                        }
                    }
                    // The enrolment token is sealed with the active intent, never stored in plain text.
                    val enrolled=device ?: ops.promoterPost("device/register",JSONObject().put("installationId",installation)
                        .put("deviceName","NAXA Android")).also {
                            check(isNaxaUuid(it.getString("deviceId")) && it.valueOfField("deviceToken").length>=32)
                            device=it
                        }
                    val prepared=ops.promoterPost("intent",JSONObject().put("canal",channel),enrolled).getJSONObject("intent")
                    check(validOfficeIntent(prepared,channel,Instant.now()))
                    recovery.save(prepared,enrolled,false)
                    intent=prepared
                } }) { FinanceProvider(channel,"Préparer · $label") }
            }
        } else if(row!=null) {
            val destination=row.getJSONObject("destination_snapshot")
            val channel=row.getString("canal")
            var expired by remember(row) { mutableStateOf(!validOfficeIntent(row,channel,Instant.now())) }
            LaunchedEffect(row) {
                delay((Instant.parse(row.getString("expires_at")).toEpochMilli()-System.currentTimeMillis()).coerceAtLeast(0))
                expired=true
            }
            if(expired) {
                Text("Délai expiré. Vérifiez votre règlement avant de recommencer.")
                TextButton(enabled=!busy,onClick={ submit { recovery.clear(); intent=null; device=null; phone=""; reference=""; date=""; uncertain=false; resumed=false } }) { Text("Retour aux canaux") }
            } else if (uncertain) {
                FinanceStatus("Déclaration à vérifier · Ne payez pas à nouveau")
                Text("Vérifiez vos règlements avant toute autre action. Aucun nouvel envoi automatique.")
            } else {
                if (resumed) FinanceStatus("Préparation retrouvée sur ce téléphone. Si vous avez déjà payé, déclarez seulement la transaction.")
                val expiry=Instant.parse(row.getString("expires_at")).atZone(java.time.ZoneId.of("Africa/Douala"))
                Text("Échéance · "+expiry.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))+" · Douala")
                FinanceTotals("Montant à régler", "${row.getLong("expected_amount")} FCFA", if(channel=="orange_money") "Orange Money" else "MTN MoMo")
                Text(destination.getString("beneficiaire")+" · "+destination.getString("reference_destination"))
                destination.valueOfField("instructions").takeIf { it.isNotBlank() }?.let { Text(it) }
                Text("Utilisez ce téléphone et le canal indiqué. Ne communiquez jamais votre code secret ni un code de vérification.")
                OutlinedTextField(phone,{phone=it.filter(Char::isDigit).take(15)},enabled=!busy,label={Text("Numéro payeur")})
                OutlinedTextField(reference,{reference=it.take(160)},enabled=!busy,label={Text("Référence de transaction")})
                OutlinedTextField(date,{date=it.take(16)},enabled=!busy,label={Text("JJ/MM/AAAA HH:MM · Douala")})
                val paid=appointmentInstant(date)
                if(phone.isNotEmpty() && phone.length<8) Text("Complétez le numéro payeur.",color=NaxaMuted)
                if(reference.isNotEmpty() && reference.trim().length<5) Text("La référence doit comporter au moins cinq caractères.",color=NaxaMuted)
                if(date.isNotBlank() && date.length<16) Text("Complétez la date et l’heure de Douala.",color=NaxaMuted)
                if (date.length==16 && !validOfficePaidAt(paid,Instant.now()))
                    Text("Indiquez l’heure réelle du paiement effectué dans les dernières 24 heures.",color=MaterialTheme.colorScheme.error)
                Button(enabled=!busy && validOfficePaidAt(paid,Instant.now()) && reference.trim().length>=5 && phone.length in 8..15,onClick={ submit {
                    check(validOfficeIntent(row,channel,Instant.now()))
                    val credentials=requireNotNull(device)
                    val args=JSONObject().put("deviceId",credentials.getString("deviceId")).put("deviceToken",credentials.getString("deviceToken"))
                        .put("payerNumber",phone).put("reference",reference.trim()).put("paidAt",requireNotNull(paid).toString())
                        .put("canal",channel).put("amount",row.getLong("expected_amount"))
                    check(validOfficePaidAt(paid,Instant.now()))
                    recovery.save(row,credentials,true)
                    uncertain=true
                    val result=ops.promoterPost("share",args)
                    check(result.opt("received")==true && isNaxaUuid(result.valueOfField("reglementId")))
                    recovery.clear()
                    sent=true; intent=null; device=null; phone=""; reference=""; date=""
                    notice="Référence · "+result.getString("reglementId")+
                        "\nLe reçu sera disponible après confirmation."
                } }) { Text("Déclarer mon règlement") }
            }
        }
    }
}

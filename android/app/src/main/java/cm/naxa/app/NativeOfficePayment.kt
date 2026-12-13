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
    val context=LocalContext.current.applicationContext
    val scope=rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var device by remember { mutableStateOf<JSONObject?>(null) }
    var intent by remember { mutableStateOf<JSONObject?>(null) }
    var phone by remember { mutableStateOf("") }
    var reference by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }
    var sent by remember { mutableStateOf(false) }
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
        if (!sent) Text("La préparation enregistre ce téléphone et réserve le canal pendant 30 minutes. Aucun débit automatique. Restez sur cet écran jusqu’à la déclaration.")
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
                    // Only the non-secret installation ID persists. The device credential stays in memory.
                    val enrolled=device ?: ops.promoterPost("device/register",JSONObject().put("installationId",installation)
                        .put("deviceName","NAXA Android")).also {
                            check(isNaxaUuid(it.getString("deviceId")) && it.valueOfField("deviceToken").length>=32)
                            device=it
                        }
                    val prepared=ops.promoterPost("intent",JSONObject().put("canal",channel),enrolled).getJSONObject("intent")
                    check(validOfficeIntent(prepared,channel,Instant.now()))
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
                TextButton(enabled=!busy,onClick={intent=null; phone=""; reference=""; date=""}) { Text("Retour aux canaux") }
            } else {
                FinanceTotals("Montant à régler", "${row.getLong("expected_amount")} FCFA", if(channel=="orange_money") "Orange Money" else "MTN MoMo")
                Text(destination.getString("beneficiaire")+" · "+destination.getString("reference_destination"))
                Text(destination.valueOfField("instructions"))
                OutlinedTextField(phone,{phone=it.filter(Char::isDigit).take(15)},enabled=!busy,label={Text("Numéro payeur")})
                OutlinedTextField(reference,{reference=it.take(160)},enabled=!busy,label={Text("Référence de transaction")})
                OutlinedTextField(date,{date=it.take(16)},enabled=!busy,label={Text("JJ/MM/AAAA HH:MM · Douala")})
                val paid=appointmentInstant(date)
                Button(enabled=!busy && paid!=null && reference.trim().length>=5 && phone.length in 8..15,onClick={ submit {
                    check(validOfficeIntent(row,channel,Instant.now()))
                    val credentials=requireNotNull(device)
                    val args=JSONObject().put("deviceId",credentials.getString("deviceId")).put("deviceToken",credentials.getString("deviceToken"))
                        .put("payerNumber",phone).put("reference",reference.trim()).put("paidAt",requireNotNull(paid).toString())
                        .put("canal",channel).put("amount",row.getLong("expected_amount"))
                    val result=ops.promoterPost("share",args)
                    check(result.opt("received")==true && isNaxaUuid(result.valueOfField("reglementId")))
                    sent=true; intent=null; device=null; phone=""; reference=""; date=""
                    notice="Référence · "+result.getString("reglementId")+
                        "\nLe reçu sera disponible après confirmation."
                } }) { Text("Déclarer mon règlement") }
            }
        }
    }
}

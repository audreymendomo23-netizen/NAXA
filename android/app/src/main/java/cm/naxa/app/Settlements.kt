package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.*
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
import java.util.UUID

private val networks = mapOf("orange_money" to "Orange Money","mtn_momo" to "MTN MoMo")
private const val register = "/api/admin/paiements/device/register"
private const val share = "/api/admin/paiements/share"
// Required bearer gateway over admin/pilotage/reglements/actions.ts. No direct table access.
// GET {items:[{id,statut,promoteur_nom,pharmacies:[name],montant,reference,canal,
// compte_payeur,destination_snapshot,paye_le,numero_recu,updated_at}]}
// POST {reglement_id,decision,preuve_verifiee,motif,expected_updated_at} -> {id,statut}
// /configuration GET {items:[{canal,beneficiaire,reference_destination,instructions,actif,updated_at}]}
// POST same item with expected_updated_at replacing updated_at -> saved item.
// Server must verify active admin, revision, identity and complete pharmacy network.
private const val ledger = "/api/v1/admin/reglements"
private const val settings = "$ledger/configuration"

internal fun validSettlementTarget(channel:String, name:String, code:String, notes:String) =
    channel in networks && name.trim().length in 2..160 && code.trim().length in 3..160 && notes.trim().length<=500

internal fun settlementReviewable(row:JSONObject) = runCatching {
    val sites=row.getJSONArray("pharmacies")
    row.getString("statut")=="en_attente" && isNaxaUuid(row.getString("id")) &&
        row.valueOfField("promoteur_nom").isNotBlank() && sites.length()>0 &&
        (0 until sites.length()).all { !sites.isNull(it) && sites.getString(it).isNotBlank() } &&
        row.getLong("montant")>0 && listOf("updated_at","reference","canal","compte_payeur","paye_le").all {
            row.valueOfField(it).isNotBlank()
        }
}.getOrDefault(false)

private suspend fun NativeOperations.callSettlement(path:String, data:JSONObject?=null):JSONObject {
    require(NaxaNativeRole.supportsAdminWorkspace(profile.effectiveRole,profile.activeWorkspace))
    val base=BuildConfig.NAXA_BASE_URL.trimEnd('/')
    require(base.startsWith("https://") && path in listOf(register,share,ledger,settings))
    val request=Request.Builder().url(base+path).header("Cache-Control","no-store")
    if(data!=null) request.post(data.toString().toRequestBody("application/json".toMediaType()))
    return JSONObject(execute(request))
}

private typealias SubmitSettlement = (suspend () -> String) -> Unit

@Composable
internal fun SettlementsPage(ops:NativeOperations,configuration:Boolean,back:()->Unit) {
    if (!NaxaNativeRole.supportsAdminWorkspace(ops.profile.effectiveRole,ops.profile.activeWorkspace)) {
        TextButton(back) { Text("Accès refusé · Retour") }
        return
    }
    val scope=rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }
    var channel by remember { mutableStateOf("orange_money") }
    var section by remember { mutableStateOf(if(configuration) 2 else 0) }
    val submit:SubmitSettlement={ task ->
        if(!busy) {
            busy=true
            message=""
            scope.launch {
                try { message=task() }
                catch(e:CancellationException) { throw e }
                catch(_:Exception) { message="Résultat non confirmé. Contrôlez l’état du dossier avant de réessayer." }
                finally { busy=false; reload++ }
            }
        }
    }
    val path=if(section==2) settings else ledger
    var rows by remember(path,reload) { mutableStateOf<List<JSONObject>?>(null) }
    var error by remember(path,reload) { mutableStateOf(false) }
    LaunchedEffect(path,reload) {
        try { rows=ops.callSettlement(path).getJSONArray("items").marketRecords() }
        catch(e:CancellationException){ throw e }
        catch(_:Exception) { error=true }
    }
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                TextButton(back,enabled=!busy) { Text("Retour") }
                TextButton({ reload++; message="" },enabled=!busy){ Text("Actualiser") }
            }
            Text("Règlements promoteurs",style=MaterialTheme.typography.headlineSmall)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                listOf("En attente","Historique","Comptes").forEachIndexed { index,title ->
                    FilterChip(section==index,{section=index;message=""},{ Text(title) },enabled=!busy,modifier=Modifier.weight(1f))
                }
            }
            if(busy || (rows==null && !error)) LinearProgressIndicator(Modifier.fillMaxWidth())
            if(message.isNotBlank()) Text(message)
        }
        if(section!=1) item {
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                networks.forEach { (key,title) -> FilterChip(channel==key,{channel=key;message=""},{FinanceProvider(key,title)},enabled=!busy) }
            }
            key(channel) { MerchantPhone(ops,channel,busy,submit) }
        }
        if(error) item {
            Text(if(section==2) "Modification des destinations indisponible. Aucun changement de compte."
                else "Consultation des règlements indisponible. Aucune décision possible.")
        }
        rows?.let { records ->
            if(section==2) item {
                key(channel,reload) { TargetEditor(ops,channel,records.firstOrNull { it.valueOfField("canal")==channel },busy,submit) }
            } else {
                val filtered=records.filter { it.valueOfField("statut") in
                    if(section==0) listOf("en_attente") else listOf("confirme","conteste") }
                if(filtered.isNotEmpty()) item {
                    val title=if(section==0) "Dossiers à examiner" else "Décisions récentes"
                    Text("$title · ${filtered.size}",style=MaterialTheme.typography.titleLarge)
                }
                if(filtered.isEmpty()) item { Text("Aucun règlement dans cette rubrique.") }
                items(filtered) { row ->
                    key(row,reload) { ReviewCard(ops,row,busy,submit) }
                }
            }
        }
    }
}

@Composable
private fun MerchantPhone(ops:NativeOperations,channel:String,busy:Boolean,submit:SubmitSettlement) {
    val context=LocalContext.current.applicationContext
    val store=remember { SecureTokenStore(context) }
    val key="admin-payment.${ops.profile.userId}.$channel"
    var device by remember { mutableStateOf<JSONObject?>(null) }
    var sms by remember { mutableStateOf("") }
    LaunchedEffect(key) {
        device=withContext(Dispatchers.IO) { runCatching { JSONObject(requireNotNull(store.preference(key))) }.getOrNull() }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Crédit marchand",style=MaterialTheme.typography.titleMedium)
            val current=device
            if(current!=null) {
                Text("Compte associé · "+current.valueOfField("merchantReference"))
                OutlinedTextField(sms,{sms=it.take(8000)},label={Text("SMS de crédit reçu")},enabled=!busy,maxLines=5)
                Text("Seul le message collé sera transmis pour contrôle manuel. Ne partagez aucun code secret.")
                Button(onClick={submit {
                    val payload=JSONObject().put("deviceId",current.getString("deviceId"))
                        .put("deviceToken",current.getString("deviceToken")).put("canal",channel)
                        .put("sourceType","voluntary_sms_share").put("smsText",sms.trim())
                    val result=ops.callSettlement(share,payload)
                    check(result.getBoolean("received") && result.getString("status")=="manual_review")
                    sms=""
                    "Message transmis pour vérification. Aucun abonnement renouvelé."
                }},enabled=!busy && sms.trim().length>=12){ Text("Transmettre pour vérification") }
            }
            OutlinedButton(onClick={submit {
                val installation=withContext(Dispatchers.IO) {
                    store.preference("$key.installation") ?: UUID.randomUUID().toString().also { store.sealPreference("$key.installation",it) }
                }
                val result=ops.callSettlement(register,JSONObject().put("installationId",installation).put("canal",channel)
                    .put("deviceName","NAXA+ Android"))
                check(result.getString("canal")==channel && isNaxaUuid(result.getString("deviceId")) &&
                    result.valueOfField("deviceToken").length>=32 && result.valueOfField("merchantReference").isNotBlank())
                withContext(Dispatchers.IO) { store.sealPreference(key,result.toString()) }
                device=result
                "Téléphone associé à "+networks[channel]
            }},enabled=!busy) { Text(if(current==null) "Associer ce téléphone" else "Renouveler l’association") }
        }
    }
}

@Composable
private fun TargetEditor(ops:NativeOperations,channel:String,row:JSONObject?,busy:Boolean,submit:SubmitSettlement) {
    var name by remember { mutableStateOf(row?.valueOfField("beneficiaire").orEmpty()) }
    var code by remember { mutableStateOf(row?.valueOfField("reference_destination").orEmpty()) }
    var notes by remember { mutableStateOf(row?.valueOfField("instructions").orEmpty()) }
    var active by remember { mutableStateOf(row?.optBoolean("actif")==true) }
    var dialog by remember { mutableStateOf(false) }
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("Destination · "+networks[channel],style=MaterialTheme.typography.titleLarge)
        OutlinedTextField(name,{name=it.take(160)},label={Text("Bénéficiaire")},enabled=!busy,singleLine=true)
        OutlinedTextField(code,{code=it.take(160)},label={Text("Référence marchande")},enabled=!busy,singleLine=true)
        OutlinedTextField(notes,{notes=it.take(500)},label={Text("Instructions")},enabled=!busy)
        FilterChip(active,{ active=!active },{Text(if(active)"Compte actif" else "Compte désactivé")},enabled=!busy)
        Button({ dialog=true },enabled=!busy && validSettlementTarget(channel,name,code,notes)
            && (row==null || row.valueOfField("updated_at").isNotBlank())) { Text("Enregistrer") }
    }
    if(dialog) AlertDialog(onDismissRequest={dialog=false}, title={Text(if(active)"Activer cette destination ?" else "Désactiver cette destination ?")},
        text={ Text("${networks[channel]} · $name · $code") },
        dismissButton={ TextButton({dialog=false}){Text("Annuler")} },
        confirmButton={ Button({
            dialog=false
            submit {
                val data=JSONObject().put("canal",channel).put("beneficiaire",name.trim())
                    .put("reference_destination",code.trim()).put("instructions",notes.trim()).put("actif",active)
                    .put("expected_updated_at",row?.getString("updated_at") ?: JSONObject.NULL)
                val saved=ops.callSettlement(settings,data)
                check(saved.getString("canal")==channel && saved.getString("reference_destination")==code.trim()
                    && saved.getBoolean("actif")==active && saved.getString("beneficiaire")==name.trim()
                    && saved.valueOfField("instructions")==notes.trim())
                "Destination enregistrée. Renouvelez l’association du téléphone si le compte a changé."
            }
        }) { Text("Confirmer") } })
}

@Composable
private fun ReviewCard(ops:NativeOperations,row:JSONObject,busy:Boolean,submit:SubmitSettlement) {
    var proof by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    var decision by remember { mutableStateOf("") }
    val status=row.valueOfField("statut")
    val ref=row.valueOfField("reference")
    val amount=row.valueOfField("montant")+" FCFA"
    val network=row.valueOfField("canal")
    val sites=row.optJSONArray("pharmacies")
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(row.valueOfField("promoteur_nom").ifBlank { "Promoteur non renseigné" },style=MaterialTheme.typography.titleMedium)
            if(sites!=null) Text((0 until sites.length()).joinToString(" · "){sites.optString(it)})
            Text(amount,style=MaterialTheme.typography.headlineMedium,color=NaxaInk)
            Text(listOf(networks[network] ?: network,ref,row.valueOfField("compte_payeur"),row.valueOfField("paye_le")).joinToString(" · "))
            row.optJSONObject("destination_snapshot")?.let {
                Text(it.valueOfField("beneficiaire")+" · "+it.valueOfField("reference_destination"))
            }
            if(status=="en_attente") {
                val complete=settlementReviewable(row)
                if(!complete) Text("Dossier incomplet. Confirmation indisponible.")
                Row {
                    Checkbox(proof,{proof=it},enabled=!busy && complete)
                    Text("J’ai vérifié l’encaissement auprès de l’opérateur, le montant, la référence, le compte payeur et la destination.")
                }
                Button({decision="confirme"},enabled=!busy && complete && proof && reason.isBlank()) { Text("Confirmer et renouveler") }
                OutlinedTextField(reason,{reason=it.take(500)},label={Text("Motif de contestation")},enabled=!busy)
                OutlinedButton({decision="conteste"},enabled=!busy && !proof && reason.trim().length>=5 &&
                    isNaxaUuid(row.valueOfField("id")) && row.valueOfField("updated_at").isNotBlank()) { Text("Contester") }
            } else Text(if(status=="confirme") "Confirmé · Reçu "+row.valueOfField("numero_recu")
                else "Contesté · "+row.valueOfField("motif_contestation"))
        }
    }
    if(decision.isNotBlank()) AlertDialog(onDismissRequest={decision=""},title={
        Text(if(decision=="confirme") "Renouveler l’abonnement ?" else "Contester le règlement ?")
    },text={Text("$ref · $amount\nCette décision sera enregistrée.")},
        dismissButton={ TextButton({decision=""}) {Text("Annuler")} },
        confirmButton={ Button({
            val target=decision
            decision=""
            submit {
                val id=row.getString("id")
                val saved=ops.callSettlement(ledger,JSONObject().put("reglement_id",id).put("decision",target)
                    .put("preuve_verifiee",proof).put("motif",reason.trim()).put("expected_updated_at",row.getString("updated_at")))
                check(saved.getString("id")==id && saved.getString("statut")==target)
                "Décision enregistrée."
            }
        }) { Text("Valider") } })
}

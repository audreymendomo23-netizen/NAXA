package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.Locale

internal val pickupChannels = linkedMapOf("especes" to "Espèces", "orange_money" to "Orange Money",
    "mtn_momo" to "MTN MoMo","mobile_money" to "Autre Mobile Money","carte" to "Carte","autre" to "Autre canal")

internal fun normalizedPickupCode(value:String):String? =
    value.trim().uppercase(Locale.ROOT).removePrefix("NAXA:PAY:").trim()
        .takeIf { it.matches(Regex("[A-Z0-9-]{6,80}")) }

internal data class PickupSplit(val customer:Long,val insurer:Long) {
    companion object {
        fun verify(total:Long,snapshot:JSONObject?,dossier:JSONObject?):PickupSplit {
            require(total in 0..Int.MAX_VALUE.toLong())
            if(snapshot==null && dossier==null) return PickupSplit(total,0)
            requireNotNull(snapshot);requireNotNull(dossier)
            require(snapshot.optBoolean("valide_client") && snapshot.optString("controle_documents_statut")=="conforme" &&
                dossier.optString("statut") in setOf("accepte","clos"))
            fun exact(key:String)=dossier.optString(key).toBigDecimal().longValueExact()
            val customer=exact("montant_client")
            val insurer=exact("montant_prise_en_charge")
            require(customer in 0..total && insurer in 0..total && customer+insurer==total &&
                snapshot.optLong("montant_brut_fcfa",-1)==total && exact("montant_total")==total)
            return PickupSplit(customer,insurer)
        }
    }
    fun validateAmount(channel:String,received:Long) {
        require(channel in pickupChannels && received in 0..Int.MAX_VALUE.toLong())
        require(if(channel=="especes") received>=customer else received==customer)
    }
}
internal data class RegisteredPickup(val code:String,val ticket:String,val credit:Boolean)

internal class MarketplacePickupRepository(
    private val site:String,
    private val actor:String,
    private val allowed:Boolean,
    private val read:suspend(String,String,Array<out Pair<String,String>>) -> List<JSONObject>,
    private val tillState:suspend(String)->CounterState,
    private val dispatch:suspend(String,JSONObject)->String,
    private val now:()->Instant=Instant::now
) {
    constructor(ops:NativeOperations):this(ops.scopeId(),ops.profile.userId,
        ops.profile.activeWorkspace=="pharmacy" && ops.profile.effectiveRole=="caisse",
        { table,cols,filters -> ops.lookup(table,cols,*filters) }, ops::counterState, ops::send)
    private fun guard() { check(allowed && isNaxaUuid(site) && isNaxaUuid(actor)) }
    private suspend fun get(table:String,cols:String,vararg filter:Pair<String,String>)=read(table,cols,filter)
    suspend fun tills():List<JSONObject> {
        guard()
        return get("caisses","id,nom,pharmacie_id,actif","pharmacie_id" to "eq.$site","actif" to "eq.true",
            "order" to "nom.asc,id","limit" to "100")
            .filter { it.optString("pharmacie_id")==site && it.optBoolean("actif") && isNaxaUuid(it.optString("id")) }
    }
    suspend fun recent():List<JSONObject> {
        guard()
        return get("reservations","id,pharmacie_id,mode,statut,code_paiement,total",
            "pharmacie_id" to "eq.$site","mode" to "eq.reservation","statut" to "in.(en_attente,confirmee,payee)",
            "order" to "created_at.desc,id","limit" to "60")
            .filter { it.optString("pharmacie_id")==site && it.optString("mode")=="reservation" &&
                normalizedPickupCode(it.optString("code_paiement"))!=null }
    }
    suspend fun reservation(code:String):JSONObject {
        guard()
        val normalized=requireNotNull(normalizedPickupCode(code))
        return get("reservations","id,pharmacie_id,mode,statut,total,expires_at,preparation_statut,code_paiement,paiement_statut,credit_request_id",
            "pharmacie_id" to "eq.$site","mode" to "eq.reservation","code_paiement" to "eq.$normalized","limit" to "2")
            .single().also {
                require(it.optString("pharmacie_id")==site && it.optString("mode")=="reservation" &&
                    it.optString("code_paiement").uppercase(Locale.ROOT)==normalized && isNaxaUuid(it.optString("id")))
            }
    }
    suspend fun split(row:JSONObject):PickupSplit {
        guard()
        val id=row.getString("id")
        require(row.optString("pharmacie_id")==site && isNaxaUuid(id))
        val s=get("assurance_reservation_snapshots","reservation_id,montant_brut_fcfa,valide_client,controle_documents_statut",
            "reservation_id" to "eq.$id","limit" to "2").also { require(it.size<=1 && it.all { r->r.optString("reservation_id")==id }) }.singleOrNull()
        val d=get("dossiers_assurance","reservation_id,pharmacie_id,statut,montant_total,montant_prise_en_charge,montant_client",
            "reservation_id" to "eq.$id","pharmacie_id" to "eq.$site","limit" to "2")
            .also { require(it.size<=1 && it.all { r->r.optString("reservation_id")==id && r.optString("pharmacie_id")==site }) }.singleOrNull()
        return PickupSplit.verify(row.getLong("total"),s,d)
    }
    private suspend fun ticket(row:JSONObject, expectedSale:String?=null, expectedTicket:String?=null):RegisteredPickup {
        require(row.optString("statut") in setOf("payee","retiree"))
        val credit=isNaxaUuid(row.optString("credit_request_id"))
        require(credit || row.optString("paiement_statut")=="effectue")
        val id=row.getString("id")
        val sale=get("ventes","id,pharmacie_id,reservation_id,numero_vente,total_net,statut",
            "pharmacie_id" to "eq.$site","reservation_id" to "eq.$id","statut" to "eq.payee","limit" to "2").single()
        val number=sale.optString("numero_vente")
        require(isNaxaUuid(sale.optString("id")) && sale.optString("pharmacie_id")==site && sale.optString("reservation_id")==id &&
            sale.optString("statut")=="payee" && sale.optLong("total_net",-1)==row.getLong("total") && number.isNotBlank() &&
            (expectedSale==null || expectedSale==sale.optString("id")) && (expectedTicket==null || expectedTicket==number))
        return RegisteredPickup(row.getString("code_paiement"),number,credit)
    }
    suspend fun handover(till:String,code:String,expectedId:String):JSONObject {
        guard()
        require(isNaxaUuid(till))
        val normalized=requireNotNull(normalizedPickupCode(code))
        val record=reservation(normalized)
        require(record.optString("id")==expectedId && record.isPhysicalHandoverReady(now()))
        val session=requireNotNull(tillState(till).session)
        val sessionId=session.getString("id")
        require(isNaxaUuid(sessionId) && session.optString("ouvert_par")==actor)
        val response=JSONObject(dispatch("caisse_confirmer_remise_reservation",
            JSONObject().put("p_reservation",expectedId).put("p_session",sessionId).put("p_code_retrait",normalized)))
        require(response.optString("reservation_id")==expectedId && response.optString("session_id")==sessionId &&
            response.optString("statut")=="retiree")
        return reservation(normalized).also {
            require(it.optString("id")==expectedId && it.optString("statut")=="retiree")
        }
    }

    suspend fun existingTicket(code:String):RegisteredPickup=ticket(reservation(code))
    suspend fun settle(till:String,code:String,expectedId:String,credit:Boolean,expectedSplit:PickupSplit?,
        channel:String?, received:Long?):RegisteredPickup {
        guard()
        require(isNaxaUuid(till))
        val normalized=requireNotNull(normalizedPickupCode(code))
        val row=reservation(normalized)
        require(row.optString("id")==expectedId && row.optString("statut")=="confirmee" &&
            row.optString("paiement_statut")!="effectue" && Instant.parse(row.getString("expires_at")).isAfter(now()))
        val creditId=row.optString("credit_request_id")
        require(credit==isNaxaUuid(creditId) && (credit || row.isNull("credit_request_id")))
        val session=requireNotNull(tillState(till).session)
        val sessionId=session.getString("id")
        require(isNaxaUuid(sessionId) && session.optString("ouvert_par")==actor)
        val payload=JSONObject().put("p_session",sessionId).put("p_reservation",expectedId)
        val rpc=if(credit) {
            require(channel==null && received==null)
            payload.put("p_reference",normalized)
            "vente_reservation_credit_finaliser"
        } else {
            val latest=split(row)
            require(latest==expectedSplit)
            latest.validateAmount(requireNotNull(channel),requireNotNull(received))
            payload.put("p_code_paiement",normalized).put("p_canal",channel).put("p_montant_percu",received)
            "vente_reservation_encaisser"
        }
        val result=JSONArray(dispatch(rpc,payload)).marketRecords().single()
        val saleId=result.getString("vente_id")
        val number=result.getString("numero_vente")
        require(isNaxaUuid(saleId) && number.isNotBlank() && result.getLong("total")==row.getLong("total"))
        return ticket(reservation(normalized),saleId,number)
    }
}

internal fun JSONObject.isPhysicalHandoverReady(now:Instant):Boolean =
    optString("statut")=="payee" && optString("preparation_statut")=="prete_au_retrait" &&
        (optString("paiement_statut")=="effectue" || isNaxaUuid(optString("credit_request_id"))) &&
        (isNull("expires_at") || runCatching{Instant.parse(getString("expires_at")).isAfter(now)}.getOrDefault(false))

@Composable
internal fun NativeMarketplacePickup(ops:NativeOperations,title:String) = key(ops) {
    val repo=remember(ops) { MarketplacePickupRepository(ops) }
    val scope=rememberCoroutineScope()
    var tills by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var till by remember { mutableStateOf<String?>(null) }
    var tillMenu by remember { mutableStateOf(false) }
    var channelMenu by remember { mutableStateOf(false) }
    var row by remember { mutableStateOf<JSONObject?>(null) }
    var split by remember { mutableStateOf<PickupSplit?>(null) }
    var ticket by remember { mutableStateOf<RegisteredPickup?>(null) }
    var input by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var channel by remember { mutableStateOf("especes") }
    var busy by remember { mutableStateOf(true) }
    var uncertain by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    var confirmHandover by remember { mutableStateOf(false) }
    val context=LocalContext.current
    var scanning by remember { mutableStateOf(false) }
    var recent by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var tillsLoaded by remember { mutableStateOf(false) }

    suspend fun refreshTills() {
        tills=repo.tills()
        till=tills.firstOrNull { it.optString("id")==till }?.optString("id")
        tillsLoaded=true
    }
    LaunchedEffect(repo) {
        try { refreshTills();recent=repo.recent() } catch(e:CancellationException) { throw e }
        catch(_:Exception) { error="Impossible de charger les caisses de cette pharmacie." }
        finally { busy=false }
    }
    fun work(message:String,block:suspend()->Unit) {
        if(busy) return
        busy=true;error=""
        scope.launch {
            try { block() } catch(e:CancellationException) { throw e }
            catch(_:Exception) { error=message }
            finally { busy=false }
        }
    }
    fun setCode(code:String) {
        input=code.take(90);row=null;ticket=null;split=null;amount="";error=""
    }
    suspend fun lookup() {
        val record=repo.reservation(input)
        row=record;split=null;ticket=null;amount=""
        if(record.optString("statut") in setOf("payee","retiree")) {
            ticket=repo.existingTicket(input)
            uncertain=false
        } else if(record.optString("statut")=="confirmee" && record.isNull("credit_request_id")) {
            split=repo.split(record)
        }
    }
    val credit=row?.let { isNaxaUuid(it.optString("credit_request_id")) }==true
    val due=split
    val received=amount.toLongOrNull()
    val valid=credit || (due!=null && received!=null && runCatching { due.validateAmount(channel,received) }.isSuccess)
    val eligible=row?.let { it.optString("statut")=="confirmee" && it.optString("paiement_statut")!="effectue" &&
        runCatching { Instant.parse(it.optString("expires_at")).isAfter(Instant.now()) }.getOrDefault(false) }==true
    if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text(if(credit) "Enregistrer le crédit approuvé ?" else "Confirmer le montant réellement reçu ?")},
        text={Text(if(credit) "Aucun encaissement comptant ne sera enregistré. La remise des produits n’est pas confirmée par cette action."
            else "Part client : "+nativeCartMoney(due?.customer?:0)+" · "+pickupChannels[channel]+". La part assureur est une créance, pas un paiement reçu.")},
        dismissButton={TextButton({confirm=false}) { Text("Annuler") }},
        confirmButton={Button(onClick={
            confirm=false
            if(busy || uncertain || !eligible || !valid) return@Button
            val id=row?.optString("id") ?: return@Button
            val activeTill=till ?: return@Button
            uncertain=true
            work("Opération ou ticket non confirmé. Retrouvez ce code avant toute nouvelle action.") {
                ticket=repo.settle(activeTill,input,id,credit,due,if(credit)null else channel,if(credit)null else received)
                row=repo.reservation(input)
                uncertain=false
                try { recent=repo.recent() } catch(e:CancellationException) { throw e } catch(_:Exception) {}
            }
        }) { Text("Confirmer") }})
    if(confirmHandover) AlertDialog(onDismissRequest={confirmHandover=false},
        title={Text("Confirmer la remise des produits ?")},
        text={Text("Cette action enregistre la remise uniquement. Elle ne crée ni règlement ni mouvement de stock.")},
        dismissButton={TextButton({confirmHandover=false}){Text("Annuler")}},
        confirmButton={Button({
            confirmHandover=false
            val id=row?.optString("id") ?: return@Button
            val selected=till ?: return@Button
            if(!busy && !uncertain){
                uncertain=true
                work("Remise non confirmée. Retrouvez le code et vérifiez l’état.") {
                    row=repo.handover(selected,input,id)
                    uncertain=false
                }
            }
        }){Text("Confirmer la remise")}})
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(10.dp),
        contentPadding=PaddingValues(bottom=24.dp)) {
        item {
            Text(title,style=MaterialTheme.typography.headlineSmall)
            if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
            Box {
                OutlinedButton(onClick={tillMenu=true},enabled=!busy && tills.isNotEmpty()) {
                    Text(tills.firstOrNull { it.optString("id")==till }?.optString("nom") ?: "Choisir ma caisse")
                }
                DropdownMenu(tillMenu,{tillMenu=false}) { tills.forEach { candidate ->
                    DropdownMenuItem(text={Text(candidate.optString("nom"))},onClick={till=candidate.getString("id");tillMenu=false})
                } }
            }
            if(tills.isEmpty() && tillsLoaded && !busy) Text("Aucune caisse disponible.")
            TextButton(onClick={work("Impossible de charger les caisses.") { refreshTills() }},enabled=!busy) { Text("Actualiser les caisses") }
            OutlinedTextField(input,::setCode,Modifier.fillMaxWidth(),enabled=!busy && !uncertain,label={Text("Code de retrait")},singleLine=true)
            if(!uncertain) TextButton(onClick={
                scanning=true
                GmsBarcodeScanning.getClient(context,GmsBarcodeScannerOptions.Builder()
                    .setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAutoZoom().build()).startScan()
                    .addOnSuccessListener { barcode ->
                        val decoded=barcode.rawValue?.let(::normalizedPickupCode)
                        if(decoded==null) error="Ce QR n’est pas un code de retrait reconnu."
                        else if(!busy && !uncertain) setCode(decoded)
                    }.addOnFailureListener { error="Scanner indisponible. Saisissez le code." }
                    .addOnCompleteListener { scanning=false }
            },enabled=!busy && !scanning) { Text("Scanner le code") }
            OutlinedButton(onClick={work("Réservation ou ticket non accessible pour ce code dans cette pharmacie.") { lookup() }},
                enabled=!busy && normalizedPickupCode(input)!=null) { Text("Retrouver la réservation") }
            if(uncertain && !busy) Text("Vérifiez le ticket avant une nouvelle saisie. Aucun renvoi automatique.")
        }
        if(row==null) item {
            Text("Réservations récentes",style=MaterialTheme.typography.titleMedium)
            recent.forEach { entry ->
                Text(entry.optString("code_paiement")+" · "+nativeCartMoney(entry.optLong("total")))
            }
        }
        row?.let { current -> item {
            Text("Code : "+current.optString("code_paiement"),style=MaterialTheme.typography.titleMedium)
            Text("Total : "+nativeCartMoney(current.optLong("total")))
            if(eligible && !credit && due!=null) {
                Text("Part client : "+nativeCartMoney(due.customer))
                if(due.insurer>0) Text("Part assureur : "+nativeCartMoney(due.insurer)+" · créance non encaissée")
                Box {
                    OutlinedButton(onClick={channelMenu=true},enabled=!busy && !uncertain) { Text(pickupChannels[channel].orEmpty()) }
                    DropdownMenu(channelMenu,{channelMenu=false}) { pickupChannels.forEach { (value,label) ->
                        DropdownMenuItem(text={Text(label)},onClick={channel=value;channelMenu=false})
                    } }
                }
                OutlinedTextField(amount,{amount=it.filter(Char::isDigit).take(10)},Modifier.fillMaxWidth(),
                    enabled=!busy && !uncertain,label={Text("Montant réellement reçu (FCFA)")},singleLine=true)
            }
            if(eligible) Button(onClick={confirm=true},enabled=!busy && !uncertain && till!=null && valid) {
                Text(if(credit) "Enregistrer le crédit approuvé" else "Enregistrer le règlement reçu")
            }
            ticket?.let {
                Text("Ticket caisse : "+it.ticket)
                Text(if(it.credit) "Crédit enregistré · aucun paiement comptant." else "Règlement enregistré.")
                Text(if(current.optString("statut")=="retiree") "Remise enregistrée." else "Remise des produits non enregistrée.")
                if(current.isPhysicalHandoverReady(Instant.now())) Button({confirmHandover=true},
                    enabled=!busy && !uncertain && till!=null && normalizedPickupCode(input)==current.optString("code_paiement").uppercase(Locale.ROOT)){
                    Text("Confirmer la remise")
                }
            }
        } }
    }
}

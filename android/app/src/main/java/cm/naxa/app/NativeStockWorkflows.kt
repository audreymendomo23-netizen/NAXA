package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId

internal object NativeStockRules {
    val roles = setOf("admin","promoteur","pharmacien","pharmacien_assistant","responsable","gestionnaire_stock","magasinier")
    fun quantity(value: String, min: Int, max: Int) = value.trim().takeIf { it.matches(Regex("[0-9]+")) }
        ?.toIntOrNull()?.takeIf { it in min..max }
    fun canSend(status: String, lines: Int) = status == "brouillon" && lines > 0
    fun canReceive(status: String, quantity: Int, ordered: Int, received: Int) =
        status in setOf("envoyee","partielle") && ordered >= received && received >= 0 && quantity in 1..(ordered-received)
    fun canTransfer(source: String, dest: String, scopes: Set<String>, quantity: Int, available: Int) =
        source != dest && source in scopes && dest in scopes && quantity in 1..minOf(available, 1_000_000)
    fun canSubmit(busy: Boolean, unconfirmed: Boolean) = !busy && !unconfirmed
}

private data class StockChoice(val id: String,val title: String)
private data class ReceiptItem(val line:String,val quantity:Int,val lot:String,val expiry:String,val location:String)
private fun JSONObject.rows(key: String): List<JSONObject> = optJSONArray(key)?.let { a ->
    (0 until a.length()).map { a.getJSONObject(it) }
}.orEmpty()
private fun JSONObject.named(key: String, fallback: String): String =
    optJSONObject(key)?.optString("nom")?.takeIf(String::isNotBlank) ?: fallback
private fun String.nullableStock() = trim().ifEmpty { null } ?: JSONObject.NULL

private class StockDesk(private val ops: NativeOperations) {
    suspend fun officeIds(): Set<String> {
        val role = ops.profile.effectiveRole
        val serverRole = ops.send("naxa_business_function", JSONObject()).trim().removeSurrounding("\"")
        require(role in NativeStockRules.roles && role == serverRole)
        if (role !in setOf("admin","promoteur")) {
            val office = ops.scopeId()
            require(ops.send("naxa_active_role_pharmacy",JSONObject()).trim().removeSurrounding("\"") == office)
            return setOf(office)
        }
        val a=JSONArray(ops.send("my_pharmacies",JSONObject()))
        return (0 until a.length()).map { a.getString(it).also { value -> require(isNaxaUuid(value)) } }.toSet()
    }
    suspend fun orders(office: String) = ops.lookup("commandes_fournisseurs",
        "id,pharmacie_id,reference,statut,fournisseurs(nom),commandes_fournisseurs_lignes(id,quantite_commandee,quantite_recue,produits(nom))",
        "pharmacie_id" to "eq.$office","order" to "date_commande.desc,id","limit" to "100")
        .also { list -> require(list.all {it.getString("pharmacie_id")==office}) }
    suspend fun receipts(office: String) = ops.lookup("receptions_fournisseurs",
        "id,commande_id,pharmacie_id,reference_reception,recu_at,commandes_fournisseurs(reference,fournisseurs(nom)),receptions_fournisseurs_lignes(quantite_recue)",
        "pharmacie_id" to "eq.$office","order" to "recu_at.desc,id","limit" to "30")
        .also { list -> require(list.all {it.getString("pharmacie_id")==office}) }
    suspend fun suppliers() = ops.lookup("fournisseurs","id,nom,actif","actif" to "eq.true","order" to "nom,id","limit" to "200")
    suspend fun products(office: String, limit: Int) = ops.lookup("stocks","pharmacie_id,produit_id,quantite,produits(nom,dosage)",
        "pharmacie_id" to "eq.$office","order" to "produit_id","limit" to limit.toString())
        .also { list -> require(list.all {it.getString("pharmacie_id")==office}) }
    suspend fun lots(office: String, product: String) = ops.lookup("stocks_lots","id,pharmacie_id,produit_id,numero_lot,quantite,bloque,date_peremption",
        "pharmacie_id" to "eq.$office","produit_id" to "eq.$product","limit" to "101")
        .also { list -> require(list.size<=100 && list.all {it.getString("pharmacie_id")==office && it.getString("produit_id")==product}) }

    private suspend fun add(table: String,data: JSONObject): JSONObject {
        require(table in setOf("commandes_fournisseurs","commandes_fournisseurs_lignes"))
        val body=ops.execute(Request.Builder().url(BuildConfig.SUPABASE_URL.trimEnd('/')+"/rest/v1/"+table)
            .header("Prefer","return=representation").post(data.toString().toRequestBody("application/json".toMediaType())))
        val a=JSONArray(body)
        check(a.length()==1)
        return a.getJSONObject(0).also {check(isNaxaUuid(it.getString("id")))}
    }
    suspend fun create(office: String,supplier: String, reference: String) {
        require(office in officeIds() && isNaxaUuid(supplier) && reference.trim().length<=100)
        require(ops.lookup("fournisseurs","id","id" to "eq.$supplier","actif" to "eq.true").single().getString("id")==supplier)
        val row=add("commandes_fournisseurs",JSONObject().put("pharmacie_id",office).put("fournisseur_id",supplier)
            .put("reference",reference.nullableStock()).put("statut","brouillon").put("created_by",ops.profile.userId))
        check(row.getString("pharmacie_id")==office && row.getString("statut")=="brouillon" && row.getString("fournisseur_id")==supplier)
    }
    private suspend fun order(office: String,id: String): JSONObject {
        require(office in officeIds() && isNaxaUuid(id))
        return ops.lookup("commandes_fournisseurs","id,pharmacie_id,statut,commandes_fournisseurs_lignes(id,quantite_commandee,quantite_recue)",
            "pharmacie_id" to "eq.$office","id" to "eq.$id").single().also {
            require(it.getString("id")==id && it.getString("pharmacie_id")==office)
        }
    }
    suspend fun addLine(office: String,id: String,product: String,qty: Int,price: Int?) {
        require(isNaxaUuid(product) && qty in 1..100000 && (price==null || price>=0))
        require(order(office,id).getString("statut")=="brouillon")
        require(ops.lookup("stocks","produit_id","pharmacie_id" to "eq.$office","produit_id" to "eq.$product").single().getString("produit_id")==product)
        val row=add("commandes_fournisseurs_lignes",JSONObject().put("commande_id",id).put("produit_id",product)
            .put("quantite_commandee",qty).put("prix_unitaire_prevu",price ?: JSONObject.NULL))
        check(row.getString("commande_id")==id && row.getString("produit_id")==product && row.getInt("quantite_commandee")==qty)
    }
    suspend fun sendOrder(office: String,id: String) {
        val row=order(office,id)
        require(NativeStockRules.canSend(row.getString("statut"),row.rows("commandes_fournisseurs_lignes").size))
        check(ops.send("fournisseur_commande_envoyer",JSONObject().put("p_commande",id)).trim()=="true")
    }
    suspend fun receive(office: String,id: String, lines: List<ReceiptItem>, reference: String, note: String) {
        val row=order(office,id)
        require(lines.isNotEmpty() && lines.map { it.line }.distinct().size==lines.size)
        require(reference.trim().length<=100 && note.trim().length<=500)
        val allowed=row.rows("commandes_fournisseurs_lignes").associateBy { it.getString("id") }
        val payload=JSONArray()
        lines.forEach { line ->
            val matching=requireNotNull(allowed[line.line])
            require(NativeStockRules.canReceive(row.getString("statut"),line.quantity,matching.getInt("quantite_commandee"),matching.getInt("quantite_recue")))
            require(line.lot.trim().isNotBlank() && line.location.trim().length<=160)
            val date=LocalDate.parse(line.expiry.trim()).toString()
            payload.put(JSONObject().put("commande_ligne_id",line.line).put("quantite_recue",line.quantity)
                .put("numero_lot",line.lot.trim()).put("date_peremption",date).put("emplacement",line.location.trim()))
        }
        val result = ops.send("fournisseur_reception_enregistrer",JSONObject().put("p_commande",id).put("p_lignes",payload)
            .put("p_reference",reference.nullableStock()).put("p_commentaire",note.nullableStock()))
        val receiptId=result.trim().removeSurrounding("\"")
        check(isNaxaUuid(receiptId))
        val logged=ops.lookup("receptions_fournisseurs","id,commande_id,pharmacie_id","id" to "eq.$receiptId","pharmacie_id" to "eq.$office").single()
        check(logged.getString("id")==receiptId && logged.getString("commande_id")==id)
    }
    suspend fun transfer(source: String,dest: String,product: String,lot: String?,qty: Int,reason: String) {
        require(isNaxaUuid(product) && reason.trim().length in 3..500)
        val offices=officeIds()
        require(source in offices && dest in offices && source!=dest)
        val available=ops.lookup("stocks","produit_id,quantite","pharmacie_id" to "eq.$source","produit_id" to "eq.$product").single().getInt("quantite")
        val options=lots(source,product)
        val selected=options.singleOrNull { it.getString("id")==lot }
        require(if(options.isEmpty()) lot==null else selected!=null && !selected.getBoolean("bloque") &&
            !LocalDate.parse(selected.getString("date_peremption")).isBefore(LocalDate.now(ZoneId.of("Africa/Douala"))) )
        require(NativeStockRules.canTransfer(source,dest,offices,qty,minOf(available,selected?.getInt("quantite") ?: available)))
        val result=ops.send("gestionnaire_stock_transfert_atomique",JSONObject().put("p_source",source).put("p_destination",dest)
            .put("p_produit",product).put("p_lot",lot ?: JSONObject.NULL).put("p_quantite",qty).put("p_motif",reason.trim()))
        val transferId=result.trim().removeSurrounding("\"")
        check(isNaxaUuid(transferId))
        val logged=ops.lookup("stock_manager_transfers","id,source_pharmacie_id,destination_pharmacie_id,produit_id,quantite",
            "id" to "eq.$transferId","source_pharmacie_id" to "eq.$source").single()
        check(logged.getString("destination_pharmacie_id")==dest && logged.getString("produit_id")==product && logged.getInt("quantite")==qty)
    }
}

@Composable
internal fun StockWorkflowPanel(ops: NativeOperations,source: Register,onChanged:()->Unit) {
    if (ops.profile.activeWorkspace!="pharmacy" || ops.profile.effectiveRole !in NativeStockRules.roles) return
    if(source !in setOf(Register.PURCHASES,Register.STOCK_SHIFT,Register.MOVEMENTS,Register.LOTS)) return
    val desk=remember(ops){StockDesk(ops)}
    val scope=rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    var notice by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val lockStore = LocalContext.current.getSharedPreferences("naxa_stock_confirmation",0)
    val lockKey = ops.profile.userId+":"+source.name
    var review by remember(lockKey) { mutableStateOf(lockStore.getBoolean(lockKey,false)) }
    var releaseReview by remember {mutableStateOf(false)}
    var prompt by remember { mutableStateOf<Pair<String,suspend () -> Unit>?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var offices by remember { mutableStateOf<List<StockChoice>>(emptyList()) }
    var selected by remember { mutableStateOf<StockChoice?>(null) }

    LaunchedEffect(open,revision,ops) {
        if(!open) return@LaunchedEffect
        loaded=false
        try {
            val ids=desk.officeIds()
            offices=if(ids.isEmpty()) emptyList() else ids.chunked(40).flatMap { group ->
                ops.lookup("pharmacies","id,nom","id" to ("in("+group.joinToString(",")+")"))
                    .filter {it.getString("id") in group}.map {StockChoice(it.getString("id"),it.optString("nom","Pharmacie"))}
            }
            selected=offices.firstOrNull{it.id==selected?.id}
                ?: offices.firstOrNull{it.id==ops.profile.activePharmacyId} ?: offices.firstOrNull()
            loaded=true
        } catch(e: CancellationException){throw e}
        catch(_: Exception){notice="Le périmètre des pharmacies est indisponible."}
    }
    fun plan(label: String, op: suspend () -> Unit) { if(loaded && !busy && !review) prompt=label to op }
    val title=when(source){Register.PURCHASES->"Gérer les commandes fournisseurs";Register.STOCK_SHIFT->"Comptages du service";else->"Transferts et écarts appliqués"}
    OutlinedButton({open=true}) { Text(title) }
    if(!open) return
    AlertDialog(onDismissRequest={if(!busy) open=false}, title={Text(title)}, text={
        Column(Modifier.fillMaxWidth().heightIn(max=465.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            if(notice.isNotBlank()) Text(notice,Modifier.semantics {liveRegion=LiveRegionMode.Polite})
            if(!loaded && notice.isBlank()) LinearProgressIndicator(Modifier.fillMaxWidth())
            if(loaded && offices.isEmpty()) Text("Aucune pharmacie autorisée.")
            StockChoiceField("Pharmacie",offices,selected,!busy && !review){ selected=it }
            val current=selected
            if(loaded && current!=null) key(current.id,revision,source) {
                when(source) {
                    Register.PURCHASES -> StockPurchases(desk,current.id,!busy && !review,::plan)
                    Register.STOCK_SHIFT -> StockService(ops,current.id,!busy && !review,::plan)
                    else -> StockTransfer(ops,desk,current,offices,!busy && !review,::plan)
                }
            }
            if(review && !busy) {
                Text("La dernière opération n’a pas pu être confirmée. Relisez les écritures avant toute nouvelle demande.")
                TextButton({releaseReview=true},enabled=loaded) { Text("J’ai vérifié le registre") }
            }
        }
    },confirmButton={TextButton({revision++},enabled=!busy){Text("Actualiser")}},
       dismissButton={TextButton({open=false},enabled=!busy){Text("Fermer")}})
    if(releaseReview) AlertDialog(onDismissRequest={releaseReview=false},title={Text("Registre vérifié ?")},
        text={Text("Vérifiez que l’opération ne figure pas déjà dans les écritures. Ce bouton ne renvoie rien.")},
        confirmButton={TextButton({releaseReview=false;if(lockStore.edit().remove(lockKey).commit())review=false}) {Text("Reprendre la saisie")}},
        dismissButton={TextButton({releaseReview=false}){Text("Annuler")}})
    prompt?.let { (label,call) ->
        AlertDialog(onDismissRequest={prompt=null}, title={Text("$label ?")}, text={Text("Vérifiez la pharmacie et les quantités saisies avant de confirmer.")},
            confirmButton={Button({
                prompt=null
                if(NativeStockRules.canSubmit(busy,review) && lockStore.edit().putBoolean(lockKey,true).commit()) {
                    busy=true; review=true; notice=""
                    scope.launch {
                        try { call();notice="Opération enregistrée.";review=!lockStore.edit().remove(lockKey).commit();onChanged() }
                        catch (e:CancellationException){throw e}
                        catch(_:IllegalArgumentException){notice="Données ou droits à vérifier. Relisez les écritures avant de continuer."}
                        catch(_:Exception){notice="Enregistrement non confirmé. Ne répétez pas l’opération ; vérifiez le registre."}
                        finally {busy=false;revision++}
                    }
                }
            }){Text("Confirmer")}},dismissButton={TextButton({prompt=null}){Text("Annuler")}})
    }
}
@Composable
private fun StockChoiceField(label:String,options:List<StockChoice>,value:StockChoice?,enabled:Boolean,onPick:(StockChoice)->Unit){
    var menu by remember {mutableStateOf(false)}
    Box {
        OutlinedButton({menu=true},enabled=enabled && options.isNotEmpty()) {Text(value?.title ?: label)}
        DropdownMenu(menu,{menu=false}) {
            options.forEach { option -> DropdownMenuItem(text={Text(option.title)},onClick={ onPick(option);menu=false }) }
        }
    }
}
@Composable
private fun StockField(label:String,value:String,enabled:Boolean,onValue:(String)->Unit) {
    OutlinedTextField(value,onValue,Modifier.fillMaxWidth(),label={Text(label)},enabled=enabled,singleLine=true)
}
@Composable
private fun StockPurchases(desk:StockDesk,office:String,enabled:Boolean,plan:(String,suspend ()->Unit)->Unit) {
    var orders by remember {mutableStateOf<List<JSONObject>?>(null)}
    var receipts by remember {mutableStateOf<List<JSONObject>>(emptyList())}
    var suppliers by remember {mutableStateOf<List<StockChoice>>(emptyList())}
    var products by remember {mutableStateOf<List<StockChoice>>(emptyList())}
    var error by remember {mutableStateOf(false)}
    LaunchedEffect(desk,office) {
        try {
            suppliers=desk.suppliers().map {StockChoice(it.getString("id"),it.optString("nom","Fournisseur"))}
            products=desk.products(office,1000).map {StockChoice(it.getString("produit_id"),it.named("produits","Produit"))}
            receipts=desk.receipts(office)
            orders=desk.orders(office)
        }catch(e:CancellationException){throw e}catch(_:Exception){error=true}
    }
    if(error){Text("Commandes fournisseurs indisponibles.");return}
    val rows=orders ?: run {LinearProgressIndicator(Modifier.fillMaxWidth());return}
    var supplier by remember {mutableStateOf<StockChoice?>(null)}
    var ref by remember {mutableStateOf("")}
    StockChoiceField("Choisir un fournisseur",suppliers,supplier,enabled){supplier=it}
    if(suppliers.isEmpty()) Text("Aucun fournisseur actif.")
    StockField("Référence du brouillon (facultative)",ref,enabled){ref=it.take(100)}
    Button({val s=supplier!!.id; val r=ref;plan("Créer le brouillon"){desk.create(office,s,r)}},enabled=enabled && supplier!=null){Text("Créer le brouillon")}
    var choice by remember {mutableStateOf<StockChoice?>(null)}
    val labels=mapOf("brouillon" to "Brouillon","envoyee" to "Envoyée","partielle" to "Réception partielle","recue" to "Reçue","annulee" to "Annulée")
    val options=rows.map {StockChoice(it.getString("id"),it.named("fournisseurs","Fournisseur")+" · "+it.optString("reference").takeIf {v->v.isNotBlank() && v!="null" }.orEmpty()+" · "+(labels[it.optString("statut")] ?: "État à vérifier"))}
    StockChoiceField("Choisir une commande",options,choice,enabled){choice=it}
    if(options.isEmpty()) Text("Aucune commande fournisseur.")
    Text("Réceptions récentes",style=MaterialTheme.typography.titleMedium)
    if(receipts.isEmpty()) Text("Aucune réception enregistrée.")
    receipts.filter {choice==null || it.getString("commande_id")==choice?.id}.take(8).forEach { row ->
        val order=row.optJSONObject("commandes_fournisseurs")
        val refReceipt=row.optString("reference_reception").takeIf{it.isNotBlank() && it!="null"} ?: "Sans référence fournie"
        Text((order?.named("fournisseurs","Fournisseur") ?: "Fournisseur")+" · "+refReceipt+" · "+
            row.optString("recu_at").take(10)+" · "+row.rows("receptions_fournisseurs_lignes").sumOf{it.getLong("quantite_recue")}+" unité(s)")
    }
    val row=rows.find{it.getString("id")==choice?.id} ?: return
    key(choice?.id) {
        val id=row.getString("id");val status=row.getString("statut");val lines=row.rows("commandes_fournisseurs_lignes")
        lines.forEach { Text(it.named("produits","Produit")+" : "+it.getInt("quantite_recue")+" / "+it.getInt("quantite_commandee")+" reçu(s)") }
        if(status=="brouillon"){
            var product by remember {mutableStateOf<StockChoice?>(null)}
            var qty by remember {mutableStateOf("")};var price by remember {mutableStateOf("")}
            StockChoiceField("Choisir un produit du stock",products,product,enabled){product=it}
            StockField("Quantité commandée",qty,enabled){qty=it.take(6)}
            StockField("Prix unitaire prévu en FCFA (facultatif)",price,enabled){price=it.take(10)}
            val q=NativeStockRules.quantity(qty,1,100000)
            val p=NativeStockRules.quantity(price,0,Int.MAX_VALUE)
            Button({val selected=product!!.id;plan("Ajouter la ligne"){desk.addLine(office,id,selected,q!!,p)}},
                enabled=enabled && product!=null && q!=null && (price.isBlank() || p!=null)){Text("Ajouter la ligne")}
            Button({plan("Marquer la commande comme envoyée"){desk.sendOrder(office,id)}},
                enabled=enabled && NativeStockRules.canSend(status,lines.size)){Text("Marquer comme envoyée")}
        } else if(status in setOf("envoyee","partielle")) {
            var line by remember {mutableStateOf<StockChoice?>(null)}
            val draft=remember { mutableStateMapOf<String,ReceiptItem>() }
            val choices=lines.filter{it.getInt("quantite_recue")<it.getInt("quantite_commandee")}
                .map{StockChoice(it.getString("id"),it.named("produits","Produit"))}
            StockChoiceField("Ligne à réceptionner",choices,line,enabled){line=it}
            var qty by remember {mutableStateOf("")};var lot by remember {mutableStateOf("")};var expiry by remember {mutableStateOf("")}
            var location by remember {mutableStateOf("")};var refR by remember {mutableStateOf("")};var note by remember {mutableStateOf("")}
            StockField("Quantité réellement reçue",qty,enabled){qty=it.take(8)}
            StockField("Numéro de lot",lot,enabled){lot=it.take(100)}
            StockField("Date de péremption (AAAA-MM-JJ)",expiry,enabled){expiry=it.take(10)}
            StockField("Emplacement (facultatif)",location,enabled){location=it.take(160)}
            StockField("Référence de réception (facultative)",refR,enabled){refR=it.take(100)}
            StockField("Commentaire (facultatif)",note,enabled){note=it.take(500)}
            val matching=lines.find{it.getString("id")==line?.id}
            val q=NativeStockRules.quantity(qty,1,Int.MAX_VALUE)
            val valid=matching!=null && q!=null && NativeStockRules.canReceive(status,q,matching.getInt("quantite_commandee"),matching.getInt("quantite_recue")) &&
                lot.isNotBlank() && runCatching{LocalDate.parse(expiry)}.isSuccess
            OutlinedButton({
                val lineId=line!!.id
                draft[lineId]=ReceiptItem(lineId,q!!,lot,expiry,location)
                line=null;qty="";lot="";expiry="";location=""
            },enabled=enabled && valid){Text("Préparer cette ligne")}
            draft.values.sortedBy { it.line }.forEach { item ->
                val title=choices.find {it.id==item.line}?.title ?: "Produit"
                Text(title+" · "+item.quantity+" · lot "+item.lot)
                TextButton({draft.remove(item.line)},enabled=enabled){Text("Retirer "+title+" de la réception")}
            }
            Button({val linesToReceive=draft.values.toList();val r=refR;val n=note
                plan("Enregistrer les ${linesToReceive.size} ligne(s) de réception"){desk.receive(office,id,linesToReceive,r,n)}
            },enabled=enabled && draft.isNotEmpty()){Text("Enregistrer la réception")}
        }
    }
}

internal class StockServiceContractLimit : IllegalStateException("Maximum 5000 références par comptage")
internal object StockServicePagination {
    const val CONTRACT_LIMIT=5000
    const val PAGE_SIZE=100
    const val FORM_PAGE_SIZE=30

    /** UUID order matches PostgreSQL's canonical lowercase UUID ordering. Read until a true empty page. */
    suspend fun <T> all(fetch: suspend (cursor:String?) -> List<T>, id:(T)->String): List<T> {
        val rows=mutableListOf<T>()
        var cursor:String?=null
        while(true) {
            val page=fetch(cursor)
            require(page.size<=PAGE_SIZE)
            if(page.isEmpty()) return rows
            for(row in page) {
                val key=id(row)
                val previous=cursor
                require(isNaxaUuid(key) && key==key.lowercase() && (previous==null || key>previous))
                if(rows.size==CONTRACT_LIMIT) throw StockServiceContractLimit()
                rows.add(row)
                cursor=key
            }
        }
    }

    fun complete(required:Set<String>, counts:Map<String,Int>):Boolean =
        required.isNotEmpty() && required.size<=CONTRACT_LIMIT && counts.keys==required && counts.values.all{it>=0}
}

private data class ServiceItem(val product:String,val label:String,val expected:Int,val counted:Int?,val variance:Int?)
private data class StockServiceSnapshot(val id:String,val opening:List<ServiceItem>,val closing:List<ServiceItem>)

private fun JSONObject.optionalStockInt(key:String):Int?=if(isNull(key)) null else getInt(key)

private class StockServiceDesk(private val ops:NativeOperations) {
    private suspend fun <T> paginate(table:String,columns:String,filters:List<Pair<String,String>>, row:(JSONObject)->T):List<T> =
        StockServicePagination.all(fetch={cursor ->
            val args=filters+listOf("order" to "produit_id.asc","limit" to StockServicePagination.PAGE_SIZE.toString())+
                if(cursor==null) emptyList() else listOf("produit_id" to "gt.$cursor")
            ops.lookup(table,columns,*args.toTypedArray())
        },id={it.getString("produit_id")}).map(row)

    private suspend fun persisted(session:String,phase:String):List<ServiceItem> =
        paginate("stock_service_inventory_counts",
            "session_id,produit_id,expected_quantity,counted_quantity,variance,produits(nom)",
            listOf("session_id" to "eq.$session","phase" to "eq.$phase")) {
            require(it.getString("session_id")==session)
            ServiceItem(it.getString("produit_id"),it.named("produits","Produit"),it.getInt("expected_quantity"),
                it.optionalStockInt("counted_quantity"),it.optionalStockInt("variance"))
        }

    private suspend fun physical(office:String):List<ServiceItem> =
        paginate("stocks","pharmacie_id,produit_id,quantite,produits(nom)",listOf("pharmacie_id" to "eq.$office")){
            require(it.getString("pharmacie_id")==office)
            ServiceItem(it.getString("produit_id"),it.named("produits","Produit"),it.getInt("quantite").coerceAtLeast(0),null,null)
        }

    private suspend fun current(office:String):String? {
        require(office in StockDesk(ops).officeIds())
        val rows=ops.lookup("stock_service_sessions","id,pharmacie_id,gestionnaire_id,status,closed_at",
            "pharmacie_id" to "eq.$office","gestionnaire_id" to ("eq."+ops.profile.userId),"status" to "eq.open","limit" to "2")
        require(rows.size<=1)
        return rows.singleOrNull()?.also {
            require(it.getString("pharmacie_id")==office && it.getString("gestionnaire_id")==ops.profile.userId &&
                it.getString("status")=="open" && it.isNull("closed_at"))
        }?.getString("id")?.also{require(isNaxaUuid(it))}
    }

    private suspend fun closingSet(office:String,id:String):List<ServiceItem> {
        val expected=physical(office)
        val saved=persisted(id,"closing")
        val savedById=saved.associateBy { it.product }
        val currentIds=expected.map { it.product }.toSet()
        val all=expected.map {savedById[it.product] ?: it}+saved.filter {it.product !in currentIds}
        if(all.size>StockServicePagination.CONTRACT_LIMIT) throw StockServiceContractLimit()
        return all.sortedBy {it.product}
    }

    suspend fun load(office:String):StockServiceSnapshot? {
        val id=current(office) ?: return null
        val opening=persisted(id,"opening")
        // A completed opening is the only route to preparing the closing inventory.
        val closing=if(opening.isNotEmpty() && opening.all {it.counted!=null}) closingSet(office,id) else emptyList()
        return StockServiceSnapshot(id,opening,closing)
    }

    suspend fun open(office:String,note:String) {
        require(current(office)==null)
        // Since the server creates an opening snapshot for the entire stock,
        // refuse before opening a session that cannot subsequently be submitted in one canonical call.
        physical(office)
        val id=ops.send("stock_service_open",JSONObject().put("p_pharmacie",office).put("p_note",note.nullableStock())).trim().removeSurrounding("\"")
        check(isNaxaUuid(id) && current(office)==id)
    }

    suspend fun record(office:String,id:String,phase:String,quantities:Map<String,Int>,note:String) {
        require(current(office)==id && phase in setOf("opening","closing"))
        val opening=persisted(id,"opening")
        val required=if(phase=="opening") opening else {
            require(opening.isNotEmpty() && opening.all {it.counted!=null})
            closingSet(office,id)
        }
        // Scope may have changed between pages or since the form opened: never send a sampled set.
        require(StockServicePagination.complete(required.map{it.product}.toSet(),quantities))
        val payload=JSONArray()
        quantities.toSortedMap().forEach { (p,q) -> payload.put(JSONObject().put("produit_id",p).put("quantite_comptee",q)) }
        val written=ops.send("stock_service_record_count",JSONObject().put("p_session",id).put("p_phase",phase).put("p_counts",payload))
        check(written.trim().toIntOrNull()==quantities.size)
        val stored=persisted(id,phase)
        check(stored.associate {it.product to it.counted}==quantities)
        if(phase=="closing"){
            ops.send("stock_service_close",JSONObject().put("p_session",id).put("p_note",note.nullableStock()))
            val session=ops.lookup("stock_service_sessions","id,status,closed_at","id" to "eq.$id","pharmacie_id" to "eq.$office").single()
            check(session.getString("id")==id && session.getString("status")=="closed" && !session.isNull("closed_at"))
        }
    }
}

@Composable
private fun StockService(ops:NativeOperations,office:String,enabled:Boolean,plan:(String,suspend ()->Unit)->Unit){
    val desk=remember(ops){StockServiceDesk(ops)}
    var snapshot by remember {mutableStateOf<StockServiceSnapshot?>(null)}
    var loaded by remember {mutableStateOf(false)}
    var error by remember {mutableStateOf("")}
    LaunchedEffect(desk,office) {
        try {snapshot=desk.load(office);loaded=true}
        catch(e:CancellationException){throw e}
        catch(_:StockServiceContractLimit){error="Le serveur accepte au plus 5 000 références par comptage. Ce service ne peut pas être clôturé dans cet état."}
        catch(_:Exception){error="Chargement incomplet. Actualisez avant tout comptage."}
    }
    if(error.isNotBlank()){Text(error,Modifier.semantics {liveRegion=LiveRegionMode.Polite});return}
    if(!loaded){LinearProgressIndicator(Modifier.fillMaxWidth());return}
    val session=snapshot
    var note by remember {mutableStateOf("")}
    StockField("Note de service (facultative)",note,enabled){note=it.take(500)}
    if(session==null){
        Button({val n=note;plan("Ouvrir le service"){desk.open(office,n)}},enabled=enabled){Text("Ouvrir le service")}
        return
    }
    val ready=session.opening.isNotEmpty() && session.opening.all{it.counted!=null}
    var closing by remember { mutableStateOf(false) }
    if(ready) TextButton({closing=!closing},enabled=enabled){Text(if(closing)"Voir le comptage d’ouverture" else "Préparer la fermeture")}
    val draftsOpening=remember(session.id){mutableStateMapOf<String,String>()}
    val draftsClosing=remember(session.id){mutableStateMapOf<String,String>()}
    val fields=if(closing) draftsClosing else draftsOpening
    val items=if(closing) session.closing else session.opening
    if(items.isEmpty()) {Text("Aucune référence à compter.");return}
    var page by remember(closing,session.id){mutableIntStateOf(0)}
    val pageSize=StockServicePagination.FORM_PAGE_SIZE
    val pageCount=(items.size+pageSize-1)/pageSize
    val answered=items.mapNotNull {line ->
        val count=NativeStockRules.quantity(fields[line.product] ?: line.counted?.toString().orEmpty(),0,Int.MAX_VALUE)
        count?.let{line.product to it}
    }.toMap()
    Text("${answered.size} référence(s) comptée(s) sur ${items.size}",Modifier.semantics{liveRegion=LiveRegionMode.Polite})
    Text("Page ${page+1} sur $pageCount")
    items.drop(page*pageSize).take(pageSize).forEach { line ->
        StockField(line.label+" · Attendu "+line.expected,fields[line.product] ?: line.counted?.toString().orEmpty(),enabled){
            fields[line.product]=it.take(10)
        }
        line.variance?.let { Text("Écart enregistré : $it") }
    }
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        TextButton({page--},enabled=enabled && page>0){Text("Précédente")}
        TextButton({page++},enabled=enabled && page+1<pageCount){Text("Suivante")}
    }
    val allIds=items.map{it.product}.toSet()
    val complete=StockServicePagination.complete(allIds,answered)
    val label=if(closing)"Enregistrer le comptage et fermer" else "Enregistrer le comptage d’ouverture"
    if(!complete) Text("Renseignez toutes les références avant de confirmer.")
    Button({val n=note;val phase=if(closing)"closing" else "opening";val values=answered.toMap()
        plan(label){desk.record(office,session.id,phase,values,n)}
    },enabled=enabled && complete){Text(label)}
}

@Composable
private fun StockTransfer(ops:NativeOperations,desk:StockDesk,office:StockChoice,offices:List<StockChoice>,enabled:Boolean,plan:(String,suspend ()->Unit)->Unit) {
    var movements by remember {mutableStateOf<List<JSONObject>?>(null)}
    var adjustments by remember {mutableStateOf<List<JSONObject>?>(null)}
    var products by remember {mutableStateOf<List<JSONObject>?>(null)}
    var failure by remember {mutableStateOf(false)}
    var product by remember {mutableStateOf<StockChoice?>(null)}
    var lots by remember {mutableStateOf<List<JSONObject>?>(null)}
    var lot by remember {mutableStateOf<StockChoice?>(null)}
    var lotError by remember {mutableStateOf(false)}
    var destination by remember {mutableStateOf<StockChoice?>(null)}
    var quantity by remember {mutableStateOf("")};var reason by remember {mutableStateOf("")}
    LaunchedEffect(office,desk) {
        try {
            val cols="id,source_pharmacie_id,destination_pharmacie_id,quantite,numero_lot,motif,cree_le,produits(nom)"
            movements=(ops.lookup("stock_manager_transfers",cols,"source_pharmacie_id" to ("eq."+office.id),"order" to "cree_le.desc","limit" to "25")+
                ops.lookup("stock_manager_transfers",cols,"destination_pharmacie_id" to ("eq."+office.id),"order" to "cree_le.desc","limit" to "25"))
                .distinctBy{it.getString("id")}.sortedByDescending{it.optString("cree_le")}
            adjustments=ops.lookup("inventaire_ajustements","id,quantite_theorique,quantite_comptee,ecart,produits(nom)",
                "pharmacie_id" to ("eq."+office.id),"order" to "cree_le.desc","limit" to "25")
            products=desk.products(office.id,1000)
        }catch(e:CancellationException){throw e}catch(_:Exception){failure=true}
    }
    LaunchedEffect(office,product) {
        lots=null;lotError=false;lot=null
        try { product?.let{lots=desk.lots(office.id,it.id)} }
        catch(e:CancellationException){throw e}catch(_:Exception){lotError=true}
    }
    if(failure){Text("Les données de stock sont incomplètes. Aucun transfert disponible.");return}
    val availableProducts=products ?: run {LinearProgressIndicator(Modifier.fillMaxWidth());return}
    if(offices.count {it.id!=office.id} > 0){
        StockChoiceField("Pharmacie de destination",offices.filter{it.id!=office.id},destination,enabled){destination=it}
        val choices=availableProducts.filter{it.getInt("quantite")>0}.map {StockChoice(it.getString("produit_id"),it.named("produits","Produit")+" · "+it.getInt("quantite")+" disponible(s)")}
        StockChoiceField("Choisir un produit",choices,product,enabled){product=it}
        val sourceLots=lots
        val today=LocalDate.now(ZoneId.of("Africa/Douala"))
        if(lotError) Text("Lots indisponibles. Le transfert est bloqué.")
        if(!sourceLots.isNullOrEmpty()) {
            val selectable=sourceLots.filter{!it.getBoolean("bloque") && it.getInt("quantite")>0 &&
                runCatching{!LocalDate.parse(it.getString("date_peremption")).isBefore(today)}.getOrDefault(false)}
                .map{StockChoice(it.getString("id"),it.getString("numero_lot")+" · "+it.getInt("quantite"))}
            StockChoiceField("Choisir un lot source",selectable,lot,enabled){lot=it}
            if(selectable.isEmpty())Text("Aucun lot disponible pour ce transfert.")
        }
        StockField("Quantité à transférer",quantity,enabled){quantity=it.take(7)}
        StockField("Motif du transfert",reason,enabled){reason=it.take(500)}
        val qty=NativeStockRules.quantity(quantity,1,1_000_000)
        Button({val dest=destination!!.id;val item=product!!.id;val l=lot?.id;val r=reason
            plan("Confirmer le transfert"){desk.transfer(office.id,dest,item,l,qty!!,r)}
        },enabled=enabled && destination!=null && product!=null && qty!=null && reason.trim().length>=3 &&
            sourceLots!=null && (sourceLots.isEmpty() || lot!=null) && !lotError){Text("Transférer le stock")}
    } else Text("Le transfert nécessite deux pharmacies autorisées.")
    Text("Transferts récents",style=MaterialTheme.typography.titleMedium)
    if(movements.orEmpty().isEmpty())Text("Aucun transfert enregistré.")
    movements.orEmpty().forEach { m ->
        val direction=if(m.getString("source_pharmacie_id")==office.id)"Sortie" else "Entrée"
        val lotLabel=m.optString("numero_lot").takeUnless{it.isBlank() || it=="null"}
        val counterpartId=m.getString(if(direction=="Sortie")"destination_pharmacie_id" else "source_pharmacie_id")
        val counterpart=offices.find{it.id==counterpartId}?.title ?: "Autre pharmacie"
        Text(direction+" · "+counterpart+" · "+m.named("produits","Produit")+" · "+m.getInt("quantite")+(lotLabel?.let{" · lot "+it} ?: "")+" · "+m.getString("motif"))
    }
    Text("Écarts d’inventaire appliqués",style=MaterialTheme.typography.titleMedium)
    if(adjustments.orEmpty().isEmpty()) Text("Aucun ajustement enregistré.")
    adjustments.orEmpty().forEach { a ->
        Text(a.named("produits","Produit")+" · Théorique "+a.getInt("quantite_theorique")+" · Compté "+a.getInt("quantite_comptee")+" · Écart "+a.getInt("ecart"))
    }
}

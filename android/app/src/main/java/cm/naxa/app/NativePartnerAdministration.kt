package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

private val partnerUniverses=AdminUniverseStatusProjection.labels+("aide" to "Aide")
private val stockKinds=linkedMapOf("receipt" to "Réception","adjustment" to "Correction","loss" to "Perte",
    "return" to "Retour","transfer_in" to "Transfert entrant","transfer_out" to "Transfert sortant","opening" to "Stock initial")
private val teamFunctions=linkedMapOf("caisse" to "Caisse","gestionnaire_stock" to "Gestion de stock",
    "magasinier" to "Magasin","pharmacien" to "Pharmacien","responsable" to "Responsable","comptable" to "Comptable")

internal fun partnerParapharmacyAllowed(p:NaxaProfile):Boolean =
    NaxaNativeRole.supportsPartnerWorkspace(p.effectiveRole,p.activeWorkspace,p.activePartnerId) &&
        p.activePartnerType=="parapharmacie"

private suspend fun NativeOperations.partnerPrivilege(id:String,code:String):Boolean =
    send("naxa_can_partner",JSONObject().put("p_privilege",code).put("p_partner_id",id)).trim()=="true"

private suspend fun NativeOperations.partnerChecked(code:String):String {
    require(partnerParapharmacyAllowed(profile))
    val id=scopeId()
    check(send("naxa_active_role_partner",JSONObject()).trim().trim('"')==id)
    check(partnerPrivilege(id,code))
    return id
}

private suspend fun NativeOperations.lotPost(path:String,body:JSONObject):JSONObject =
    JSONObject(execute(Request.Builder().url(BuildConfig.NAXA_BASE_URL.trimEnd('/')+path)
        .post(body.toString().toRequestBody("application/json".toMediaType())))).also { check(it.get("ok")==true) }

internal object PartnerOperationsValidation {
    fun delta(raw:String): java.math.BigDecimal? =
        raw.trim().replace(',','.').toBigDecimalOrNull()?.takeIf {
            it.signum()!=0 && it.abs()<=java.math.BigDecimal("1000000") && it.stripTrailingZeros().scale()<=3
        }
    fun allowedAssociation(slug:String,enabled:Boolean):Boolean =
        slug in partnerUniverses && (!enabled || slug !in setOf("suivi","bebe-maman"))
}

@Composable
internal fun PartnerAdministrationModule(id:String,ops:NativeOperations,back:(()->Unit)? = null) {
    val admin=id=="partner-universes"
    val team=id=="partner-team"
    val title=when { admin -> "Rattachements aux univers"; team -> "Affectations"; else -> "Catalogue et stock" }
    val scope=rememberCoroutineScope()
    var offset by remember(ops,id){mutableIntStateOf(0)}
    var rows by remember(ops,id){mutableStateOf<List<JSONObject>?>(null)}
    var selected by remember(ops,id){mutableStateOf<JSONObject?>(null)}
    var associations by remember(ops,id){mutableStateOf<Map<String, Boolean>?>(null)}
    var maySeeStock by remember(ops,id){mutableStateOf(false)}
    var mayAdjust by remember(ops,id){mutableStateOf(false)}
    var feedback by remember(ops,id){mutableStateOf<String?>(null)}
    var busy by remember(ops,id){mutableStateOf(false)}
    var delta by remember(ops,id){mutableStateOf("")}
    var kind by remember(ops,id){mutableStateOf("")}
    var reason by remember(ops,id){mutableStateOf("")}
    var username by remember(ops,id){mutableStateOf("")}
    var fn by remember(ops,id){mutableStateOf("")}
    var slug by remember(ops,id){mutableStateOf("")}
    var confirmation by remember(ops,id){mutableStateOf<String?>(null)}
    suspend fun refresh(){
        val page=arrayOf("order" to if(team)"accorde_at.desc,id" else "name.asc,id.asc","limit" to "26","offset" to offset.toString())
        rows=when {
            admin -> {
                check(NaxaNativeRole.supportsAdminWorkspace(ops.profile.effectiveRole,ops.profile.activeWorkspace))
                ops.lookup("partners","id,name,status",*page)
            }
            team -> {
                val partner=ops.partnerChecked("VIEW_TEAM")
                val result=JSONObject(ops.execute(Request.Builder().url(BuildConfig.NAXA_BASE_URL.trimEnd('/')+
                    "/api/v1/partenaire/affectations?partner_id="+partner+"&offset="+offset)))
                check(result.get("ok")==true && result.getString("partner_id")==partner)
                val data=result.getJSONArray("rows")
                List(data.length()){data.getJSONObject(it)}
            }
            else -> {
                val partner=ops.partnerChecked("VIEW_PRODUCTS")
                maySeeStock=ops.partnerPrivilege(partner,"VIEW_STOCK")
                mayAdjust=maySeeStock && ops.partnerPrivilege(partner,"EDIT_STOCK_QUANTITY")
                ops.lookup("partner_products",if(maySeeStock)"id,name,stock_quantity,status" else "id,name,status","partner_id" to "eq."+partner,
                    "universe_slug" to "eq.parapharmacie",*page)
            }
        }
    }
    suspend fun associationsFor(row:JSONObject) =
        ops.lookup("partner_universes","universe_slug,enabled","partner_id" to "eq."+row.getString("id"))
            .associate { it.getString("universe_slug") to it.getBoolean("enabled") }
    suspend fun safely(block:suspend ()->Unit) {
        if(busy)return
        busy=true
        feedback=null
        try { block() }
        catch(e:CancellationException){throw e}
        catch(_:Exception){feedback="Impossible de vérifier l’opération. Actualisez avant de recommencer."}
        finally {busy=false}
    }
    LaunchedEffect(ops,id,offset) { safely { rows=null; refresh() } }
    val draft=selected
    val expected=associations?.get(slug)==true
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        item {
            if(back!=null) TextButton(back){Text("Retour")}
            Text(title,style=MaterialTheme.typography.titleLarge)
            feedback?.let{Text(it)}
            if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            else TextButton(onClick={scope.launch{safely{refresh();if(admin && draft!=null) associations=associationsFor(draft)}}}){Text("Actualiser")}
        }
        if(team && rows!=null && draft==null) item {
            Text("Nouvelle affectation",style=MaterialTheme.typography.titleMedium)
            OutlinedTextField(username,{username=it},enabled=!busy,singleLine=true,label={Text("Identifiant du collaborateur")})
            teamFunctions.filterKeys{ops.profile.effectiveRole!="responsable" || it=="caisse"}.forEach { (key,label) ->
                FilterChip(selected=fn==key,onClick={fn=key},enabled=!busy,label={Text(label)})
            }
            OutlinedTextField(reason,{reason=it},enabled=!busy,label={Text("Motif")})
            Button(onClick={confirmation="Accorder cette affectation ?"},enabled=!busy && username.isNotBlank() && fn.isNotEmpty() && reason.trim().length>=5){Text("Vérifier l’affectation")}
        }
        if(draft==null && rows?.isEmpty()==true) item {Text("Aucun élément dans cette liste.")}
        if(draft==null) rows?.take(25)?.forEach { row ->
            item(key=row.getString("id")) {
                val label=row.optString("name")
                val detail=if(team) (teamFunctions[row.optString("role_code")]?:"Collaborateur")+" · "+
                    (if(row.optBoolean("current")) "Active" else "Inactive")
                    else if(admin || !maySeeStock) workLabel(row) else row.optString("stock_quantity")+" en stock"
                OutlinedButton(onClick={ if(!busy) {
                    reason="";slug="";kind="";delta="";selected=row;associations=null
                    if(admin) scope.launch{safely{associations=associationsFor(row)}}
                }},enabled=!busy) { Text(label+" · "+detail) }
            }
        }
        if(draft==null) item {
            Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                if(offset>0) TextButton(onClick={offset-=25},enabled=!busy){Text("Page précédente")}
                if(rows.orEmpty().size>25) TextButton(onClick={offset+=25},enabled=!busy){Text("Page suivante")}
            }
        }
        if(draft!=null) item {
            TextButton(onClick={selected=null;reason=""},enabled=!busy){Text("Revenir à la liste")}
            if(admin) {
                Text(draft.optString("name"),style=MaterialTheme.typography.titleMedium)
                associations?.let { active ->
                    partnerUniverses.forEach { (key,label) ->
                        FilterChip(selected=slug==key,onClick={slug=key},label={Text(label+" · "+if(active[key]==true)"Rattaché" else "Non rattaché")})
                    }
                    Button(onClick={confirmation=if(expected)"Retirer ce rattachement ?" else "Rattacher ce partenaire ?"},
                        enabled=!busy && PartnerOperationsValidation.allowedAssociation(slug,!expected) && (expected || draft.optString("status")=="active")) {
                        Text(if(expected)"Vérifier le retrait" else "Vérifier le rattachement")
                    }
                }
            } else if(team) {
                Text(draft.optString("name"),style=MaterialTheme.typography.titleMedium)
                Text(teamFunctions[draft.optString("role_code")]?:"Collaborateur")
                // No change without an explicit reason, exact selected assignment and server authorization.
                if(draft.optBoolean("may_revoke")) {
                    OutlinedTextField(reason,{reason=it},enabled=!busy,label={Text("Motif du retrait")})
                    Button(onClick={confirmation="Retirer cette affectation ?"},enabled=!busy && reason.trim().length>=5){Text("Vérifier le retrait")}
                }
            } else {
                Text(draft.optString("name"),style=MaterialTheme.typography.titleMedium)
                if(maySeeStock) Text(draft.optString("stock_quantity")+" en stock")
                if(mayAdjust) {
                    stockKinds.forEach { (key,label) ->
                        FilterChip(selected=kind==key,onClick={kind=key},enabled=!busy,label={Text(label)})
                    }
                    OutlinedTextField(delta,{delta=it},enabled=!busy,label={Text("Variation de quantité")},
                        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
                    OutlinedTextField(reason,{reason=it},enabled=!busy,label={Text("Motif")})
                    Button(onClick={confirmation="Confirmer ce mouvement de stock ?"},
                        enabled=!busy && kind.isNotEmpty() && PartnerOperationsValidation.delta(delta)!=null &&
                            reason.trim().length in 1..240){Text("Vérifier le mouvement")}
                }
            }
        }
    }
    confirmation?.let { message ->
        AlertDialog(onDismissRequest={confirmation=null},title={Text(message)},
            dismissButton={TextButton(onClick={confirmation=null}){Text("Annuler")}},
            confirmButton={Button(onClick={
                confirmation=null
                scope.launch { safely {
                    when {
                        admin -> {
                            val partner=requireNotNull(draft).getString("id")
                            val target=!expected
                            check(isNaxaUuid(partner) && PartnerOperationsValidation.allowedAssociation(slug,target))
                            val r=ops.lotPost("/api/v1/admin/partner-universe",JSONObject().put("partner_id",partner)
                                .put("universe_slug",slug).put("enabled",target))
                            check(r.getString("partner_id")==partner && r.getString("universe_slug")==slug && r.get("enabled")==target)
                            associations=associationsFor(requireNotNull(draft))
                            check(associations?.get(slug)==target)
                        }
                        team -> {
                            val partner=ops.partnerChecked("VIEW_TEAM")
                            val action=if(draft==null)"grant" else "revoke"
                            val payload=JSONObject().put("partner_id",partner).put("action",action).put("reason",reason.trim())
                            if(draft==null) payload.put("username",username.trim()).put("function_code",fn)
                            else payload.put("assignment_id",draft.getString("id"))
                            val r=ops.lotPost("/api/v1/partenaire/affectations",payload)
                            check(r.getString("partner_id")==partner && r.getString("action")==action)
                        }
                        else -> {
                            val partner=ops.partnerChecked("EDIT_STOCK_QUANTITY")
                            val product=requireNotNull(draft).getString("id")
                            val filters=arrayOf("id" to "eq."+product,"partner_id" to "eq."+partner,"universe_slug" to "eq.parapharmacie")
                            check(isNaxaUuid(product) && ops.lookup("partner_products","id",*filters).single().getString("id")==product)
                            val amount=requireNotNull(PartnerOperationsValidation.delta(delta))
                            check(kind in stockKinds)
                            val actual=ops.send("partner_adjust_universe_stock",JSONObject().put("p_product_id",product)
                                .put("p_quantity_delta",amount.toDouble()).put("p_movement_type",kind).put("p_reason",reason.trim()))
                                .trim().toBigDecimal()
                            val read=ops.lookup("partner_products","id,stock_quantity",*filters).single()
                            check(read.getString("id")==product && actual.compareTo(read.getString("stock_quantity").toBigDecimal())==0)
                        }
                    }
                    refresh()
                    selected=null; reason=""; username=""; fn=""; delta=""
                    feedback="Modification confirmée."
                } }
            }){Text("Confirmer")}})
    }
}

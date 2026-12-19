package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.time.LocalDate

internal val insuranceReviewRoles=setOf("promoteur","pharmacien","responsable","caisse")
internal val insuranceSettingsRoles=setOf("promoteur","pharmacien","responsable")
internal val insuranceRepaymentRoles=setOf("promoteur","comptable","responsable","caisse")

internal data class InsuranceActions(val status:String,val snapshot:String?,val documents:String,val pending:Boolean,val covered:Long,val remaining:Long)

internal fun insuranceOptions(role:String, state:InsuranceActions): Set<String> = buildSet {
    if (state.status=="soumis" && state.snapshot!=null) {
        if (role in insuranceReviewRoles) {
            add("documents")
            if(state.documents=="conforme" && !state.pending) add("approve")
        }
        if (role in insuranceSettingsRoles && state.documents!="non_conforme" && state.covered>0) add("proposal")
    }
    if (state.status=="accepte" && state.remaining>0 && role in insuranceRepaymentRoles) add("repayment")
}

internal suspend fun NativeOperations.insuranceVerify(roles:Set<String>, requested:String?=null): String {
    require(profile.activeWorkspace=="pharmacy" && profile.effectiveRole in roles)
    val role=send("naxa_business_function",JSONObject()).trim().trim('"')
    require(role==profile.effectiveRole && role in roles)
    val pharmacy=requested ?: scopeId()
    require(isNaxaUuid(pharmacy))
    if(role=="promoteur") {
        check(lookup("promoteur_pharmacies","pharmacie_id","pharmacie_id" to "eq.$pharmacy",
            "promoteur_id" to "eq."+profile.userId,"actif" to "eq.true").singleOrNull()?.optString("pharmacie_id")==pharmacy)
    } else {
        check(send("naxa_active_role_pharmacy",JSONObject()).trim().trim('"')==pharmacy)
    }
    return pharmacy
}

private suspend fun NativeOperations.insuranceState(id:String,site:String?): InsuranceActions {
    val pharmacy=insuranceVerify(insuranceReviewRoles+insuranceRepaymentRoles,site)
    require(isNaxaUuid(id))
    val item=lookup("dossiers_assurance","id,statut,reservation_id,montant_prise_en_charge,montant_rembourse",
        "id" to "eq.$id","pharmacie_id" to "eq.$pharmacy").single()
    val reservation=item.optString("reservation_id")
    val snapshot=if(item.optString("statut")=="soumis" && isNaxaUuid(reservation)) lookup("assurance_reservation_snapshots",
        "id,valide_client,controle_documents_statut","reservation_id" to "eq.$reservation","pharmacie_id" to "eq.$pharmacy").singleOrNull() else null
    val pending=snapshot!=null && lookup("assurance_montant_propositions","id","dossier_id" to "eq.$id",
        "pharmacie_id" to "eq.$pharmacy","statut" to "eq.proposee","limit" to "1").isNotEmpty()
    val covered=item.optLong("montant_prise_en_charge")
    return InsuranceActions(item.optString("statut"),snapshot?.optString("id")?.takeIf {
        isNaxaUuid(it) && snapshot.optBoolean("valide_client")
    },snapshot?.optString("controle_documents_statut").orEmpty(),pending,covered,(covered-item.optLong("montant_rembourse")).coerceAtLeast(0))
}

@Composable
internal fun InsuranceDossierActions(ops:NativeOperations,row:JSONObject,busy:Boolean,save:(suspend ()->Unit)->Unit) {
    if(ops.profile.effectiveRole !in insuranceReviewRoles+insuranceRepaymentRoles || ops.profile.activeWorkspace!="pharmacy") return
    val id=row.getString("id")
    val site=row.optString("pharmacie_id").takeIf { isNaxaUuid(it) }
    var state by remember(ops,id){mutableStateOf<InsuranceActions?>(null)}
    var error by remember(ops,id){mutableStateOf(false)}
    var action by remember(ops,id){mutableStateOf<String?>(null)}
    var amount by remember(ops,id){mutableStateOf("")}
    var reference by remember(ops,id){mutableStateOf("")}
    var date by remember(ops,id){mutableStateOf(LocalDate.now().toString())}
    LaunchedEffect(ops,id) {
        try { state=ops.insuranceState(id,site) } catch(e: CancellationException){throw e} catch(_:Exception){error=true}
    }
    if(error) Text("Les actions de ce dossier sont indisponibles. Actualisez avant de continuer.")
    val current=state ?: return
    val options=insuranceOptions(ops.profile.effectiveRole,current)
    InsuranceHistory(ops,row,false)
    if(current.pending) Text("Une proposition attend la réponse du client. La prise en charge ne peut pas encore être confirmée.")
    if ("documents" in options) {
        OutlinedButton({action="conforme"},enabled=!busy){Text("Justificatifs conformes")}
        OutlinedButton({action="non_conforme"},enabled=!busy){Text("Justificatifs non conformes")}
    }
    if ("approve" in options) Button({reference="";action="approve"},enabled=!busy){Text("Confirmer la prise en charge")}
    if ("proposal" in options) OutlinedButton({reference="";amount="";action="proposal"},enabled=!busy){Text("Proposer un autre montant")}
    if ("repayment" in options) Button({reference="";amount="";action="repayment"},enabled=!busy){Text("Enregistrer un remboursement reçu")}
    val choice=action?:return
    val n=amount.trim().toLongOrNull()
    val stamp=runCatching {LocalDate.parse(date.trim())}.getOrNull()
    val valid=when(choice){
        "proposal"-> n!=null && n>=0 && n<current.covered && reference.trim().length in 3..500
        "repayment"-> n!=null && n in 1..current.remaining && reference.trim().length>=3 && stamp!=null && !stamp.isAfter(LocalDate.now())
        else->true
    }
    val title=when(choice){
        "conforme"->"Confirmer la conformité des justificatifs ?"
        "non_conforme"->"Bloquer la prise en charge ?"
        "approve"->"Confirmer la prise en charge ?"
        "proposal"->"Proposer un autre montant"
        else->"Enregistrer un remboursement reçu"
    }
    AlertDialog(onDismissRequest={action=null},title={Text(title)},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            when(choice){
                "conforme"->Text("La prise en charge reste à confirmer séparément.")
                "non_conforme"->Text("Le dossier reste bloqué à la caisse tant que les justificatifs ne sont pas conformes.")
                "approve"->{Text("La part assureur devient une créance, pas un encaissement.");InsuranceField(reference,{reference=it.take(160)},"Référence facultative")}
                else->{
                    if(choice=="proposal") Text("Seul le client peut accepter cette proposition.")
                    InsuranceField(amount,{amount=it.take(16)},"Montant (FCFA)",true)
                    InsuranceField(reference,{reference=it.take(500)},if(choice=="proposal") "Motif" else "Référence du reçu")
                    if(choice=="repayment") InsuranceField(date,{date=it.take(10)},"Date de réception (AAAA-MM-JJ)")
                }
            }
        }
    },confirmButton={Button(enabled=valid && !busy,onClick={
        val captured=reference.trim()
        action=null
        save {
            val fresh=ops.insuranceState(id,site)
            val required=if(choice in setOf("conforme","non_conforme")) "documents" else choice
            check(required in insuranceOptions(ops.profile.effectiveRole,fresh))
            if (choice=="repayment") check(n!=null && n in 1..fresh.remaining)
            if (choice=="proposal") check(n!=null && n>=0 && n<fresh.covered)
            val dossier=JSONObject().put("p_dossier",id)
            when(choice){
                "conforme","non_conforme" -> ops.send("assurance_controler_documents",JSONObject()
                    .put("p_snapshot",fresh.snapshot).put("p_conforme",choice=="conforme")
                    .put("p_details",JSONObject().put("source","tableau_assurance").put("decision",choice)))
                "approve"->ops.send("assurance_confirmer_prise_en_charge",dossier.put("p_reference",captured.takeIf { it.isNotEmpty() }?:JSONObject.NULL))
                "proposal"->ops.send("assurance_proposer_montant",dossier.put("p_montant_assureur_fcfa",n).put("p_motif",captured))
                "repayment"->ops.send("assurance_enregistrer_remboursement",dossier.put("p_montant_fcfa",n).put("p_date",stamp.toString())
                    .put("p_reference",captured).put("p_preuve_path",JSONObject.NULL))
                else -> error("Action inconnue")
            }
            Unit
        }
    }){Text("Confirmer")}},dismissButton={TextButton({action=null}){Text("Annuler")}})
}

@Composable
private fun InsuranceField(value:String,change:(String)->Unit,label:String,numeric:Boolean=false) {
    OutlinedTextField(value,change,Modifier.fillMaxWidth(),label={Text(label)},singleLine=true,
        keyboardOptions=KeyboardOptions(keyboardType=if(numeric) KeyboardType.Number else KeyboardType.Text))
}

private data class InsuranceTerms(val start:LocalDate,val end:LocalDate?,val rate:Double,val cap:Long?,val deductible:Long) {
    fun args()=JSONObject().put("p_debut",start.toString()).put("p_fin",end?.toString()?:JSONObject.NULL)
        .put("p_taux",rate).put("p_plafond",cap?:JSONObject.NULL).put("p_franchise",deductible)
}
private fun insuranceTerms(start:String,end:String,rate:String,cap:String,deductible:String):InsuranceTerms? = runCatching {
    val from=LocalDate.parse(start.trim())
    val until=end.trim().takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it) }
    val percentage=rate.trim().replace(',','.').toDouble()
    val ceiling=cap.trim().takeIf { it.isNotEmpty() }?.toLong()
    val franchise=deductible.trim().toLong()
    require((until==null || !until.isBefore(from)) && percentage in 0.0..100.0 && (ceiling==null || ceiling>=0) && franchise>=0)
    InsuranceTerms(from,until,percentage,ceiling,franchise)
}.getOrNull()

@Composable
internal fun InsuranceConventionEditor(ops:NativeOperations,row:JSONObject?,busy:Boolean,save:(suspend ()->Unit)->Unit) {
    if(ops.profile.activeWorkspace!="pharmacy" || ops.profile.effectiveRole !in insuranceSettingsRoles ||
        (row!=null && row.optString("statut")!="active")) return
    val editingRule=row!=null
    var open by remember(ops,row){mutableStateOf(false)}
    var error by remember(ops,row){mutableStateOf(false)}
    var ready by remember(ops,row){mutableStateOf(false)}
    var choices by remember(ops,row){mutableStateOf<List<JSONObject>>(emptyList())}
    var chosen by remember(ops,row){mutableStateOf<JSONObject?>(null)}
    var showList by remember(ops,row){mutableStateOf(false)}
    var scope by remember(ops,row){mutableStateOf("tout")}
    var category by remember(ops,row){mutableStateOf("")}
    var reference by remember(ops,row){mutableStateOf("")}
    var start by remember(ops,row){mutableStateOf(LocalDate.now().toString())}
    var end by remember(ops,row){mutableStateOf("")}
    var rate by remember(ops,row){mutableStateOf("")}
    var cap by remember(ops,row){mutableStateOf("")}
    var deductible by remember(ops,row){mutableStateOf("0")}
    var exclusions by remember(ops,row){mutableStateOf("")}
    var documents by remember(ops,row){mutableStateOf("")}
    var query by remember(ops,row){mutableStateOf("")}
    LaunchedEffect(ops,row,open,scope,query) {
        if (!open) return@LaunchedEffect
        error=false
        ready=false
        try {
            ops.insuranceVerify(insuranceSettingsRoles,row?.optString("pharmacie_id")?.takeIf { isNaxaUuid(it) })
            choices=when {
                !editingRule -> ops.lookup("assureurs","id,nom","actif" to "eq.true","order" to "nom.asc","limit" to "200")
                scope=="produit" && query.trim().length>=2 -> {
                    val needle=query.trim().take(50).filter { it.isLetterOrDigit() || it==' ' || it=='-' }
                    if(needle.length<2) emptyList() else ops.lookup("produits","id,nom","fiche_validee" to "eq.true",
                        "nom" to "ilike.*$needle*","order" to "nom.asc","limit" to "30")
                }
                else->emptyList()
            }
            ready=true
        } catch(e:CancellationException){throw e} catch(_:Exception){error=true}
    }
    if(!open) {
        OutlinedButton({open=true},enabled=!busy){Text(if(editingRule) "Ajouter une règle" else "Nouvelle convention")}
        if (row!=null) InsuranceHistory(ops,row,true)
        return
    }
    val form=insuranceTerms(start,end,rate,cap,deductible)
    val valid=ready && !error && form!=null && when {
        !editingRule || scope=="produit" -> chosen?.optString("id")?.let{isNaxaUuid(it)}==true
        scope=="categorie" -> category.isNotBlank()
        else -> true
    }
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(if(editingRule)"Nouvelle règle de prise en charge" else "Convention de la pharmacie active",style=MaterialTheme.typography.titleMedium)
        if(error) Text("Impossible de vérifier les droits ou de charger les choix. Fermez puis réessayez.")
        if(!editingRule) InsuranceField(reference,{reference=it.take(160)},"Référence facultative")
        else {
            listOf("tout" to "Toute la convention","categorie" to "Catégorie","produit" to "Produit").forEach { (v,label)->
                Row { RadioButton(selected=scope==v,onClick={scope=v;chosen=null;showList=false},enabled=!busy);Text(label,Modifier.padding(top=14.dp)) }
            }
            if(scope=="categorie") InsuranceField(category,{category=it.take(160)},"Catégorie")
        }
        if(!editingRule || scope=="produit"){
            if(editingRule) InsuranceField(query,{query=it.take(50);chosen=null;showList=true},"Rechercher un produit")
            Box {
                OutlinedButton({showList=true},enabled=ready && !busy && choices.isNotEmpty()){Text(chosen?.optString("nom")?:if(editingRule)"Choisir un produit" else "Choisir un assureur")}
                DropdownMenu(expanded=showList && ready && choices.isNotEmpty(),onDismissRequest={showList=false}){
                    choices.forEach{ item -> DropdownMenuItem(text={Text(item.optString("nom"))},onClick={chosen=item;showList=false}) }
                }
            }
        }
        InsuranceField(start,{start=it.take(10)},"Début (AAAA-MM-JJ)")
        InsuranceField(end,{end=it.take(10)},"Fin facultative (AAAA-MM-JJ)")
        InsuranceField(rate,{rate=it.take(8)},"Taux de prise en charge (%)")
        InsuranceField(cap,{cap=it.take(16)},"Plafond facultatif (FCFA)",true)
        InsuranceField(deductible,{deductible=it.take(16)},"Franchise (FCFA)",true)
        if(editingRule) {
            InsuranceField(exclusions,{exclusions=it.take(500)},"Exclusions, séparées par des virgules")
            InsuranceField(documents,{documents=it.take(500)},"Justificatifs, séparés par des virgules")
        }
        Button(onClick={
            val terms=form?:return@Button
            val selected=chosen?.optString("id")
            val currentScope=scope
            val categoryValue=category.trim()
            val ref=reference.trim()
            val exclusionValues=org.json.JSONArray(exclusions.split(',', ';').map(String::trim).filter(String::isNotEmpty))
            val documentValues=org.json.JSONArray(documents.split(',', ';').map(String::trim).filter(String::isNotEmpty))
            save {
                val pharmacy=ops.insuranceVerify(insuranceSettingsRoles,row?.optString("pharmacie_id")?.takeIf { isNaxaUuid(it) })
                val args=terms.args()
                if(row==null) {
                    require(selected!=null && isNaxaUuid(selected))
                    val result=ops.send("assurance_configurer_convention", args.put("p_pharmacie",pharmacy)
                        .put("p_assureur",selected).put("p_reference",ref.takeIf { it.isNotEmpty() }?:JSONObject.NULL))
                    check(isNaxaUuid(result.trim().trim('"')))
                } else {
                    val id=row.getString("id")
                    require(isNaxaUuid(id))
                    check(ops.lookup("assurance_conventions","id","id" to "eq.$id","pharmacie_id" to "eq.$pharmacy",
                        "statut" to "eq.active").singleOrNull()?.optString("id")==id)
                    val result=ops.send("assurance_enregistrer_regle",args.put("p_convention",id).put("p_portee",currentScope)
                        .put("p_categorie",if(currentScope=="categorie")categoryValue else JSONObject.NULL)
                        .put("p_produit",if(currentScope=="produit")selected else JSONObject.NULL)
                        .put("p_exclusions",exclusionValues).put("p_justificatifs",documentValues))
                    check(isNaxaUuid(result.trim().trim('"')))
                }
                open=false
            }
        },enabled=valid && !busy){Text(if(editingRule)"Enregistrer la règle" else "Enregistrer la convention")}
        TextButton({open=false},enabled=!busy){Text("Annuler")}
    }
}

package cm.naxa.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Local published-schema workbench. Not an official declaration or submission. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun NaxaDsfPageEditor(preparationId:String, canEdit:Boolean, accountant:Boolean, call:suspend (JSONObject)->JSONObject, close:()->Unit) {
    val scope=rememberCoroutineScope()
    val context=LocalContext.current
    var catalog by remember(preparationId){mutableStateOf<JSONObject?>(null)}
    var loaded by remember(preparationId){mutableStateOf<JSONObject?>(null)}
    val values=remember(preparationId){mutableStateMapOf<String,String>()}
    val documentReferences=remember(preparationId){mutableStateMapOf<String,String>()}
    var segment by remember(preparationId){mutableIntStateOf(0)}
    var busy by remember(preparationId){mutableStateOf(false)}
    var dirty by remember(preparationId){mutableStateOf(false)}
    var message by remember(preparationId){mutableStateOf("")}
    var confirmation by remember(preparationId){mutableStateOf(false)}
    var balanceDialog by remember(preparationId){mutableStateOf(false)}
    var overrideReason by remember(preparationId){mutableStateOf("")}
    var ruleField by remember(preparationId){mutableStateOf<String?>(null)}
    var ruleValue by remember(preparationId){mutableStateOf("")}
    var ruleEvidence by remember(preparationId){mutableStateOf("")}
    var ruleOffset by remember(preparationId){mutableIntStateOf(0)}
    var includeComparatives by remember(preparationId){mutableStateOf(false)}
    var ruleMeasure by remember(preparationId){mutableStateOf("netDebit")}
    fun request(action:String)=JSONObject().put("action",action).put("preparationId",preparationId)
    fun setPage(data:JSONObject){
        require(data.getString("preparationId")==preparationId)
        loaded=data;values.clear();documentReferences.clear()
        val saved=data.optJSONObject("values")?:JSONObject()
        saved.keys().forEach{key->values[key]=saved.get(key).toString()}
        val trace=data.optJSONObject("prefillTrace")?:JSONObject()
        trace.keys().forEach{key->trace.optJSONObject(key)?.optString("documentReference")?.takeIf{it.isNotBlank()}?.let{documentReferences[key]=it}}
        overrideReason=data.optString("overrideReason");dirty=false;segment=0
    }
    fun failure(e:Exception){message=when(e.message){
        "DSF_BALANCE_RECONCILIATION"->"Solde d’ouverture + mouvements ≠ solde de clôture. Vérifiez la balance."
        "DSF_BALANCE_MATURITY_MISMATCH"->"Le total des échéances diffère du solde de clôture."
        "DSF_BALANCE_EXISTING_VALUE"->"Une valeur enregistrée diffère. Corrigez-la explicitement avant de reprendre la balance."
        "DSF_BALANCE_BINDING_CONFLICT"->"Ligne, catégorie ou compte déjà associé. Vérifiez les correspondances."
        "DSF_BALANCE_SOURCE_UNAVAILABLE"->"Source comptable clôturée et complète indisponible pour ce compte."
        "DSF_BALANCE_INVALID"->"Balance incomplète : références, année, comptes et montants exacts requis."
        "DSF_STALE_REVISION"->"Cette rubrique a changé. Rechargez-la avant de modifier."
        "DSF_TOTAL_RECONCILIATION_REQUIRED"->"Rapprochez le total des achats de marchandises avec ses trois composantes avant relecture."
        "DSF_REQUIRED_FIELDS_MISSING"->"Des champs documentés sont encore manquants."
        "DSF_DOCUMENT_EVIDENCE_REQUIRED"->"Renseignez les références justificatives des valeurs manuelles ou provisoires avant relecture."
        "DSF_EVIDENCE_INVALID"->"Référence justificative invalide."
        "DSF_OVERRIDE_REASON_REQUIRED"->"Indiquez le motif des modifications apportées aux valeurs proposées."
        "DSF_PREFILL_CHANGED"->"Les propositions ont changé. Rechargez la rubrique avant de sauvegarder."
        "DSF_PREFILL_RULE_INVALID"->"Correspondance invalide : vérifiez les comptes, le type de calcul et la référence."
        "DSF_DATE_INVALID"->"La date de clôture doit être une date AAAA-MM-JJ de l’exercice sélectionné."
        "DSF_DURATION_INVALID"->"La durée doit être comprise entre 1 et 12 mois."
        "DSF_NUMBER_INVALID"->"Saisissez un nombre entier exact, sans séparateur."
        else->"Opération indisponible ou refusée. Aucune transmission DGI."
    }}
    fun runAction(action:String,model:JSONObject?=null,extra:JSONObject?=null){
        if(busy)return
        busy=true;message=""
        scope.launch{
            try{
                val req=request(action)
                if(model!=null)req.put("page",model.getString("page")).put("version",model.getInt("version"))
                if(extra!=null)extra.keys().forEach{req.put(it,extra.get(it))}
                if(action=="save_page"||action=="review_page"||action=="save_prefill_rule"||action=="import_balance"){
                    req.put("revision",requireNotNull(loaded).getInt("revision"))
                    if(action=="save_page")req.put("values",JSONObject().apply{values.forEach{(k,v)->put(k,v)}}).put("proposalToken",requireNotNull(loaded).getString("proposalToken")).put("overrideReason",overrideReason).put("documentReferences",JSONObject().apply{documentReferences.forEach{(key,value)->if(values[key].orEmpty().isNotBlank()&&value.isNotBlank())put(key,value)}})
                    else {req.put("confirm",true);if(action=="import_balance")req.put("proposalToken",requireNotNull(loaded).getString("proposalToken"))}
                }
                val data=call(req)
                if(action=="models")catalog=data else {
                    setPage(data)
                    if(action in setOf("save_page","review_page","save_prefill_rule","import_balance")){
                        catalog=null
                        catalog=call(request("models"))
                    }
                }
                message=when(action){"import_balance"->"Balance rapprochée et enregistrée dans le brouillon local. Aucune soumission.";"save_page"->"Brouillon local enregistré.";"review_page"->"Rubrique relue localement. Déclaration non soumise.";"save_prefill_rule"->"Correspondance enregistrée. Les valeurs déjà sauvegardées sont conservées.";else->""}
            }catch(e:CancellationException){throw e}catch(e:Exception){failure(e)}finally{busy=false}
        }
    }
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
        if(uri!=null&&!busy){
            busy=true
            scope.launch{
                try{
                    val data=call(request("export_local"))
                    require(data.getString("preparationId")==preparationId&&!data.getBoolean("official")&&!data.getBoolean("submitted"))
                    withContext(Dispatchers.IO){requireNotNull(context.contentResolver.openOutputStream(uri,"wt")).use{it.write(data.toString(2).toByteArray(Charsets.UTF_8))}}
                    message="Copie locale enregistrée. Ce fichier n’est pas une déclaration officielle."
                }catch(e:CancellationException){throw e}catch(e:Exception){failure(e)}finally{busy=false}
            }
        }
    }
    LaunchedEffect(preparationId){runAction("models")}
    OutlinedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Rubriques DSF locales",style=MaterialTheme.typography.titleMedium)
            if(!canEdit)Text("Lecture seule : droit d’écriture comptable non accordé.")
            Text("Préremplissage par défaut. Vérifiez les propositions et modifiez-les si nécessaire. Les rubriques sans source fiable restent à compléter.")
            if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(message.isNotBlank())Text(message)
            val calendar=catalog?.optJSONObject("exerciseCalendar")
            if(calendar!=null){
                Text("Exercice "+calendar.optInt("year")+" · N−1 : "+calendar.optInt("previousYear")+" · N−2 : "+calendar.optInt("previousPreviousYear"))
                if(calendar.optBoolean("calendarVerified"))Text("Période : "+calendar.optString("openingDate")+" au "+calendar.optString("closingDate")+" · "+calendar.optInt("durationMonths")+" mois")
                else Text("Période comptable non confirmée : dates à vérifier avant relecture.")
            }
            val closureEvidence=catalog?.optJSONObject("accountingClosureEvidence")
            if(closureEvidence!=null)Text(if(closureEvidence.optBoolean("attested"))"Sept contrôles de clôture comptable attestés ; vérifier les valeurs fiscales." else "Contrôles comptables annuels non attestés : "+(closureEvidence.optJSONArray("missing")?.length()?:0))
            val inventory=catalog?.optJSONObject("mappingInventory")
            if(inventory!=null)Text("Contrats documentés : "+inventory.optInt("documentedPages")+"/"+inventory.optInt("expectedPages")+" · "+(inventory.optJSONArray("missingContracts")?.length()?:0)+" contrats manquants")
            val progress=catalog?.optJSONObject("coverage")
            if(progress!=null){
                Text("Couverture des rubriques documentées : "+progress.optInt("fieldCount")+" champs · "+progress.optInt("missing")+" obligatoires manquants")
                Text(if(progress.optBoolean("allKnownPagesReviewed"))"Toutes les rubriques connues sont relues localement ; catalogue DGI partiel." else "Relecture du catalogue local à compléter.")
                val closure=progress.optJSONObject("closure")
                val checks=closure?.optJSONArray("pages")
                if(checks!=null){
                    var missingEvidence=0
                    for(j in 0 until checks.length())missingEvidence+=checks.optJSONObject(j)?.optJSONArray("evidenceMissing")?.length()?:0
                    Text("Justificatifs de valeurs à compléter : "+missingEvidence)
                }
                Text("Soumission DGI verrouillée : catalogue, annexes, soldes d’ouverture et contrat de transmission à qualifier.")
            }
            val models=catalog?.optJSONArray("models")
            if(models==null)OutlinedButton(onClick={runAction("models")},enabled=!busy){Text("Charger les rubriques")}
            else if(models.length()==0)Text("Aucun modèle validé dans ce catalogue pour ce type.")
            else {
                DsfPageDirectory(models,progress?.optJSONArray("pages"),!busy&&!dirty) { item ->
                    runAction("load_page",item)
                }
            }
            val page=loaded
            if(page!=null){
                val model=page.getJSONObject("model")
                val fields=model.getJSONArray("fields")
                if(accountant&&canEdit&&(page.optJSONArray("balanceOptions")?.length()?:0)>0)OutlinedButton(onClick={balanceDialog=true},enabled=!busy&&!dirty){Text("Rapprocher une balance et ses échéances")}
                Text(model.getString("page")+" · Révision "+page.getInt("revision"),style=MaterialTheme.typography.titleMedium)
                Text(if(page.optBoolean("locallyReviewed")&&!dirty)"Relecture locale enregistrée" else "Brouillon local")
                Text("Champs obligatoires manquants au dernier enregistrement : "+(page.optJSONArray("missing")?.length()?:0))
                val proposals=page.optJSONObject("proposals")?:JSONObject()
                val hasOverrides=proposals.keys().asSequence().any{key->values[key].orEmpty()!=proposals.getJSONObject(key).getString("value")}
                Text(proposals.length().toString()+" proposition(s) automatique(s) · "+fields.length()+" champs")
                val count=(fields.length()+11)/12
                val start=segment*12
                val anchor=remember { BringIntoViewRequester() }
                LaunchedEffect(model.optString("page"),segment) {
                    if(count>0) anchor.bringIntoView()
                }
                if(count>0) Text("Champs "+(start+1)+" à "+minOf(start+12,fields.length())+" sur "+fields.length(),
                    Modifier.bringIntoViewRequester(anchor),style=MaterialTheme.typography.titleMedium)
                if(count>1) {
                    val firstMissing=(0 until fields.length()).firstOrNull { position ->
                        val spec=fields.getJSONObject(position)
                        spec.optBoolean("required") && values[spec.getString("path")].isNullOrBlank()
                    }
                    if(firstMissing!=null && firstMissing/12!=segment) TextButton(
                        {segment=firstMissing/12},enabled=!busy
                    ) { Text("Aller au premier champ obligatoire vide") }
                }
                for(i in start until minOf(start+12,fields.length())){
                    val field=fields.getJSONObject(i);val path=field.getString("path")
                    val guides=page.optJSONArray("mappingGuide")
                    val guide=(0 until (guides?.length()?:0)).mapNotNull{guides?.optJSONObject(it)}.firstOrNull{it.optString("path")==path}
                    val proposal=proposals.optJSONObject(path)
                    val proposed=proposal?.optString("value")
                    val isOverride=proposed!=null&&values[path].orEmpty()!=proposed
                    val source=when(proposal?.optString("source")){"calendar"->"Calendrier comptable";"identity"->"Identité validée";"accounting"->if(proposal?.optBoolean("provisional")==true)"Comptabilité provisoire" else "Comptabilité";else->"Saisie manuelle"}
                    val yearLabel=calendar?.let{c->when(path.substringAfterLast('.').lowercase()){
                        "anneen","n"->c.optInt("year").toString()
                        "anneen-1","anneenmin1","nmin1"->c.optInt("previousYear").toString()
                        "nmin2"->c.optInt("previousPreviousYear").toString()
                        else->""
                    }}.orEmpty()
                    OutlinedTextField(value=values[path].orEmpty(),onValueChange={if(canEdit&&it.length<=2000){values[path]=it;documentReferences.remove(path);dirty=true}},label={Text(path+(if(yearLabel.isNotBlank())" · "+yearLabel else "")+(if(field.optBoolean("required"))" *" else ""))},modifier=Modifier.fillMaxWidth(),enabled=!busy,readOnly=!canEdit,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Text),supportingText={Text(if(isOverride)"Modifiée · proposition : "+proposed else source)})
                    if(proposal!=null)Text(proposal.optString("reference"),style=MaterialTheme.typography.bodySmall)
                    if(proposal==null&&guide!=null)Text(guide.optString("label"),style=MaterialTheme.typography.bodySmall)
                    if(guide?.optString("sourceKind")=="syscohada_candidate"){
                        val candidates=guide.optJSONArray("candidateCodes")
                        Text("SYSCOHADA : "+(0 until (candidates?.length()?:0)).mapNotNull{candidates?.optString(it)}.joinToString(", ")+" · à confirmer",style=MaterialTheme.typography.bodySmall)
                    }
                    val missingEvidence=page.optJSONArray("evidenceMissing")?.let{missing->(0 until missing.length()).any{missing.optString(it)==path}}==true
                    val needsEvidence=missingEvidence||(field.optString("kind")=="number"||path in setOf("numerodIdent","desigEntite","exerciceClos"))&&values[path].orEmpty().isNotBlank()&&(proposal==null||isOverride||proposal.optBoolean("provisional"))
                    if(needsEvidence||documentReferences[path].orEmpty().isNotBlank())OutlinedTextField(value=documentReferences[path].orEmpty(),onValueChange={if(canEdit&&it.length<=500){documentReferences[path]=it;dirty=true}},label={Text("Référence du justificatif (balance, annexe, pièce)")},modifier=Modifier.fillMaxWidth(),enabled=!busy,readOnly=!canEdit)
                    if(canEdit&&isOverride)TextButton(onClick={values[path]=requireNotNull(proposed);documentReferences.remove(path);dirty=true},enabled=!busy){Text("Rétablir la proposition")}
                    if(accountant&&canEdit&&(path in setOf("desigEntite","numerodIdent")||guide?.optString("sourceKind")=="syscohada_candidate")){
                        TextButton(onClick={
                            ruleField=path;ruleValue="";ruleEvidence="";ruleOffset=guide?.optInt("offset",0)?:0;ruleMeasure=guide?.optString("suggestedMeasure","netDebit")?:"netDebit";includeComparatives=false
                            if(guide?.optBoolean("allCodesAvailable")==true){
                                val candidates=guide.optJSONArray("candidateCodes")
                                ruleValue=(0 until (candidates?.length()?:0)).mapNotNull{candidates?.optString(it)}.joinToString(", ")
                            }
                        },enabled=!busy&&!dirty){Text("Définir la source automatique")}
                    }
                }
                if(count>1) Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    OutlinedButton(onClick={segment--},enabled=segment>0&&!busy){Text("Précédent")}
                    Text((segment+1).toString()+" / "+count)
                    OutlinedButton(onClick={segment++},enabled=segment+1<count&&!busy){Text("Suivant")}
                }
                if(hasOverrides||overrideReason.isNotBlank())OutlinedTextField(overrideReason,{if(canEdit&&it.length<=1000){overrideReason=it;dirty=true}},label={Text("Motif des corrections manuelles")},modifier=Modifier.fillMaxWidth(),enabled=!busy,readOnly=!canEdit)
                Button(onClick={runAction("save_page",model)},enabled=canEdit&&!busy&&(dirty||page.getInt("revision")==0)&&(!hasOverrides||overrideReason.isNotBlank())){Text("Enregistrer le brouillon")}
                if(dirty) {
                    var discard by remember { mutableStateOf(false) }
                    OutlinedButton(onClick={discard=true},enabled=!busy){Text("Abandonner les modifications")}
                    if(discard) AlertDialog(onDismissRequest={discard=false},
                        title={Text("Revenir au dernier enregistrement ?")},
                        text={Text("Les corrections non enregistrées de cette rubrique seront perdues.")},
                        confirmButton={TextButton({discard=false;runAction("load_page",model)},enabled=!busy) {
                            Text("Abandonner",color=MaterialTheme.colorScheme.error)
                        }},
                        dismissButton={TextButton({discard=false}){Text("Continuer la saisie")}})
                }
                if((page.optJSONArray("evidenceMissing")?.length()?:0)>0)Text("Justificatifs manquants au dernier enregistrement : "+page.optJSONArray("evidenceMissing")?.length())
                val arithmetic=page.optJSONArray("arithmeticChecks")
                val checks=(0 until (arithmetic?.length()?:0)).mapNotNull{arithmetic?.optJSONObject(it)}
                for(check in checks){
                    if(check.optString("status")!="matched")Text("Total à rapprocher : "+check.optString("target")+(if(check.isNull("expected"))" · composantes à compléter" else " · attendu : "+check.optString("expected")))
                    if(canEdit&&!busy&&!dirty&&!check.isNull("expected")&&check.optString("status")!="matched")TextButton(onClick={val target=check.optString("target");values[target]=check.optString("expected");documentReferences.remove(target);dirty=true}){Text("Reprendre le total calculé")}
                }
                if(accountant)OutlinedButton(onClick={confirmation=true},enabled=canEdit&&!busy&&!dirty&&page.getInt("revision")>0&&(page.optJSONArray("missing")?.length()==0)&&(page.optJSONArray("evidenceMissing")?.length()==0)&&checks.all{it.optString("status")=="matched"}&&!page.optBoolean("locallyReviewed")){Text("Confirmer la relecture locale")}
            }
            OutlinedButton(onClick={export.launch("NAXA-DSF-preparation-locale.json")},enabled=!busy&&!dirty&&catalog!=null){Text("Exporter une copie locale")}
            TextButton(onClick=close,enabled=!busy&&!dirty){Text("Fermer")}
        }
    }
    ruleField?.let{field->
        val identity=field in setOf("desigEntite","numerodIdent")
        val accountCodes=catalog?.optJSONArray("accountCodes")
        val codes=(0 until (accountCodes?.length()?:0)).mapNotNull{accountCodes?.optString(it)}
        AlertDialog(onDismissRequest={ruleField=null},title={Text("Source de préremplissage")},text={
            Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text(field,style=MaterialTheme.typography.titleMedium)
                if(identity)OutlinedTextField(ruleValue,{ruleValue=it},label={Text("Valeur d’identité vérifiée")},modifier=Modifier.fillMaxWidth())
                else{
                    Text("Associer uniquement une rubrique de mouvements comptables dont la correspondance a été vérifiée. Les écritures annuelles peuvent inclure la clôture : le montant reste provisoire jusqu’au rapprochement documentaire.")
                    val comparable=Regex("^(.*)\\.(anneeN|anneeN-1|anneeNmin1|anneeNmin2|N|Nmin1|Nmin2)$",RegexOption.IGNORE_CASE).matches(field)
                    if(comparable)Row{Checkbox(checked=includeComparatives,onCheckedChange={includeComparatives=it});Text("Appliquer aussi aux années comparatives de cette ligne (remplace les règles correspondantes).",Modifier.padding(top=8.dp))}

                    Text("Comptes disponibles : "+codes.take(30).joinToString(", ")+(if(codes.size>30)"…" else ""),style=MaterialTheme.typography.bodySmall)
                    OutlinedTextField(ruleValue,{ruleValue=it},label={Text("Codes comptes séparés par virgules")},modifier=Modifier.fillMaxWidth())
                    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf(0,1,2).forEach{n->FilterChip(selected=ruleOffset==n,onClick={ruleOffset=n},label={Text(if(n==0)"N" else "N−"+n)})}}
                    listOf("debit" to "Débit", "credit" to "Crédit", "netDebit" to "Débit − Crédit", "netCredit" to "Crédit − Débit").forEach{(value,label)->
                        Row{RadioButton(selected=ruleMeasure==value,onClick={ruleMeasure=value});Text(label,Modifier.padding(top=12.dp))}
                    }
                }
                OutlinedTextField(ruleEvidence,{if(it.length<=500)ruleEvidence=it},label={Text("Référence / justification vérifiée")},modifier=Modifier.fillMaxWidth())
                Text("Cette règle sera réutilisée pour les prochaines préparations de ce type. Aucun montant manquant n’est remplacé par zéro.")
            }
        },confirmButton={TextButton(onClick={
            val rule=JSONObject().put("evidence",ruleEvidence)
            if(identity)rule.put("kind","identity").put("value",ruleValue)
            else rule.put("kind","movement").put("codes",org.json.JSONArray(ruleValue.split(",").map{it.trim()}.filter{it.isNotEmpty()})).put("offset",ruleOffset).put("measure",ruleMeasure)
            val model=loaded?.optJSONObject("model")
            ruleField=null
            if(model!=null)runAction("save_prefill_rule",model,JSONObject().put("field",field).put("rule",rule).put("includeComparatives",includeComparatives))
        },enabled=ruleValue.isNotBlank()&&ruleEvidence.isNotBlank()&&!busy){Text("Valider la source")}},dismissButton={TextButton(onClick={ruleField=null}){Text("Annuler")}})
    }
    if(balanceDialog){
        val page=loaded
        if(page!=null){
            val options=page.optJSONArray("balanceOptions")
            val rows=page.optJSONArray("balanceRows")
            var row by remember{mutableStateOf("")}
            var label by remember{mutableStateOf("")}
            var accountLines by remember{mutableStateOf("")}
            var previous by remember{mutableStateOf("")}
            var bucket1 by remember{mutableStateOf("")}
            var bucket2 by remember{mutableStateOf("")}
            var bucket3 by remember{mutableStateOf("")}
            var binding by remember{mutableStateOf("")}
            var proof by remember{mutableStateOf("")}
            var openingReason by remember{mutableStateOf("")}
            var verified by remember{mutableStateOf(false)}
            var openingExcluded by remember{mutableStateOf(false)}
            val year=page.getJSONObject("exerciseCalendar").getInt("year")
            AlertDialog(onDismissRequest={balanceDialog=false},title={Text("Rapprochement de balance")},text={
                Column(Modifier.heightIn(max=460.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
                    Text("Exercice "+year+" : sélectionnez la ligne JSON après vérification de son libellé dans le portail DGI. Aucun numéro de ligne n’est présumé.")
                    for(i in 0 until (rows?.length()?:0)){
                        val id=rows?.optString(i).orEmpty()
                        Row{RadioButton(selected=row==id,onClick={row=id;verified=false});Text(id,Modifier.padding(top=12.dp))}
                    }
                    Text("Rubrique imprimée DGI")
                    for(i in 0 until (options?.length()?:0)){
                        val item=options?.optJSONObject(i)?:continue
                        Row{RadioButton(selected=label==item.optString("key"),onClick={label=item.optString("key");verified=false});Text(item.optString("label"),Modifier.padding(top=12.dp))}
                    }
                    OutlinedTextField(binding,{if(it.length<=300){binding=it;verified=false}},label={Text("Preuve de la correspondance avec le portail")},modifier=Modifier.fillMaxWidth())
                    OutlinedTextField(proof,{if(it.length<=300)proof=it},label={Text("Référence balance auxiliaire / échéancier")},modifier=Modifier.fillMaxWidth())
                    Text("Une ligne par compte : code;débit ouverture;crédit ouverture;débit clôture;crédit clôture. Les mouvements viennent du journal NAXA+. Tous les montants sont en FCFA entiers.")
                    OutlinedTextField(accountLines,{if(it.length<=6000)accountLines=it},label={Text("Comptes et soldes documentés")},modifier=Modifier.fillMaxWidth(),minLines=3)
                    OutlinedTextField(previous,{previous=it},label={Text("Solde déclaré N−1")},modifier=Modifier.fillMaxWidth(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
                    OutlinedTextField(openingReason,{if(it.length<=300)openingReason=it},label={Text("Justification si N−1 diffère de l’ouverture")},modifier=Modifier.fillMaxWidth())
                    OutlinedTextField(bucket1,{bucket1=it},label={Text("Échéances à un an au plus")},modifier=Modifier.fillMaxWidth(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
                    OutlinedTextField(bucket2,{bucket2=it},label={Text("Plus d’un an à deux ans")},modifier=Modifier.fillMaxWidth(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
                    OutlinedTextField(bucket3,{bucket3=it},label={Text("Plus de deux ans")},modifier=Modifier.fillMaxWidth(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
                    Row{Checkbox(checked=openingExcluded,onCheckedChange={openingExcluded=it});Text("J’ai vérifié que les soldes d’ouverture ne sont pas déjà inclus dans les mouvements annuels NAXA+.",Modifier.padding(top=8.dp))}
                    Row{Checkbox(checked=verified,onCheckedChange={verified=it});Text("J’ai vérifié les libellés, les pièces, les unités et le périmètre des comptes.",Modifier.padding(top=8.dp))}
                }
            },confirmButton={TextButton(onClick={
                val accounts=org.json.JSONArray()
                val lines=accountLines.lineSequence().filter{it.isNotBlank()}.map{it.split(";").map(String::trim)}.toList()
                if(lines.isEmpty()||lines.size>30||lines.any{it.size!=5}){message="Format de compte invalide : cinq colonnes séparées par ;";balanceDialog=false}
                else{
                    lines.forEach{v->accounts.put(JSONObject().put("code",v[0]).put("openingDebit",v[1]).put("openingCredit",v[2]).put("closingDebit",v[3]).put("closingCredit",v[4]))}
                    val item=JSONObject().put("row",row).put("labelKey",label).put("bindingEvidence",binding).put("documentReference",proof).put("accounts",accounts).put("previousBalance",previous).put("openingReconciliation",openingReason).put("maturities",org.json.JSONArray(listOf(bucket1,bucket2,bucket3)))
                    val packet=JSONObject().put("year",year).put("confirmed",true).put("openingExcludedFromMovements",openingExcluded).put("rows",org.json.JSONArray().put(item))
                    balanceDialog=false;runAction("import_balance",page.getJSONObject("model"),JSONObject().put("balance",packet))
                }
            },enabled=verified&&openingExcluded&&row.isNotBlank()&&label.isNotBlank()&&binding.isNotBlank()&&proof.isNotBlank()&&accountLines.isNotBlank()&&listOf(previous,bucket1,bucket2,bucket3).all{it.isNotBlank()}){Text("Rapprocher et enregistrer")}},dismissButton={TextButton(onClick={balanceDialog=false}){Text("Annuler")}})
        }
    }
    if(confirmation)AlertDialog(onDismissRequest={confirmation=false},title={Text("Confirmer la relecture ?")},text={Text("Cette validation porte uniquement sur la rubrique locale. Elle ne soumet aucune déclaration et ne certifie pas sa conformité.")},confirmButton={TextButton(onClick={confirmation=false;loaded?.getJSONObject("model")?.let{runAction("review_page",it)}}){Text("Confirmer")}},dismissButton={TextButton(onClick={confirmation=false}){Text("Annuler")}})
}

@Composable
internal fun DsfPageDirectory(models:org.json.JSONArray,coverage:org.json.JSONArray?,enabled:Boolean,
                              open:(JSONObject)->Unit) {
    var query by remember { mutableStateOf("") }
    var incomplete by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    val pages=(0 until models.length()).filter { index ->
        val item=models.optJSONObject(index) ?: return@filter false
        val missing=coverage?.optJSONObject(index)?.optInt("missing",-1) ?: -1
        item.optString("page").matchesNaxaQuery(query) && (!incomplete || missing>0)
    }
    if(models.length()>4) LocalSearch("Rechercher une rubrique",query) { query=it; expanded=false }
    if(coverage!=null) FilterChip(incomplete,{incomplete=!incomplete;expanded=false},
        label={Text("Obligatoires manquants")})
    if(query.isNotBlank() || incomplete) ResultCount(pages.size,models.length()) { query="";incomplete=false }
    if(pages.isEmpty()) Text("Aucune rubrique pour ce filtre.",color=NaxaMuted)
    for(i in if(expanded) pages else pages.take(4)) {
        val item=models.getJSONObject(i)
        val stats=coverage?.optJSONObject(i)
        TextButton(onClick={expanded=false;open(item)},enabled=enabled) {
            Text(item.optString("page")+" · "+item.optInt("fieldCount")+" champs"+
                (stats?.let { p->" · "+p.optInt("automatic")+" auto · "+p.optInt("missing")+" manquants" } ?: ""))
        }
    }
    if(pages.size>4) TextButton({expanded=!expanded}) {
        Text(if(expanded) "Réduire les rubriques" else "Voir les "+pages.size+" rubriques")
    }
}

package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDate

internal val equipmentManagers = setOf("directeur","technicien_laboratoire","biologiste","manipulateur_imagerie","radiologue","responsable_qualite")
internal val equipmentKinds = mapOf("laboratoire" to "Laboratoire","imagerie" to "Imagerie","cardiologie" to "Cardiologie","monitoring" to "Monitoring","autre" to "Autre")
internal val maintenanceKinds = mapOf("preventive" to "Préventive","corrective" to "Corrective","calibration" to "Étalonnage","inspection" to "Inspection")

@Composable
internal fun EquipmentForm(ops: NativeOperations, id: String?, busy: Boolean, save: (suspend () -> Unit) -> Unit) {
    if (ops.profile.activeWorkspace != "medical_exams" || ops.profile.effectiveRole !in equipmentManagers) return
    val kinds = if (id == null) equipmentKinds else maintenanceKinds
    var kind by remember { mutableStateOf(kinds.keys.first()) }
    var open by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var extra by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }
    var cost by remember { mutableStateOf("0") }
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick={ open = !open }) { Text(if (open) "Fermer" else if (id == null) "Ajouter un équipement" else "Planifier une maintenance") }
        if (open) {
            Choice(kinds,kind) { kind=it }
            OutlinedTextField(name,{ name=it.take(180) },label={ Text(if (id == null) "Nom" else "Prestataire") })
            if (id == null) OutlinedTextField(model,{ model=it.take(120) },label={ Text("Modèle") })
            else {
                OutlinedTextField(date,{ date=it.take(16) },label={ Text("JJ/MM/AAAA HH:MM · Douala") })
                OutlinedTextField(cost,{ cost=it.filter(Char::isDigit).take(10) },label={ Text("Coût en FCFA") })
            }
            OutlinedTextField(extra,{ extra=it.take(if (id==null) 120 else 1500) },label={ Text(if (id==null) "Numéro de série" else "Notes") })
            Button(enabled=!busy && (if (id==null) name.trim().length >= 2 else
                (date.isEmpty() || appointmentInstant(date)!=null) && (cost.toLongOrNull() ?: -1L) in 0L..1000000000L),
                onClick={ save { ops.equipment(id,kind,name,model,extra,date,cost.toLong()); open=false; name=""; model=""; extra="" } }) {
                Text("Enregistrer")
            }
        }
    }
}

private val events = mapOf("vente_encaissee" to "Vente encaissée","depense_validee" to "Dépense validée",
    "assurance_prise_en_charge" to "Prise en charge","assurance_remboursement_recu" to "Remboursement assurance",
    "credit_octroi" to "Octroi de crédit","credit_remboursement" to "Remboursement de crédit")
private val sections = mapOf("comptes" to "Comptes","mappings" to "Correspondances","journaux" to "Journaux","periodes" to "Périodes")
private val validate = mapOf("comptes" to ("compta_plan_valider_compte" to "p_compte"),
    "mappings" to ("compta_plan_valider_mapping" to "p_mapping"),"journaux" to ("compta_config_valider_journal" to "p_parametre"))
private val write = mapOf("comptes" to "compta_plan_enregistrer_compte","mappings" to "compta_plan_enregistrer_mapping",
    "journaux" to "compta_config_enregistrer_journal","periodes" to "compta_config_ouvrir_periode")
internal const val VALIDATE_PLAN = "compta_plan_valider_plan"
internal val planOperations = write.values.toSet() + validate.values.map { it.first } + VALIDATE_PLAN

internal fun canAmendPlan(section: String, writable: Boolean, row: JSONObject): Boolean =
    writable && section in validate && row.valueOfField("statut") == "a_valider" && isNaxaUuid(row.valueOfField("id"))

internal fun validJournalCode(code: String) = Regex("[A-Za-z0-9_-]{1,20}").matches(code.trim())

internal fun pendingPlanAccounts(plan: JSONObject): Map<String, List<String>> {
    require(plan.opt("ecriture_autorisee") == true)
    val pending = plan.getJSONArray("comptes").marketRecords().filter { it.valueOfField("statut") == "a_valider" }
    return pending.associate { row ->
        require(canAmendPlan("comptes", true, row))
        row.getString("id") to listOf("code","libelle","classe").map { row.valueOfField(it) }
    }.also { require(it.size == pending.size) }
}

internal fun validPlanDates(section: String, start: String, end: String): Boolean {
    if (section == "comptes") return true
    if (section !in sections || start.isBlank() && section != "mappings" || end.isBlank() && section == "periodes") return false
    return runCatching {
        val from = if (start.isBlank()) LocalDate.MIN else LocalDate.parse(start)
        val until = if (end.isBlank()) LocalDate.MAX else LocalDate.parse(end)
        !until.isBefore(from)
    }.getOrDefault(false)
}

@Composable
internal fun AccountingPlan(ops: NativeOperations, initialSection:String="comptes") {
    var data by remember(ops) { mutableStateOf<JSONObject?>(null) }
    var section by rememberSaveable(initialSection) { mutableStateOf(initialSection) }
    var busy by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var reload by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf<Pair<String,JSONObject>?>(null) }
    var detail by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var notice by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(ops,reload) {
        busy=true
        error=""
        try { data=ops.plan() }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { data=null; error="Plan indisponible pour cette officine." }
        finally { busy=false }
    }
    val writable = data?.opt("ecriture_autorisee") == true
    val accounts = data?.optJSONArray("comptes")?.marketRecords().orEmpty().filter { it.optString("statut")=="valide" }
        .associate { it.getString("id") to (it.getString("code")+" · "+it.getString("libelle")) }
    val list = data?.optJSONArray(section)?.marketRecords().orEmpty()
    Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
            Text("Plan comptable",Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall)
            IconButton({editing=null;adding=false;notice="";reload++},enabled=!busy) { Icon(Icons.Rounded.Refresh,"Actualiser") }
        }
        if (error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
        if (notice.isNotBlank() && data!=null && !busy) Text(notice, color=NaxaGreen)
        if (busy) NaxaLoadingRows(Modifier.fillMaxWidth())
        else {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                sections.forEach { (code,title) ->
                    FilterChip(section==code,{ section=code; adding=false; editing=null; notice="" },label={Text(title)})
                }
            }
            if(data!=null) Text("${list.size} éléments · "+if(writable)"Édition autorisée" else "Lecture seule",
                color=NaxaMuted,style=MaterialTheme.typography.labelLarge)
            key(section) {
                val scroll = rememberLazyListState()
                val pending = if (section=="comptes" && writable) list.count { canAmendPlan(section,true,it) } else 0
                LazyColumn(state=scroll,verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    if (pending>0 && !adding) item {
                        Button(onClick={
                            detail="Valider tous les comptes en attente ($pending) de cette officine"
                            confirm=VALIDATE_PLAN to JSONObject()
                        },modifier=Modifier.fillMaxWidth()) { Text("Valider le plan · $pending") }
                    }
                    if (writable) item {
                        OutlinedButton(onClick={ editing=null;adding=!adding }) { Text(if (adding) "Fermer" else "Ajouter") }
                        if (adding) key(editing) { PlanForm(section,accounts,editing) { args ->
                            detail=(if(editing==null) "Ajouter" else "Modifier")+" dans « "+sections.getValue(section)+" »"
                            confirm=write.getValue(section) to args
                        } }
                    }
                    if (data!=null && list.isEmpty()) item { Text("Aucun élément") }
                    items(list,key={ it.getString("id") }) { row ->
                        val title = listOf("code","libelle","evenement_type","sens","compte_code","journal_code","date_debut","date_fin")
                            .map { row.valueOfField(it).replace('_',' ') }.filter { it.isNotBlank() }.joinToString(" · ")
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text(title,style=MaterialTheme.typography.titleMedium)
                                Text(row.optString("statut").replace('_',' '))
                                val action=validate[section]
                                if (section=="periodes" && ops.profile.effectiveRole=="comptable")
                                    PeriodReview(ops,row) { reload++ }
                                if (section=="journaux" || section=="mappings")
                                    Text(row.valueOfField("valide_du").ifBlank { "Sans début" }+" → "+
                                        row.valueOfField("valide_jusquau").ifBlank { "Sans fin" },style=MaterialTheme.typography.bodySmall)
                                if (action!=null && !adding && canAmendPlan(section,writable,row)) {
                                    TextButton(onClick={
                                        editing=row
                                        adding=true
                                        scope.launch { scroll.scrollToItem(0) }
                                    }) { Text("Modifier") }
                                    TextButton(onClick={
                                        detail="Valider "+title
                                        confirm=action.first to JSONObject().put(action.second,row.getString("id"))
                                    }) { Text("Valider") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    confirm?.let { action ->
        AlertDialog(onDismissRequest={ confirm=null },title={ Text(detail+" ?") },
            confirmButton={ Button(onClick={
                if (busy || confirm!==action) return@Button
                confirm=null
                busy=true
                notice=""
                scope.launch {
                    try {
                        if (action.first==VALIDATE_PLAN) {
                            val before=pendingPlanAccounts(requireNotNull(data))
                            val fresh=ops.plan()
                            require(before.isNotEmpty() && before==pendingPlanAccounts(fresh))
                            val count=ops.send(VALIDATE_PLAN, JSONObject().put("p_pharmacie",ops.scopeId())).trim().toInt()
                            require(count>0)
                            notice="Comptes validés · $count"
                        } else {
                            ops.updatePlan(action.first,action.second)
                            notice="Mise à jour enregistrée"
                        }
                        editing=null
                        adding=false
                        reload++
                    }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { data=null; editing=null; adding=false; error="Mise à jour non confirmée. Actualisez le plan."; busy=false }
                }
            }) { Text("Confirmer") } },
            dismissButton={ TextButton(onClick={ confirm=null }) { Text("Retour") } })
    }
}

@Composable
private fun PlanForm(section: String, accounts: Map<String,String>, row: JSONObject?, save: (JSONObject)->Unit) {
    fun field(key:String) = row?.valueOfField(key).orEmpty()
    var code by rememberSaveable { mutableStateOf(field(if(section=="journaux") "journal_code" else "code")) }
    var title by rememberSaveable { mutableStateOf(field("libelle")) }
    var group by rememberSaveable { mutableStateOf(field("classe")) }
    var from by rememberSaveable { mutableStateOf(field("valide_du")) }
    var until by rememberSaveable { mutableStateOf(field("valide_jusquau")) }
    var event by rememberSaveable { mutableStateOf(field("evenement_type").ifBlank { events.keys.first() }) }
    var side by rememberSaveable { mutableStateOf(field("sens").ifBlank { "debit" }) }
    var account by rememberSaveable { mutableStateOf(if(row==null) accounts.keys.firstOrNull().orEmpty() else field("compte_id")) }
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        if (section=="comptes" || section=="journaux")
            OutlinedTextField(code,{ code=it.take(if(section=="journaux")20 else 32) },label={ Text("Code") })
        if (section=="comptes") {
            OutlinedTextField(title,{ title=it.take(180) },label={ Text("Libellé") })
            OutlinedTextField(group,{ group=it.filter { c -> c in '1'..'9' }.take(1) },label={ Text("Classe facultative") })
        }
        if (section=="mappings" || section=="journaux") {
            Choice(if (section=="journaux") events+("vente_annulee" to "Vente annulée") else events,event) { event=it }
            if (section=="mappings") {
                if (accounts.isEmpty()) { Text("Validez un compte pour continuer."); return }
                Choice(accounts,account) { account=it }
                Choice(mapOf("debit" to "Débit","credit" to "Crédit"),side) { side=it }
            }
        }
        if (section!="comptes") {
            OutlinedTextField(from,{ from=it.take(10) },label={ Text("Début · AAAA-MM-JJ") })
            OutlinedTextField(until,{ until=it.take(10) },label={ Text("Fin · AAAA-MM-JJ") })
        }
        if(section!="comptes" && !validPlanDates(section,from,until)) {
            Text(when {
                section!="mappings" && from.isBlank() -> "Indiquez la date de début."
                section=="periodes" && until.isBlank() -> "Indiquez la date de fin de période."
                else -> "Vérifiez les dates et leur ordre au format AAAA-MM-JJ."
            },style=MaterialTheme.typography.bodySmall,color=NaxaMuted)
        }
        if(section=="journaux" && code.isNotBlank() && !validJournalCode(code))
            Text("Le code accepte les lettres sans accent, les chiffres, le tiret et le tiret bas.",
                color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
        Button(enabled=validPlanDates(section,from,until) && when(section) {
            "comptes" -> code.isNotBlank() && title.isNotBlank()
            "journaux" -> validJournalCode(code) && (event in events || event=="vente_annulee")
            "mappings" -> account in accounts && event in events && side in setOf("debit","credit")
            else -> true
        },onClick={
            val args=JSONObject()
            if (section=="periodes") args.put("p_date_debut",from).put("p_date_fin",until)
            else {
                args.put("p_id",row?.getString("id") ?: JSONObject.NULL)
                if (section=="comptes") args.put("p_code",code.trim()).put("p_libelle",title.trim()).put("p_classe",group.toIntOrNull() ?: JSONObject.NULL)
                else {
                    args.put("p_evenement_type",event).put("p_valide_du",from.ifBlank { null } ?: JSONObject.NULL)
                        .put("p_valide_jusquau",until.ifBlank { null } ?: JSONObject.NULL)
                    if (section=="journaux") args.put("p_journal_code",code.trim())
                    else args.put("p_sens",side).put("p_compte",account)
                }
            }
            save(args)
        }) { Text("Enregistrer") }
    }
}

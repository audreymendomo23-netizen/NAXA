package cm.naxa.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale

private val fieldNames = mapOf(
    "ended_at" to "Fin de service", "opened_at" to "Début de service", "start_note" to "Note d’ouverture",
    "end_note" to "Note de fin", "opening_note" to "Note d’ouverture", "closing_note" to "Note de fin",
    "severity" to "Gravité", "state" to "État", "subject" to "Objet", "updated_at" to "Mise à jour",
    "offer_name" to "Prestation", "service_area_label" to "Zone", "preferred_at" to "Date souhaitée",
    "scheduled_at" to "Date prévue", "next_maintenance_at" to "Prochaine maintenance",
    "payment_method" to "Moyen de paiement", "amount_fcfa" to "Montant", "event_date" to "Date",
    "display_name" to "Nom", "professional_role" to "Fonction", "verified" to "Vérifié",
    "enabled" to "Activé", "manufacturer" to "Fabricant", "serial_number" to "Numéro de série",
    "maintenance_type" to "Type de maintenance", "resolution_summary" to "Résolution",
    "provider_name" to "Prestataire", "cost_fcfa" to "Coût", "performed_at" to "Réalisée le",
    "saved_at" to "Ajouté le", "reminder_date" to "Rappel", "produit_nom" to "Produit",
    "total_fcfa" to "Total", "pickup_code" to "Code de retrait", "payment_status" to "Paiement",
    "total_net" to "Net", "created_at" to "Création", "status" to "État", "item_name" to "Examen",
    "price_fcfa" to "Tarif", "expected_amount" to "Montant attendu", "name" to "Nom", "title" to "Titre",
    "starts_at" to "Début", "ends_at" to "Fin", "duration_minutes" to "Durée (min)", "capacity" to "Capacité",
    "reserved_count" to "Réservés", "is_active" to "Actif", "assigned_at" to "Affectation", "role_key" to "Fonction",
    "member_role" to "Fonction", "entry_date" to "Date", "entry_number" to "Écriture", "label" to "Libellé",
    "quantity_delta" to "Variation", "movement_type" to "Mouvement", "reason" to "Motif", "city" to "Ville",
    "partner_type" to "Catégorie", "stock_quantity" to "En stock", "brand" to "Marque", "category" to "Catégorie",
    "ticket_code" to "Ticket", "entity_type" to "Dossier", "started_at" to "Ouverture", "closed_at" to "Clôture"
)

private fun JSONObject.fields(source: Register): List<Pair<String, String>> = buildList {
    optString("insurance_office_name").takeIf{it.isNotBlank()}?.let{add("Pharmacie" to it)}
    optJSONObject("produits")?.let { add("Produit" to it.optString("nom")) }
    for (field in source.columns.substringBefore('(').split(',')) {
        if (field in setOf("id", "pharmacie_id", "user_id", "center_id", "exam_slots", "prescription_id", "credit_request_id", "reservation_items", "produits") || isNull(field)) continue
        val label = fieldNames[field] ?: field.replace('_', ' ').replaceFirstChar { it.uppercase() }
        val value = when {
            field in setOf("status","statut","state") -> workLabel(this@fields)
            field.endsWith("status") || field.endsWith("_statut") -> readableStatus(optString(field))
            field.endsWith("_at") || field.startsWith("date_") || field in setOf("debut","fin","du","au","echeance","horodatage") -> workDate(optString(field))
            field == "severity" -> severityLevels[optString(field)] ?: optString(field)
            field == "heures" -> optJSONArray(field)?.join(", ")?.replace("\"","").orEmpty()
            get(field) is Boolean -> if (getBoolean(field)) "Oui" else "Non"
            field.endsWith("_fcfa") || field.startsWith("montant_") || field in setOf("prix", "total", "total_fcfa", "total_net", "price_fcfa", "montant", "expected_amount", "montant_mensuel") ->
                optString(field).toBigDecimalOrNull()?.let { NumberFormat.getIntegerInstance(Locale.FRANCE).format(it) + " FCFA" } ?: optString(field)
            else -> optString(field).replace('_', ' ')
        }
        if (value.isNotBlank()) add(label to value)
    }
    if (source == Register.APPOINTMENTS) optJSONObject("exam_slots")?.let { slot ->
        if (!slot.isNull("starts_at")) add("Début du rendez-vous" to workDate(slot.optString("starts_at")))
        if (!slot.isNull("ends_at")) add("Fin du rendez-vous" to workDate(slot.optString("ends_at")))
    }
    optJSONArray("reservation_items")?.let { lines ->
        for (i in 0 until lines.length()) {
            val line = lines.getJSONObject(i)
            val product = line.optJSONObject("produits")
            add("× " + line.optInt("quantite") to listOfNotNull(product?.optString("nom"), product?.optString("dosage")).joinToString(" "))
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun RegisterPage(ops: NativeOperations, source: Register, title: String, tools: @Composable () -> Unit = {}) {
    if(source==Register.PICKUPS && ops.profile.activeWorkspace=="pharmacy" && ops.profile.effectiveRole=="caisse") {
        NativeMarketplacePickup(ops,title)
    } else if (ops.profile.activeWorkspace == "medical_exams" && source == Register.SLOTS && title == "Agenda") {
        var appointments by rememberSaveable(ops.profile.userId,ops.profile.activeCenterId) { mutableStateOf(false) }
        Column(Modifier.fillMaxSize()) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=8.dp)) {
                listOf("Créneaux","Rendez-vous").forEachIndexed { i, label ->
                    SegmentedButton(selected=appointments==(i==1),onClick={appointments=i==1},
                        shape=SegmentedButtonDefaults.itemShape(i,2),label={Text(label)})
                }
            }
            Box(Modifier.weight(1f)) {
                RegisterPageBody(ops,if (appointments) Register.APPOINTMENTS else Register.SLOTS,
                    if (appointments) "Rendez-vous" else title,tools)
            }
        }
    } else RegisterPageBody(ops,source,title,tools)
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun RegisterPageBody(ops: NativeOperations, source: Register, title: String, tools: @Composable () -> Unit) {
    key(ops, source, title) {
        var insuranceNetwork by rememberSaveable { mutableStateOf(false) }
        val canChooseInsuranceNetwork=source in setOf(Register.INSURANCE,Register.COVER_EVENTS,Register.CONVENTIONS) && ops.profile.activeWorkspace=="pharmacy" && ops.profile.effectiveRole=="promoteur"
        var offset by rememberSaveable { mutableIntStateOf(0) }
        var refresh by remember { mutableIntStateOf(0) }
        var query by rememberSaveable { mutableStateOf("") }
        var rows by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
        var loading by remember { mutableStateOf(true) }
        var error by remember { mutableStateOf<String?>(null) }
        var message by remember { mutableStateOf<String?>(null) }
        var selected by remember { mutableStateOf<JSONObject?>(null) }
        var creating by remember { mutableStateOf(false) }
        var busy by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        LaunchedEffect(offset, refresh, insuranceNetwork) {
            rows = emptyList()
            loading = true
            error = null
            try {
                rows = ops.read(source, offset, canChooseInsuranceNetwork && insuranceNetwork)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = "Chargement impossible. Vérifiez la connexion et les droits de votre poste."
            } finally { loading = false }
        }
        fun save(action: suspend () -> Unit) {
            if (busy) return
            busy = true
            error = null
            message = null
            scope.launch {
                try {
                    action()
                    selected = null
                    creating = false
                    message = "Enregistrement confirmé."
                    refresh++
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    error = "Enregistrement non confirmé. Consultez le dossier avant de réessayer."
                } finally { busy = false }
            }
        }
        val row = selected
        val detail = creating || row != null
        fun close() {
            if (!busy) {
                creating = false
                selected = null
                error = null
            }
        }
        BackHandler(detail) { close() }
        val listState = key(offset) { rememberLazyListState() }
        val detailState = key(detail) { rememberLazyListState() }
        var filter by rememberSaveable(offset) { mutableStateOf<String?>(null) }
        val page = remember(rows,source) { rows.take(30).map { Triple(it,workLabel(it),it.fields(source)) } }
        val statuses = page.map { it.second }
        val activeFilter = filter?.takeIf { wanted -> statuses.any { it.ifBlank { "Sans état" } == wanted } }
        val visible = page.filter { (_,status,fields) ->
            (activeFilter == null || status.ifBlank { "Sans état" } == activeFilter) &&
                (query.isBlank() || fields.any { it.second.matchesNaxaQuery(query) || it.first.matchesNaxaQuery(query) })
        }
        key(offset, detail) {
            LazyColumn(Modifier.fillMaxSize().imePadding(), state=if(detail) detailState else listState, contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                        if (detail) IconButton(onClick=::close,enabled=!busy) { Icon(Icons.Rounded.Close,"Fermer") }
                        Column(Modifier.weight(1f)) {
                            WorkHeadline(if(creating && source==Register.HOME_OFFERS) "Nouvelle prestation" else if(creating)"Nouvelle consultation" else title,when {
                                creating && source==Register.HOME_OFFERS -> "Brouillon"
                                creating -> "Patient"
                                detail -> "Détail"
                                else -> "Page "+(offset/30+1)
                            })
                        }
                        if (!detail) FilledTonalIconButton(onClick={refresh++},enabled=!loading && !busy) {
                            Icon(Icons.Rounded.Refresh,"Actualiser")
                        }
                    }
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                error?.let { problem -> item {
                    if(!detail && rows.isEmpty() && !loading && !busy) RecoveryNotice(problem) { refresh++ }
                    else RecoveryNotice(problem)
                } }
                message?.let { item { Text(it, color = MaterialTheme.colorScheme.primary) } }
                if (creating) {
                    item { if(source==Register.HOME_OFFERS) ServiceOfferEditor(ops,busy,::save) else ConsultationForm(ops, busy, ::save) }
                } else if (row != null && source == Register.TILLS && ops.profile.effectiveRole == "caisse") {
                    item { CashDesk(ops, row) }
                } else if (row != null) {
                    item { DetailFields(row.fields(source)) }
                    item { RecordActions(ops, source, row, busy, ::save) }
                } else {
                    item { tools() }
                    if(canChooseInsuranceNetwork) item { Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        FilterChip(!insuranceNetwork,onClick={offset=0;query="";filter=null;insuranceNetwork=false},label={Text("Pharmacie active")},enabled=!busy)
                        FilterChip(insuranceNetwork,onClick={offset=0;query="";filter=null;insuranceNetwork=true},label={Text("Mon réseau")},enabled=!busy)
                    } }
                    if (source==Register.HOME_OFFERS && ops.profile.activeWorkspace=="partner" &&
                        ops.profile.activePartnerType=="professionnel_domicile" && !loading && error==null) item {
                        Button({creating=true; message=null},Modifier.fillMaxWidth().heightIn(min=50.dp),enabled=!busy) {
                            Text("Nouvelle prestation")
                        }
                    }
                    if(source==Register.INSURANCE && offset==0) item { InsuranceTotals(ops,canChooseInsuranceNetwork && insuranceNetwork,refresh) }
                    if (source == Register.CONVENTIONS && !loading && error==null && offset==0) item {
                        if(!insuranceNetwork) { InsuranceConventionEditor(ops,null,busy,::save);InsuranceRosterImport(ops) }
                        if(ops.profile.effectiveRole=="promoteur") InsuranceDirectoryEditor(ops,busy,::save)
                    }
                    if (source == Register.DOSAGE) item { ScheduleForm(ops,null,busy,::save) }
                    if (source == Register.EQUIPMENT) item { EquipmentForm(ops,null,busy,::save) }
                    if (!loading && error == null && offset == 0 && source in setOf(Register.ACCOUNT_SHIFT, Register.PHARMACIST_SHIFT)) item {
                        val active = rows.firstOrNull { it.isNull("ended_at") }
                        var note by remember(active) { mutableStateOf("") }
                        var confirm by remember { mutableStateOf(false) }
                        val label = if (active == null) "Prendre mon service" else "Terminer mon service"
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(note,{ note=it.take(1000) },Modifier.fillMaxWidth(),label={ Text("Note facultative") })
                            Button(onClick={ confirm=true },enabled=!busy) { Text(label) }
                        }
                        if (confirm) AlertDialog(onDismissRequest={ confirm=false },title={ Text(label+" ?") },
                            confirmButton={ Button(onClick={ confirm=false; save { ops.shift(active?.getString("id"),note); note="" } }) { Text("Confirmer") } },
                            dismissButton={ TextButton(onClick={ confirm=false }) { Text("Retour") } })
                    }
                    if (source == Register.STAFF && ops.profile.activeWorkspace == "medical_exams")
                        item { ExamStaffAssignmentEditor(ops,busy,::save) }
                    if (source == Register.INCIDENT && ops.profile.activeWorkspace == "medical_exams")
                        item { IncidentForm(ops,busy,::save) }
                    if (source in setOf(Register.PURCHASES,Register.STOCK_SHIFT,Register.MOVEMENTS) ||
                        (source==Register.LOTS && ops.profile.effectiveRole in setOf("gestionnaire_stock","magasinier"))) item {
                        StockWorkflowPanel(ops,source) { refresh++ }
                    }
                    if (source == Register.COUNTS) item { NewInventory(ops, busy, ::save) }
                    if (source == Register.CONSULTS) item {
                        Button(onClick = { creating = true; message = null }, modifier = Modifier.fillMaxWidth()) {
                            Text("Nouvelle consultation")
                        }
                    }
                    if (loading) item { NaxaLoadingRows(Modifier.fillMaxWidth()) }
                    if (rows.isNotEmpty()) item {
                        LocalSearch("Rechercher dans cette page",query) { query=it }
                        if(query.isNotBlank() || activeFilter!=null) ResultCount(visible.size,page.size) {
                            query=""
                            filter=null
                        }
                    }
                    if (statuses.any { it.isNotBlank() }) stickyHeader {
                        Surface(Modifier.fillMaxWidth(),color=NaxaBackground) {
                            WorkDistribution(statuses,activeFilter) { filter=it }
                        }
                    }
                    if (!loading && error == null && visible.isEmpty()) item {
                        WorkEmpty(if(page.isEmpty()) "Aucun enregistrement sur cette page." else "Aucun résultat sur cette page.")
                    }
                    items(visible) { (record,status,fields) ->
                        WorkRecordLine(title,fields,status) { if(!busy) { selected=record; message=null } }
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton({ offset -= 30; query = "" }, enabled = offset > 0 && !loading && !busy) { Text("Précédent") }
                            TextButton({ offset += 30; query = "" }, enabled = rows.size > 30 && !loading && !busy) { Text("Suivant") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsultationForm(ops: NativeOperations, busy: Boolean, save: (suspend () -> Unit) -> Unit) {
    val values = remember { mutableStateListOf("", "", "", "", "") }
    var step by remember { mutableIntStateOf(0) }
    val labels=listOf("Nom du patient", "Motif", "Observations", "Conclusion", "Recommandations")
    val ready=values[0].isNotBlank() && values[1].isNotBlank()
    BackHandler(step>0) { if(!busy) step-- }
    Column(Modifier.animateContentSize(),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        WorkProgress(if(step==0) "Identification" else "Compte rendu",step+1,2)
        if (step==1) {
            Text(values[0],style=MaterialTheme.typography.titleLarge)
            Text(values[1],color=NaxaMuted)
        }
        for(index in if(step==0) 0..1 else 2..4) {
            OutlinedTextField(values[index], { values[index] = it }, Modifier.fillMaxWidth(),
                enabled = !busy, label = { Text(labels[index]) }, keyboardOptions = KeyboardOptions(autoCorrectEnabled = false))
        }
        if(step==0 && !ready) Text("Renseignez le nom du patient et le motif pour continuer.",
            style=MaterialTheme.typography.bodySmall,color=NaxaMuted)
        if (step==0) Button({step=1},enabled=ready && !busy,modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)) {
            Text("Continuer")
        } else {
            TextButton({step=0},enabled=!busy) { Text("Modifier le patient ou le motif") }
            Button({ save { ops.recordConsultation(values[0], values[1], values[2], values[3], values[4]) } },
                modifier=Modifier.fillMaxWidth().heightIn(min=52.dp), enabled = !busy && ready) { Text("Enregistrer la consultation") }
        }
    }
}

@Composable
private fun RecordActions(ops: NativeOperations, source: Register, row: JSONObject, busy: Boolean, save: (suspend () -> Unit) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when {
            source == Register.CREDIT && ops.profile.effectiveRole=="responsable" -> ResponsibleCreditDecision(ops,row,busy,save)
            ops.profile.activeWorkspace == "medical_exams" && source in setOf(Register.INCIDENT,Register.STAFF,Register.FINANCE) ->
                ExamCenterRecordAction(ops,source,row,busy,save)
            source == Register.INSURANCE -> InsuranceDossierActions(ops,row,busy,save)
            source == Register.CONVENTIONS -> InsuranceConventionEditor(ops,row,busy,save)
            source == Register.EQUIPMENT -> EquipmentForm(ops,row.getString("id"),busy,save)
            source == Register.DOSAGE -> ScheduleForm(ops,row,busy,save)
            source == Register.THREAD -> ExamThread(ops,row.getString("id"),busy,save)
            source == Register.HOME_OFFERS -> ServiceOfferActions(ops,row,busy,save)
            source == Register.HOME_REQUESTS -> CareActions(ops,row,busy,save)
            source == Register.APPOINTMENTS && ops.profile.effectiveRole in setOf("accueil", "directeur") ->
                AppointmentActions(ops, row, busy, save)
            source == Register.COUNTS -> InventoryCount(ops, row)
            source == Register.LOTS && ops.profile.effectiveRole in setOf("gestionnaire_stock", "magasinier") ->
                LotActions(ops, row, busy, save)
            source == Register.ORDERS && ops.profile.effectiveRole in setOf("gestionnaire_stock", "magasinier") ->
                PreparationActions(ops, row, busy, save)
            source == Register.SALES && ops.profile.effectiveRole == "caisse" -> SaleTicket(ops, row.getString("id"))
            source == Register.PICKUPS && row.canCollect() -> {
                var confirm by remember { mutableStateOf(false) }
                Button({ confirm = true }, enabled = !busy) { Text("Remettre la commande") }
                if (confirm) AlertDialog(onDismissRequest = { confirm = false },
                    title = { Text("Confirmer le retrait " + row.optString("code_paiement") + " ?") },
                    confirmButton = { Button({ confirm = false; save { ops.pickup(row) } }) { Text("Confirmer la remise") } },
                    dismissButton = { TextButton({ confirm = false }) { Text("Annuler") } })
            }
            source == Register.SCRIPTS && ops.profile.effectiveRole == "pharmacien" && row.optString("statut") == "en_attente" -> {
                var reason by remember { mutableStateOf("") }
                OutlinedTextField(reason, { reason = it }, label = { Text("Motif du complément") }, enabled = !busy)
                Button({ save { ops.requestDetails(row, reason) } }, enabled = !busy && reason.isNotBlank()) {
                    Text("Demander un complément")
                }
            }
            source == Register.OFFICE && ops.profile.effectiveRole in setOf("pharmacie", "promoteur") -> {
                var active by remember { mutableStateOf(row.optBoolean("livraison_active")) }
                var radius by remember { mutableIntStateOf(row.optInt("rayon_livraison_km", 1).coerceIn(1, 50)) }
                Text("Livraison à domicile")
                DeliverySquashToggle(active, { active = it }, enabled = !busy)
                Text("Rayon de livraison · $radius km")
                VelocityTiltSlider(radius, { radius = it }, enabled = !busy)
                DeliveryPressButton(enabled = !busy) { save { ops.delivery(active, radius) } }
            }
            else -> Unit
        }
    }
}

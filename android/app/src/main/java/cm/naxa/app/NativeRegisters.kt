package cm.naxa.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
    optJSONObject("produits")?.let { add("Produit" to it.optString("nom")) }
    for (field in source.columns.substringBefore('(').split(',')) {
        if (field in setOf("id", "user_id", "prescription_id", "credit_request_id", "reservation_items", "produits") || isNull(field)) continue
        val label = fieldNames[field] ?: field.replace('_', ' ').replaceFirstChar { it.uppercase() }
        val value = when {
            field.endsWith("status") || field == "state" -> readableStatus(optString(field))
            field == "severity" -> severityLevels[optString(field)] ?: optString(field)
            field == "heures" -> optJSONArray(field)?.join(", ")?.replace("\"","").orEmpty()
            get(field) is Boolean -> if (getBoolean(field)) "Oui" else "Non"
            field.endsWith("_fcfa") || field.startsWith("montant_") || field in setOf("prix", "total", "total_fcfa", "total_net", "price_fcfa", "montant", "expected_amount", "montant_mensuel") ->
                optString(field).toBigDecimalOrNull()?.let { NumberFormat.getIntegerInstance(Locale.FRANCE).format(it) + " FCFA" } ?: optString(field)
            else -> optString(field).replace('_', ' ')
        }
        if (value.isNotBlank()) add(label to value)
    }
    optJSONArray("reservation_items")?.let { lines ->
        for (i in 0 until lines.length()) {
            val line = lines.getJSONObject(i)
            val product = line.optJSONObject("produits")
            add("× " + line.optInt("quantite") to listOfNotNull(product?.optString("nom"), product?.optString("dosage")).joinToString(" "))
        }
    }
}

@Composable
internal fun RegisterPage(ops: NativeOperations, source: Register, title: String, tools: @Composable () -> Unit = {}) {
    key(ops, source, title) {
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
        LaunchedEffect(offset, refresh) {
            rows = emptyList()
            loading = true
            error = null
            try {
                rows = ops.read(source, offset)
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
        key(offset, detail) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primary) {
                        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (detail) IconButton(onClick = ::close, enabled = !busy) {
                                Icon(Icons.Rounded.Close, "Fermer")
                            }
                            Text(if (creating) "Nouvelle consultation" else title,
                                Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            if (!detail) FilledIconButton(onClick = { refresh++ }, enabled = !loading,
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.tertiary,
                                    contentColor = MaterialTheme.colorScheme.onTertiary)) {
                                Icon(Icons.Rounded.Refresh, "Actualiser")
                            }
                        }
                    }
                }
                error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
                message?.let { item { Text(it, color = MaterialTheme.colorScheme.primary) } }
                if (creating) {
                    item { ConsultationForm(ops, busy, ::save) }
                } else if (row != null && source == Register.TILLS && ops.profile.effectiveRole == "caisse") {
                    item { CashDesk(ops, row) }
                } else if (row != null) {
                    items(row.fields(source)) { (label, value) ->
                        Column {
                            Text(label, color = NaxaMuted, style = MaterialTheme.typography.labelMedium)
                            Text(value, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    item { RecordActions(ops, source, row, busy, ::save) }
                } else {
                    item { tools() }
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
                    if (source == Register.INCIDENT && ops.profile.activeWorkspace == "medical_exams")
                        item { IncidentForm(ops,busy,::save) }
                    if (source == Register.COUNTS) item { NewInventory(ops, busy, ::save) }
                    if (source == Register.CONSULTS) item {
                        Button(onClick = { creating = true; message = null }, modifier = Modifier.fillMaxWidth()) {
                            Text("Nouvelle consultation")
                        }
                    }
                    if (loading) item { NaxaLoadingRows(Modifier.fillMaxWidth()) }
                    if (rows.isNotEmpty()) item {
                        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                            leadingIcon = { Icon(Icons.Rounded.Search, null) }, label = { Text("Rechercher dans cette page") })
                    }
                    val visible = rows.take(30).filter { record -> record.fields(source).any { it.second.contains(query.trim(), true) } }
                    if (!loading && error == null && visible.isEmpty()) item { Text("Aucun résultat sur cette page.") }
                    items(visible) { record ->
                        val fields = record.fields(source)
                        Card(onClick = { selected = record; message = null }, modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(fields.firstOrNull()?.second ?: title, fontWeight = FontWeight.Bold)
                                    Text(fields.drop(1).take(3).joinToString("  ·  ") { it.second }, color = NaxaMuted)
                                }
                                Icon(Icons.Rounded.ChevronRight, "Consulter", tint = NaxaGreen)
                            }
                        }
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton({ offset -= 30; query = "" }, enabled = offset > 0 && !loading) { Text("Précédent") }
                            TextButton({ offset += 30; query = "" }, enabled = rows.size > 30 && !loading) { Text("Suivant") }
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
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf("Nom du patient", "Motif", "Observations", "Conclusion", "Recommandations").forEachIndexed { index, label ->
            OutlinedTextField(values[index], { values[index] = it }, Modifier.fillMaxWidth(),
                enabled = !busy, label = { Text(label) }, keyboardOptions = KeyboardOptions(autoCorrectEnabled = false))
        }
        Button({ save { ops.recordConsultation(values[0], values[1], values[2], values[3], values[4]) } },
            enabled = !busy && values[0].isNotBlank() && values[1].isNotBlank()) { Text("Enregistrer la consultation") }
    }
}

@Composable
private fun RecordActions(ops: NativeOperations, source: Register, row: JSONObject, busy: Boolean, save: (suspend () -> Unit) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when {
            source == Register.EQUIPMENT -> EquipmentForm(ops,row.getString("id"),busy,save)
            source == Register.DOSAGE -> ScheduleForm(ops,row,busy,save)
            source == Register.THREAD -> ExamThread(ops,row.getString("id"),busy,save)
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
                Switch(active, { active = it }, enabled = !busy)
                Text("Rayon de livraison · $radius km")
                Slider(radius.toFloat(), { radius = it.toInt() }, valueRange = 1f..50f, steps = 48, enabled = !busy)
                Button({ save { ops.delivery(active, radius) } }, enabled = !busy) { Text("Enregistrer la zone") }
            }
            else -> Unit
        }
    }
}

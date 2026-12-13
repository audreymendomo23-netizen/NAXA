package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

internal typealias SubmitRecord = (suspend () -> Unit) -> Unit

@Composable
internal fun PharmacyPicker(ops: NativeOperations, select: (JSONObject) -> Unit) {
    var rows by remember { mutableStateOf<List<JSONObject>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload) {
        rows = null
        failed = false
        try { rows = ops.offices() }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { failed = true }
    }
    var query by remember(ops) { mutableStateOf("") }
    val filtered=rows.orEmpty().filter { office ->
        listOf("nom","ville","quartier").any { office.valueOfField(it).contains(query.trim(),true) }
    }
    LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            WorkHeadline("Mes pharmacies","Choisir une officine")
            if (!rows.isNullOrEmpty()) {
                OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),singleLine=true,
                    label={Text("Nom, ville ou quartier")},leadingIcon={Icon(Icons.Rounded.Search,null)})
                if(filtered.isEmpty()) WorkEmpty("Aucun résultat")
            }
            if (failed) TextButton({ reload++ }) { Text("Réessayer") }
            else if (rows == null) NaxaLoadingRows(Modifier.fillMaxWidth())
            else if (rows.isNullOrEmpty()) Text("Aucune pharmacie rattachée à votre compte.")
        }
        items(filtered) { office ->
            val active=office.optBoolean("actif")
            Surface(onClick={select(office)}, modifier=Modifier.fillMaxWidth().heightIn(min=72.dp),
                shape=MaterialTheme.shapes.large,color=if(active) MaterialTheme.colorScheme.primaryContainer else NaxaCard) {
                Row(Modifier.padding(16.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
                    Icon(Icons.Rounded.LocalPharmacy,null,tint=if(active) NaxaGreen else NaxaMuted)
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Text(office.getString("nom"),style=MaterialTheme.typography.titleLarge)
                        val place=listOf("ville","quartier").map { office.valueOfField(it) }.filter(String::isNotBlank)
                        if(place.isNotEmpty()) Text(place.joinToString(" · "))
                        Text(if(active)"Active" else "Inactive", style=MaterialTheme.typography.labelLarge)
                    }
                    Icon(Icons.Rounded.ChevronRight,null)
                }
            }
        }
    }
}

@Composable
private fun ConfirmOperation(label: String, enabled: Boolean, run: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    OutlinedButton({ confirm = true }, enabled = enabled) { Text(label) }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("$label ?") },
        confirmButton = { Button({ confirm = false; run() }, enabled = enabled) { Text("Confirmer") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Annuler") } })
}

@Composable
internal fun AppointmentActions(ops: NativeOperations, row: JSONObject, busy: Boolean, save: SubmitRecord) {
    val status = row.optString("status")
    if (status == "booked") ConfirmOperation("Confirmer le rendez-vous", !busy) { save { ops.appointment(row, "confirmed") } }
    if (status == "confirmed") ConfirmOperation("Marquer comme réalisé", !busy) { save { ops.appointment(row, "completed") } }
    if (status in setOf("booked", "confirmed")) ConfirmOperation("Annuler le rendez-vous", !busy) { save { ops.appointment(row, "cancelled") } }
}

@Composable
internal fun PreparationActions(ops: NativeOperations, row: JSONObject, busy: Boolean, save: SubmitRecord) {
    val payload = JSONObject().put("p_reservation", row.getString("id"))
    if (row.optString("statut") == "en_attente") {
        ConfirmOperation("Confirmer la disponibilité", !busy) {
            save { ops.stockAction("gestionnaire_stock_reservation_confirmer", payload) }
        }
    } else if (row.optString("statut") == "confirmee") {
        val next = when (row.optString("preparation_statut")) {
            "non_commencee" -> "en_preparation"
            "en_preparation" -> "prete_au_retrait"
            else -> return
        }
        ConfirmOperation(if (next == "en_preparation") "Démarrer la préparation" else "Marquer comme prête", !busy) {
            save { ops.stockAction("gestionnaire_stock_commande_preparation", payload.put("p_etat", next)) }
        }
    }
}

@Composable
internal fun LotActions(ops: NativeOperations, row: JSONObject, busy: Boolean, save: SubmitRecord) {
    var location by remember { mutableStateOf(row.optString("emplacement", "")) }
    var reason by remember { mutableStateOf("") }
    val blocked = row.optBoolean("bloque")
    val id = row.getString("id")
    OutlinedTextField(location, { location = it.take(160) }, enabled = !busy, label = { Text("Nouvel emplacement") })
    Button({ save {
        ops.stockAction("stock_lot_emplacement_modifier", JSONObject().put("p_lot", id).put("p_emplacement", location.trim()))
    } }, enabled = !busy && location.isNotBlank()) { Text("Modifier l’emplacement") }
    if (ops.profile.effectiveRole == "gestionnaire_stock") {
        OutlinedTextField(reason, { reason = it.take(500) }, enabled = !busy, label = { Text("Justification") })
        ConfirmOperation(if (blocked) "Débloquer ce lot" else "Bloquer ce lot", !busy && reason.isNotBlank()) {
            save { ops.stockAction("stock_lot_blocage_modifier", JSONObject().put("p_lot", id)
                .put("p_bloque", !blocked).put("p_motif", reason.trim())) }
        }
    }
}

@Composable
internal fun NewInventory(ops: NativeOperations, busy: Boolean, save: SubmitRecord) {
    var reference by remember { mutableStateOf("") }
    if (ops.profile.effectiveRole != "gestionnaire_stock") return
    Column {
        OutlinedTextField(reference, { reference = it.take(80) }, label = { Text("Référence d’inventaire") }, enabled = !busy)
        ConfirmOperation("Démarrer un inventaire complet", !busy && reference.isNotBlank()) {
            save {
                ops.stockAction("gestionnaire_stock_inventaire_demarrer", JSONObject().put("p_pharmacie", ops.scopeId())
                    .put("p_type", "complet").put("p_reference", reference.trim()))
                reference = ""
            }
        }
    }
}

@Composable
internal fun InventoryCount(ops: NativeOperations, row: JSONObject) {
    var page by remember { mutableIntStateOf(0) }
    var lines by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var closed by remember { mutableStateOf(false) }
    val id = row.getString("id")
    val scope = rememberCoroutineScope()
    val editable = !closed && row.optString("statut") in setOf("brouillon", "en_cours")
    fun update(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        notice = ""
        scope.launch {
            try {
                action()
                lines = ops.inventoryLines(id, page * 20)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { lines = emptyList(); notice = "Vérifiez le comptage avant de poursuivre." }
            finally { busy = false }
        }
    }
    LaunchedEffect(page) { lines = emptyList(); update {} }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        WorkHeadline("Comptage des articles","Page "+(page+1))
        val batch = lines.take(20)
        WorkProgress("Comptés sur cette page",batch.count { !it.isNull("quantite_comptee") },batch.size)
        if (busy) LinearProgressIndicator()
        if (notice.isNotEmpty()) Text(notice)
        if (closed) Text("Inventaire clôturé.")
        TextButton({ update {} }, enabled = !busy) { Text("Actualiser les quantités") }
        batch.forEach { line ->
            key(line.getString("id"), line.optString("quantite_comptee")) {
                val product = line.optJSONObject("produits")
                Text(listOfNotNull(product?.optString("nom"), product?.optString("dosage"),
                    line.optJSONObject("stocks_lots")?.optString("numero_lot")).joinToString(" · "))
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    listOf("Théorique" to "quantite_theorique", "Compté" to "quantite_comptee", "Écart" to "ecart").forEach { (label,key) ->
                        Column(Modifier.weight(1f).animateContentSize()) {
                            Text(label,color=NaxaMuted,style=MaterialTheme.typography.labelLarge)
                            Text(line.valueOfField(key).ifBlank { "—" },style=MaterialTheme.typography.titleLarge)
                        }
                    }
                }
                if (editable) {
                    var count by remember { mutableStateOf("") }
                    OutlinedTextField(count, { count = it.filter(Char::isDigit).take(9) },Modifier.fillMaxWidth(),singleLine=true,label = { Text("Quantité constatée") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), enabled = !busy)
                    Button({ update {
                        ops.stockAction("gestionnaire_stock_inventaire_compter", JSONObject().put("p_ligne", line.getString("id")).put("p_quantite", count.toInt()))
                    } }, enabled = !busy && count.toIntOrNull() != null) { Text("Valider le comptage") }
                }
                HorizontalDivider()
            }
        }
        Row {
            TextButton({ page-- }, enabled = !busy && page > 0) { Text("Précédent") }
            TextButton({ page++ }, enabled = !busy && lines.size > 20) { Text("Suivant") }
        }
        if (editable && ops.profile.effectiveRole == "gestionnaire_stock") {
            ConfirmOperation("Clôturer et appliquer les écarts", !busy && lines.isNotEmpty() && lines.none { it.isNull("quantite_comptee") }) {
                update {
                    ops.stockAction("inventaire_cloturer", JSONObject().put("p_inventaire", id))
                    closed = true
                }
            }
        }
    }
}

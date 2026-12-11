package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale

internal data class CounterState(val session: JSONObject?, val draft: JSONObject?)

private fun fcfa(value: Long) = NumberFormat.getIntegerInstance(Locale.FRANCE).format(value) + " FCFA"

@Composable
internal fun CashDesk(ops: NativeOperations, till: JSONObject) {
    val id = till.getString("id")
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<CounterState?>(null) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var amount by remember { mutableStateOf("") }
    var adjustment by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var matches by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var confirm by remember { mutableStateOf<String?>(null) }
    var confirmationAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun ask(label: String, action: () -> Unit) {
        confirm = label
        confirmationAction = action
    }
    fun perform(operation: (suspend () -> String?)? = null) {
        if (busy) return
        busy = true
        notice = null
        scope.launch {
            try {
                val result = operation?.invoke()
                matches = emptyList()
                amount = ""
                adjustment = ""
                state = null
                notice = result
                state = ops.counterState(id)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                state = null
                notice = (notice ?: "Session ou opération non confirmée.") + " Revérifiez la caisse avant de poursuivre."
            } finally { busy = false }
        }
    }
    fun search(code: String? = null) {
        if (busy || (code == null && query.isBlank())) return
        busy = true
        matches = emptyList()
        scope.launch {
            try {
                val rows = JSONArray(ops.counterCall("caisse_rechercher_produit", JSONObject()
                    .put("p_pharmacie", ops.scopeId()).put("p_code_barre", code ?: JSONObject.NULL)
                    .put("p_recherche", if (code == null) query.trim() else JSONObject.NULL)))
                matches = List(rows.length()) { rows.getJSONObject(it) }
                notice = if (matches.isEmpty()) "Aucun produit disponible." else null
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { notice = "Recherche indisponible." }
            finally { busy = false }
        }
    }
    LaunchedEffect(id) { perform() }
    val current = state
    val session = current?.session
    val draft = current?.draft
    val value = amount.toLongOrNull()?.takeIf { it >= 0 }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(till.getString("nom"), style = MaterialTheme.typography.titleLarge)
        notice?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        OutlinedButton({ perform() }, enabled = !busy) { Text("Vérifier la caisse") }
        if (current == null) return@Column
        if (session != null) Text("Fond initial · " + fcfa(session.getLong("fond_initial")))
        if (draft != null) {
            val sale = draft.getString("id")
            val lines = draft.getJSONArray("vente_lignes")
            val total = draft.getLong("total_net")
            if (!busy) CounterBarcodeCapture { search(it) }
            OutlinedTextField(query, { query = it; matches = emptyList() }, label = { Text("Produit ou référence") }, enabled = !busy)
            TextButton({ search() }, enabled = !busy && query.isNotBlank()) { Text("Rechercher") }
            matches.forEach { product ->
                OutlinedButton({
                    perform {
                        ops.counterCall("vente_ajouter_produit", JSONObject().put("p_vente", sale)
                            .put("p_produit", product.getString("produit_id")).put("p_quantite", 1))
                        query = ""
                        "Produit ajouté."
                    }
                }, enabled = !busy && product.optInt("quantite") > 0) {
                    Text("+ " + product.getString("nom") + " " + product.optString("dosage", "") + " · " + fcfa(product.getLong("prix")))
                }
            }
            Text("Panier", style = MaterialTheme.typography.titleMedium)
            for (i in 0 until lines.length()) {
                val line = lines.getJSONObject(i)
                val product = line.optJSONObject("produits")
                val name = product?.optString("nom").orEmpty() + " " + product?.optString("dosage", "").orEmpty()
                Text(name + " × " + line.getInt("quantite") + " · " + fcfa(line.getLong("total_ligne")))
                TextButton({
                    ask("Retirer toutes les unités de $name ?") {
                        perform {
                            ops.counterCall("vente_produit_retirer", JSONObject().put("p_vente", sale)
                                .put("p_produit", line.getString("produit_id")))
                            "Panier actualisé."
                        }
                    }
                }, enabled = !busy) { Text("Retirer") }
            }
            Text("Total · " + fcfa(total), style = MaterialTheme.typography.headlineSmall)
            TextButton({
                ask("Abandonner ce panier ?") {
                    perform {
                        ops.counterCall("vente_brouillon_abandonner", JSONObject().put("p_vente", sale))
                        "Panier abandonné."
                    }
                }
            }, enabled = !busy) { Text("Abandonner le panier") }
        }
        val label = when {
            session == null -> "Fond initial"
            draft == null -> "Montant compté à la clôture"
            else -> "Espèces reçues"
        }
        OutlinedTextField(amount, { amount = it.filter(Char::isDigit).take(12) }, enabled = !busy,
            label = { Text("$label (FCFA)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        when {
            session == null -> Button({
                perform {
                    ops.counterCall("caisse_ouvrir", JSONObject().put("p_caisse", id).put("p_fond_initial", value))
                    "Caisse ouverte."
                }
            }, enabled = !busy && value != null) { Text("Ouvrir la session") }
            draft == null -> {
                Button({
                    perform {
                        ops.counterCall("vente_creer", JSONObject().put("p_session", session.getString("id")).put("p_client", JSONObject.NULL))
                        "Vente créée."
                    }
                }, enabled = !busy) { Text("Nouvelle vente") }
                OutlinedTextField(adjustment, { adjustment = it }, enabled = !busy, label = { Text("Justification d’écart éventuel") })
                OutlinedButton({
                    ask("Clôturer la session avec $amount FCFA ?") {
                        perform {
                            ops.counterCall("caisse_cloturer", JSONObject().put("p_session", session.getString("id"))
                                .put("p_total_compte", value).put("p_ecart_justification", adjustment.trim().ifBlank { null } ?: JSONObject.NULL))
                            "Session clôturée."
                        }
                    }
                }, enabled = !busy && value != null) { Text("Clôturer") }
            }
            else -> {
                val total = draft.getLong("total_net")
                val enough = value != null && value >= total && total > 0
                if (enough) Text("À rendre · " + fcfa(requireNotNull(value) - total))
                Button({
                    ask("Encaisser " + fcfa(total) + " en espèces ?") {
                        perform {
                            val result = JSONArray(ops.counterCall("vente_encaisser_finaliser",
                                JSONObject().put("p_vente", draft.getString("id")).put("p_montant_percu", value))).getJSONObject(0)
                            "Encaissement confirmé · Monnaie " + fcfa(result.getLong("monnaie_rendue"))
                        }
                    }
                }, enabled = !busy && enough && draft.getJSONArray("vente_lignes").length() > 0) { Text("Encaisser") }
            }
        }
    }
    confirm?.let { label ->
        AlertDialog(onDismissRequest = { confirm = null }, title = { Text(label) },
            confirmButton = { Button({ confirm = null; confirmationAction?.invoke(); confirmationAction = null }) { Text("Confirmer") } },
            dismissButton = { TextButton({ confirm = null }) { Text("Annuler") } })
    }
}

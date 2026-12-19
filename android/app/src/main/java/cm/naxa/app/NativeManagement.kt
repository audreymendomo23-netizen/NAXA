package cm.naxa.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale

private fun JSONArray.records() = List(length()) { getJSONObject(it) }
private fun amount(value: Long) = NumberFormat.getIntegerInstance(Locale.FRANCE).format(value) + " FCFA"

@Composable
internal fun NetworkReport(ops: NativeOperations) {
    var days by remember { mutableIntStateOf(7) }
    var version by remember { mutableIntStateOf(0) }
    var data by remember { mutableStateOf<JSONObject?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(days, version) {
        failed = false
        data = null
        try { data = ops.report(days) }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { failed = true }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Pilotage réseau", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(7, 30, 90).forEach { period ->
                FilterChip(days == period, { days = period; version++ }, { Text("$period j") })
            }
        }
        val report = data
        if (failed) RecoveryNotice("Indicateurs indisponibles pour cette période.") { version++ }
        else if (report == null) LinearProgressIndicator()
        else {
            val metrics = listOf(
                "Chiffre d’affaires" to report.optLong("ca", -1),
                "Ventes" to (report.optJSONObject("entonnoir")?.optLong("ventes", -1) ?: -1L),
                "Officines actives" to (report.optJSONObject("pharmacies")?.optLong("actives", -1) ?: -1L),
                "Ruptures" to (report.optJSONObject("stock")?.optLong("ruptures", -1) ?: -1L)
            )
            val compact = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 380 ||
                androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.18f
            metrics.chunked(if(compact) 1 else 2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { (label, count) ->
                        val highlight = label == "Ruptures" && count > 0
                        Surface(Modifier.weight(1f), shape = MaterialTheme.shapes.large,
                            color = if (highlight) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primaryContainer,
                            contentColor = if (highlight) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onPrimaryContainer) {
                            Column(Modifier.padding(16.dp)) {
                                Text(label, style = MaterialTheme.typography.labelMedium)
                                Text(when {
                                    count < 0 -> "—"
                                    label == "Chiffre d’affaires" -> amount(count)
                                    else -> count.toString()
                                }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PromoterContracts(ops: NativeOperations) {
    var rows by remember { mutableStateOf<List<JSONObject>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var dueOnly by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf("") }
    LaunchedEffect(reload) {
        failed = false
        rows = null
        try { rows = ops.contracts().records() }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { failed = true }
    }
    fun late(row: JSONObject) = row.optString("statut") == "impaye" || row.optInt("jours_restants", 0) < 0
    val contracts = rows.orEmpty()
    val visible=contracts.filter { (!dueOnly || late(it)) && it.optString("promoteur_nom").matchesNaxaQuery(filter) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Conventions et échéances", style = MaterialTheme.typography.headlineSmall)
            LocalSearch("Promoteur",filter) { filter=it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(dueOnly, { dueOnly = !dueOnly }, { Text("En retard · " + contracts.count(::late)) })
                TextButton({ reload++ }) { Text("Actualiser") }
            }
            if (failed) RecoveryNotice("Accès aux conventions indisponible.") { reload++ }
            else if (rows == null) LinearProgressIndicator()
            else if (contracts.isEmpty()) Text("Aucune convention disponible.")
        }
        if(contracts.isNotEmpty() && (dueOnly || filter.isNotBlank())) item {
            ResultCount(visible.size,contracts.size) { filter="";dueOnly=false }
            if(visible.isEmpty()) WorkEmpty("Aucune convention pour ces filtres.")
        }
        items(visible) { row ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(row.optString("promoteur_nom", "Promoteur"), fontWeight = FontWeight.Bold)
                    Text("Pharmacies · " + row.valueOfField("pharmacies_count").ifBlank { "—" })
                    Text("Échéance · " + row.optString("echeance", "À définir"))
                    if (!row.isNull("montant_mensuel")) Text(amount(row.getLong("montant_mensuel")) + " / mois")
                    Text(if (!row.optBoolean("promoteur_actif")) "Inactif" else if (late(row)) "À régulariser" else row.optString("statut", "À configurer"),
                        color = if (late(row)) MaterialTheme.colorScheme.error else NaxaGreen)
                    row.optString("promoteur_id").takeIf(::isNaxaUuid)?.let { AdminPromoterHolderInvitations(ops,it) }
                }
            }
        }
    }
}

@Composable
internal fun SaleTicket(ops: NativeOperations, sale: String) {
    var rows by remember(sale) { mutableStateOf<List<JSONObject>>(emptyList()) }
    var error by remember { mutableStateOf(false) }
    var version by remember { mutableIntStateOf(0) }
    LaunchedEffect(sale, version) {
        error = false
        try {
            val data = JSONArray(ops.counterCall("vente_ticket", JSONObject().put("p_vente", sale))).records()
            check(data.isNotEmpty() && data.all { it.getString("pharmacie_id") == ops.scopeId() && it.getString("vente_id") == sale })
            rows = data
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { error = true }
    }
    if (error) TextButton({ version++ }) { Text("Recharger le ticket") }
    else if (rows.isEmpty()) LinearProgressIndicator()
    else {
        val receipt = rows.first()
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Ticket " + receipt.getString("numero_vente"), style = MaterialTheme.typography.titleLarge)
            rows.filterNot { it.isNull("produit_id") }.forEach { row ->
                Text(row.optString("produit_nom") + " × " + row.optInt("quantite") + " · " + amount(row.optLong("total_ligne")))
            }
            HorizontalDivider()
            Text("Remise · " + amount(receipt.optLong("remise")))
            Text("Total · " + amount(receipt.getLong("total_net")), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun TeamInvitations(ops: NativeOperations) {
    val roles = mapOf("accueil" to "Accueil", "caissier" to "Caissier", "comptable" to "Comptable",
        "technicien_laboratoire" to "Technicien de laboratoire", "biologiste" to "Biologiste",
        "manipulateur_imagerie" to "Imagerie", "radiologue" to "Radiologue",
        "responsable_qualite" to "Qualité", "responsable_securite" to "Sécurité")
    var email by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("accueil") }
    var busy by remember { mutableStateOf(false) }
    var link by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    var invites by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var revoke by remember { mutableStateOf<JSONObject?>(null) }
    val scope = rememberCoroutineScope()
    fun update(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        notice = ""
        link = ""
        scope.launch {
            try {
                action()
                invites = JSONArray(ops.team("exam_list_staff_invites")).records()
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { notice = "Vérifiez la liste et vos droits avant de réessayer." }
            finally { busy = false }
        }
    }
    LaunchedEffect(Unit) { update {} }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Inviter un collaborateur", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(email, { email = it }, enabled = !busy, label = { Text("Adresse e-mail") })
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            roles.forEach { (id, label) -> FilterChip(role == id, { role = id }, { Text(label) }, enabled = !busy) }
        }
        Button({
            update {
                val token = ops.team("exam_create_staff_invite", JSONObject().put("p_email", email.trim().lowercase())
                    .put("p_role_key", role)).trim('"')
                check(isNaxaUuid(token))
                link = BuildConfig.NAXA_BASE_URL.trimEnd('/') + "/invitation/personnel-examen?token=" + token
                email = ""
            }
        }, enabled = !busy && android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) { Text("Créer l’invitation") }
        if (link.isNotEmpty()) SelectionContainer { Text(link) }
        if (notice.isNotEmpty()) Text(notice)
        TextButton({ update {} }, enabled = !busy) { Text("Actualiser les invitations") }
        invites.forEach { invite ->
            Text(invite.optString("email") + " · " + roles[invite.optString("role_key")].orEmpty())
            TextButton({ revoke = invite }, enabled = !busy) { Text("Révoquer") }
        }
        revoke?.let { invite ->
            AlertDialog(onDismissRequest = { revoke = null }, title = { Text("Révoquer l’invitation de " + invite.getString("email") + " ?") },
                confirmButton = { Button({
                    revoke = null
                    update { ops.team("exam_revoke_staff_invite", JSONObject().put("p_invite_id", invite.getString("invite_id"))) }
                }) { Text("Révoquer") } },
                dismissButton = { TextButton({ revoke = null }) { Text("Annuler") } })
        }
    }
}

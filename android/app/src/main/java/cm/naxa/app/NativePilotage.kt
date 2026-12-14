package cm.naxa.app
import androidx.compose.animation.animateContentSize

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

private enum class Section(val title: String) {
    OVERVIEW("Activité"), REPORT("Rapports"), HISTORY("Archives"), ORDERS("Réservations"), TERMS("Validité")
}

@Composable
internal fun PilotagePage(ops: NativeOperations, back: () -> Unit, initial:String = "") = key(ops.profile) {
    val admin = NaxaNativeRole.supportsAdminWorkspace(ops.profile.effectiveRole, ops.profile.activeWorkspace)
    var section by androidx.compose.runtime.saveable.rememberSaveable(initial) { mutableStateOf(Section.entries.firstOrNull { it.name==initial && (admin || it==Section.REPORT) } ?: Section.OVERVIEW) }
    var reload by remember { mutableIntStateOf(0) }
    val up: () -> Unit = { if (section == Section.OVERVIEW) back() else section = Section.OVERVIEW }
    BackHandler(onBack = up)
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = up) { Text("Retour") }
            TextButton(onClick = { reload++ }) { Text("Actualiser") }
        }
        if (!pilotageAllowed(ops.profile)) {
            Text("Pilotage indisponible pour ce poste.")
            return@Column
        }
        Text("Pilotage", style = MaterialTheme.typography.headlineSmall)
        val sections = if (admin) Section.entries.toList() else listOf(Section.OVERVIEW, Section.REPORT)
        Choices(sections.map { it.title }, section.title) { title -> section = sections.first { it.title == title } }
        key(section) {
            when (section) {
                Section.OVERVIEW, Section.REPORT -> Indicators(ops, reload, section == Section.REPORT, admin)
                Section.ORDERS -> if (admin) Orders(ops, reload)
                Section.HISTORY, Section.TERMS -> if (admin) Archive(ops, reload, section == Section.TERMS)
            }
        }
    }
}

@Composable
internal fun Choices(values: List<String>, current: String, choose: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach { value ->
            FilterChip(current == value, { choose(value) }, { Text(value) })
        }
    }
}

@Composable
private fun <T : Any> LoadPanel(request: Any, load: suspend () -> T, display: @Composable (T) -> Unit) {
    var attempt by remember { mutableIntStateOf(0) }
    val result by produceState<Result<T>?>(null, request, attempt) {
        value = null
        value = try { Result.success(load()) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { Result.failure(e) }
    }
    val data = result?.getOrNull()
    when {
        result == null -> NaxaLoadingRows(label="Chargement du bilan")
        data == null -> {
            Text("Données indisponibles. Vérifiez votre accès et la connexion.")
            OutlinedButton({ attempt++ }) { Text("Réessayer") }
        }
        else -> display(data)
    }
}

@Composable
private fun Indicators(ops: NativeOperations, reload: Int, report: Boolean, admin: Boolean) {
    val days = if (report) listOf(1, 7, 30, 90, 180, 365) else listOf(7, 30, 90)
    var period by remember { mutableIntStateOf(7) }
    Choices(days.map { "$it j" }, "$period j") { period = it.substringBefore(" ").toInt() }
    key(period, reload) {
        LoadPanel(period, {
            val rpc = if (ops.profile.effectiveRole == "caisse") "stats_caisse_scope" else "stats_pilotage_scope"
            val args = JSONObject().put("p_jours", period)
            val data = JSONObject(ops.send(rpc, args))
            data.checkPilotage(ops.profile, period)
            val accounts = if (admin) try { JSONObject(ops.send("admin_comptes_indicateurs", args)) }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { null } else null
            val sessions = if (ops.profile.effectiveRole=="caisse") try { ops.tillSessions(period) }
                catch(e:CancellationException) {throw e}
                catch(_:Exception) {null} else null
            Triple(data, accounts,sessions)
        }) { (data, accounts,sessions) ->
            val metrics = remember(data) { data.pilotMetrics(accounts) + (sessions?.let(::tillMetrics) ?: emptyList()) }
            val series = data.optJSONArray("serie")?.marketRecords().orEmpty()
            var details by remember { mutableStateOf(false) }
            if (admin && accounts!=null) {
                var network by remember { mutableStateOf(false) }
                BackHandler(enabled=network) { network=false }
                TextButton(onClick={network=!network}) {
                    Text(if(network) "Revenir aux indicateurs" else "Détail des comptes du réseau")
                }
                if(network) {
                    NetworkDetail(accounts)
                    return@LoadPanel
                }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
                if(sessions==null && ops.profile.effectiveRole=="caisse") item { Text("Détails des sessions indisponibles.") }
                if (admin && accounts == null) item { Text("Indicateurs de comptes indisponibles.") }
                if (report) item {
                    PilotageExports(ops.profile.effectiveRole, period, metrics)
                }
                item {
                    FinanceTotals("Chiffre d’affaires",metrics.first().display()+" FCFA",
                        if(period==1) "Sur un jour" else "Sur $period jours")
                }
                if(series.isNotEmpty()) item { FinanceSeries(series) }
                items(metrics.drop(1)) { metric ->
                    FinanceRow(metric.title,metric.display())
                }
                if(series.isNotEmpty()) item {
                    TextButton({details=!details}) { Text(if(details)"Réduire le détail quotidien" else "Toutes les journées") }
                }
                if(details) items(series) { point ->
                    FinanceRow(point.pilotValue("jour"),point.pilotValue("reservations"))
                }
                if(sessions!=null) tillDetails(sessions)
            }
        }
    }
}

@Composable
private fun Archive(ops: NativeOperations, reload: Int, terms: Boolean) {
    var search by remember { mutableStateOf("") }
    OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text(if (terms) "Promoteur ou pharmacie" else "Période ou contenu") })
    LoadPanel(reload, {
        if (terms) ops.contracts().marketRecords()
        else ops.lookup("rapports", "id,periode,du,au,texte,pharmacies(nom)", "portee" to "eq.admin",
            "order" to "created_at.desc", "limit" to "30")
    }) { rows ->
        val filtered = rows.filter { row ->
            val text = if (terms) row.pilotValue("promoteur_nom") + " " + row.pilotValue("pharmacies_noms")
                else row.pilotValue("periode") + " " + row.pilotValue("texte")
            text.contains(search.trim(), true)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (terms && rows.isNotEmpty()) item {
                Text(rows.groupingBy { it.validityLabel() }.eachCount().entries.joinToString(" · ") { "${it.key} ${it.value}" })
            }
            if (filtered.isEmpty()) item { Text("Aucun dossier correspondant.") }
            items(filtered) { row ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (terms) {
                            Text(row.pilotValue("promoteur_nom") + " · " + row.validityLabel(), style = MaterialTheme.typography.titleMedium)
                            Text(row.pilotValue("pharmacies_noms"))
                            Text("Dernier paiement · " + row.pilotValue("date_paiement"))
                            Text("Échéance · " + row.pilotValue("echeance") + " · " + row.pilotValue("jours_restants") + " j")
                            Text(row.pilotValue("montant_mensuel") + " FCFA / mois")
                        } else {
                            Text(row.pilotValue("periode") + " · " + (row.optJSONObject("pharmacies")?.pilotValue("nom") ?: "NAXA"))
                            Text(row.pilotValue("du") + " → " + row.pilotValue("au"))
                            Text(row.pilotValue("texte"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Orders(ops: NativeOperations, reload: Int) {
    var status by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    fun label(s: String) = s.replace('_', ' ').ifBlank { "Tous" }
    Choices(pilotStatuses.map(::label), label(status)) { s -> status = pilotStatuses.first { label(it) == s } }
    Choices(pilotModes.map(::label), label(mode)) { s -> mode = pilotModes.first { label(it) == s } }
    OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text("Référence, pharmacie ou produit") })
    key(status, mode, reload) {
        LoadPanel(reload, { ops.marketplacePilotage(status, mode) }) { rows ->
            val filtered = rows.filter { row ->
                listOf("id", "pharmacies", "reservation_items").any { row.optString(it).contains(search.trim(), true) }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text("${filtered.size} sur ${rows.size} réservations · 100 maximum",style=MaterialTheme.typography.titleMedium)
                    val review = rows.count { it.optBoolean("stock_decremented") && !it.optBoolean("stock_restored") && it.isNull("consumed_at") }
                    val issues = rows.count { it.optBoolean("stock_restored") && !it.isNull("consumed_at") }
                    Text("Stock à vérifier · $review   Incohérences · $issues")
                }
                items(filtered, key = { it.getString("id") }) { row ->
                    val id = row.getString("id")
                    var expanded by remember { mutableStateOf(false) }
                    Card(Modifier.fillMaxWidth().animateContentSize()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text((row.optJSONObject("pharmacies")?.pilotValue("nom") ?: "Pharmacie") +
                                " · " + row.pilotValue("statut"), style = MaterialTheme.typography.titleMedium)
                            Text(row.pilotValue("mode") + " · " + row.pilotValue("total") + " FCFA",style=MaterialTheme.typography.titleLarge)
                            Text(id, style = MaterialTheme.typography.bodySmall)
                            Text("Paiement · " + row.pilotValue("paiement_statut") + " · " + row.pilotValue("paiement_mode"))
                            TextButton({ expanded = !expanded }) { Text(if (expanded) "Réduire" else "Produits et historique") }
                            if (expanded) {
                                Text("Création · " + row.pilotValue("created_at"))
                                Text("Expiration · " + row.pilotValue("expires_at"))
                                Text("Livraison · " + row.pilotValue("frais_livraison") + " FCFA")
                                row.optJSONArray("reservation_items")?.marketRecords()?.forEach {
                                    Text((it.optJSONObject("produits")?.pilotValue("nom") ?: "Produit") +
                                        " · " + it.pilotValue("quantite") + " × " + it.pilotValue("prix_unitaire") + " FCFA")
                                }
                                LoadPanel(id, {
                                    require(isNaxaUuid(id) && NaxaNativeRole.supportsAdminWorkspace(ops.profile.effectiveRole, ops.profile.activeWorkspace))
                                    ops.lookup("reservation_events", "event_type,from_statut,to_statut,occurred_at",
                                        "reservation_id" to "eq.$id", "order" to "occurred_at.desc", "limit" to "400")
                                }) { events ->
                                    if (events.isEmpty()) Text("Aucun événement.")
                                    events.forEach {
                                        Text(it.pilotValue("occurred_at") + " · " + it.pilotValue("event_type") +
                                            " · " + it.pilotValue("from_statut") + " → " + it.pilotValue("to_statut"))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

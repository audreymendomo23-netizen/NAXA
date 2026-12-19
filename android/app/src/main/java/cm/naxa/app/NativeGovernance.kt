package cm.naxa.app
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

private typealias GovernAction = (suspend () -> String) -> Unit

private fun JSONObject.field(name: String) = valueOfField(name).ifBlank { "—" }
private fun JSONObject.nested(name: String) = optJSONObject(name) ?: optJSONArray(name)?.optJSONObject(0) ?: JSONObject()
private fun JSONObject.line(vararg keys: String) = keys.map { valueOfField(it) }.filter(String::isNotBlank).joinToString(" · ")
private fun status(value: String) = when(value) {
    "pending" -> "En attente"
    "approved" -> "Approuvée"
    "validated" -> "Validé"
    "rejected" -> "Refusé"
    "cancelled" -> "Annulée"
    "completed" -> "Traitée"
    "invalidated" -> "Invalidée"
    else -> value
}

@Composable
private fun Panel(title: String, content: @Composable ColumnScope.() -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
internal fun GovernancePage(ops: NativeOperations, back: () -> Unit, initial:String = "") {
    val admin = NaxaNativeRole.supportsAdminWorkspace(ops.profile.effectiveRole,ops.profile.activeWorkspace)
    var section by androidx.compose.runtime.saveable.rememberSaveable(initial) { mutableStateOf(if (admin) GovernanceSection.entries.firstOrNull { it.name == initial } else GovernanceSection.CUMUL) }
    val current = section
    val leave: () -> Unit = { if (admin && current != null) section = null else back() }
    BackHandler(onBack = leave)
    if (current == null) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { TextButton(back) { Text("Retour au tableau de bord") } }
            item { Text("Administration du réseau", style = MaterialTheme.typography.headlineSmall) }
            item {
                val options=GovernanceSection.entries
                FinanceActions(options.map { item -> item.title to when(item) {
                    GovernanceSection.ALERTS -> Icons.Rounded.NotificationsActive
                    GovernanceSection.RECALLS -> Icons.Rounded.Warning
                    GovernanceSection.AGREEMENTS -> Icons.Rounded.Description
                    GovernanceSection.PARTNERS -> Icons.Rounded.Groups
                    GovernanceSection.CUMUL -> Icons.Rounded.Work
                    GovernanceSection.SETTINGS -> Icons.Rounded.Settings
                } }) { index -> section=options[index] }
            }
            item { TextButton(back) { Text("Pharmaciens · Tableau de bord") } }
        }
    } else key(ops,current) { GovernanceList(ops,current,leave) }
}

@Composable
private fun GovernanceList(ops: NativeOperations, section: GovernanceSection, back: () -> Unit) {
    var contracts by remember { mutableStateOf(false) }
    if (contracts) {
        BackHandler { contracts = false }
        Column(Modifier.fillMaxSize()) {
            TextButton({ contracts = false }) { Text("Retour aux alertes") }
            PromoterContracts(ops)
        }
        return
    }
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<GovernanceData?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    LaunchedEffect(revision) {
        busy = true
        error = ""
        data = null
        try { data = ops.governanceData(section) }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { error = "Lecture impossible. Vérifiez la connexion et les droits du compte actif." }
        finally { busy = false }
    }
    val submit: GovernAction = { action ->
        if (!busy) {
            busy = true
            error = ""
            message = ""
            scope.launch {
                try { message = action(); revision++ }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) {
                    busy = false
                    error = "Opération non confirmée. Actualisez avant de réessayer."
                }
            }
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(back) { Text("Retour") }
            if (section != GovernanceSection.SETTINGS)
                TextButton({ revision++; message = "" }, enabled = !busy) { Text("Actualiser") }
        }
        Text(section.title, style = MaterialTheme.typography.titleLarge)
        if (busy && data==null) NaxaLoadingRows(label="Chargement") else if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (error.isNotEmpty()) {
            if(data==null && !busy) RecoveryNotice(error) { revision++ }
            else RecoveryNotice(error)
        }
        if (message.isNotEmpty()) Text(message, color = NaxaGreen)
        val result = data ?: return@Column
        var query by remember(section,ops) { mutableStateOf("") }
        val listed=result.rows.withIndex().filter { (_,row) ->
            if(query.isBlank()) true else when(section) {
                GovernanceSection.RECALLS -> row.line("produit_nom","numero_lot","reference_avis","statut").matchesNaxaQuery(query)
                GovernanceSection.AGREEMENTS -> (row.nested("partners").line("name","city")+" "+
                    row.nested("profiles").line("first_name","last_name","username")).matchesNaxaQuery(query)
                GovernanceSection.PARTNERS -> (row.nested("partners").line("name","city")+" "+
                    row.line("universe_slug","dossier_status")).matchesNaxaQuery(query)
                GovernanceSection.CUMUL -> row.line("target_display_name","destination_role_code","status").matchesNaxaQuery(query)
                else -> true
            }
        }
        if (result.officesUnavailable) Text("Pharmacies indisponibles.",color = MaterialTheme.colorScheme.error)
        if (result.validityUnavailable) Text("Échéances indisponibles.",color = MaterialTheme.colorScheme.error)
        key(revision) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if(section !in listOf(GovernanceSection.ALERTS,GovernanceSection.SETTINGS) &&
                    (result.rows.size>4 || query.isNotEmpty())) item {
                    LocalSearch(when(section) {
                        GovernanceSection.RECALLS -> "Produit, lot ou avis"
                        GovernanceSection.CUMUL -> "Nom ou fonction"
                        else -> "Nom ou ville"
                    },query) { query=it }
                    if(query.isNotBlank()) ResultCount(listed.size,result.rows.size) { query="" }
                    if(listed.isEmpty() && result.rows.isNotEmpty()) WorkEmpty("Aucun dossier pour cette recherche.")
                }
                when(section) {
                    GovernanceSection.SETTINGS -> item { Settings(ops.profile.userId) }
                    GovernanceSection.ALERTS -> {
                        item { Text("Une date manquante ne signifie pas que le produit est en rupture.",style=MaterialTheme.typography.bodyMedium) }
                        if (!result.officesUnavailable) {
                            val missing = result.rows.filter { it.valueOfField("stock_updated_at").isBlank() }
                            val hidden = result.rows.filter { it.opt("actif") == false || it.opt("visible_recherche") == false }
                            item { Panel("Dates de stock manquantes · ${missing.size}") { missing.forEach { Text(it.field("nom")) } } }
                            item { Text("Inactives ou masquées · ${hidden.size}",style = MaterialTheme.typography.titleMedium) }
                            items(hidden) { office -> OfficeAlert(ops,office) }
                        }
                        if (!result.validityUnavailable) item {
                            Panel("Échéances à régulariser · ${result.related.size}") {
                                OutlinedButton({ contracts = true }) { Text("Ouvrir les validités") }
                                result.related.forEach { Text(it.field("promoteur_nom") + " · " + it.field("pharmacies_count") +
                                    " pharmacie(s) · " + if (it.valueOfField("statut") == "impaye") "paiement à vérifier" else "échéance dépassée") }
                            }
                        }
                    }
                    GovernanceSection.RECALLS -> {
                        item { RecallForm(ops,busy,submit) }
                        item { Text("Historique et accusés de réception", style = MaterialTheme.typography.titleMedium) }
                        val targets = result.related.groupBy { it.valueOfField("avis_id") }
                        items(listed,key={"recall-"+it.index}) { (_,notice) ->
                            val recipients = targets[notice.valueOfField("id")].orEmpty()
                            Panel(notice.field("produit_nom") + " · lot " + notice.field("numero_lot")) {
                                Text(notice.line("reference_avis","created_at","statut"))
                                Text(notice.field("motif"))
                                Text("Consigne · " + notice.field("consigne"))
                                var open by remember { mutableStateOf(false) }
                                TextButton({ open = !open }) { Text("Accusés · ${recipients.count { !it.isNull("accuse_at") }}/${recipients.size}") }
                                if (open) recipients.forEach {
                                    Text(it.nested("pharmacies").field("nom") + " · " + it.valueOfField("accuse_at").ifBlank { "En attente" })
                                }
                            }
                        }
                    }
                    GovernanceSection.AGREEMENTS -> {
                        item { TemplateForm(ops,result.related.firstOrNull(),busy,submit) }
                        items(listed,key={"agreement-"+it.index}) { (_,row) -> ReviewAgreement(ops,row,busy,submit) }
                    }
                    GovernanceSection.PARTNERS -> items(listed,key={"partner-"+it.index}) { (_,row) -> Partner(ops,row,busy,submit) }
                    GovernanceSection.CUMUL -> {
                        item { Text("Les accords des organisations ne remplacent pas les habilitations professionnelles.") }
                        val approvals = result.related.groupBy { it.valueOfField("request_id") }
                        items(listed,key={"request-"+it.index}) { (_,row) -> Cumul(ops,row,approvals[row.valueOfField("id")].orEmpty(),busy,submit) }
                    }
                }
                if (section !in listOf(GovernanceSection.ALERTS,GovernanceSection.SETTINGS) && result.rows.isEmpty())
                    item { Text(if (section == GovernanceSection.AGREEMENTS) "Aucune convention en attente." else "Aucun dossier accessible.") }
            }
        }
    }
}

@Composable
private fun Settings(user: String) {
    val prefs = LocalContext.current.getSharedPreferences("client_language",0)
    var language by remember(user) { mutableStateOf(if (prefs.getBoolean(user,false)) "en" else "fr") }
    Panel("Préférences sur cet appareil") {
        AppearanceButton(expanded = true)
        Text("Langue préférée")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            mapOf("fr" to "Français","en" to "English").forEach { (code,label) ->
                FilterChip(language == code, {
                    prefs.edit().putBoolean(user,code == "en").apply()
                    language = code
                }, { Text(label) })
            }
        }
        Text(if (language == "en") "Screens without an English translation stay in French."
             else "Les écrans sans traduction restent en français.")
    }
}

@Composable
private fun RecallForm(ops: NativeOperations, busy: Boolean, submit: GovernAction) {
    val fields = remember { mutableStateListOf("","","","","") }
    Panel("Nouvel avis réseau") {
        listOf("Produit" to 180,"Numéro de lot" to 120,"Référence officielle (facultative)" to 120,
            "Motif (5 caractères minimum)" to 500,"Consigne (5 caractères minimum)" to 500).forEachIndexed { i,(label,max) ->
            OutlinedTextField(fields[i], { fields[i] = it.take(max) }, Modifier.fillMaxWidth(), enabled = !busy, label = { Text(label) })
        }
        val args = runCatching { recallArgs(fields) }.getOrNull()
        Button({ submit {
            val id = ops.send("admin_avis_rappel_lot_diffuser",requireNotNull(args)).trim('"')
            check(isNaxaUuid(id))
            "Avis diffusé aux pharmacies actives."
        } }, enabled = !busy && args != null) { Text("Diffuser aux pharmacies actives") }
    }
}

@Composable
private fun TemplateForm(ops: NativeOperations, template: JSONObject?, busy: Boolean, submit: GovernAction) {
    var version by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    Panel("Modèle officiel de convention") {
        if (template != null) Text("Version publiée · " + template.line("version","title"))
        Text("Publiez uniquement un texte juridique validé par NAXA.")
        OutlinedTextField(version,{ version = it.take(80) },Modifier.fillMaxWidth(),enabled = !busy,label = { Text("Version") })
        OutlinedTextField(title,{ title = it.take(180) },Modifier.fillMaxWidth(),enabled = !busy,label = { Text("Titre") })
        OutlinedTextField(body,{ body = it },Modifier.fillMaxWidth(),enabled = !busy,minLines = 4,label = { Text("Texte intégral (100 caractères minimum)") })
        Button({ submit {
            val args = JSONObject().put("p_version",version.trim()).put("p_title",title.trim())
                .put("p_body",body.trim()).put("p_sha256",conventionHash(body))
            check(isNaxaUuid(ops.send("admin_publish_partner_independent_agreement_template",args).trim('"')))
            "Convention publiée."
        } }, enabled = !busy && version.trim().length >= 3 && title.trim().length >= 3 && body.trim().length >= 100) {
            Text("Publier cette version")
        }
    }
}

@Composable
private fun Decision(busy: Boolean, submit: GovernAction, canApprove: Boolean = true, decide: suspend (Boolean,String) -> String) {
    var reason by remember { mutableStateOf("") }
    OutlinedTextField(reason,{ reason = it.take(500) },Modifier.fillMaxWidth(),enabled = !busy,
        label = { Text("Motif du refus (5 caractères minimum)") })
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({ submit { decide(true,reason.trim()) } },enabled = !busy && canApprove) { Text("Approuver") }
        OutlinedButton({ submit { decide(false,reason.trim()) } },enabled = !busy && reason.trim().length >= 5) { Text("Refuser") }
    }
}

@Composable
private fun ReviewAgreement(ops: NativeOperations, row: JSONObject, busy: Boolean, submit: GovernAction) {
    Panel(row.nested("partners").line("name","city")) {
        Text(row.nested("profiles").line("first_name","last_name","username").ifBlank { row.field("professional_user_id") })
        Text("Acceptée · " + row.line("agreement_version","accepted_at"))
        val template = row.nested("template")
        val valid = template.valueOfField("body").isNotBlank() && template.field("version") == row.field("agreement_version") &&
            conventionHash(template.field("body")) == template.valueOfField("sha256")
        if (valid) {
            Text(template.field("title"))
            Text(template.field("body"))
            Text("Version du document vérifiée",style = MaterialTheme.typography.bodySmall)
        } else Text("Le texte accepté ou son empreinte est invérifiable.",color = MaterialTheme.colorScheme.error)
        Decision(busy,submit,valid) { approve,reason ->
            val id = row.getString("id")
            require(isNaxaUuid(id))
            ops.send("admin_review_partner_independent_agreement",JSONObject().put("p_agreement_id",id)
                .put("p_approve",approve).put("p_expires_at",JSONObject.NULL).put("p_reason",if (approve) JSONObject.NULL else reason))
            if (approve) "Convention activée." else "Convention refusée."
        }
    }
}

@Composable
private fun Cumul(ops: NativeOperations, row: JSONObject, approvals: List<JSONObject>, busy: Boolean, submit: GovernAction) {
    Panel(row.field("target_display_name")) {
        Text(when(row.field("direction")) {
            "PHARMACIE_VERS_SPD" -> "Pharmacie → Soins et prestations à domicile"
            "SPD_VERS_PHARMACIE" -> "Soins et prestations à domicile → Pharmacie"
            else -> row.field("direction")
        })
        Text(row.line("destination_role_code","created_at") + " · " + status(row.field("status")))
        Text(row.field("reason"))
        if (approvals.isEmpty()) Text("Aucune autorisation visible.")
        approvals.forEach { approval ->
            HorizontalDivider()
            Text(approval.line("organization_label","organization_type") + " · " + status(approval.field("status")))
            if (approval.optBoolean("is_admin_required")) Text("Arbitrage Admin requis")
            if (!approval.isNull("decision_reason")) Text(approval.field("decision_reason"))
            if (row.field("status") == "pending" && approval.optBoolean("actionable")) {
                Decision(busy,submit) { approve,reason ->
                    require(canDecideCumul(ops.profile,approval))
                    val args = JSONObject().put("p_approval_id",approval.getString("id"))
                        .put("p_decision",if (approve) "approve" else "reject").put("p_reason",reason.ifBlank { null } ?: JSONObject.NULL)
                    when(ops.send("naxa_decide_cumulative_activity",args).trim('"')) {
                        "cancelled" -> "Demande annulée après un changement d’autorité ou d’affectation."
                        "pending" -> "Accord enregistré. D’autres décisions sont attendues."
                        "approved" -> "Toutes les autorisations sont réunies."
                        "rejected" -> "Refus enregistré. Cumul bloqué."
                        else -> error("Décision non confirmée")
                    }
                }
            }
        }
    }
}

@Composable
private fun Partner(ops: NativeOperations, row: JSONObject, busy: Boolean, submit: GovernAction) {
    val id = row.valueOfField("partner_id")
    var open by remember { mutableStateOf(false) }
    var file by remember { mutableStateOf<JSONObject?>(null) }
    var failed by remember { mutableStateOf(false) }
    Panel(row.nested("partners").line("name","city").ifBlank { id }) {
        Text(row.field("universe_slug") + " · " + status(row.field("dossier_status")))
        OutlinedButton({ open = !open }) { Text(if (open) "Fermer" else "Ouvrir le dossier") }
        if (open) {
            LaunchedEffect(id) {
                failed = false
                file = null
                try { file = ops.partnerFile(id) }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { failed = true }
            }
            if (failed) Text("Dossier indisponible. Fermez et rouvrez pour réessayer.")
            else if (file == null) LinearProgressIndicator()
            else file?.let { dossier ->
                val partner = dossier.nested("partners")
                val owner = dossier.nested("profiles")
                Text(partner.line("name","partner_type","status"))
                Text(partner.line("address_private","neighborhood","city","phone_private","whatsapp"))
                Text("Tarif mensuel · " + dossier.field("monthly_fee_fcfa") + " FCFA")
                Text(dossier.line("architecture_code","created_at"))
                if (partner.field("partner_type") == "professionnel_domicile") {
                    Text("Position Admin · " + partner.field("latitude") + " / " + partner.field("longitude"))
                    Text("Position professionnelle prioritaire · " + partner.field("provider_latitude") + " / " + partner.field("provider_longitude"))
                    AdminPartnerPositionForm(
                        initialLatitude=partner.valueOfField("latitude"),
                        initialLongitude=partner.valueOfField("longitude"),
                        enabled=!busy
                    ) { latitude,longitude ->
                        submit {
                            ops.changeAdminPartnerPosition(id,latitude,longitude)
                            file=ops.partnerFile(id)
                            "Position de référence enregistrée."
                        }
                    }
                }
                Text("Promoteur · " + owner.line("first_name","last_name","username","phone","date_of_birth"))
                if(dossier.field("dossier_status")=="validated" && isNaxaUuid(id)) {
                    val ownerId=owner.valueOfField("id").takeIf{isNaxaUuid(it)}
                    NativeInvitationsPanel(ops,NativeInvitationScope("partner",id,"holder",ownerId))
                }
                Text("Pièces déclarées reçues",style = MaterialTheme.typography.titleSmall)
                val documents = dossier.nested("documents_received")
                listOf("kyc" to "KYC","piece_existence_legale" to "Existence légale","registre_commerce" to "Registre de commerce",
                    "niu" to "NIU","attestation_non_redevance" to "Attestation de non-redevance",
                    "plan_localisation" to "Plan de localisation","cni_promoteur" to "CNI du promoteur").forEach { (key,label) ->
                    Text(label + if (documents.opt(key) == true) " · reçue" else " · non déclarée")
                }
                if (dossier.field("dossier_status") == "pending") {
                    Text("Vérifiez les pièces avant activation du promoteur, du partenaire et de son association à l’univers.")
                    Button({ submit {
                        ops.send("admin_valider_dossier_partenaire",JSONObject().put("p_partner_id",id))
                        check(ops.partnerFile(id).field("dossier_status") == "validated")
                        "Dossier validé et partenaire activé."
                    } },enabled = !busy) { Text("Valider et activer le partenaire") }
                }
            }
        }
    }
}

@Composable
private fun OfficeAlert(ops: NativeOperations, office: JSONObject) {
    val id = office.valueOfField("id")
    var open by remember { mutableStateOf(false) }
    var record by remember { mutableStateOf<JSONObject?>(null) }
    var failed by remember { mutableStateOf(false) }
    Panel(office.field("nom")) {
        Text(listOfNotNull(
            "Inactive".takeIf { office.opt("actif") == false },
            "Masquée".takeIf { office.opt("visible_recherche") == false }
        ).joinToString(" · "))
        TextButton({ open = !open }) { Text(if (open) "Fermer" else "Ouvrir le dossier") }
        if (open) {
            LaunchedEffect(id) {
                failed = false
                record = null
                try {
                    require(isNaxaUuid(id))
                    record = ops.lookup("pharmacies","id,nom,ville,quartier,adresse,livraison_active,rayon_livraison_km,stock_updated_at",
                        "id" to "eq.$id").single().also { check(it.getString("id") == id) }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { failed = true }
            }
            if (failed) Text("Dossier indisponible. Fermez et rouvrez pour réessayer.")
            else if (record == null) LinearProgressIndicator()
            else record?.let {
                Text(it.line("adresse","quartier","ville"))
                Text("Dernière mise à jour du stock · " + it.field("stock_updated_at"))
                Text(when (it.opt("livraison_active")) {
                    true -> "Livraison · " + it.field("rayon_livraison_km") + " km"
                    false -> "Livraison désactivée"
                    else -> "Livraison non renseignée"
                })
            }
        }
    }
}

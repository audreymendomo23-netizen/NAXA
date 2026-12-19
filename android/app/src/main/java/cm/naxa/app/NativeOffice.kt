package cm.naxa.app
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.*

internal enum class OfficeSection(val title:String, vararg val roles:String) {
    REFERENCES("Référentiels et commandes","comptable"),
    REPORTS("Rapports et exports","comptable"),
    RECONCILIATION("Trésorerie et rapprochements","comptable"),
    INSURERS("Créances et bordereaux","comptable"),
    RIGHTS("Droits comptables","promoteur"),
    TILLS("Privilèges de caisse","promoteur","responsable"),
    PAYMENT("Règlement de l’abonnement","promoteur"),
    MERCHANT("Paiements marchands","pharmacie","responsable","promoteur");

    fun allows(profile:NaxaProfile) = profile.activeWorkspace=="pharmacy" &&
        profile.effectiveRole in roles && (this!=PAYMENT || profile.role=="promoteur")
}

private data class OfficeLine(val text:String, val action:String?=null, val insurerId:String="", val insurerName:String="", val coverage:java.math.BigDecimal?=null, val executeAction:suspend ()->Unit={})

private suspend fun NativeOperations.verifyOffice(section:OfficeSection) {
    require(section.allows(profile) && isNaxaUuid(profile.userId))
    check(send("naxa_business_function",JSONObject()).trim('"')==profile.effectiveRole)
    val me=lookup("profiles","actif,pharmacie_id","id" to "eq.${profile.userId}").single()
    check(me.opt("actif")==true)
    if (profile.effectiveRole=="comptable") {
        check(send("naxa_active_role_pharmacy",JSONObject()).trim('"')==scopeId())
        check(send("compta_scope_autorise",JSONObject().put("p_pharmacie",scopeId()))=="true")
        if(section==OfficeSection.RECONCILIATION || section==OfficeSection.INSURERS) {
            val site=lookup("pharmacies","id,actif","id" to "eq.${scopeId()}").single()
            check(site.optString("id")==scopeId() && site.opt("actif")==true)
        }
    }
    if (profile.effectiveRole in setOf("responsable","pharmacie")) check(me.optString("pharmacie_id")==scopeId())
}

private suspend fun NativeOperations.rights():List<OfficeLine> =
    JSONArray(send("compta_promoteur_lister_comptables",JSONObject().put("p_pharmacie",JSONObject.NULL))).marketRecords().map { row ->
        val allow=!row.getBoolean("ecriture_autorisee")
        val text=row.getString("pharmacie_nom")+" · "+row.valueOfField("nom").ifBlank { row.valueOfField("username") }+
            if (allow) " · Lecture seule" else " · Écriture autorisée"
        OfficeLine(text,when {
            !allow -> "Retirer l’écriture et conserver la lecture"
            row.opt("compte_actif")==true -> "Autoriser l’écriture"
            else -> null
        }) {
            val args=JSONObject().put("p_pharmacie",row.getString("pharmacie_id"))
                .put("p_comptable",row.getString("comptable_id")).put("p_autorise",allow)
            val result=JSONObject(send("compta_promoteur_configurer_ecriture",args))
            check(result.opt("lecture_conservee")==true && result.opt("ecriture_autorisee")==allow)
        }
    }

internal fun activeOfficeAssignment(row:JSONObject, now:Instant) = runCatching {
    !Instant.parse(row.getString("commence_at")).isAfter(now) &&
        (row.isNull("expire_at") || Instant.parse(row.getString("expire_at")).isAfter(now))
}.getOrDefault(false)

private suspend fun NativeOperations.tills():List<OfficeLine> {
    val pharmacy=scopeId()
    val scope="pharmacie_id" to "eq.$pharmacy"
    suspend fun authorize(code:String,target:String?) {
        check(send("naxa_can",JSONObject().put("p_privilege",code).put("p_target",target?:JSONObject.NULL)
            .put("p_pharmacie",pharmacy))=="true")
    }
    suspend fun permitted(code:String,target:String):Boolean = try {
        authorize(code,target)
        true
    } catch(e:CancellationException) { throw e }
    catch(_:Exception) { false }
    if (profile.effectiveRole=="responsable") authorize("VIEW_PRIVILEGES",null)
    else check(lookup("promoteur_pharmacies","pharmacie_id",scope,"promoteur_id" to "eq.${profile.userId}","actif" to "eq.true").size==1)
    val name=lookup("pharmacies","nom","id" to "eq.$pharmacy","actif" to "eq.true","visible_recherche" to "eq.true").single().getString("nom")
    val arch=lookup("pharmacie_architectures","architecture_code",scope,"active" to "eq.true").single().getString("architecture_code")
    val allowed=lookup("naxa_architecture_privileges","privilege_code","architecture_code" to "eq.$arch","role_key" to "eq.caisse")
        .map { it.getString("privilege_code") }.toSet()
    val catalog=lookup("naxa_privileges","code,libelle","active" to "eq.true","delegable" to "eq.true","governance" to "eq.false",
        "governance_only" to "not.is.true","niveau_min" to "lte.3","niveau_max" to "gte.3").associate { it.getString("code") to it.getString("libelle") }
    val staff=lookup("naxa_professional_assignments","profile_id,commence_at,expire_at",scope,"role_code" to "eq.caisse","statut" to "eq.active")
        .filter { activeOfficeAssignment(it,Instant.now()) }.map { it.getString("profile_id") }.distinct()
    return staff.flatMap { id ->
        require(isNaxaUuid(id))
        val person=lookup("profiles","username,first_name,last_name","id" to "eq.$id","actif" to "eq.true").singleOrNull() ?: return@flatMap emptyList()
        val assigned=lookup("naxa_profile_privileges","privilege_code",scope,"profile_id" to "eq.$id","scope_type" to "eq.POSTE_CAISSE",
            "active" to "eq.true","revoked_at" to "is.null").map { it.getString("privilege_code") }.toSet()
        val label=listOf("first_name","last_name","username").joinToString(" ") { person.valueOfField(it) }.trim().ifBlank { id }
        val mayGrant=permitted("ASSIGN_PRIVILEGE",id)
        val mayRevoke=permitted("REVOKE_PRIVILEGE",id)
        (assigned+catalog.keys.intersect(allowed)).map { code ->
            val revoke=code in assigned
            val action=when {
                revoke && mayRevoke -> "Retirer le privilège"
                !revoke && mayGrant -> "Attribuer le privilège"
                else -> null
            }
            val state=if(revoke) "Attribué" else "Non attribué"
            OfficeLine("$name · $label\n${catalog[code]?:code} · $state",action) {
                require(code.matches(Regex("[A-Z][A-Z0-9_]{1,79}")))
                val assignment=lookup("naxa_professional_assignments","commence_at,expire_at",scope,
                    "profile_id" to "eq.$id","role_code" to "eq.caisse","statut" to "eq.active").single()
                check(activeOfficeAssignment(assignment,Instant.now()))
                authorize(if (revoke) "REVOKE_PRIVILEGE" else "ASSIGN_PRIVILEGE",id)
                send(if (revoke) "naxa_revoke_privilege" else "naxa_grant_privilege",JSONObject().put("p_target",id)
                    .put("p_privilege",code).put("p_pharmacie",pharmacy).put("p_scope","POSTE_CAISSE"))
                val grants=lookup("naxa_profile_privileges","privilege_code",scope,"profile_id" to "eq.$id",
                    "scope_type" to "eq.POSTE_CAISSE","privilege_code" to "eq.$code","active" to "eq.true","revoked_at" to "is.null")
                check(grants.isEmpty()==revoke)
            }
        }
    }
}

private suspend fun NativeOperations.references():List<OfficeLine> {
    val orders=lookup("commandes_fournisseurs","reference,statut,date_commande,date_reception,fournisseur_id",
        "pharmacie_id" to "eq.${scopeId()}","order" to "date_commande.desc","limit" to "100")
    val suppliers=lookup("fournisseurs","id,nom,actif","order" to "nom","limit" to "100")
        .filter { s -> s.optBoolean("actif") || orders.any { it.optString("fournisseur_id")==s.getString("id") } }.associateBy { it.getString("id") }
    val insurers=lookup("assureurs","nom,code","actif" to "eq.true","order" to "nom","limit" to "100")
    return orders.map { row ->
        val name=suppliers[row.optString("fournisseur_id")]?.valueOfField("nom")?:"Fournisseur non visible"
        OfficeLine("Commande "+row.valueOfField("reference")+" · $name\n"+row.valueOfField("statut")+" · "+row.valueOfField("date_commande")+
            "\nRéception · "+row.valueOfField("date_reception").ifBlank { "En attente" })
    }+suppliers.values.map { OfficeLine("Fournisseur · "+it.getString("nom")+if(it.getBoolean("actif")) " · Actif" else " · Inactif") }+
        insurers.map { OfficeLine("Assureur · "+it.getString("nom")+" · "+it.valueOfField("code")) }
}

internal fun officeDates(start:String,end:String):Pair<LocalDate,LocalDate>? = runCatching {
    val a=LocalDate.parse(start)
    val b=LocalDate.parse(end)
    require(a<=b && a.year in 1..9999 && b.year in 1..9999)
    a to b
}.getOrNull()

private suspend fun NativeOperations.reports(period:Pair<LocalDate,LocalDate>):List<OfficeLine> {
    val (a,b)=period
    val zone=ZoneId.of("Africa/Douala")
    val scope="pharmacie_id" to "eq.${scopeId()}"
    suspend fun source(table:String,columns:String,date:String,timed:Boolean):List<JSONObject> {
        val from=if(timed) a.atStartOfDay(zone).toInstant().toString() else a.toString()
        val until=if(timed) b.plusDays(1).atStartOfDay(zone).toInstant().toString() else b.plusDays(1).toString()
        val rows=mutableListOf<JSONObject>()
        while(rows.size<=5000) {
            val page=lookup(table,columns,scope,date to "gte.$from",date to "lt.$until","order" to "$date,id",
                "limit" to "500","offset" to rows.size.toString())
            if(page.isEmpty()) return rows
            rows.addAll(page)
        }
        error("Période trop longue")
    }
    val sales=source("ventes","total_net,statut","created_at",true).filter { it.optString("statut")=="payee" }
    val expenses=source("depenses","montant","date_depense",false)
    val movements=source("tresorerie_mouvements","montant","date_operation",true)
    val entries=source("compta_ecriture","id","date_ecriture",false)
    val summary=OfficeLine("$a au $b · Douala\nVentes payées · ${sales.sumOf { it.getLong("total_net") }} FCFA\n"+
        "Dépenses · ${expenses.sumOf { it.getLong("montant") }} FCFA\nTrésorerie · ${movements.sumOf { it.getLong("montant") }} FCFA\nÉcritures · ${entries.size}")
    val scheduled=lookup("rapports","periode,du,au,texte","scope_type" to "eq.PHARMACIE","scope_pharmacie_id" to scope.second,
        "contenu->compta_naxa" to "not.is.null","order" to "created_at.desc","limit" to "12")
    val history=lookup("compta_audit","horodatage,objet_type,resultat,objet_id",scope,"action" to "eq.export_generation","order" to "horodatage.desc","limit" to "50")
    return listOf(summary)+scheduled.map { OfficeLine("Rapport · "+it.valueOfField("du")+" au "+it.valueOfField("au")+"\n"+it.valueOfField("texte")) }+
        history.map { OfficeLine("Export · "+it.valueOfField("horodatage")+"\n"+it.valueOfField("objet_id")+" · "+it.valueOfField("resultat")) }
}

private suspend fun NativeOperations.merchantSales():List<OfficeLine> =
    lookup("ventes","numero_vente,total_net,mode_paiement,created_at","pharmacie_id" to "eq.${scopeId()}",
        "statut" to "eq.payee","order" to "created_at.desc","limit" to "100").map {
        OfficeLine(it.valueOfField("numero_vente")+" · "+it.valueOfField("mode_paiement")+" · "+
            it.getLong("total_net")+" FCFA\n"+it.valueOfField("created_at"))
    }

@Composable
internal fun OfficePage(ops:NativeOperations,back:()->Unit,initial:String = "") {
    val sections=OfficeSection.entries.filter { it.allows(ops.profile) }
    var selected by remember(ops,initial) { mutableStateOf(sections.firstOrNull { it.name == initial }) }
    val section=selected
    if(section==null) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
            TextButton(onClick=back) { Text("Retour") }
            Text("Gestion de l’officine",style=MaterialTheme.typography.titleLarge)
            if(sections.isEmpty()) Text("Aucune rubrique accessible à ce poste.")
            FinanceActions(sections.map { item -> item.title to when(item) {
                OfficeSection.REFERENCES -> Icons.Rounded.Inventory
                OfficeSection.REPORTS -> Icons.Rounded.BarChart
                OfficeSection.RECONCILIATION -> Icons.Rounded.BarChart
                OfficeSection.INSURERS -> Icons.Rounded.Receipt
                OfficeSection.RIGHTS -> Icons.Rounded.Lock
                OfficeSection.TILLS -> Icons.Rounded.PointOfSale
                OfficeSection.PAYMENT -> Icons.Rounded.Receipt
                OfficeSection.MERCHANT -> Icons.Rounded.Payments
            } }) { index -> selected=sections[index] }
        }
        return
    }
    key(ops,section) {
        val today=LocalDate.now(ZoneId.of("Africa/Douala"))
        var start by remember { mutableStateOf(today.withDayOfMonth(1).toString()) }
        var end by remember { mutableStateOf(today.toString()) }
        var period by remember { mutableStateOf(requireNotNull(officeDates(start,end))) }
        var insurer by remember { mutableStateOf("") }
        var version by remember { mutableIntStateOf(0) }
        var lines by remember(version,period) { mutableStateOf<List<OfficeLine>?>(null) }
        var error by remember(version,period) { mutableStateOf(false) }
        var busy by remember { mutableStateOf(false) }
        var notice by remember { mutableStateOf("") }
        var pending by remember { mutableStateOf<OfficeLine?>(null) }
        val scope=rememberCoroutineScope()
        LaunchedEffect(version,period) {
            try {
                ops.verifyOffice(section)
                lines=when(section) {
                    OfficeSection.RECONCILIATION -> ops.reconciliation(period)
                    OfficeSection.INSURERS -> ops.insurerPreview()
                    OfficeSection.RIGHTS -> ops.rights()
                    OfficeSection.TILLS -> ops.tills()
                    OfficeSection.REFERENCES -> ops.references()
                    OfficeSection.REPORTS -> ops.reports(period)
                    OfficeSection.MERCHANT -> ops.merchantSales()
                    OfficeSection.PAYMENT -> emptyList()
                }
            } catch(e:CancellationException) { throw e }
            catch(_:Exception) { error=true }
        }
        androidx.activity.compose.BackHandler { if(!busy) selected=null }
        LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            item {
                TextButton(enabled=!busy,onClick={ selected=null }) { Text("Retour aux rubriques") }
                Text(section.title,style=MaterialTheme.typography.titleLarge)
                if(section==OfficeSection.REPORTS || section==OfficeSection.RECONCILIATION) {
                    OutlinedTextField(start,{ start=it.take(10) },label={ Text("Du · AAAA-MM-JJ") })
                    OutlinedTextField(end,{ end=it.take(10) },label={ Text("Au · AAAA-MM-JJ") })
                    val dates=officeDates(start,end)
                    Button(enabled=dates!=null,onClick={ period=requireNotNull(dates); version++ }) { Text("Calculer") }
                    if(dates==null) Text("Vérifiez les dates et leur ordre.")
                    if(section==OfficeSection.REPORTS) AccountingExportPanel(ops,dates)
                }
                if(section==OfficeSection.MERCHANT) Text("100 dernières ventes réglées. La configuration des destinations marchandes est réservée au service Web.")
                if(section==OfficeSection.INSURERS && lines!=null) {
                    var expanded by remember { mutableStateOf(false) }
                    val choices=lines.orEmpty().filter { it.insurerId.isNotEmpty() }.distinctBy { it.insurerId }.sortedBy { it.insurerName }
                    Box {
                        OutlinedButton(onClick={expanded=true}) {
                            Text(choices.firstOrNull { it.insurerId==insurer }?.insurerName ?: "Tous les assureurs")
                        }
                        DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
                            DropdownMenuItem(text={Text("Tous les assureurs")},onClick={insurer="";expanded=false})
                            choices.forEach { option -> DropdownMenuItem(text={Text(option.insurerName)},onClick={insurer=option.insurerId;expanded=false}) }
                        }
                    }
                    val shown=lines.orEmpty().filter { it.coverage!=null && (insurer.isBlank() || it.insurerId==insurer) }
                    Text("${shown.size} dossier(s) affiché(s) · ${shown.sumOf { requireNotNull(it.coverage) }.toPlainString()} FCFA pris en charge")
                }
                if(notice.isNotEmpty()) Text(notice)
                if(error) Text("Accès ou données indisponibles. Vérifiez le poste et l’officine active."+
                    if(section==OfficeSection.REPORTS) " Réduisez la période si elle dépasse 5 000 lignes par source." else "")
                if(!error && lines==null || busy) LinearProgressIndicator()
                if(error || section!=OfficeSection.PAYMENT) TextButton(enabled=!busy,onClick={ version++; notice="" }) { Text("Actualiser") }
            }
            if(lines!=null && section==OfficeSection.PAYMENT) item { OfficePayment(ops) }
            else if(lines?.isEmpty()==true) item { Text("Aucune donnée visible.") }
            items(lines.orEmpty().filter { section!=OfficeSection.INSURERS || it.coverage==null || insurer.isBlank() || it.insurerId==insurer }) { line ->
                Column(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(vertical=10.dp)) {
                        Text(line.text)
                        line.action?.let { title -> TextButton(enabled=!busy,onClick={ pending=line }) { Text(title) } }
                    }
                    HorizontalDivider()
                }
            }
        }
        pending?.let { line ->
            AlertDialog(onDismissRequest={pending=null},title={Text(line.action.orEmpty())},text={Text(line.text)},
                dismissButton={ TextButton(onClick={pending=null}) { Text("Annuler") } },
                confirmButton={ Button(onClick={
                    pending=null; busy=true
                    scope.launch {
                        try {
                            ops.verifyOffice(section)
                            line.executeAction()
                            notice="Modification enregistrée."
                        } catch(e:CancellationException) { throw e }
                        catch(_:Exception) { notice="Modification non confirmée. Vérifiez vos droits et l’état du poste." }
                        finally { busy=false; version++ }
                    }
                }) { Text("Confirmer") } })
        }
    }
}

internal fun JSONObject.officeAmount(key:String) =
    if(isNull(key)) java.math.BigDecimal.ZERO else get(key).toString().toBigDecimal()

internal fun officeRowsBelongToSite(site:String, rows:List<JSONObject>) = rows.all { it.optString("pharmacie_id")==site }

internal fun officeSampleIncomplete(vararg sizes:Int)=sizes.any { it>=200 }

internal fun officeSaleLinked(type:String?, source:String?, actualSaleIds:Set<String>) =
    type=="vente" && !source.isNullOrBlank() && source in actualSaleIds

private suspend fun NativeOperations.reconciliation(period:Pair<LocalDate,LocalDate>):List<OfficeLine> {
    val (start,end)=period
    val zone=ZoneId.of("Africa/Douala")
    val from=start.atStartOfDay(zone).toInstant()
    val until=end.plusDays(1).atStartOfDay(zone).toInstant()
    val site=scopeId()
    suspend fun rows(table:String, columns:String, time:String, vararg extras:Pair<String,String>) =
        lookup(table,"id,pharmacie_id,$columns","pharmacie_id" to "eq.$site",time to "gte.$from",time to "lt.$until",
            "order" to "$time.desc,id","limit" to "201",*extras).also { check(officeRowsBelongToSite(site,it)) }
    val movementSource=rows("tresorerie_mouvements","source_type,source_id,montant,libelle,nature,date_operation","date_operation")
    val saleSource=rows("ventes","numero_vente,total_net,mode_paiement,paid_at","paid_at","statut" to "eq.payee")
    val movements=movementSource.take(200)
    val sales=saleSource.take(200)
    val ids=sales.map { it.getString("id") }.toSet()
    val linked=movements.filter { officeSaleLinked(it.optString("source_type"),it.optString("source_id"),ids) }
    val linkedIds=linked.map { it.getString("source_id") }.toSet()
    val unmatched=sales.filter { it.getString("id") !in linkedIds }
    val incomplete=officeSampleIncomplete(movementSource.size,saleSource.size)
    return listOf(OfficeLine("$start au $end · Douala\n${movements.size} mouvements · ${sales.size} ventes réglées affichées."),
        OfficeLine("${linked.size} mouvements liés · ${linked.sumOf { it.officeAmount("montant") }.toPlainString()} FCFA"),
        OfficeLine("${unmatched.size} ventes sans mouvement chargé · ${unmatched.sumOf { it.officeAmount("total_net") }.toPlainString()} FCFA"),
        OfficeLine(if(incomplete) "Aperçu potentiellement incomplet. Réduisez la période. Aucun manque d’encaissement n’est déduit." else "Les liens sont établis uniquement à partir des références de vente. Aucun manque d’encaissement n’est déduit.")) +
        movements.map { OfficeLine("${it.optString("libelle")} · ${it.officeAmount("montant").toPlainString()} FCFA") } +
        unmatched.map { OfficeLine("Vente sans lien chargé · ${it.optString("numero_vente")} · ${it.officeAmount("total_net").toPlainString()} FCFA") }
}

private suspend fun NativeOperations.insurerPreview():List<OfficeLine> {
    val site=scopeId()
    val source=lookup("dossiers_assurance","id,pharmacie_id,couverture_id,statut,montant_total,montant_prise_en_charge,montant_client",
        "pharmacie_id" to "eq.$site","order" to "created_at.desc,id","limit" to "201")
    check(officeRowsBelongToSite(site,source))
    val rows=source.take(200)
    suspend fun related(table:String, columns:String, ids:List<String>):List<JSONObject> =
        if(ids.isEmpty()) emptyList() else {
            check(ids.all { isNaxaUuid(it) })
            lookup(table,columns,"id" to ("in.("+ids.joinToString(",")+")"))
                .also { check(it.all { row -> row.optString("id") in ids }) }
        }
    val links=related("couvertures_assurance","id,assureur_id",rows.map { it.optString("couverture_id") }.filter { isNaxaUuid(it) }.distinct())
        .associate { it.getString("id") to it.optString("assureur_id") }
    val names=related("assureurs","id,nom",links.values.filter { isNaxaUuid(it) }.distinct())
        .associate { it.getString("id") to it.getString("nom") }
    val incomplete=officeSampleIncomplete(source.size) || rows.any { links[it.optString("couverture_id")].orEmpty() !in names }
    return listOf(OfficeLine(if(incomplete) "Aperçu incomplet : certains dossiers ou assureurs ne sont pas disponibles. Aucun bordereau n’est enregistré." else "Consultation uniquement. Aucun bordereau n’est enregistré.")) + rows.map {
        val insurerId=links[it.optString("couverture_id")].orEmpty()
        val name=names[insurerId] ?: "Assureur non disponible"
        val amount=it.officeAmount("montant_prise_en_charge")
        OfficeLine("$name · ${it.optString("statut")}\nPrise en charge : ${amount.toPlainString()} FCFA\nMontant total : ${it.officeAmount("montant_total").toPlainString()} FCFA · Part client : ${it.officeAmount("montant_client").toPlainString()} FCFA",
            insurerId=if(insurerId in names) insurerId else "",insurerName=name,coverage=amount)
    }
}

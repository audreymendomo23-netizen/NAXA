package cm.naxa.app

import org.json.JSONObject
import java.security.MessageDigest

internal enum class GovernanceSection(val title: String) {
    ALERTS("Alertes réseau"), RECALLS("Rappels de lots"), AGREEMENTS("Conventions indépendantes"),
    PARTNERS("Dossiers des partenaires"), CUMUL("Demandes de cumul professionnel"), SETTINGS("Configuration")
}

internal data class GovernanceData(
    val rows: List<JSONObject> = emptyList(),
    val related: List<JSONObject> = emptyList(),
    val officesUnavailable: Boolean = false,
    val validityUnavailable: Boolean = false
)

private val demoName = Regex("""(^|[^\p{L}\p{N}])(démo|demo|test|mock|exemple|fictif)(?=$|[^\p{L}\p{N}])""", RegexOption.IGNORE_CASE)

internal fun isOperationalOffice(row: JSONObject): Boolean =
    if (row.isNull("est_demo")) !demoName.containsMatchIn(row.valueOfField("nom"))
    else row.opt("est_demo") == false

internal fun conventionHash(text: String): String =
    MessageDigest.getInstance("SHA-256").digest(text.trim().toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

internal fun canDecideCumul(profile: NaxaProfile, approval: JSONObject): Boolean {
    if (approval.valueOfField("status") != "pending" || !isNaxaUuid(approval.valueOfField("id"))) return false
    if (NaxaNativeRole.supportsAdminWorkspace(profile.effectiveRole, profile.activeWorkspace))
        return approval.opt("is_admin_required") == true
    if (approval.opt("is_admin_required") != false || approval.valueOfField("approver_id") != profile.userId) return false
    return when (approval.valueOfField("organization_type")) {
        "pharmacie" -> profile.effectiveRole == "promoteur" && profile.activeWorkspace == "pharmacy"
        "spd" -> profile.effectiveRole == "prestations" && profile.activeWorkspace == "partner" &&
            !profile.activePartnerId.isNullOrBlank() && profile.activePartnerId == approval.valueOfField("organization_id")
        else -> false
    }
}

internal fun recallArgs(values: List<String>): JSONObject {
    val (product, lot, reference, reason, instruction) = values.map { it.trim() }
    require(product.length in 2..180 && lot.length in 1..120 && reference.length <= 120 &&
        reason.length in 5..500 && instruction.length in 5..500)
    return JSONObject().put("p_produit_nom",product).put("p_numero_lot",lot)
        .put("p_reference_avis",reference.ifEmpty { null } ?: JSONObject.NULL)
        .put("p_motif",reason).put("p_consigne",instruction)
}

private suspend fun NativeOperations.governanceRows(
    table: String, columns: String, order: String, vararg filters: Pair<String, String>
): List<JSONObject> {
    val result = mutableListOf<JSONObject>()
    do {
        val page = lookup(table, columns, *filters, "order" to order, "limit" to "500", "offset" to result.size.toString())
        result.addAll(page)
    } while (page.size == 500)
    return result
}

internal suspend fun NativeOperations.governanceData(section: GovernanceSection): GovernanceData {
    if (section == GovernanceSection.SETTINGS) return GovernanceData()
    val admin = NaxaNativeRole.supportsAdminWorkspace(profile.effectiveRole, profile.activeWorkspace)
    require(admin || section == GovernanceSection.CUMUL)
    require(isNaxaUuid(profile.userId))
    val account = lookup("profiles","id,actif,role","id" to "eq."+profile.userId).single()
    check(account.getString("id") == profile.userId && account.opt("actif") == true)
    val role = send("naxa_business_function",JSONObject()).trim('"')
    if (admin) check(role == "admin")
    return when(section) {
        GovernanceSection.ALERTS -> {
            var officesUnavailable = false
            var validityUnavailable = false
            val offices = try {
                governanceRows("pharmacies","id,nom,stock_updated_at,actif,visible_recherche,est_demo","nom,id")
                    .filter(::isOperationalOffice)
            } catch (_: java.io.IOException) { officesUnavailable = true; emptyList() }
            val overdue = try {
                org.json.JSONArray(send("validites_promoteurs_admin", JSONObject())).marketRecords()
                    .filter { it.valueOfField("statut") == "impaye" || it.optInt("jours_restants") < 0 }
            } catch (_: java.io.IOException) { validityUnavailable = true; emptyList() }
            GovernanceData(offices, overdue, officesUnavailable, validityUnavailable)
        }
        GovernanceSection.RECALLS -> {
            check(account.getString("role") == "admin")
            val notices = lookup("avis_rappels_lots_reseau","id,produit_nom,numero_lot,reference_avis,motif,consigne,statut,created_at",
                "order" to "created_at.desc","limit" to "100")
            val ids = notices.map { it.getString("id").also { id -> require(isNaxaUuid(id)) } }
            val recipients = ids.chunked(40).flatMap { batch ->
                governanceRows("avis_rappels_lots_destinataires","avis_id,pharmacie_id,accuse_at,pharmacies(nom)",
                    "avis_id,pharmacie_id","avis_id" to batch.joinToString(",", "in.(", ")"))
            }
            GovernanceData(notices,recipients)
        }
        GovernanceSection.AGREEMENTS -> GovernanceData(
            lookup("partner_independent_agreements","id,partner_id,professional_user_id,agreement_version,accepted_at," +
                "partners!partner_independent_agreements_partner_id_fkey(name,city)," +
                "profiles!partner_independent_agreements_professional_user_id_fkey(username,first_name,last_name)," +
                "template:partner_independent_agreement_templates!partner_independent_agreements_template_id_fkey(version,title,body,sha256)",
                "status" to "eq.pending_review","order" to "accepted_at.asc","limit" to "200"),
            lookup("partner_independent_agreement_templates","id,version,title,body,sha256",
                "partner_type" to "eq.professionnel_domicile","status" to "eq.published","limit" to "1")
        )
        GovernanceSection.PARTNERS -> GovernanceData(governanceRows("admin_partner_dossiers",
            "partner_id,universe_slug,dossier_status,created_at,partners(name,city)","created_at.desc,partner_id"))
        GovernanceSection.CUMUL -> {
            val partner = if (role == "prestations") send("naxa_active_role_partner",JSONObject()).trim('"') else null
            val requests = lookup("naxa_cumulative_activity_requests",
                "id,direction,destination_role_code,reason,target_display_name,status,created_at",
                "order" to "created_at.desc","limit" to "100")
            val approvals = lookup("naxa_cumulative_activity_approvals",
                "id,request_id,approver_id,organization_type,organization_id,organization_label,is_admin_required,status,decision_reason,created_at",
                "order" to "created_at.desc","limit" to "200")
            approvals.forEach { it.put("actionable",role == profile.effectiveRole &&
                (role != "prestations" || partner == profile.activePartnerId) && canDecideCumul(profile,it)) }
            GovernanceData(requests, approvals)
        }
        GovernanceSection.SETTINGS -> GovernanceData()
    }
}

internal suspend fun NativeOperations.partnerFile(id: String): JSONObject {
    require(NaxaNativeRole.supportsAdminWorkspace(profile.effectiveRole,profile.activeWorkspace) && isNaxaUuid(id))
    return lookup("admin_partner_dossiers",
        "partner_id,universe_slug,monthly_fee_fcfa,architecture_code,documents_received,dossier_status,created_at," +
            "partners!inner(name,partner_type,city,neighborhood,address_private,phone_private,whatsapp,latitude,longitude,provider_latitude,provider_longitude,status)," +
            "profiles!inner(id,username,first_name,last_name,phone,date_of_birth)", "partner_id" to "eq.$id")
        .single().also { check(it.getString("partner_id") == id) }
}

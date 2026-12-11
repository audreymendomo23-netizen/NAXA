package cm.naxa.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** The server enforces RLS. Each read is also limited to the selected workspace. */
internal class NativeOperations(private val auth: AuthRepository, val profile: NaxaProfile) {
    private val http = OkHttpClient.Builder().callTimeout(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false).build()

    fun scopeId(): String {
        val id = when (profile.activeWorkspace) {
            "pharmacy" -> profile.activePharmacyId
            "medical_exams" -> profile.activeCenterId
            "partner" -> profile.activePartnerId
            "client" -> profile.userId
            else -> null
        }
        return id?.takeIf { isNaxaUuid(it) }
            ?: throw IOException("Sélectionnez un établissement actif avant de continuer.")
    }

    private suspend fun execute(builder: Request.Builder): String = withContext(Dispatchers.IO) {
        val request = builder.header("apikey", BuildConfig.SUPABASE_ANON_KEY)
            .header("Authorization", "Bearer " + auth.currentAccessToken()).build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException(when (response.code) {
                401 -> "Reconnectez-vous pour continuer."
                403 -> "Accès refusé pour ce poste."
                409 -> "Le dossier a changé. Actualisez avant de continuer."
                else -> "Opération refusée. Vérifiez les données et actualisez."
            })
            response.body?.string().orEmpty()
        }
    }

    suspend fun rename(first: String, last: String) {
        require(profile.activeWorkspace == "client" && profile.effectiveRole == "client")
        require(first.trim().length in 2..80 && last.trim().length in 2..80)
        val url = BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder().addPathSegments("rest/v1/profiles")
            .addQueryParameter("id", "eq." + scopeId()).addQueryParameter("select", "id,first_name,last_name").build()
        val fields = JSONObject().put("first_name", first.trim()).put("last_name", last.trim())
        val response = execute(Request.Builder().url(url).header("Prefer", "return=representation")
            .patch(fields.toString().toRequestBody("application/json".toMediaType())))
        val result = JSONArray(response).getJSONObject(0)
        check(result.getString("id") == scopeId() && result.getString("first_name") == first.trim() && result.getString("last_name") == last.trim())
    }

    suspend fun offices(): List<JSONObject> {
        require(profile.activeWorkspace == "pharmacy" && profile.effectiveRole == "promoteur")
        val result = JSONArray(send("my_pharmacies", JSONObject()))
        val ids = List(result.length()) { result.getString(it) }.filter { isNaxaUuid(it) }.distinct()
        return ids.chunked(40).flatMap { group ->
            val url = BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder().addPathSegments("rest/v1/pharmacies")
                .addQueryParameter("select", "id,nom,ville,quartier,actif")
                .addQueryParameter("id", "in(" + group.joinToString(",") + ")").build()
            val rows = JSONArray(execute(Request.Builder().url(url)))
            List(rows.length()) { rows.getJSONObject(it) }.filter { it.getString("id") in group }
        }.sortedBy { it.optString("nom") }
    }

    suspend fun stockAction(name: String, data: JSONObject) {
        require(profile.activeWorkspace == "pharmacy" && profile.effectiveRole in setOf("gestionnaire_stock", "magasinier"))
        require(name in setOf("stock_lot_emplacement_modifier", "stock_lot_blocage_modifier",
            "gestionnaire_stock_inventaire_demarrer", "gestionnaire_stock_inventaire_compter",
            "inventaire_cloturer", "gestionnaire_stock_reservation_confirmer", "gestionnaire_stock_commande_preparation"))
        val result = send(name, data)
        if (name == "gestionnaire_stock_commande_preparation") check(result == "true")
    }

    suspend fun inventoryLines(id: String, offset: Int): List<JSONObject> {
        require(isNaxaUuid(id) && profile.effectiveRole in setOf("gestionnaire_stock", "magasinier"))
        val url = BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder().addPathSegments("rest/v1/inventaire_lignes")
            .addQueryParameter("select", "id,quantite_theorique,quantite_comptee,ecart,produits(nom,dosage),stocks_lots(numero_lot),inventaires!inner(pharmacie_id)")
            .addQueryParameter("inventaires.pharmacie_id", "eq." + scopeId())
            .addQueryParameter("inventaire_id", "eq." + id).addQueryParameter("limit", "21")
            .addQueryParameter("offset", offset.toString()).addQueryParameter("order", "id.asc").build()
        val rows = JSONArray(execute(Request.Builder().url(url)))
        return List(rows.length()) { rows.getJSONObject(it) }
    }

    suspend fun appointment(row: JSONObject, status: String) {
        require(profile.activeWorkspace == "medical_exams" && profile.effectiveRole in setOf("directeur", "accueil"))
        require(status in setOf("confirmed", "cancelled", "completed"))
        send("transition_exam_appointment", JSONObject().put("p_appointment_id", row.getString("id")).put("p_next_status", status))
    }

    suspend fun read(source: Register, offset: Int): List<JSONObject> {
        val url = BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder()
            .addPathSegments("rest/v1/" + source.table)
            .addQueryParameter("select", source.columns)
            .addQueryParameter("order", source.order)
            .addQueryParameter("offset", offset.toString())
            .addQueryParameter("limit", "31")
        val column = when (profile.activeWorkspace) {
            "admin" -> {
                require(profile.effectiveRole == "admin")
                null
            }
            "pharmacy" -> if (source == Register.OFFICE) "id" else "pharmacie_id"
            "medical_exams" -> "center_id"
            "partner" -> if (source == Register.PARTNER) "id" else "partner_id"
            "client" -> when (source) {
                Register.PROFILE -> "id"
                Register.FAVORITES, Register.REMINDERS -> "user_id"
                Register.APPOINTMENTS, Register.SCRIPTS, Register.RESULTS -> "client_id"
                else -> error("Rubrique indisponible")
            }
            else -> error("Espace inconnu")
        }
        if (column != null) url.addQueryParameter(column, "eq." + scopeId())
        if (source == Register.TILLS) url.addQueryParameter("actif", "eq.true")
        if (source == Register.PICKUPS) url.addQueryParameter("mode", "eq.reservation")
        if (source == Register.SCRIPTS) url.addQueryParameter("source", "eq.client")
        val array = JSONArray(execute(Request.Builder().url(url.build())))
        return List(array.length()) { array.getJSONObject(it) }
    }

    suspend fun counterState(till: String): CounterState {
        require(profile.effectiveRole == "caisse" && isNaxaUuid(till))
        suspend fun lookup(table: String, columns: String, vararg filters: Pair<String, String>): JSONObject? {
            val url = BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder().addPathSegments("rest/v1/" + table)
                .addQueryParameter("select", columns).addQueryParameter("limit", "2")
            filters.forEach { (column, value) -> url.addQueryParameter(column, "eq." + value) }
            val rows = JSONArray(execute(Request.Builder().url(url.build())))
            check(rows.length() <= 1)
            return rows.optJSONObject(0)
        }
        check(lookup("caisses", "id", "id" to till, "pharmacie_id" to scopeId(), "actif" to "true") != null)
        val session = lookup("caisses_sessions", "id,ouvert_par,fond_initial", "caisse_id" to till,
            "statut" to "ouverte") ?: return CounterState(null, null)
        check(session.getString("ouvert_par") == profile.userId)
        val draft = lookup("ventes", "id,client_id,total_net,vente_lignes(produit_id,quantite,total_ligne,produits(nom,dosage))",
            "pharmacie_id" to scopeId(), "caisse_session_id" to session.getString("id"),
            "created_by" to profile.userId, "statut" to "brouillon")
        return CounterState(session, draft)
    }

    suspend fun counterCall(name: String, args: JSONObject): String {
        require(profile.effectiveRole == "caisse" && profile.activeWorkspace == "pharmacy")
        require(name in setOf("caisse_ouvrir", "caisse_cloturer", "vente_creer", "caisse_rechercher_produit",
            "vente_ajouter_produit", "vente_produit_retirer", "vente_brouillon_abandonner", "vente_encaisser_finaliser", "vente_ticket"))
        return send(name, args)
    }

    suspend fun report(days: Int): JSONObject {
        require(profile.activeWorkspace == "admin" && profile.effectiveRole == "admin" && days in setOf(7, 30, 90))
        return JSONObject(send("stats_pilotage_scope", JSONObject().put("p_jours", days)))
    }

    suspend fun contracts(): JSONArray {
        require(profile.activeWorkspace == "admin" && profile.effectiveRole == "admin")
        return JSONArray(send("validites_promoteurs_admin", JSONObject()))
    }

    suspend fun team(action: String, data: JSONObject = JSONObject()): String {
        require(profile.activeWorkspace == "medical_exams")
        require(action in setOf("exam_list_staff_invites", "exam_create_staff_invite", "exam_revoke_staff_invite", "exam_get_staff_invite_token"))
        return send(action, data.put("p_center_id", scopeId()))
    }

    private suspend fun send(name: String, args: JSONObject): String {
        val result = execute(Request.Builder().url(BuildConfig.SUPABASE_URL.trimEnd('/') + "/rest/v1/rpc/" + name)
            .post(args.toString().toRequestBody("application/json; charset=utf-8".toMediaType())))
        if (result == "false" || (result.startsWith("{") && JSONObject(result).optBoolean("ok", true).not())) {
            throw IOException("Opération non confirmée. Actualisez le dossier.")
        }
        return result
    }

    suspend fun recordConsultation(patient: String, reason: String, observations: String, conclusion: String, advice: String) {
        require(profile.effectiveRole == "pharmacien" && patient.isNotBlank() && reason.isNotBlank())
        send("pharmacien_creer_consultation", JSONObject().put("p_pharmacie", scopeId())
            .put("p_patient_nom", patient.trim()).put("p_motif", reason.trim()).put("p_client_id", JSONObject.NULL)
            .put("p_observations", observations).put("p_conclusion", conclusion).put("p_recommandations", advice))
    }

    suspend fun requestDetails(row: JSONObject, reason: String) {
        require(profile.effectiveRole == "pharmacien" && reason.isNotBlank() && row.getString("statut") == "en_attente")
        send("pharmacien_demander_complement", JSONObject().put("p_prescription", row.getString("id"))
            .put("p_motif", reason.trim()))
    }

    suspend fun pickup(row: JSONObject) {
        require(profile.effectiveRole == "caisse" && row.canCollect())
        send("set_reservation_status", JSONObject().put("p_id", row.getString("id")).put("p_statut", "retiree"))
    }

    suspend fun delivery(active: Boolean, radius: Int) {
        require(profile.effectiveRole in setOf("pharmacie", "promoteur") && radius in 1..50)
        send("naxa_set_pharmacy_delivery_config", JSONObject().put("p_pharmacie", scopeId())
            .put("p_active", active).put("p_rayon_km", radius))
    }
}

internal fun JSONObject.canCollect() = optString("statut") == "payee" &&
    (optString("paiement_statut") == "effectue" || isNaxaUuid(optString("credit_request_id")))

internal enum class Register(val table: String, val columns: String, val order: String = "created_at.desc,id.desc") {
    PROFILE("profiles", "id,first_name,last_name,username,phone", "id"),
    FAVORITES("favoris_client", "id,nom,dosage,pharmacie,prix,saved_at", "saved_at.desc,id"),
    REMINDERS("naxa_favoris_rappels", "id,produit_nom,reminder_date,actif", "reminder_date.desc,id"),
    OFFICE("pharmacies", "id,nom,ville,quartier,livraison_active,rayon_livraison_km,actif"),
    TEAM("naxa_professional_assignments", "id,fonction,statut,commence_at,expire_at", "commence_at.desc,id.desc"),
    PLANS("abonnements", "id,formule,montant_mensuel,statut,debut,fin"),
    ORDERS("reservations", "id,code_paiement,total,statut,paiement_statut,mode,preparation_statut,created_at,reservation_items(quantite,produits(nom,dosage))"),
    PICKUPS("reservations", "id,code_paiement,total,statut,paiement_statut,credit_request_id,created_at,reservation_items(quantite,produits(nom,dosage))"),
    CREDIT("client_credit_requests", "id,montant,statut,created_at,decided_at"),
    SALES("ventes", "id,numero_vente,total_net,statut,mode_paiement,created_at"),
    COSTS("depenses", "id,libelle,montant,statut,date_depense", "date_depense.desc,id.desc"),
    TILLS("caisses", "id,nom,actif,created_at"),
    PAYMENTS("naxa_delivery_payment_intents", "id,canal,expected_amount,status,created_at"),
    CONSULTS("consultations_pharmaceutiques", "id,patient_nom,motif,created_at,observations,conclusion,recommandations"),
    SCRIPTS("prescriptions", "id,statut,motif_rejet,created_at"),
    LOTS("stocks_lots", "id,numero_lot,quantite,date_peremption,emplacement,bloque,produits(nom)", "date_peremption.asc,id.asc"),
    RECEIPTS("receptions_fournisseurs", "id,reference_reception,recu_at,commentaire"),
    COUNTS("inventaires", "id,reference,type,statut,started_at,closed_at"),
    APPOINTMENTS("exam_appointments", "id,item_name,ticket_code,price_fcfa,status,created_at"),
    SLOTS("exam_slots", "id,starts_at,ends_at,capacity,reserved_count,status", "starts_at.desc,id.desc"),
    EXAMS("exam_services", "id,name,category,price_fcfa,duration_minutes,status"),
    RESULTS("exam_results", "id,title,status", "id.desc"),
    STAFF("exam_staff_assignments", "id,role_key,is_active,assigned_at", "assigned_at.desc,id.desc"),
    JOURNAL("exam_journal_entries", "id,label,entry_number,entry_date", "entry_date.desc,id.desc"),
    PARTNER("partners", "id,name,partner_type,city,status"),
    SERVICES("partner_products", "id,name,brand,stock_quantity,price_fcfa,status", "name.asc,id.asc"),
    PARTNER_TEAM("partner_members", "user_id,member_role,created_at", "created_at.desc,user_id"),
    PARTNER_ORDERS("universe_reservations", "id,pickup_code,total_fcfa,status,payment_status,created_at"),
    MOVEMENTS("stock_movements", "id,movement_type,quantity_delta,reason,created_at"),
    PREPARATIONS("prescription_preparations", "prescription_id,statut,notes_preparation,updated_at", "updated_at.desc,prescription_id"),
    CASH_LOG("caisse_audit_events", "id,operation,entity_type,event_at", "event_at.desc,id.desc"),
    PURCHASES("commandes_fournisseurs", "id,reference,statut,date_commande,date_reception"),
    PROMOTERS("abonnements_promoteurs", "id,montant_mensuel,statut,debut,echeance"),
    DELIVERIES("naxa_delivery_missions", "id,statut,ready_at,accepted_at,picked_up_at,delivered_at", "ready_at.desc,id.desc"),
    AUDIT("audit_log", "id,action,entity_type,created_at")
}

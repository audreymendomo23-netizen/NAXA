package cm.naxa.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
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

internal class NativeMissingRpc : IOException("Contrat catalogue indisponible.")

/** The server enforces RLS. Each read is also limited to the selected workspace. */
internal class NativeOperations(internal val auth: AuthRepository, val profile: NaxaProfile) {
    private val http = OkHttpClient.Builder().callTimeout(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false).build()
    suspend fun acceptInvitation(invitation: StaffInvitation): NaxaProfile {
        checkPatient()
        require(isNaxaUuid(invitation.token))
        val response = JSONObject(send(if (invitation.center) "exam_accept_staff_invite" else "naxa_accept_livreur_invite",
            JSONObject().put("p_token",invitation.token)))
        check(response.opt("accepted")==true && (!invitation.center || isNaxaUuid(response.optString("center_id"))))
        return requireNotNull(auth.restoreSession())
    }

    suspend fun subscriptions(): List<JSONObject> {
        if (NaxaNativeRole.supportsAdminWorkspace(profile.effectiveRole,profile.activeWorkspace))
            return JSONArray(send("admin_lister_reglements_partenaires",JSONObject().put("p_status","pending"))).marketRecords()
        require(profile.activeWorkspace=="partner")
        val id=scopeId()
        require(lookup("partner_members","partner_id","user_id" to "eq."+profile.userId,
            "partner_id" to "eq.$id","member_role" to "eq.owner").single().getString("partner_id")==id)
        val record=JSONObject(send("partner_lire_abonnement",JSONObject().put("p_partner_id",id)))
        check(record.getString("partner_id")==id)
        return listOf(record)
    }

    suspend fun submitSubscription(amount: Long, channel: String, payer: String, reference: String, at: java.time.Instant) {
        require(profile.activeWorkspace=="partner" && payer.trim().length in 3..120 && reference.trim().length in 5..160)
        require(subscriptions().single().canSubmitFee(amount,channel))
        send("partner_soumettre_reglement_abonnement",JSONObject().put("p_partner_id",scopeId()).put("p_montant",amount)
            .put("p_canal",channel).put("p_compte_payeur",payer.trim()).put("p_reference",reference.trim())
            .put("p_paye_le",at.toString()).put("p_preuve_path",JSONObject.NULL))
    }

    suspend fun reviewFee(item: JSONObject, verified: Boolean, reason: String) {
        require(NaxaNativeRole.supportsAdminWorkspace(profile.effectiveRole,profile.activeWorkspace))
        val id=item.getString("id")
        require(isNaxaUuid(id))
        val current=subscriptions().single { it.getString("id")==id }
        require(current.getString("status")=="pending" && listOf("partner_id","amount_fcfa","canal","transaction_reference","payer_account")
            .all { current.get(it).toString()==item.get(it).toString() })
        val args=JSONObject().put("p_reglement",id).put("p_admin",profile.userId)
        if (verified && reason.isEmpty()) send("admin_confirmer_reglement_partenaire",args)
        else {
            require(!verified && reason.trim().length in 5..500)
            send("admin_refuser_reglement_partenaire",args.put("p_motif",reason.trim()))
        }
    }
    suspend fun ownProfile(): JSONObject {
        require(isNaxaUuid(profile.userId))
        return lookup("profiles","id,username,first_name,last_name,phone,actif,created_at",
            "id" to "eq."+profile.userId).single().also {
            check(it.getString("id")==profile.userId && it.getBoolean("actif"))
        }
    }

    suspend fun assignments(): List<JSONObject> {
        require(profile.activeWorkspace in setOf("livreur","pharmacy") && isNaxaUuid(profile.userId))
        return lookup("naxa_professional_assignments","statut,nature_affectation,commence_at,expire_at,revoque_at,pharmacies(nom)",
            "profile_id" to "eq."+profile.userId,"role_code" to "eq."+profile.effectiveRole,"order" to "commence_at.desc")
    }

    suspend fun editAdmin(values: Map<String,String>) {
        require(NaxaNativeRole.supportsAdminWorkspace(profile.effectiveRole,profile.activeWorkspace))
        require(values.keys==setOf("username","first_name","last_name","phone") && isNaxaUuid(profile.userId))
        val url=BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder().addPathSegments("rest/v1/profiles")
            .addQueryParameter("id","eq."+profile.userId).addQueryParameter("select","id").build()
        val args=JSONObject()
        values.forEach { (k,v) -> args.put(k,v.trim().ifBlank { null } ?: JSONObject.NULL) }
        val saved=execute(Request.Builder().url(url).header("Prefer","return=representation")
            .patch(args.toString().toRequestBody("application/json".toMediaType())))
        check(JSONArray(saved).marketRecords().single().getString("id")==profile.userId)
    }

    suspend fun completeBasketPharmacies(lines: List<NativeCartLine>, lat: Double, lng: Double): List<CompleteBasketPharmacy> {
        checkPatient()
        val requested = basketRequiredStock(lines)
        require(requested.isNotEmpty())
        val items = JSONArray(requested.map { (id, count) ->
            JSONObject().put("produit_id",id).put("quantite",count)
        })
        val response = send("search_pharmacies_panier",JSONObject()
            .put("p_items",items).put("p_lat",lat).put("p_lng",lng).put("p_rayon_km",35))
        return completeBasketResults(JSONArray(response).marketRecords(),requested)
    }

    suspend fun schedule(id: String?, name: String, dose: String, unit: String, hours: List<String>, reminders: Boolean) {
        checkPatient()
        require(name.trim().length in 1..100 && dose.trim().length in 1..40 && unit.trim().length in 1..40)
        require(validHours(hours))
        val url = BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder().addPathSegments("rest/v1/naxa_posologie_schedules")
            .addQueryParameter("select","id,user_id")
        val args=JSONObject().put("medicament",name.trim()).put("dose",dose.trim()).put("unite",unit.trim())
            .put("heures",JSONArray(hours)).put("rappels",reminders).put("timezone","Africa/Douala")
            .put("updated_at",java.time.Instant.now().toString()).put("user_id",scopeId())
        val request=Request.Builder().header("Prefer","return=representation")
        if (id!=null) {
            require(isNaxaUuid(id))
            url.addQueryParameter("id","eq.$id").addQueryParameter("user_id","eq."+scopeId())
        }
        val body=args.toString().toRequestBody("application/json".toMediaType())
        val saved=JSONArray(execute(request.url(url.build()).method(if (id==null) "POST" else "PATCH",body))).marketRecords().single()
        check(saved.getString("user_id")==scopeId() && (id==null || saved.getString("id")==id))
    }

    suspend fun deleteSchedule(id: String) {
        checkPatient()
        require(isNaxaUuid(id))
        val url=BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder().addPathSegments("rest/v1/naxa_posologie_schedules")
            .addQueryParameter("select","id").addQueryParameter("id","eq.$id").addQueryParameter("user_id","eq."+scopeId()).build()
        val saved=execute(Request.Builder().url(url).header("Prefer","return=representation").delete())
        check(JSONArray(saved).marketRecords().single().getString("id")==id)
    }

    private fun favoriteTransport(): NativeFavoritesTransport {
        checkPatient()
        return NativeFavoritesTransport(BuildConfig.SUPABASE_URL, scopeId(), ::execute)
    }

    suspend fun favoriteRows(productRef: String? = null): List<JSONObject> =
        favoriteTransport().read(productRef)

    suspend fun writeFavorite(product: JSONObject) {
        favoriteTransport().add(product)
    }

    suspend fun removeFavorite(ref: String) {
        favoriteTransport().remove(ref)
    }

    suspend fun product(id: String): JSONObject {
        checkPatient()
        require(isNaxaUuid(id))
        return lookup("produits","id,nom,dci,dosage,forme,description,indications,precautions,source_fiche,fiche_maj,fabricant,sur_ordonnance,photo_path,photo_licence,photo_verifiee_le",
            "id" to "eq.$id").single()
    }

    suspend fun offer(id: String, pharmacy: String): JSONObject {
        checkPatient()
        require(isNaxaUuid(id) && isNaxaUuid(pharmacy))
        val office=lookup("pharmacies","id,nom,quartier,adresse,garde_debut,garde_fin",
            "id" to "eq.$pharmacy","actif" to "eq.true","visible_recherche" to "eq.true",
            "est_demo" to "eq.false","archivee_le" to "is.null","nom" to "not.ilike.*démo*","nom" to "not.ilike.*test*").single()
        val stock=JSONArray(send("marketplace_offre_stock_disponible",JSONObject()
            .put("p_pharmacie",pharmacy).put("p_produit",id))).marketRecords().single()
        return stock.put("office",office)
    }
    suspend fun plan(): JSONObject {
        require(profile.activeWorkspace == "pharmacy" && profile.effectiveRole in setOf("comptable","promoteur"))
        val id = scopeId()
        val allowed = JSONArray(send("compta_plan_lister_pharmacies",JSONObject())).marketRecords()
        require(allowed.any { it.getString("pharmacie_id") == id })
        val args = JSONObject().put("p_pharmacie",id)
        val data = JSONObject(send("compta_plan_lire",args))
        require(data.getString("pharmacie_id") == id)
        val config = JSONObject(send("compta_config_lire",args))
        return data.put("journaux",config.getJSONArray("journaux")).put("periodes",config.getJSONArray("periodes"))
    }

    suspend fun updatePlan(operation: String, args: JSONObject) {
        require(operation in planOperations)
        val fresh = plan()
        require(fresh.opt("ecriture_autorisee") == true)
        if (operation == "compta_plan_enregistrer_mapping") {
            require(fresh.getJSONArray("comptes").marketRecords().any {
                it.getString("statut") == "valide" && it.getString("id") == args.getString("p_compte")
            })
        }
        send(operation,args.put("p_pharmacie",scopeId()))
    }

    suspend fun equipment(id: String?, kind: String, name: String, model: String, extra: String, schedule: String, cost: Long) {
        require(profile.activeWorkspace == "medical_exams" && profile.effectiveRole in equipmentManagers)
        val row = JSONObject().put("center_id",scopeId()).put("created_by",profile.userId)
        if (id == null) {
            require(kind in equipmentKinds && name.trim().length in 2..180 && model.length <= 120 && extra.length <= 120)
            insertCenter("exam_equipment",row.put("category",kind).put("name",name.trim()).put("model",model.trim())
                .put("serial_number",extra.trim().ifBlank { null } ?: JSONObject.NULL).put("is_public",false))
        } else {
            require(isNaxaUuid(id) && kind in maintenanceKinds && cost in 0L..1000000000L && name.length <= 180 && extra.length <= 1500)
            val at = if (schedule.isBlank()) JSONObject.NULL else requireNotNull(appointmentInstant(schedule)).toString()
            require(lookup("exam_equipment","id","id" to "eq.$id","center_id" to "eq."+scopeId()).single().getString("id") == id)
            insertCenter("exam_equipment_maintenance",row.put("equipment_id",id).put("maintenance_type",kind)
                .put("scheduled_at",at).put("cost_fcfa",cost).put("provider_name",name.trim()).put("notes",extra.trim()))
        }
    }
    suspend fun shift(id: String?, note: String) {
        val role = profile.effectiveRole
        require(profile.activeWorkspace == "pharmacy" && role in setOf("pharmacien","comptable"))
        require(note.length <= 1000)
        val active = send("naxa_active_role_pharmacy",JSONObject()).trim().trim('"')
        check(active == scopeId())
        if (role == "comptable") check(send("compta_scope_autorise", JSONObject().put("p_pharmacie",active)) == "true")
        val args = JSONObject().put("p_note",note.trim().ifBlank { null } ?: JSONObject.NULL)
        if (id == null) send(role+"_service_demarrer",args)
        else {
            require(isNaxaUuid(id))
            send(role+"_service_terminer",args.put("p_session",id))
        }
    }
    suspend fun address(): JSONObject {
        checkPatient()
        return lookup("client_preferences","adresse_defaut,ville_defaut,quartier,repere_defaut,latitude_defaut,longitude_defaut",
            "user_id" to "eq."+scopeId()).singleOrNull() ?: JSONObject()
    }

    /** Metadata only; the existing download methods re-check ownership and access. */
    internal suspend fun backupDocumentChoices(kind:NaxaBackupDocument):List<NaxaBackupChoice> {
        checkPatient()
        require(profile.activeWorkspace=="client" && profile.effectiveRole=="client")
        fun JSONObject.date(key:String) = optString(key).take(10).takeIf { it.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")) }.orEmpty()
        return when(kind) {
            NaxaBackupDocument.RECEIPT -> lookup("client_achats","reservation_id,pharmacie,achat_le",
                "order" to "achat_le.desc.nullslast","limit" to "100")
                .map { NaxaBackupChoice(it.optString("reservation_id"), listOf(it.optString("pharmacie").ifBlank{"Reçu de caisse"},it.date("achat_le")).filter(String::isNotBlank).joinToString(" · ")) }
            NaxaBackupDocument.PRESCRIPTION -> lookup("prescriptions","id,created_at,pharmacies(nom)",
                "client_id" to "eq."+profile.userId,"source" to "eq.client","document_ref" to "not.is.null",
                "order" to "created_at.desc","limit" to "30")
                .map { NaxaBackupChoice(it.optString("id"),listOf(it.optJSONObject("pharmacies")?.optString("nom").orEmpty().ifBlank{"Ordonnance"},it.date("created_at")).filter(String::isNotBlank).joinToString(" · ")) }
            NaxaBackupDocument.EXAM_FILE -> {
                val results=lookup("exam_results","id,title,published_at","client_id" to "eq."+profile.userId,
                    "status" to "eq.published","order" to "published_at.desc","limit" to "30")
                    .filter { isNaxaUuid(it.optString("id")) }.associateBy { it.optString("id") }
                if(results.isEmpty()) return emptyList()
                lookup("exam_result_files","id,result_id,file_name,size_bytes","result_id" to "in.("+results.keys.joinToString(",")+")",
                    "order" to "created_at.desc","limit" to "60").mapNotNull { row ->
                    val result=results[row.optString("result_id")]?:return@mapNotNull null
                    if(row.optLong("size_bytes") !in 1L..10_485_760L) return@mapNotNull null
                    NaxaBackupChoice(row.optString("id"),listOf(result.optString("title").ifBlank{"Résultat d’examen"},row.optString("file_name").take(80),result.date("published_at")).filter(String::isNotBlank).joinToString(" · "))
                }
            }
        }.filter { isNaxaUuid(it.id) }.distinctBy { it.id }.take(30)
    }

    suspend fun backupOriginalPrescription(id:String):JSONObject {
        checkPatient()
        require(profile.activeWorkspace=="client" && profile.effectiveRole=="client" && isNaxaUuid(id))
        val row=lookup("prescriptions","id,client_id,pharmacie_id,source,document_ref",
            "id" to "eq."+id,"client_id" to "eq."+profile.userId,"source" to "eq.client","limit" to "2").single()
        require(row.getString("id")==id&&row.getString("client_id")==profile.userId&&row.getString("source")=="client")
        val parts=NaxaBackupPrescription.safePath(row.getString("document_ref"),profile.userId,row.getString("pharmacie_id"))
        val url=BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder()
            .addPathSegments("storage/v1/object/authenticated/naxa-client-prescriptions")
            .apply{parts.forEach{addPathSegment(it)}}.build()
        val token=auth.currentAccessToken()
        return withContext(Dispatchers.IO){
            val client=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false).callTimeout(30,TimeUnit.SECONDS).build()
            val request=Request.Builder().url(url).header("apikey",BuildConfig.SUPABASE_ANON_KEY)
                .header("Authorization","Bearer "+token).header("Cache-Control","no-store").build()
            client.newCall(request).execute().use{response->
                require(response.isSuccessful)
                val body=requireNotNull(response.body)
                val mime=body.contentType()?.let{it.type+"/"+it.subtype}?:error("Type inconnu")
                require(mime in setOf("application/pdf","image/jpeg","image/png"))
                require(body.contentLength()<=NaxaBackupPrescription.MAX)
                val bytes=body.byteStream().use{input->
                    val output=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
                    while(true){val n=input.read(buffer);if(n<0)break;require(output.size()+n<=NaxaBackupPrescription.MAX);output.write(buffer,0,n)}
                    output.toByteArray()
                }
                try{NaxaBackupPrescription.pack(id,mime,bytes)}finally{bytes.fill(0)}
            }
        }
    }

    /** Read the exact patient-published attachment under the existing JWT/RLS and download audit. */
    suspend fun backupPublishedExamFile(id:String):JSONObject {
        checkPatient()
        require(profile.activeWorkspace=="client" && profile.effectiveRole=="client" && isNaxaUuid(id))
        val file=lookup("exam_result_files","id,result_id,center_id,storage_path,content_type,size_bytes","id" to "eq."+id,"limit" to "2").single()
        val resultId=file.getString("result_id");val centerId=file.getString("center_id")
        val result=lookup("exam_results","id,center_id,client_id,status","id" to "eq."+resultId,"center_id" to "eq."+centerId,"client_id" to "eq."+profile.userId,"status" to "eq.published","limit" to "2").single()
        val parts=NaxaBackupExamFile.authorize(file,result,id,profile.userId)
        val token=auth.currentAccessToken()
        val client=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false).callTimeout(30,TimeUnit.SECONDS).build()
        val root=BuildConfig.SUPABASE_URL.toHttpUrl()
        fun request(url:okhttp3.HttpUrl)=Request.Builder().url(url).header("apikey",BuildConfig.SUPABASE_ANON_KEY).header("Authorization","Bearer "+token).header("Cache-Control","no-store")
        val log=JSONObject().put("result_id",resultId).put("center_id",centerId).put("actor_id",profile.userId).put("action_key","download")
        return withContext(Dispatchers.IO){
            val auditUrl=root.newBuilder().addPathSegments("rest/v1/exam_result_access_log").build()
            client.newCall(request(auditUrl).header("Prefer","return=minimal").post(log.toString().toRequestBody("application/json".toMediaType())).build()).execute().use{require(it.isSuccessful)}
            val url=root.newBuilder().addPathSegments("storage/v1/object/authenticated/exam-results").apply{parts.forEach{addPathSegment(it)}}.build()
            client.newCall(request(url).build()).execute().use{response->
                require(response.isSuccessful)
                val body=requireNotNull(response.body)
                val mime=body.contentType()?.let{it.type+"/"+it.subtype}?:error("Type inconnu")
                val expected=file.getLong("size_bytes")
                require(mime==file.getString("content_type") && (body.contentLength()<0||body.contentLength()==expected))
                val bytes=body.byteStream().use{input->
                    val output=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
                    while(true){val n=input.read(buffer);if(n<0)break;require(output.size()+n<=expected);output.write(buffer,0,n)}
                    output.toByteArray()
                }
                try{require(bytes.size.toLong()==expected);NaxaBackupExamFile.pack(id,resultId,mime,bytes)}finally{bytes.fill(0)}
            }
        }
    }

    suspend fun backupPaidReceipt(id:String):JSONObject {
        checkPatient()
        require(profile.activeWorkspace=="client" && profile.effectiveRole=="client" && isNaxaUuid(id))
        val row=lookup("reservations","id,client_id,pharmacies(nom)",
            "id" to "eq."+id,"client_id" to "eq."+profile.userId,"limit" to "2").single()
        require(row.getString("id")==id && row.getString("client_id")==profile.userId)
        val receipt=NativePatientOrderActionsRepository(auth).receipt(id)
        val ticket=receipt.clientTicket(id,row.optJSONObject("pharmacies")?.optString("nom").orEmpty().ifBlank{"Pharmacie"})
        // Reuse the same native verified receipt renderer as the existing print action.
        return withContext(Dispatchers.Default){
            val url=BuildConfig.NAXA_BASE_URL.trimEnd('/')+"/reservation/"+id+"/recu"
            val matrix=com.google.zxing.qrcode.QRCodeWriter().encode(url,com.google.zxing.BarcodeFormat.QR_CODE,512,512)
            val bitmap=android.graphics.Bitmap.createBitmap(IntArray(512*512){if(matrix[it%512,it/512])0xff000000.toInt() else 0xffffffff.toInt()},
                512,512,android.graphics.Bitmap.Config.ARGB_8888)
            try{
                val buffer=java.io.ByteArrayOutputStream()
                ClientTicketPrint(ticket,bitmap).writePdf(buffer,arrayOf(android.print.PageRange.ALL_PAGES),android.os.CancellationSignal())
                NaxaBackupReceipt.pack(id,buffer.toByteArray())
            }finally{bitmap.recycle()}
        }
    }

    suspend fun backupPersonalIndex(medical:Boolean,financial:Boolean):JSONObject {
        checkPatient()
        require(profile.activeWorkspace=="client" && profile.effectiveRole=="client")
        require(medical||financial)
        val index=JSONObject()
        if(medical){
            index.put("prescriptions",NaxaBackupIndex.section("prescriptions",read(Register.SCRIPTS,0)))
            index.put("exam_results",NaxaBackupIndex.section("exam_results",read(Register.RESULTS,0)))
        }
        if(financial){
            val rows=lookup("client_credit_requests","id,statut","client_id" to "eq."+profile.userId,
                "origine" to "in.(marketplace,caisse)","order" to "created_at.desc,id.desc","limit" to "31")
            index.put("credit_requests",NaxaBackupIndex.section("credit_requests",rows))
        }
        return NaxaBackupIndex.validate(index)
    }

    suspend fun backupAddressForRestore(): JSONObject {
        checkPatient()
        require(profile.activeWorkspace=="client" && profile.effectiveRole=="client")
        return lookup("client_preferences","user_id,adresse_defaut,ville_defaut,quartier,repere_defaut,latitude_defaut,longitude_defaut,updated_at",
            "user_id" to "eq."+profile.userId).single().also {
            require(it.getString("user_id")==profile.userId)
            require(it.getString("updated_at").isNotBlank())
        }
    }

    // Compare-and-set in one server UPDATE, under the existing caller JWT and RLS.
    // Never create a missing record or silently overwrite geocoded addresses.
    suspend fun restoreBackupAddress(expected:JSONObject, archived:JSONObject) {
        checkPatient()
        require(profile.activeWorkspace=="client" && profile.effectiveRole=="client")
        require(expected.getString("user_id")==profile.userId)
        require(expected.isNull("latitude_defaut") && expected.isNull("longitude_defaut"))
        val fields=backupAddressFields(archived)
        val url=BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder().addPathSegments("rest/v1/client_preferences")
            .addQueryParameter("user_id","eq."+profile.userId)
            .addQueryParameter("updated_at","eq."+expected.getString("updated_at"))
            .addQueryParameter("latitude_defaut","is.null").addQueryParameter("longitude_defaut","is.null")
            .addQueryParameter("select","user_id,adresse_defaut,ville_defaut,quartier,repere_defaut")
        // Also compare every address field, so even a writer that forgot updated_at cannot be overwritten.
        fields.keys().asSequence().forEach { field ->
            url.addQueryParameter(field,if(expected.isNull(field))"is.null" else "eq."+expected.getString(field))
        }
        val body=JSONObject(fields.toString()).put("updated_at",java.time.Instant.now().toString())
        val saved=JSONArray(execute(Request.Builder().url(url.build()).header("Prefer","return=representation")
            .patch(body.toString().toRequestBody("application/json".toMediaType())))).marketRecords().singleOrNull()
            ?: throw IOException("L’adresse a changé ou n’existe plus. Actualisez l’aperçu.")
        require(saved.getString("user_id")==profile.userId)
        fields.keys().asSequence().forEach { require(saved.getString(it)==fields.getString(it)) }
    }

    suspend fun saveAddress(address: String, city: String, area: String, landmark: String) {
        checkPatient()
        require(address.trim().length in 5..200 && city.trim().length in 2..100 && area.length <= 100 && landmark.length <= 180)
        val body = JSONObject().put("user_id",scopeId()).put("adresse_defaut",address.trim()).put("ville_defaut",city.trim())
            .put("quartier",area.trim()).put("repere_defaut",landmark.trim()).put("updated_at",java.time.Instant.now().toString())
            .put("latitude_defaut",JSONObject.NULL).put("longitude_defaut",JSONObject.NULL)
        val url = BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder().addPathSegments("rest/v1/client_preferences")
            .addQueryParameter("on_conflict","user_id").addQueryParameter("select","user_id,adresse_defaut").build()
        val result = execute(Request.Builder().url(url).header("Prefer","resolution=merge-duplicates,return=representation")
            .post(body.toString().toRequestBody("application/json".toMediaType())))
        val saved = JSONArray(result).marketRecords().single()
        check(saved.getString("user_id") == scopeId() && saved.getString("adresse_defaut") == address.trim())
    }
    private suspend fun requireOpen(market: Market) {
        val slug = when (market) {
            Market.HOME -> "prestations"
            Market.EXAMS -> "examens"
            Market.BABY, Market.PARA -> market.slug
            else -> return
        }
        val status = JSONArray(send("get_universe_public_status",JSONObject())).marketRecords()
        if (status.singleOrNull { it.optString("slug") == slug }?.opt("enabled") != true) throw ClosedMarket()
    }

    suspend fun requestCare(offer: String, area: String, address: String, phone: String, note: String) {
        checkPatient()
        requireOpen(Market.HOME)
        require(isNaxaUuid(offer) && area.trim().length in 2..180 && address.trim().length in 5..500 &&
            phone.trim().length in 7..40 && note.length <= 500)
        val result = send("request_home_service",JSONObject().put("p_offer_id",offer)
            .put("p_area_label",area.trim()).put("p_exact_address",address.trim())
            .put("p_contact_phone",phone.trim()).put("p_client_note",note.trim()).put("p_preferred_at",JSONObject.NULL))
        check(isNaxaUuid(result.trim().trim('"')))
    }

    suspend fun careAction(id: String, next: String, whenAt: java.time.Instant?) {
        require(isNaxaUuid(id))
        val client = profile.activeWorkspace == "client"
        if (client) {
            checkPatient()
            require(next == "cancelled")
        } else {
            require(profile.activeWorkspace == "partner" && profile.activePartnerType == "professionnel_domicile")
            require(next in setOf("confirmed","completed"))
            val membership = lookup("partner_members","member_role,partners!inner(status,partner_type)",
                "partner_id" to "eq."+scopeId(),"user_id" to "eq."+profile.userId,
                "partners.status" to "eq.active","partners.partner_type" to "eq.professionnel_domicile").single()
            require(membership.getString("member_role") in setOf("owner","manager","operator"))
        }
        suspend fun status(): String = lookup("home_service_requests","status,scheduled_at","id" to "eq.$id",
            (if (client) "client_id" else "partner_id") to "eq."+scopeId()).single().getString("status")
        val before = status()
        val args = JSONObject().put("p_request_id",id)
        if (next == "confirmed") {
            require(before == "requested" && whenAt != null && whenAt.isAfter(java.time.Instant.now().plusSeconds(300)))
            send("confirm_home_service_appointment",args.put("p_scheduled_at",whenAt.toString()))
        } else {
            require(before == "confirmed" || (client && before == "requested"))
            send("transition_home_service_request",args.put("p_status",next))
        }
        check(status() == next)
    }

    private suspend fun insertCenter(table: String, data: JSONObject) {
        require(profile.activeWorkspace == "medical_exams")
        val url = BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder().addPathSegments("rest/v1/$table").build()
        execute(Request.Builder().url(url).post(data.toString().toRequestBody("application/json".toMediaType())))
    }

    suspend fun incident(category: String, severity: String, title: String, description: String) {
        require(Register.INCIDENT in additionalRegisters(profile.activeWorkspace,profile.effectiveRole).values)
        require(category in incidentTypes && severity in severityLevels && title.trim().length in 3..180 &&
            description.trim().length in 3..5000)
        insertCenter("exam_security_incidents", JSONObject().put("center_id",scopeId()).put("opened_by",profile.userId)
            .put("category",category).put("severity",severity).put("title",title.trim()).put("description",description.trim()))
    }

    private suspend fun verifyThread(thread: String) {
        require(Register.THREAD in additionalRegisters(profile.activeWorkspace,profile.effectiveRole).values && isNaxaUuid(thread))
        require(lookup("exam_conversations","id","id" to "eq.$thread","center_id" to "eq."+scopeId())
            .single().getString("id") == thread)
    }

    suspend fun messages(thread: String): List<JSONObject> {
        verifyThread(thread)
        return lookup("exam_messages","id,sender_id,body,created_at","conversation_id" to "eq.$thread",
            "order" to "created_at.desc","limit" to "100").reversed()
    }

    suspend fun reply(thread: String, body: String) {
        require(profile.effectiveRole in examWriters && body.trim().length in 1..5000)
        verifyThread(thread)
        insertCenter("exam_messages",JSONObject().put("conversation_id",thread).put("sender_id",profile.userId).put("body",body.trim()))
    }
    fun partnerPayments(): NativePatientOrderActionsRepository {
        checkPatient()
        return NativePatientOrderActionsRepository(auth)
    }

    private fun checkPatient() {
        require(profile.ageVerified && NaxaNativeRole.supportsClientWorkspace(profile.effectiveRole,profile.activeWorkspace))
    }

    internal suspend fun lookup(table: String, columns: String, vararg filters: Pair<String,String>): List<JSONObject> {
        val url = BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder().addPathSegments("rest/v1/$table")
            .addQueryParameter("select",columns)
        filters.forEach { (key,value) -> url.addQueryParameter(key,value) }
        return JSONArray(execute(Request.Builder().url(url.build()))).marketRecords()
    }

    suspend fun marketRows(market: Market, receipt: String = ""): List<JSONObject> {
        checkPatient()
        if (receipt.isNotEmpty()) {
            require(isNaxaUuid(receipt))
            return JSONArray(send("get_universe_reservation_receipt",JSONObject().put("p_reservation_id",receipt))).marketRecords().also {
                require(it.single().getString("reservation_id") == receipt)
                it.single().getJSONArray("items")
            }
        }
        requireOpen(market)
        val now = java.time.Instant.now()
        return when (market) {
            Market.PARA, Market.BABY -> {
                val args = JSONObject().put("p_universe_slug",market.slug)
                try { JSONArray(send("get_universe_catalog_v2",args)).marketRecords().filter { it.eligible(market) } }
                catch (_: NativeMissingRpc) {
                    legacyPublicCatalog(JSONArray(send("get_universe_catalog",args)).marketRecords(), market)
                }
            }
            Market.HOME -> JSONArray(send("get_home_service_catalog_for_client",JSONObject())).marketRecords()
            Market.HISTORY -> lookup("universe_reservations","id,pickup_code,total_fcfa,status,payment_status,created_at",
                "client_id" to "eq."+scopeId(),"order" to "created_at.desc")
            Market.DUTY -> lookup("pharmacies","id,nom,ville,quartier,adresse,garde_fin",
                "actif" to "eq.true","visible_recherche" to "eq.true","est_demo" to "eq.false",
                "archivee_le" to "is.null","de_garde" to "eq.true","garde_debut" to "lte.$now",
                "garde_fin" to "gt.$now","garde_source_url" to "not.is.null",
                "garde_verifiee_le" to "gte."+now.minusSeconds(86400),"order" to "ville,nom")
            Market.EXAMS -> kotlinx.coroutines.coroutineScope {
                val centers = async { lookup("exam_centers","id,display_name,address_label,city,latitude,longitude","status" to "eq.active").associateBy { it.getString("id") } }
                val slots = async { lookup("exam_slots","id,center_id,starts_at,reserved_count,capacity","status" to "eq.open",
                    "starts_at" to "gt.$now","order" to "starts_at","limit" to "200").filter {
                        it.getInt("reserved_count") < it.getInt("capacity")
                    }.groupBy { it.getString("center_id") } }
                listOf("exam_services","exam_packs").map { table -> async {
                    lookup(table,if(table=="exam_services") "id,center_id,name,category,description,price_fcfa"
                        else "id,center_id,name,description,price_fcfa","status" to "eq.active","order" to "name")
                        .mapNotNull { item ->
                            val id = item.getString("center_id")
                            val center = centers.await()[id] ?: return@mapNotNull null
                            item.put("pack",table=="exam_packs").put("partner_name",center.getString("display_name"))
                                .put("city",center.opt("city")).put("address_label",center.opt("address_label"))
                                .put("latitude",center.opt("latitude")).put("longitude",center.opt("longitude"))
                                .put("slots",JSONArray(slots.await()[id].orEmpty()))
                        }
                } }.flatMap { it.await() }
            }
        }
    }

    suspend fun reserve(market: Market, rows: List<JSONObject>, cart: Map<String,Int>): Pair<Boolean,String> {
        checkPatient()
        val args = reservationBody(market,rows,cart)
        val fresh = marketRows(market).filter { it.itemKey() in cart }
        reservationBody(market,fresh,cart)
        require(rows.associate { it.itemKey() to it.getLong("price_fcfa") } ==
            fresh.associate { it.itemKey() to it.getLong("price_fcfa") })
        val pharmacy = args.has("p_pharmacie")
        val id = if (pharmacy) JSONObject(send("reserve_pharmacy_stock_in_universe",args)).getString("id")
            else send("reserve_universe_products",args).trim().trim('"')
        require(isNaxaUuid(id))
        return pharmacy to id
    }

    suspend fun cancelPartner(id: String) {
        require(marketRows(Market.HISTORY,id).single().canCancelPartner(java.time.Instant.now()))
        send("transition_universe_reservation",JSONObject().put("p_reservation_id",id).put("p_status","cancelled"))
        check(marketRows(Market.HISTORY,id).single().getString("status") == "cancelled")
    }

    suspend fun bookExam(item: JSONObject, slot: String) {
        checkPatient()
        requireOpen(Market.EXAMS)
        val id = item.getString("id")
        require(isNaxaUuid(slot) && isNaxaUuid(id) && item.getJSONArray("slots").marketRecords().any {
            it.getString("id") == slot && it.getString("center_id") == item.getString("center_id") &&
                java.time.Instant.parse(it.getString("starts_at")).isAfter(java.time.Instant.now())
        })
        val pack = item.getBoolean("pack")
        send("book_exam_appointment",JSONObject().put("p_slot_id",slot)
            .put("p_service_id",if (pack) JSONObject.NULL else id).put("p_pack_id",if (pack) id else JSONObject.NULL)
            .put("p_client_note",JSONObject.NULL))
    }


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

    internal suspend fun execute(builder: Request.Builder): String = withContext(Dispatchers.IO) {
        val request = builder.header("apikey", BuildConfig.SUPABASE_ANON_KEY)
            .header("Authorization", "Bearer " + auth.currentAccessToken()).build()
        http.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (response.code == 404 && request.url.encodedPath.endsWith("/rpc/get_universe_catalog_v2") &&
                runCatching { JSONObject(raw).optString("code") == "PGRST202" }.getOrDefault(false)) throw NativeMissingRpc()
            if (!response.isSuccessful) throw IOException(when (response.code) {
                401 -> "Reconnectez-vous pour continuer."
                403 -> "Accès refusé pour ce poste."
                409 -> "Le dossier a changé. Actualisez avant de continuer."
                else -> "Opération refusée. Vérifiez les données et actualisez."
            })
            raw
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
        val id = row.getString("id")
        ExamAgendaTransition.requireRequest(row,scopeId(),status)
        val raw = send("transition_exam_appointment", JSONObject().put("p_appointment_id", id).put("p_next_status", status))
        ExamAgendaTransition.requireResponse(raw,status)
    }

    suspend fun read(source: Register, offset: Int, insuranceNetwork:Boolean=false): List<JSONObject> {
        val url = BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder()
            .addPathSegments("rest/v1/" + source.table)
            .addQueryParameter("select", source.columns)
            .addQueryParameter("order", source.order)
            .addQueryParameter("offset", offset.toString())
            .addQueryParameter("limit", "31")
        if (source in setOf(Register.INSURANCE,Register.COVER_EVENTS,Register.CONVENTIONS))
            require(source in additionalRegisters(profile.activeWorkspace,profile.effectiveRole).values)
        val shiftOwner = when (source) {
            Register.ACCOUNT_SHIFT -> "comptable_id"
            Register.PHARMACIST_SHIFT -> "pharmacien_id"
            Register.STOCK_SHIFT -> "gestionnaire_id"
            else -> null
        }
        if (shiftOwner != null) {
            require(source in additionalRegisters(profile.activeWorkspace,profile.effectiveRole).values)
            url.addQueryParameter(shiftOwner,"eq."+profile.userId)
        }
        if (source in accountingPages.values || source == Register.ACCOUNT_SHIFT) {
            require(profile.activeWorkspace == "pharmacy" && profile.effectiveRole == "comptable")
            check(send("compta_scope_autorise",JSONObject().put("p_pharmacie",scopeId())) == "true")
        }
        if (source == Register.REJECT) url.addQueryParameter("or","(statut.ilike.*rejet*,statut.ilike.*refus*)")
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
                Register.DOSAGE, Register.FAVORITES, Register.REMINDERS -> "user_id"
                Register.HOME_REQUESTS, Register.APPOINTMENTS, Register.SCRIPTS, Register.RESULTS -> "client_id"
                else -> error("Rubrique indisponible")
            }
            else -> error("Espace inconnu")
        }
        val insuranceSites=if(insuranceNetwork) {
            require(source in setOf(Register.INSURANCE,Register.COVER_EVENTS,Register.CONVENTIONS))
            insuranceOfficeNames()
        } else emptyMap()
        if(insuranceNetwork && insuranceSites.isEmpty()) return emptyList()
        if(insuranceNetwork) url.addQueryParameter("pharmacie_id", insuranceSites.keys.joinToString(",", "in.(", ")"))
        else if (column != null) url.addQueryParameter(column, "eq." + scopeId())
        if (source == Register.TILLS) url.addQueryParameter("actif", "eq.true")
        if (source == Register.PICKUPS) url.addQueryParameter("mode", "eq.reservation")
        if (source == Register.SCRIPTS) url.addQueryParameter("source", "eq.client")
        val array = JSONArray(execute(Request.Builder().url(url.build())))
        return List(array.length()) { array.getJSONObject(it).also { row ->
            if (insuranceNetwork) row.put("insurance_office_name", insuranceSites[row.getString("pharmacie_id")].orEmpty())
        } }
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

    suspend fun examJ1Reminders(audit: String? = null): JSONObject {
        require(profile.ageVerified &&
            NaxaNativeRole.supportsMedicalExamsWorkspace(profile.effectiveRole,profile.activeWorkspace,profile.activeCenterId) &&
            profile.effectiveRole in setOf("directeur","accueil","caissier"))
        require(audit == null || isNaxaUuid(audit))
        val args = JSONObject().put("p_center_id",scopeId()).put("p_action",if(audit==null) "prepare" else "confirm")
        if(audit!=null) args.put("p_audit_id",audit)
        return JSONObject(send("exam_j1_reminders",args))
    }

    internal suspend fun send(name: String, args: JSONObject): String {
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
    DOSAGE("naxa_posologie_schedules","id,medicament,dose,unite,heures,rappels,created_at"),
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
    APPOINTMENTS("exam_appointments", "id,center_id,item_name,ticket_code,price_fcfa,status,created_at,exam_slots(starts_at,ends_at)"),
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
    ACCOUNT_SHIFT("comptable_service_sessions","id,started_at,ended_at,start_note,end_note","started_at.desc,id"),
    PHARMACIST_SHIFT("pharmacien_service_sessions","id,started_at,ended_at,start_note,end_note","started_at.desc,id"),
    STOCK_SHIFT("stock_service_sessions","id,opened_at,closed_at,status,opening_note,closing_note","opened_at.desc,id"),
    PERIOD("compta_periodes", "id,date_debut,date_fin,statut,cloturee_le", "date_debut.desc,id"),
    CONTROL("compta_controles_cloture", "controle_code,statut,reference_preuve,motif,controle_le", "controle_le.desc,periode_id,controle_code"),
    INSURANCE("dossiers_assurance","id,pharmacie_id,statut,montant_total,montant_prise_en_charge,montant_client,montant_rembourse,statut_remboursement,created_at"),
    COVER_EVENTS("assurance_evenements","id,pharmacie_id,type,montant_fcfa,reference,created_at"),
    CONVENTIONS("assurance_conventions","id,pharmacie_id,reference_convention,statut,date_debut,date_fin","date_debut.desc,id"),
    CLAIM("dossiers_assurance", "id,reference_externe,statut,montant_total,montant_prise_en_charge,montant_client,soumis_at,traite_at"),
    REJECT("dossiers_assurance", "id,reference_externe,statut,motif_refus,montant_total,traite_at"),
    DOC("rapports", "id,periode,du,au,texte,created_at"),
    LEDGER("compta_audit", "sequence_no,action,objet_type,resultat,motif,horodatage", "horodatage.desc,sequence_no"),
    RECALL("rappels_lots", "id,reference_rappel,motif,statut,date_rappel,created_at"),
    EQUIPMENT("exam_equipment", "id,name,category,status,manufacturer,model,serial_number,next_maintenance_at"),
    MAINTENANCE("exam_equipment_maintenance", "id,maintenance_type,status,scheduled_at,performed_at,provider_name,cost_fcfa,notes", "scheduled_at.desc,id"),
    INCIDENT("exam_security_incidents", "id,title,severity,state,category,description,created_at,resolution_summary"),
    FINANCE("exam_accounting_events", "id,label,direction,category,amount_fcfa,payment_method,event_date,status,reference", "event_date.desc,id"),
    THREAD("exam_conversations", "id,subject,status,updated_at", "updated_at.desc,id"),
    HOME_OFFERS("home_service_offers", "id,name,category,price_fcfa,status,service_area_label,description"),
    HOME_REQUESTS("home_service_requests", "id,offer_name,status,service_area_label,preferred_at,scheduled_at,price_fcfa,created_at"),
    PRODUCTS("produits", "id,nom,dci,dosage,forme,source_fiche", "nom,id"),
    UNIVERSES("universes", "name,enabled,slug,display_order", "display_order,slug"),
    DUTY("pharmacies", "id,nom,ville,quartier,de_garde,garde_debut,garde_fin,garde_verifiee_le", "nom,id"),
    GEO("pharmacies", "id,nom,ville,quartier,adresse,lat,lng,actif", "nom,id"),
    PROS("suivi_professionals", "display_name,professional_role,verified,created_at", "created_at.desc,user_id"),
    ZONES("naxa_delivery_tariff_zones", "id,nom,zone_type,rayon_km,supplement_fcfa,actif", "nom,id"),
    TRACK("exam_appointments", "id,item_name,status,price_fcfa,created_at"),
    FLAGS("feature_flags", "flag_key,enabled,description", "flag_key"),
    AUDIT("audit_log", "id,action,entity_type,created_at")
}

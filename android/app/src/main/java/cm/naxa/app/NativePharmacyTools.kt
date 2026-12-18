package cm.naxa.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

internal enum class PharmacyTool(val title:String) {
    INBOX("Messages"), REVIEW("Ordonnances reçues"), FOLLOW("Suivi patients"),
    SERVICES("Services"), SETTINGS("Paramètres"), SECURITY("Sécurité")
}

internal fun pharmacyTools(profile:NaxaProfile):List<PharmacyTool> {
    if (!profile.ageVerified || profile.activeWorkspace!="pharmacy" || !isNaxaUuid(profile.userId)) return emptyList()
    if (profile.effectiveRole=="promoteur" && profile.role=="promoteur")
        return listOf(PharmacyTool.SERVICES,PharmacyTool.SETTINGS,PharmacyTool.SECURITY,PharmacyTool.INBOX)
    if (!isNaxaUuid(profile.activePharmacyId.orEmpty())) return emptyList()
    return when(profile.effectiveRole) {
        "pharmacien" -> listOf(PharmacyTool.REVIEW,PharmacyTool.FOLLOW,PharmacyTool.INBOX)
        "pharmacie","responsable","gestionnaire_stock","magasinier","caisse","comptable" -> listOf(PharmacyTool.INBOX)
        else -> emptyList()
    }
}
internal fun pharmacyToolsAllowed(profile:NaxaProfile)=pharmacyTools(profile).isNotEmpty()
private fun String.rows()=JSONArray(this).let { array -> List(array.length()){array.getJSONObject(it)} }
private fun JSONObject.parts(vararg keys:String)=keys.map { valueOfField(it) }.filter(String::isNotBlank).joinToString(" · ")

private suspend fun NativeOperations.verifyTool(tool:PharmacyTool, office:String) {
    require(tool in pharmacyTools(profile) && isNaxaUuid(office))
    if(profile.effectiveRole=="promoteur") {
        check(scopeId()==office)
        check(offices().any { it.getString("id")==office && it.getBoolean("actif") })
        check(lookup("pharmacies","id","id" to "eq.$office","actif" to "eq.true",
            "visible_recherche" to "eq.true","archivee_le" to "is.null").single().getString("id")==office)
    } else {
        check(scopeId()==office && send("naxa_active_role_pharmacy",JSONObject()).trim().trim('"')==office)
    }
}

private suspend fun NativeOperations.inbox(office:String)=
    send("boite_pharmacie",JSONObject().put("p_pharmacie",office)).rows()

private suspend fun NativeOperations.pending(office:String)=lookup("prescriptions",
    "id,created_at,statut,document_ref,pharmacie_id","pharmacie_id" to "eq.$office",
    "source" to "eq.client","statut" to "eq.en_attente","order" to "created_at.asc")

private suspend fun NativeOperations.loadTool(tool:PharmacyTool,office:String,selected:String?):List<JSONObject> {
    verifyTool(tool,office)
    require(selected==null || isNaxaUuid(selected))
    return when(tool) {
        PharmacyTool.INBOX -> {
            val box=inbox(office)
            if(selected==null) box else {
                check(box.any { it.getString("fil_id")==selected })
                val conversation=lookup("messages_pharmacie","expediteur,corps,created_at","fil_id" to "eq.$selected","order" to "created_at.desc")
                send("marquer_fil_lu",JSONObject().put("p_fil",selected))
                conversation
            }
        }
        PharmacyTool.REVIEW -> {
            val queue=pending(office)
            if(selected==null) queue else {
                val request=queue.single { it.getString("id")==selected }
                val lines=lookup("prescription_items","designation_prescrite,quantite_prescrite,posologie,duree,instructions,commentaire_pharmacien",
                    "prescription_id" to "eq.$selected","order" to "id")
                listOf(request.put("lines",JSONArray(lines)))
            }
        }
        PharmacyTool.FOLLOW -> error("Le suivi utilise le dossier professionnel.")
        PharmacyTool.SERVICES -> {
            val assignments=lookup("naxa_professional_assignments","fonction,statut,commence_at,expire_at",
                "pharmacie_id" to "eq.$office","accorde_par" to "eq."+profile.userId,"order" to "accorde_at.desc","limit" to "500")
            val stock=lookup("stocks","quantite","pharmacie_id" to "eq.$office","quantite" to "lte.5","limit" to "1000")
            val reservations=lookup("reservations","statut","pharmacie_id" to "eq.$office","statut" to "in.(en_attente,confirmee)","limit" to "1000")
            listOf(JSONObject().put("stock",stock.size).put("reservations",reservations.size).put("assignments",assignments.size))+assignments
        }
        PharmacyTool.SETTINGS -> listOf(lookup("profiles","username,architecture_code,niveau_interne","id" to "eq."+profile.userId,
            "role" to "eq.promoteur","actif" to "eq.true").single())
        PharmacyTool.SECURITY -> listOf(ownProfile())
    }
}

internal fun prescriptionCanApprove(lines:JSONArray)=lines.length() in 1..999 && (0 until lines.length()).all {
    val line=lines.optJSONObject(it)
    line!=null && line.valueOfField("designation_prescrite").isNotBlank() && line.optInt("quantite_prescrite")>0
}

@Composable
internal fun PharmacyToolsPage(ops:NativeOperations,back:()->Unit,initial:String = "") {
    val tools=pharmacyTools(ops.profile)
    if(tools.isEmpty()) { TextButton(onClick=back){ Text("Accès indisponible · Retour") }; return }
    key(ops.profile) { ToolsContent(ops,back,tools,initial) }
}

@Composable
private fun ToolsContent(ops:NativeOperations,back:()->Unit,tools:List<PharmacyTool>,initial:String) {
    var tool by remember(initial) { mutableStateOf(tools.firstOrNull { it.name==initial } ?: tools.first()) }
    if(tool==PharmacyTool.FOLLOW) {
        FollowUpPage(ops) { tool=tools.first() }
        return
    }
    val id=ops.profile.activePharmacyId
    if(id==null || !isNaxaUuid(id)) {
        TextButton(onClick=back){ Text("Sélectionnez une officine · Retour") }
        return
    }
    var selected by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var version by remember { mutableIntStateOf(0) }
    var notice by remember { mutableStateOf("") }
    val scope=rememberCoroutineScope()
    androidx.activity.compose.BackHandler {
        if(!busy) {
            if(selected==null) back() else { selected=null; notice="" }
        }
    }
    fun update(action:suspend ()->Unit) {
        if(busy) return
        busy=true
        notice=""
        scope.launch {
            try {
                action()
                notice="Opération confirmée."
                if(tool==PharmacyTool.REVIEW) selected=null
                version++
            } catch(e:CancellationException){ throw e } catch(_:Exception){ notice="Opération non confirmée. Actualisez avant de réessayer." }
            finally { busy=false }
        }
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Row {
            TextButton(enabled=!busy,onClick={ if(selected!=null) { selected=null; notice="" } else back() }) { Text("Retour") }
            TextButton(enabled=!busy,onClick={ version++; notice="" }) { Text("Actualiser") }
        }
        WorkHeadline(tool.title,if(ops.profile.effectiveRole=="pharmacien") "Poste pharmacien" else "Officine")
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            tools.forEach { t -> FilterChip(tool==t,{ tool=t; selected=null; notice="" },{ Text(t.title) },enabled=!busy) }
        }
        if(notice.isNotBlank()) Text(notice)
        if(busy) LinearProgressIndicator()
        val item=selected
        key(tool,id,item,version) {
            var data by remember { mutableStateOf<List<JSONObject>?>(null) }
            var error by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                try { data=ops.loadTool(tool,id,item) }
                catch(e:CancellationException){ throw e } catch(_:Exception){ error=true }
            }
            val rows=data
            if(error) RecoveryNotice("Données indisponibles ou accès expiré. Vérifiez votre affectation et actualisez.") { if(!busy) version++ }
            else if(rows==null) NaxaLoadingRows(Modifier.fillMaxWidth())
            else {
                if(tool==PharmacyTool.INBOX && item!=null) {
                    var body by remember { mutableStateOf("") }
                    OutlinedTextField(body,{ body=it.take(1000) },label={ Text("Réponse de l’officine") },enabled=!busy,maxLines=4)
                    Button(enabled=!busy && body.isNotBlank(),onClick={ update {
                        ops.verifyTool(tool,id)
                        check(ops.inbox(id).any { it.getString("fil_id")==item })
                        check(isNaxaUuid(ops.send("repondre_message",JSONObject().put("p_fil",item).put("p_corps",body.trim())).trim().trim('"')))
                    } }) { Text("Envoyer") }
                }
                if(rows.isEmpty()) WorkEmpty("Aucun élément accessible pour cette sélection.")
                LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    items(rows) { r ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                                when(tool) {
                                    PharmacyTool.INBOX -> if(item==null) {
                                        Text(r.getString("libelle"),style=MaterialTheme.typography.titleMedium)
                                        if(r.optInt("non_lus")>0) Text(r.optInt("non_lus").toString()+" non lu(s)",style=MaterialTheme.typography.labelLarge,color=NaxaGreen)
                                        Text(r.parts("dernier_message","date_dernier_message"))
                                        OutlinedButton(enabled=!busy,onClick={ selected=r.getString("fil_id"); notice="" }){ Text("Ouvrir la conversation") }
                                    } else { Text(r.parts("expediteur","created_at")); Text(r.getString("corps")) }
                                    PharmacyTool.FOLLOW -> Unit
                                    PharmacyTool.REVIEW -> {
                                        Text("Ordonnance "+r.getString("id").take(8),style=MaterialTheme.typography.titleLarge)
                                        Text(workDate(r.getString("created_at")),style=MaterialTheme.typography.bodyMedium,color=NaxaMuted)
                                        if(item==null) OutlinedButton(enabled=!busy,onClick={ selected=r.getString("id"); notice="" }) { Text("Examiner") }
                                        else PrescriptionReview(ops,id,r,busy,::update)
                                    }
                                    PharmacyTool.SERVICES -> {
                                        if (r.has("stock")) {
                                            Text("Activité de l’officine",style=MaterialTheme.typography.titleLarge)
                                            listOf("Références à 5 unités ou moins" to "stock",
                                                "Réservations en attente ou confirmées" to "reservations",
                                                "Affectations accordées par vous" to "assignments").forEach { (label,field) ->
                                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                                    Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyLarge)
                                                    Text(r.getInt(field).toString(),style=MaterialTheme.typography.headlineSmall)
                                                }
                                                HorizontalDivider()
                                            }
                                            Text("Jusqu’à 1 000 références, 1 000 réservations et 500 affectations.",
                                                style=MaterialTheme.typography.bodySmall,color=NaxaMuted)
                                        } else {
                                            Text(r.parts("fonction","statut").replace('_',' '))
                                            Text("Début · "+r.valueOfField("commence_at"))
                                            Text("Fin · "+r.valueOfField("expire_at").ifBlank { "Non précisée" })
                                        }
                                    }
                                    PharmacyTool.SETTINGS,PharmacyTool.SECURITY -> PromoteurTools(r,tool,id)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrescriptionReview(ops:NativeOperations,office:String,row:JSONObject,busy:Boolean,update:(suspend ()->Unit)->Unit) {
    val lines=row.getJSONArray("lines")
    val id=row.getString("id")
    var note by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf<String?>(null) }
    repeat(lines.length()) { index ->
        val line=lines.getJSONObject(index)
        Text(line.parts("designation_prescrite","quantite_prescrite","posologie","duree","instructions","commentaire_pharmacien"))
    }
    val original=row.valueOfField("document_ref")
    val reviewed=if(original.isBlank()) true else OriginalPrescription(ops,original)
    if(!prescriptionCanApprove(lines) && original.isBlank()) Text("Contenu incomplet. Demandez un complément.")
    OutlinedTextField(note,{ note=it.take(1000) },label={ Text("Motif ou note de préparation") },enabled=!busy)
    listOf("Valider","Rejeter","Demander un complément","Enregistrer la préparation").forEach { label ->
        OutlinedButton(enabled=!busy && (if(label=="Valider") reviewed && (original.isNotBlank() || prescriptionCanApprove(lines)) else note.isNotBlank()),
            onClick={ confirm=label }) { Text(label) }
    }
    confirm?.let { decision ->
        AlertDialog(onDismissRequest={ confirm=null },title={ Text("$decision ?") },text={ Text("Ordonnance "+id.take(8)+"\n"+note.trim()) },
            dismissButton={ TextButton(onClick={ confirm=null }){ Text("Annuler") } },
            confirmButton={ Button(onClick={
                confirm=null
                update {
                    val current=ops.loadTool(PharmacyTool.REVIEW,office,id).single()
                    check(current.getJSONArray("lines").toString()==lines.toString() && current.valueOfField("document_ref")==original)
                    val args=JSONObject().put("p_prescription",id)
                    when(decision) {
                        "Demander un complément" -> ops.requestDetails(current,note)
                        "Enregistrer la préparation" -> ops.send("pharmacien_soumettre_preparation",args.put("p_notes",note.trim()))
                        else -> ops.send("prescription_valider",args.put("p_accepter",decision=="Valider").put("p_motif",if(note.isBlank()) JSONObject.NULL else note.trim()))
                    }
                }
            }) { Text("Confirmer") } })
    }
}

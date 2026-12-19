package cm.naxa.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URI

internal object NativeAccessInvitationPolicy {
    private val token = Regex("[0-9a-fA-F]{64}")
    private val exactQuery = Regex("token=([0-9a-fA-F]{64})")
    fun token(raw:String?):String? = raw?.takeIf(token::matches)

    fun inbound(uri:URI):String? {
        if (uri.rawPath!="/invitation/acces" || (uri.rawQuery!=null && uri.rawFragment!=null)) return null
        val payload = uri.rawFragment ?: uri.rawQuery ?: return null
        return exactQuery.matchEntire(payload)?.groupValues?.get(1)
    }

    // Only the canonical invitation may carry a fragment into the native router.
    // Keep encoded values until validation: encoded token characters are not accepted.
    fun inboundMarketPath(
        scheme:String?, authority:String?, expectedAuthority:String?, path:String?,
        query:String?, fragment:String?
    ):String? {
        if (scheme!="https" || expectedAuthority.isNullOrEmpty() || authority!=expectedAuthority || path==null) return null
        if (fragment!=null) {
            if (path!="/invitation/acces" || query!=null || !exactQuery.matches(fragment)) return null
            return path+"#"+fragment
        }
        return path+(query?.let { "?"+it } ?: "")
    }

    fun whatsAppUrl(raw:String):String? {
        if(raw.length !in 20..4096 || raw.any{it.isISOControl()} || '\\' in raw) return null
        val uri=runCatching{URI(raw)}.getOrNull()?:return null
        if(uri.scheme!="https" || uri.rawAuthority!="wa.me" || uri.rawFragment!=null ||
            !Regex("/[1-9][0-9]{7,14}").matches(uri.rawPath.orEmpty())) return null
        val query=uri.rawQuery.orEmpty()
        if(!query.startsWith("text=") || query.length==5 || '&' in query || '=' in query.drop(5)) return null
        return raw
    }

    fun maskedPhone(raw:String):String? = raw.takeIf {
        it.length in 4..30 && it.count(Char::isDigit)<=5 && it.any { char->char in "•*×…" } &&
            it.all { char->char.isDigit() || char in "+ •*×…()-" }
    }

    fun statusLabel(status:String):String = when(status) {
        "pending" -> "En attente"
        "sent" -> "Envoi confirmé"
        "accepted" -> "Acceptée"
        "expired" -> "Expirée"
        "revoked" -> "Révoquée"
        else -> "État indisponible"
    }
    fun actionable(status:String) = status in setOf("pending","sent")
}

private val inviteRoles=mapOf(
    "caisse" to "Caisse", "gestionnaire_stock" to "Gestion du stock","magasinier" to "Magasin",
    "pharmacien" to "Pharmacien","responsable" to "Responsable","comptable" to "Comptable",
    "preparateur" to "Préparateur","agent_accueil" to "Agent d’accueil",
    "accueil" to "Accueil","caissier" to "Caissier","technicien_laboratoire" to "Technicien de laboratoire",
    "biologiste" to "Biologiste","manipulateur_imagerie" to "Imagerie", "radiologue" to "Radiologue",
    "responsable_qualite" to "Qualité","responsable_securite" to "Sécurité"
)

internal data class NativeInvitationScope(val workspace:String,val establishment:String,val kind:String,val owner:String?=null,
    val partnerType:String?=null) {
    init {
        require(workspace in setOf("pharmacy","partner","medical_exams") && isNaxaUuid(establishment))
        require(kind in setOf("holder","staff") && (owner==null || isNaxaUuid(owner)))
        require(kind!="staff" || (owner==null && (workspace!="partner" || partnerType=="parapharmacie")))
        require(partnerType==null || (workspace=="partner" && kind=="staff" && partnerType=="parapharmacie"))
        require(kind!="holder" || workspace!="medical_exams")
    }
}

/** UI eligibility only. The roles permitted to create invitations are projected by the server. */
internal fun nativeStaffInvitationScope(profile:NaxaProfile):NativeInvitationScope? {
    if(!profile.ageVerified) return null
    return when(profile.activeWorkspace) {
        "pharmacy" -> if(profile.effectiveRole in setOf("promoteur","responsable"))
            profile.activePharmacyId?.takeIf(::isNaxaUuid)?.let { NativeInvitationScope("pharmacy",it,"staff") } else null
        "partner" -> if(profile.activePartnerType=="parapharmacie" && profile.effectiveRole in setOf("promoteur","responsable"))
            profile.activePartnerId?.takeIf(::isNaxaUuid)?.let {
                NativeInvitationScope("partner",it,"staff",partnerType="parapharmacie")
            } else null
        "medical_exams" -> if(profile.effectiveRole=="directeur")
            profile.activeCenterId?.takeIf(::isNaxaUuid)?.let { NativeInvitationScope("medical_exams",it,"staff") } else null
        else -> null
    }
}

internal fun inviteServerRoles(canCreate:Any?,advertised:List<String>):List<String> =
    if(canCreate==true) advertised.distinct().filter(inviteRoles::containsKey) else emptyList()

private fun NativeOperations.invitationUrl(path:String)=BuildConfig.NAXA_BASE_URL.toHttpUrl().newBuilder()
    .addPathSegments("api/invitations").apply { if(path.isNotEmpty())addPathSegments(path) }

private suspend fun NativeOperations.invitationPost(path:String,body:JSONObject):JSONObject =
    JSONObject(execute(Request.Builder().url(invitationUrl(path).build()).post(
        body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))))

private fun NativeInvitationScope.verify(record:JSONObject):JSONObject = record.also {
    check(isNaxaUuid(it.getString("id")) && it.getString("workspace")==workspace &&
        it.getString("establishmentId")==establishment && it.getString("kind")==kind)
}

private data class NativeInvitationList(val items:List<JSONObject>,val canCreate:Boolean,val roles:List<String>)
private suspend fun NativeOperations.loadInvitations(scope:NativeInvitationScope):NativeInvitationList {
    val url=invitationUrl("").addQueryParameter("workspace",scope.workspace)
        .addQueryParameter("establishmentId",scope.establishment).build()
    val response=JSONObject(execute(Request.Builder().url(url)))
    val rows=response.getJSONArray("invitations")
    val roles=response.optJSONArray("roles")
    return NativeInvitationList(
        List(rows.length()){rows.getJSONObject(it)}.filter{it.getString("kind")==scope.kind}.map(scope::verify),
        response.opt("canCreate")==true,
        inviteServerRoles(response.opt("canCreate"),if(roles==null)emptyList() else List(roles.length()){roles.getString(it)})
    )
}

@Composable
internal fun NativeInvitationsPanel(ops:NativeOperations,place:NativeInvitationScope) {
    if(place.kind=="staff" && nativeStaffInvitationScope(ops.profile)!=place) return
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var list by remember(ops,place){mutableStateOf<NativeInvitationList?>(null)}
    var configuredRole by remember(ops,place){mutableStateOf("")}
    var email by remember(ops,place){mutableStateOf("")}
    var busy by remember(ops,place){mutableStateOf(false)}
    var notice by remember(ops,place){mutableStateOf("")}
    var pending by remember(ops,place){mutableStateOf<Pair<String,String>?>(null)}
    var handoff by remember(ops,place){mutableStateOf<Triple<String,String,String>?>(null)}
    fun run(action:suspend ()->Unit) {
        if(busy)return
        busy=true;notice=""
        scope.launch {
            try {action()}
            catch(e:CancellationException){throw e}
            catch(_:Exception){notice="Action non confirmée. Actualisez la liste avant de réessayer."}
            finally {busy=false}
        }
    }
    LaunchedEffect(ops,place){run{list=ops.loadInvitations(place)}}
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(if(place.kind=="holder")"Invitation du titulaire" else "Invitations de l’équipe",style=MaterialTheme.typography.titleMedium)
        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if(notice.isNotBlank()) Text(notice)
        TextButton(onClick={handoff=null;run{list=null;list=ops.loadInvitations(place)}},enabled=!busy){Text("Actualiser les invitations")}
        val current=list
        if(current!=null) {
            if(current.canCreate && place.kind=="staff" && current.roles.isNotEmpty()) {
                current.roles.forEach { code ->
                    FilterChip(selected=configuredRole==code,onClick={configuredRole=code},enabled=!busy,label={Text(inviteRoles.getValue(code))})
                }
                OutlinedTextField(email,{email=it},enabled=!busy,singleLine=true,label={Text("Adresse e-mail du collaborateur")})
                Button(onClick={pending="create" to ""},enabled=!busy && configuredRole in current.roles &&
                    android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {Text("Vérifier l’invitation")}
            } else if(current.canCreate && place.kind=="holder") {
                Text("Le destinataire est celui du dossier validé.")
                Button(onClick={pending="create" to ""},enabled=!busy){Text("Vérifier l’invitation du titulaire")}
            }
            if(current.items.isEmpty()) Text("Aucune invitation enregistrée.")
            current.items.forEach { row ->
                val id=row.getString("id")
                val status=row.optString("status")
                Text(row.optString("email")+" · "+NativeAccessInvitationPolicy.statusLabel(status))
                inviteRoles[row.optString("role")]?.let {Text(it,style=MaterialTheme.typography.bodySmall)}
                if(NativeAccessInvitationPolicy.actionable(status)) {
                    TextButton(onClick={handoff=null;pending="resend" to id},enabled=!busy){Text("Renouveler le lien par e-mail")}
                    TextButton(onClick={handoff=null;pending="revoke" to id},enabled=!busy){Text("Révoquer")}
                    TextButton(onClick={
                        handoff=null
                        run {
                            val response=ops.invitationPost(id+"/whatsapp",JSONObject())
                            val url=requireNotNull(NativeAccessInvitationPolicy.whatsAppUrl(response.getString("whatsappUrl")))
                            val mask=requireNotNull(NativeAccessInvitationPolicy.maskedPhone(response.getString("maskedPhone")))
                            handoff=Triple(id,url,mask)
                        }
                    },enabled=!busy){Text("Préparer WhatsApp")}
                }
            }
        }
        handoff?.let { prepared ->
            AlertDialog(onDismissRequest={handoff=null},
                title={Text("Ouvrir WhatsApp ?")},
                text={Text("Destinataire : "+prepared.third+". Le message n’est pas envoyé par NAXA+.")},
                confirmButton={Button(onClick={
                    val url=NativeAccessInvitationPolicy.whatsAppUrl(prepared.second)
                    handoff=null
                    if(url!=null) {
                        val opened=runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
                        }.isSuccess
                        notice=if(opened)"Lien ouvert. Envoi non confirmé." else "Impossible d’ouvrir WhatsApp sur cet appareil."
                    }
                }){Text("Ouvrir WhatsApp")}},
                dismissButton={TextButton(onClick={handoff=null}){Text("Annuler")}})
        }
        pending?.let { (action,id) ->
            val label=when(action){"create"->"Créer cette invitation ?";"revoke"->"Révoquer cette invitation ?";else->"Renouveler ce lien ?"}
            AlertDialog(onDismissRequest={pending=null},title={Text(label)},confirmButton={Button(onClick={
                pending=null
                run {
                    val result=if(action=="create"){
                        val body=JSONObject().put("kind",place.kind).put("workspace",place.workspace).put("establishmentId",place.establishment)
                        // Re-read capabilities immediately before mutation for an expired or changed delegation.
                        val capability=try { ops.loadInvitations(place) }
                        catch(e:CancellationException){throw e}
                        catch(e:Exception){list=null;throw e}
                        list=capability
                        check(capability.canCreate)
                        if(place.kind=="staff") {
                            check(configuredRole in capability.roles &&
                                android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches())
                            body.put("email",email.trim()).put("role",configuredRole)
                        } else if(place.owner!=null)body.put("targetUserId",place.owner)
                        ops.invitationPost("",body)
                    } else ops.invitationPost(id+"/"+action,JSONObject())
                    val created=place.verify(result.getJSONObject("invitation"))
                    if(action!="create")check(created.getString("id")==id)
                    if(action=="revoke")check(created.getString("status")=="revoked")
                    list=ops.loadInvitations(place)
                    email=""
                    notice=when(action) {
                        "create" -> "Invitation enregistrée. Vérifiez son état dans la liste."
                        "revoke" -> "Invitation révoquée."
                        else -> "Lien renouvelé. Vérifiez son état dans la liste."
                    }
                }
            }){Text("Confirmer")}},dismissButton={TextButton(onClick={pending=null}){Text("Annuler")}})
        }
    }
}

@Composable
internal fun NativeAccessInvitationScreen(ops:NativeOperations,token:String,onClose:()->Unit,onAccepted:(NaxaProfile?)->Unit) {
    val scope=rememberCoroutineScope()
    var busy by remember(token){mutableStateOf(false)}
    var error by remember(token){mutableStateOf(false)}
    Column(Modifier.fillMaxSize().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Text("Accepter une invitation",style=MaterialTheme.typography.headlineSmall)
        Text("Utilisez le compte vérifié qui a reçu l’invitation.")
        if(error) Text("Invitation non confirmée. Vérifiez le compte destinataire ou demandez un nouveau lien.")
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        Button(onClick={
            if(busy)return@Button
            busy=true;error=false
            scope.launch {
                try {
                    require(ops.profile.ageVerified && NativeAccessInvitationPolicy.token(token)!=null)
                    val r=ops.invitationPost("accept",JSONObject().put("token",token))
                    check(r.get("accepted")==true && r.getString("workspace") in setOf("pharmacy","partner","medical_exams") &&
                        isNaxaUuid(r.getString("establishmentId")))
                    val refreshed=try{ops.auth.restoreSession()}catch(e:CancellationException){throw e}catch(_:Exception){null}
                    onAccepted(refreshed?.takeIf{it.userId==ops.profile.userId})
                } catch(e:CancellationException){throw e}
                catch(_:Exception){error=true}
                finally{busy=false}
            }
        },enabled=!busy){Text("Accepter l’invitation")}
        TextButton(onClick=onClose,enabled=!busy){Text("Fermer")}
    }
}

@Composable
internal fun AdminPromoterHolderInvitations(ops:NativeOperations,promoter:String) {
    var expanded by remember(ops,promoter){mutableStateOf(false)}
    var failed by remember(ops,promoter){mutableStateOf(false)}
    var offices by remember(ops,promoter){mutableStateOf<List<JSONObject>?>(null)}
    var selected by remember(ops,promoter){mutableStateOf<String?>(null)}
    OutlinedButton(onClick={expanded=!expanded;selected=null}) {
        Text(if(expanded)"Masquer les invitations" else "Invitations du promoteur")
    }
    if(expanded) {
        LaunchedEffect(ops,promoter) {
            offices=null;failed=false
            try {
                require(NaxaNativeRole.supportsAdminWorkspace(ops.profile.effectiveRole,ops.profile.activeWorkspace) && isNaxaUuid(promoter))
                offices=ops.lookup("promoteur_pharmacies","pharmacie_id,pharmacies!inner(id,nom)",
                    "promoteur_id" to "eq."+promoter,"order" to "pharmacie_id","limit" to "101").also { rows ->
                    check(rows.size<=100 && rows.all{row->row.getString("pharmacie_id")==row.getJSONObject("pharmacies").getString("id")})
                }
            } catch(e:CancellationException){throw e}catch(_:Exception){failed=true}
        }
        if(failed) Text("Impossible de vérifier les pharmacies rattachées.")
        else if(offices==null) LinearProgressIndicator()
        else if(offices?.isEmpty()==true) Text("Aucune pharmacie rattachée.")
        else offices.orEmpty().forEach { row ->
            val pharmacy=row.getString("pharmacie_id")
            FilterChip(selected=selected==pharmacy,onClick={selected=pharmacy.takeUnless{it==selected}},
                label={Text(row.getJSONObject("pharmacies").getString("nom"))})
        }
        selected?.let { NativeInvitationsPanel(ops,NativeInvitationScope("pharmacy",it,"holder",promoter)) }
    }
}

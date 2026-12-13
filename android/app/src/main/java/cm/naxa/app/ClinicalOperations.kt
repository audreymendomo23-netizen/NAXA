package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

internal fun centerAssistantAllowed(p:NaxaProfile) = p.ageVerified &&
    NaxaNativeRole.supportsMedicalExamsWorkspace(p.effectiveRole,p.activeWorkspace,p.activeCenterId) &&
    p.effectiveRole in setOf("directeur","accueil","caissier","comptable","responsable_qualite","responsable_securite")

private val offsets = mapOf(1440 to "La veille",120 to "2 heures avant",60 to "1 heure avant",
    30 to "30 minutes avant",15 to "15 minutes avant",0 to "À l’heure prévue")

private suspend fun NativeOperations.authorizeClinical(id:String) {
    require(id in availableModules(profile))
    val user = "user_id" to "eq."+profile.userId
    if (id == "assistant") {
        val assignment = lookup("exam_staff_assignments","center_id,role_key",user,
            "active_role" to "eq.true","is_active" to "eq.true","revoked_at" to "is.null",
            "center_id" to "eq."+scopeId()).single()
        require(assignment.getString("role_key")==profile.effectiveRole)
    } else {
        val membership = lookup("partner_members","member_role,partners!inner(status,partner_type)",user,
            "partner_id" to "eq."+scopeId(),"partners.status" to "eq.active").single()
        val role = membership.getString("member_role")
        require(role in setOf("owner","manager") || (id=="reminders" && role=="operator"))
        if (id=="reminders") require(membership.getJSONObject("partners").getString("partner_type")=="professionnel_domicile")
    }
}

private suspend fun NativeOperations.clinicalWrite(path:String, data:JSONObject, conflict:String?=null):JSONObject {
    val url = BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder().addPathSegments("rest/v1/$path")
    if (conflict!=null) url.addQueryParameter("on_conflict",conflict)
    val response = execute(Request.Builder().url(url.build()).header("Prefer",
        if (conflict==null) "return=representation" else "resolution=merge-duplicates,return=representation")
        .post(data.toString().toRequestBody("application/json".toMediaType())))
    return JSONArray(response).marketRecords().single()
}

private suspend fun NativeOperations.prepareSummary() {
    authorizeClinical("assistant")
    require(profile.effectiveRole!="responsable_securite")
    val center = scopeId()
    val records = lookup("exam_appointments","status","center_id" to "eq.$center","limit" to "1000")
    val counts = records.groupingBy { it.getString("status") }.eachCount()
    val summary = listOf("booked" to "à confirmer","confirmed" to "confirmés","completed" to "réalisés",
        "cancelled" to "annulés").joinToString(" · ",prefix = "${records.size} rendez-vous chargés · ") {
        "${counts[it.first] ?: 0} ${it.second}"
    }
    val record = clinicalWrite("exam_ai_action_audit",JSONObject().put("center_id",center)
        .put("actor_id",profile.userId).put("actor_role",profile.effectiveRole)
        .put("action_key","daily_operations_summary").put("status","prepared")
        .put("scope_summary","Synthèse des rendez-vous, sans donnée clinique."))
    val url = BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder().addPathSegments("rest/v1/exam_ai_action_audit")
        .addQueryParameter("id","eq."+record.getString("id")).addQueryParameter("center_id","eq.$center")
        .addQueryParameter("actor_id","eq."+profile.userId).addQueryParameter("status","eq.prepared").build()
    val body = JSONObject().put("status","executed").put("result_summary",summary)
    val response = execute(Request.Builder().url(url).header("Prefer","return=representation")
        .patch(body.toString().toRequestBody("application/json".toMediaType())))
    check(JSONArray(response).marketRecords().single().getString("status")=="executed")
}

@Composable
internal fun ClinicalOperationsPage(id:String, ops:NativeOperations, back:()->Unit) = key(ops,id) {
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(true) }
    var notice by remember { mutableStateOf("") }
    var lines by remember { mutableStateOf<List<Pair<String,String>>?>(null) }
    var enabled by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf(setOf(1440,120,30)) }
    val user = ops.profile.userId
    LaunchedEffect(refresh) {
        busy = true
        lines = null
        try {
            ops.authorizeClinical(id)
            val owner = ops.scopeId()
            lines = when(id) {
                "assistant" -> ops.lookup("exam_ai_action_audit","action_key,status,scope_summary,result_summary,created_at",
                    "center_id" to "eq.$owner","actor_id" to "eq.$user","order" to "created_at.desc","limit" to "50").map {
                    val title = if (it.getString("action_key")=="daily_operations_summary") "Synthèse" else "Rappels"
                    val state = when(it.getString("status")) {
                        "executed" -> "Exécuté"
                        "prepared" -> "Préparé"
                        "rejected" -> "Refusé"
                        else -> "À vérifier"
                    }
                    "$title · $state · "+it.getString("created_at").take(10) to
                        it.valueOfField("result_summary").ifBlank { it.valueOfField("scope_summary") }
                }
                "exams" -> {
                    val centers = ops.lookup("exam_centers","id,display_name,address_label",
                        "partner_id" to "eq.$owner").associateBy { it.getString("id") }
                    val list = centers.values.map { it.getString("display_name") to it.valueOfField("address_label") }
                    if (centers.isEmpty()) list else list + ops.lookup("exam_appointments",
                        "center_id,item_name,status,price_fcfa,exam_slots(starts_at)",
                        "center_id" to "in.("+centers.keys.joinToString(",")+")","order" to "created_at.desc","limit" to "200").map {
                        val name = centers.getValue(it.getString("center_id")).getString("display_name")
                        val time = it.optJSONObject("exam_slots")?.optString("starts_at").orEmpty()
                        val date = if (time.isEmpty()) "" else Instant.parse(time).atZone(java.time.ZoneId.of("Africa/Douala"))
                            .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
                        val status = when(it.getString("status")) {
                            "booked" -> "Réservé"
                            "confirmed" -> "Confirmé"
                            "completed" -> "Réalisé"
                            "cancelled" -> "Annulé"
                            else -> "À vérifier"
                        }
                        it.getString("item_name")+" · "+it.getLong("price_fcfa")+" FCFA" to "$name · $date · $status"
                    }
                }
                else -> {
                    val row = ops.lookup("home_service_reminder_preferences","enabled,offsets_minutes",
                        "partner_id" to "eq.$owner","user_id" to "eq.$user").singleOrNull()
                    if (row!=null) {
                        enabled = row.getBoolean("enabled")
                        val values = row.getJSONArray("offsets_minutes")
                        selected = (0 until values.length()).map { values.getInt(it) }.toSet().intersect(offsets.keys)
                    }
                    emptyList()
                }
            }
        } catch(e:CancellationException) { throw e }
        catch (_:Exception) { notice = "Consultation impossible. Vérifiez votre accès et réessayez." }
        finally { busy = false }
    }
    fun submit() {
        busy = true
        notice = ""
        scope.launch {
            try {
                if (id=="assistant") ops.prepareSummary() else {
                    ops.authorizeClinical("reminders")
                    require(selected.isNotEmpty() && offsets.keys.containsAll(selected))
                    val data = JSONObject().put("partner_id",ops.scopeId()).put("user_id",user)
                        .put("enabled",enabled).put("offsets_minutes",JSONArray(selected.sortedDescending()))
                        .put("timezone","Africa/Douala").put("updated_at",Instant.now().toString())
                    val row = ops.clinicalWrite("home_service_reminder_preferences",data,"partner_id,user_id")
                    check(row.getString("user_id")==user && row.getBoolean("enabled")==enabled)
                }
                notice = "Enregistrement confirmé."
                refresh++
            } catch(e:CancellationException) { throw e }
            catch (_:Exception) { notice = "Résultat incertain. Actualisez avant de réessayer."; lines = null; busy = false }
        }
    }
    var query by remember { mutableStateOf("") }
    val filtered=lines.orEmpty().filter { it.first.contains(query.trim(),true) || it.second.contains(query.trim(),true) }
    LazyColumn(Modifier.fillMaxSize().imePadding(),contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                TextButton(back) { Text("Retour") }
                TextButton({ notice=""; refresh++ },enabled=!busy) { Text("Actualiser") }
            }
            WorkHeadline(availableModules(ops.profile).getValue(id),when(id) {
                "assistant"->"Journal personnel"
                "exams"->"Agenda"
                else->"Mes préférences"
            })
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (notice.isNotBlank()) Text(notice)
        }
        if (lines!=null) {
            if (id=="reminders") {
                item { FilterChip(enabled,{enabled=!enabled},label={Text(if(enabled)"Rappels activés" else "Rappels désactivés")},enabled=!busy) }
                offsets.forEach { (value,title) ->
                    item { FilterChip(value in selected,{
                        selected = if(value in selected) selected-value else selected+value
                    },label={Text(title)},enabled=!busy) }
                }
                item { Button(::submit,enabled=!busy && selected.isNotEmpty()) { Text("Enregistrer") } }
            } else {
                if (id=="assistant" && ops.profile.effectiveRole!="responsable_securite") {
                    item { Button(::submit,enabled=!busy) { Text("Préparer une synthèse") } }
                }
                if(!lines.isNullOrEmpty()) item {
                    OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),singleLine=true,
                        leadingIcon={Icon(Icons.Rounded.Search,null)},label={Text("Filtrer les résultats")})
                }
                if(filtered.isEmpty()) item { WorkEmpty("Aucune entrée disponible.") }
                items(filtered) { row ->
                    Row(Modifier.fillMaxWidth().padding(vertical=6.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),
                        verticalAlignment=Alignment.Top) {
                        Icon(if(id=="assistant") Icons.Rounded.FactCheck else Icons.Rounded.CalendarMonth,null,tint=NaxaGreen)
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                            Text(row.first,style=MaterialTheme.typography.titleMedium)
                            if(row.second.isNotBlank()) Text(row.second,color=NaxaMuted)
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

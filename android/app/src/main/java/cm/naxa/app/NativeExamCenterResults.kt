package cm.naxa.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

internal object ExamCenterResultPolicy {
    fun canDraft(role: String) = role in setOf("technicien_laboratoire","manipulateur_imagerie","biologiste","radiologue")
    fun canReview(role: String) = role in setOf("biologiste","radiologue")
    fun next(status: String, role: String, owner: String, actor: String): List<String> {
        if (!canReview(role) || !isNaxaUuid(owner) || !isNaxaUuid(actor)) return emptyList()
        return when(status) {
            "draft" -> if (owner != actor) listOf("validated") else emptyList()
            "validated" -> listOf("published","withdrawn")
            "published" -> listOf("withdrawn")
            else -> emptyList()
        }
    }
    fun transitionResponse(raw: String, result: String, center: String, target: String) {
        val rows = JSONArray(raw)
        require(rows.length() == 1)
        val row = rows.getJSONObject(0)
        require(row.getString("id") == result && row.getString("center_id") == center && row.getString("status") == target)
    }
}

private fun NativeOperations.examCenterScope(): String {
    require(profile.activeWorkspace == "medical_exams" && ExamCenterResultPolicy.canDraft(profile.effectiveRole))
    return scopeId()
}
private suspend fun NativeOperations.examCenterDraft(appointment: String,title: String,report: String,conclusion: String) {
    val center = examCenterScope()
    require(isNaxaUuid(appointment) && title.trim().length in 2..180 && report.trim().length in 1..50000 && conclusion.length <= 10000)
    val persisted = send("exam_create_result_draft",JSONObject().put("p_center_id",center).put("p_appointment_id",appointment)
        .put("p_title",title.trim()).put("p_report_text",report.trim()).put("p_conclusion",conclusion.trim().ifBlank { null } ?: JSONObject.NULL))
    require(isNaxaUuid(JSONArray("[" + persisted + "]").getString(0)))
}
private suspend fun NativeOperations.examCenterAdvance(row: JSONObject,next: String) {
    val center = examCenterScope()
    val id = row.getString("id")
    val expected = row.getString("status")
    require(isNaxaUuid(id) && row.getString("center_id") == center &&
        next in ExamCenterResultPolicy.next(expected,profile.effectiveRole,row.optString("drafted_by"),profile.userId))
    val url = BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder().addPathSegments("rest/v1/exam_results")
        .addQueryParameter("id","eq."+id).addQueryParameter("center_id","eq."+center)
        .addQueryParameter("status","eq."+expected).addQueryParameter("select","id,center_id,status").build()
    val raw = execute(Request.Builder().url(url).header("Prefer","return=representation")
        .patch(JSONObject().put("status",next).toString().toRequestBody("application/json".toMediaType())))
    ExamCenterResultPolicy.transitionResponse(raw,id,center,next)
}
private fun examStatus(value: String) = when(value) {
    "draft" -> "Brouillon"; "validated" -> "Validé"; "published" -> "Publié"; "withdrawn" -> "Retiré"; else -> "État indisponible"
}
private fun examAction(value: String) = when(value) {
    "validated" -> "Valider"; "published" -> "Publier au patient"; else -> "Retirer"
}

@Composable
internal fun NativeExamCenterResults(ops: NativeOperations) {
    val scope=rememberCoroutineScope()
    var appointments by remember(ops) { mutableStateOf<List<JSONObject>>(emptyList()) }
    var results by remember(ops) { mutableStateOf<List<JSONObject>>(emptyList()) }
    var loading by remember(ops) { mutableStateOf(true) }
    var busy by remember(ops) { mutableStateOf(false) }
    var available by remember(ops) { mutableStateOf(false) }
    var notice by remember(ops) { mutableStateOf("") }
    var refresh by remember(ops) { mutableIntStateOf(0) }
    var appointment by remember(ops) { mutableStateOf<JSONObject?>(null) }
    var selected by remember(ops) { mutableStateOf<Pair<JSONObject,String>?>(null) }
    var reviewing by remember(ops) { mutableStateOf<String?>(null) }
    var title by remember(ops) { mutableStateOf("") }
    var report by remember(ops) { mutableStateOf("") }
    var conclusion by remember(ops) { mutableStateOf("") }
    val canReview=ExamCenterResultPolicy.canReview(ops.profile.effectiveRole)
    LaunchedEffect(ops,refresh) {
        loading=true; available=false
        try {
            val center=ops.examCenterScope()
            val columns="id,center_id,appointment_id,title,status,drafted_by" +
                if (canReview) ",exam_result_contents(report_text,conclusion)" else ""
            val records=ops.lookup("exam_results",columns,"center_id" to "eq."+center,"order" to "created_at.desc,id.desc","limit" to "200")
            val visits=ops.lookup("exam_appointments","id,center_id,item_name,status,ticket_code","center_id" to "eq."+center,
                "status" to "eq.completed","order" to "created_at.desc,id.desc","limit" to "150")
            require(records.all { it.optString("center_id")==center && isNaxaUuid(it.optString("id")) && isNaxaUuid(it.optString("appointment_id")) })
            require(visits.all { it.optString("center_id")==center && it.optString("status")=="completed" && isNaxaUuid(it.optString("id")) })
            val linked=records.map { it.getString("appointment_id") }.toSet()
            appointments=visits.filter { it.getString("id") !in linked }
            results=records
            available=true
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { results=emptyList(); appointments=emptyList() }
        finally { loading=false }
    }
    fun perform(action: suspend () -> Unit, success: String) {
        if (busy || !available) return
        busy=true; notice=""
        scope.launch {
            try {
                action()
                appointment=null; selected=null; reviewing=null
                title=""; report=""; conclusion=""
                notice=success; refresh++
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { notice="Action non confirmée. Vérifiez vos droits ou actualisez le dossier." }
            finally { busy=false }
        }
    }
    val resolver=LocalContext.current.contentResolver
    var attachmentId by remember(ops) { mutableStateOf<String?>(null) }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){ uri ->
        val id=attachmentId;attachmentId=null
        if(uri!=null && id!=null)perform({
            ops.examProfessionalAction("upload-result-file",mapOf("result_id" to id),resolver to uri)
        },"Pièce jointe ajoutée au brouillon.")
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=20.dp),contentPadding=PaddingValues(vertical=16.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            Text("Comptes rendus du centre",style=MaterialTheme.typography.headlineSmall)
            Text("Un professionnel prépare le brouillon. Un autre professionnel habilité le valide avant publication.")
            TextButton({ refresh++ },enabled=!loading && !busy) { Text("Actualiser") }
            if (notice.isNotBlank()) Text(notice)
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            else if (!available) Text("Impossible de charger les dossiers du centre.")
        }
        if (available) {
            item { Text("Examens réalisés sans compte rendu",style=MaterialTheme.typography.titleMedium) }
            if (appointments.isEmpty()) item { Text("Aucun rendez-vous à préparer dans la liste chargée.") }
            items(appointments,key={ "a"+it.getString("id") }) { visit ->
                OutlinedButton(onClick={
                    appointment=visit
                    title=("Compte rendu · "+visit.optString("item_name")).take(180)
                    report=""; conclusion=""
                },enabled=!busy) { Text("Préparer · "+visit.optString("item_name")+" · "+visit.optString("ticket_code")) }
            }
            item { Text("Validation et publication",style=MaterialTheme.typography.titleMedium) }
            if (results.isEmpty()) item { Text("Aucun résultat préparé.") }
            items(results,key={ "r"+it.getString("id") }) { row ->
                val id=row.getString("id")
                val body=row.optJSONObject("exam_result_contents")
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(row.optString("title"),style=MaterialTheme.typography.titleMedium)
                        Text(examStatus(row.optString("status")))
                        if(row.optString("status")=="draft") OutlinedButton({
                            attachmentId=id;picker.launch(ExamProfessionalActions.mime)
                        },enabled=!busy&&attachmentId==null){Text("Ajouter une pièce jointe") }
                        if (canReview && body != null) {
                            TextButton(onClick={ reviewing=if(reviewing==id) null else id }) {
                                Text(if(reviewing==id) "Masquer le compte rendu" else "Lire le compte rendu")
                            }
                            if (reviewing==id) {
                                Text(body.optString("report_text"))
                                if (!body.isNull("conclusion")) Text("Conclusion : "+body.optString("conclusion"))
                            }
                        }
                        ExamCenterResultPolicy.next(row.optString("status"),ops.profile.effectiveRole,row.optString("drafted_by"),ops.profile.userId)
                            .filter { it == "withdrawn" || (reviewing==id && body?.optString("report_text").orEmpty().isNotBlank()) }
                            .forEach { next ->
                                OutlinedButton(onClick={ selected=row to next },enabled=!busy) { Text(examAction(next)) }
                            }
                    }
                }
            }
        }
    }
    appointment?.let { visit ->
        AlertDialog(onDismissRequest={ if (!busy) appointment=null },title={ Text("Préparer le brouillon") },
            text={
                Column(Modifier.heightIn(max=330.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title,{ title=it.take(180) },label={ Text("Titre") },enabled=!busy,singleLine=true)
                    OutlinedTextField(report,{ report=it.take(50000) },label={ Text("Compte rendu") },enabled=!busy,minLines=2,maxLines=4)
                    OutlinedTextField(conclusion,{ conclusion=it.take(10000) },label={ Text("Conclusion") },enabled=!busy,maxLines=2)
                    if (notice.isNotBlank()) Text(notice)
                }
            },
            confirmButton={ TextButton(onClick={ perform({ ops.examCenterDraft(visit.getString("id"),title,report,conclusion) },"Brouillon enregistré. Aucun résultat publié.") },
                enabled=!busy && title.trim().length>=2 && report.isNotBlank()) { Text("Enregistrer le brouillon") } },
            dismissButton={ TextButton(onClick={ appointment=null },enabled=!busy) { Text("Annuler") } })
    }
    selected?.let { (row,next) ->
        AlertDialog(onDismissRequest={ if (!busy) selected=null },title={ Text(examAction(next)+" ?") },
            text={ Text(if(notice.isNotBlank()) notice else when(next){
                "published" -> "Le patient pourra consulter ce résultat."
                "withdrawn" -> "Le résultat ne sera plus accessible au patient."
                else -> "Confirmez la validation indépendante. Cette étape ne publie pas le résultat."
            }) },
            confirmButton={ TextButton(onClick={ perform({ ops.examCenterAdvance(row,next) },"Résultat : "+examStatus(next)+".") },enabled=!busy) { Text(examAction(next)) } },
            dismissButton={ TextButton(onClick={ selected=null },enabled=!busy) { Text("Annuler") } })
    }
}

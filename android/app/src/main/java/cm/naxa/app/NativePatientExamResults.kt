package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

internal data class PatientExamAttachment(val id:String,val name:String)

internal data class PatientExamResult(
    val id: String, val title: String, val date: String, val report: String,
    val conclusion: String, val methodology: String, val fileNames: List<String>,
    val attachments: List<PatientExamAttachment> = emptyList()
)

internal object PatientExamResultsProjection {
    const val columns = "id,client_id,title,status,published_at,exam_result_contents(report_text,conclusion,methodology),exam_result_files(id,file_name)"
    fun fileActions(rows:org.json.JSONArray?):List<PatientExamAttachment> =
        (0 until (rows?.length() ?: 0)).mapNotNull { index ->
            val row=rows?.optJSONObject(index) ?: return@mapNotNull null
            val id=row.optString("id")
            val name=row.optString("file_name").takeIf { !row.isNull("file_name") && it.isNotBlank() }
            if(isNaxaUuid(id) && name!=null) PatientExamAttachment(id,name) else null
        }.distinctBy { it.id }
    fun filters(userId: String): Array<Pair<String, String>> {
        require(isNaxaUuid(userId))
        return arrayOf("client_id" to "eq."+userId, "status" to "eq.published",
            "order" to "published_at.desc,id.desc", "limit" to "100")
    }
    fun decode(rows: List<JSONObject>, userId: String): List<PatientExamResult> {
        require(isNaxaUuid(userId))
        val seen = mutableSetOf<String>()
        return rows.map { row ->
            val id = row.getString("id")
            require(isNaxaUuid(id) && seen.add(id))
            require(row.getString("client_id") == userId && row.getString("status") == "published")
            val body = row.optJSONObject("exam_result_contents")
            val attachments = row.optJSONArray("exam_result_files")
            fun JSONObject?.label(key: String): String = if (this == null || isNull(key)) "" else optString(key)
            PatientExamResult(id,row.label("title").ifBlank { "Résultat d’examen" },
                row.label("published_at").take(10).takeIf { it.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")) }.orEmpty(),
                body.label("report_text"),body.label("conclusion"),body.label("methodology"),
                (0 until (attachments?.length() ?: 0)).mapNotNull { i ->
                    attachments?.optJSONObject(i).label("file_name").takeIf { it.isNotBlank() }
                }, fileActions(attachments))
        }
    }
}

internal suspend fun NativeOperations.patientPublishedExamResults(): List<PatientExamResult> {
    require(profile.ageVerified && profile.activeWorkspace == "client" && profile.effectiveRole == "client")
    val owner = profile.userId
    return PatientExamResultsProjection.decode(
        lookup("exam_results",PatientExamResultsProjection.columns,*PatientExamResultsProjection.filters(owner)),owner
    )
}

@Composable
internal fun NativePatientExamResults(ops: NativeOperations) {
    var results by remember(ops) { mutableStateOf<List<PatientExamResult>>(emptyList()) }
    var loading by remember(ops) { mutableStateOf(true) }
    var unavailable by remember(ops) { mutableStateOf(false) }
    var revision by remember(ops) { mutableIntStateOf(0) }
    var preview by remember(ops) { mutableStateOf<Pair<String,PatientExamAttachment>?>(null) }
    var expanded by remember(ops) { mutableStateOf<String?>(null) }
    LaunchedEffect(ops,revision) {
        loading = true
        results = emptyList()
        unavailable = false
        expanded = null
        preview = null
        try {
            results = ops.patientPublishedExamResults()
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { unavailable = true }
        finally { loading = false }
    }
    preview?.let { (resultId,file) ->
        key(ops,file.id) {
            PatientPrivateFilePreview("Mon résultat d’examen", {
                val session = ops.auth.currentAccessToken()
                val document=ops.backupPublishedExamFile(file.id)
                check(session==ops.auth.currentAccessToken())
                check(document.getString("file_id")==file.id && document.getString("result_id")==resultId)
                document.getString("mime") to NaxaBackupExamFile.bytes(document)
            }) { preview=null }
        }
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Mes résultats",style=MaterialTheme.typography.headlineSmall)
            TextButton(onClick={ revision++ },enabled=!loading) { Text("Actualiser") }
        }
        when {
            loading -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            unavailable -> item {
                Text("Impossible de consulter vos résultats. Réessayez dans un instant.",
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            results.isEmpty() -> item { Text("Aucun résultat publié pour le moment.") }
            else -> items(results,key={ it.id }) { result ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text(result.title,style=MaterialTheme.typography.titleMedium)
                        if (result.date.isNotBlank()) Text("Publié le " + result.date.split("-").reversed().joinToString("/"))
                        TextButton(onClick={ expanded = if (expanded == result.id) null else result.id }) {
                            Text(if (expanded == result.id) "Masquer le détail" else "Voir le détail")
                        }
                        if (expanded == result.id) {
                            if (result.report.isNotBlank()) { Text("Compte rendu",style=MaterialTheme.typography.titleSmall); Text(result.report) }
                            if (result.conclusion.isNotBlank()) { Text("Conclusion",style=MaterialTheme.typography.titleSmall); Text(result.conclusion) }
                            if (result.methodology.isNotBlank()) { Text("Méthode",style=MaterialTheme.typography.titleSmall); Text(result.methodology) }
                            if (result.fileNames.isNotEmpty()) {
                                Text("Pièces associées",style=MaterialTheme.typography.titleSmall)
                                result.attachments.forEach { file ->
                                    TextButton(onClick={preview=result.id to file}) { Text("Ouvrir : "+file.name) }
                                }
                                result.fileNames.filter { name -> result.attachments.none { it.name==name } }
                                    .forEach { Text(it) }
                            }
                            if (result.report.isBlank() && result.conclusion.isBlank() && result.methodology.isBlank() && result.fileNames.isEmpty()) {
                                Text("Ce résultat ne contient pas de compte rendu détaillé.")
                            }
                        }
                    }
                }
            }
        }
    }
}

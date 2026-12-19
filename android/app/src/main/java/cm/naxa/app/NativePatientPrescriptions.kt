package cm.naxa.app

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

internal enum class PrescriptionListState { LOADING, EMPTY, READY, ERROR }

internal fun prescriptionListState(count: Int, failed: Boolean = false) =
    if (failed) PrescriptionListState.ERROR else if (count == 0) PrescriptionListState.EMPTY else PrescriptionListState.READY

internal fun <T> currentPrescriptionOffice(offices: List<T>, previous: T?, id: (T) -> String): T? {
    val previousId=previous?.let(id)?.takeIf(String::isNotBlank) ?: return null
    return offices.firstOrNull { id(it)==previousId }
}

internal fun prescriptionDisplayName(value: String?): String? = value
    ?.substringAfterLast('/')?.substringAfterLast('\\')?.filterNot(Char::isISOControl)
    ?.trim()?.take(160)?.takeIf(String::isNotBlank)

internal object PatientPrescriptionFile {
    fun displayName(resolver: ContentResolver, uri: Uri): String? {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) return null
        return try {
            resolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use { cursor ->
                val column=cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (column >= 0 && cursor.moveToFirst()) prescriptionDisplayName(cursor.getString(column)) else null
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { null }
    }
    const val MAX = 10 * 1024 * 1024
    val mimeTypes = arrayOf("application/pdf", "image/jpeg", "image/png")
    fun extension(mime: String, bytes: ByteArray): String? {
        if (bytes.isEmpty() || bytes.size > MAX) return null
        fun begins(vararg signature: Int) =
            bytes.size > signature.size && signature.indices.all { (bytes[it].toInt() and 255) == signature[it] }
        return when {
            mime == "application/pdf" && begins(37,80,68,70,45) -> "pdf"
            mime == "image/jpeg" && begins(255,216,255) -> "jpg"
            mime == "image/png" && begins(137,80,78,71,13,10,26,10) -> "png"
            else -> null
        }
    }

    fun read(resolver: ContentResolver, uri: Uri): Pair<String,ByteArray> {
        require(uri.scheme == ContentResolver.SCHEME_CONTENT)
        val mime = requireNotNull(resolver.getType(uri))
        require(mime in mimeTypes)
        val data = requireNotNull(resolver.openInputStream(uri)).use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            try {
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    require(n <= MAX - output.size())
                    output.write(buffer, 0, n)
                }
                output.toByteArray()
            } finally { buffer.fill(0) }
        }
        if (extension(mime,data) == null) { data.fill(0); throw IllegalArgumentException() }
        return mime to data
    }
}

internal class NativePatientPrescriptionRepository(private val ops: NativeOperations) {
    private val http = OkHttpClient.Builder().callTimeout(45,TimeUnit.SECONDS)
        .retryOnConnectionFailure(false).followRedirects(false).followSslRedirects(false).build()
    private fun patient() {
        require(ops.profile.activeWorkspace=="client" && ops.profile.effectiveRole=="client")
        require(isNaxaUuid(ops.profile.userId))
    }
    suspend fun offices(): List<JSONObject> {
        patient()
        return ops.lookup("pharmacies","id,nom,ville",
            "actif" to "eq.true","visible_recherche" to "eq.true","archivee_le" to "is.null",
            "order" to "nom.asc","limit" to "100").filter { isNaxaUuid(it.optString("id")) }
    }
    suspend fun list(): List<JSONObject> {
        patient()
        val rows = JSONArray(ops.send("naxa_client_mes_ordonnances",JSONObject()))
        return List(rows.length()) { rows.getJSONObject(it) }
    }
    suspend fun open(id: String): Pair<String,ByteArray> = withContext(Dispatchers.IO) {
        patient()
        require(isNaxaUuid(id))
        val token=ops.auth.currentAccessToken()
        val row=list().single { it.optString("id")==id }
        check(token==ops.auth.currentAccessToken())
        val path=NaxaBackupPrescription.safePath(row.getString("document_ref"),ops.profile.userId,row.getString("pharmacie_id"))
        val root=BuildConfig.SUPABASE_URL.toHttpUrl()
        require(root.isHttps)
        val url=root.newBuilder().addPathSegments("storage/v1/object/authenticated/naxa-client-prescriptions")
            .apply { path.forEach { addPathSegment(it) } }.build()
        val request=Request.Builder().url(url).header("apikey",BuildConfig.SUPABASE_ANON_KEY)
            .header("Authorization","Bearer "+token).header("Cache-Control","no-store").build()
        val doc=http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Document inaccessible.")
            val body=requireNotNull(response.body)
            val mime=body.contentType()?.let { it.type+"/"+it.subtype }.orEmpty()
            require(mime in PatientPrescriptionFile.mimeTypes)
            require(body.contentLength()<=PatientPrescriptionFile.MAX)
            val bytes=body.byteStream().use { input ->
                val output=ByteArrayOutputStream()
                val buffer=ByteArray(8192)
                try {
                    while (true) {
                        val n=input.read(buffer)
                        if(n<0) break
                        require(n<=PatientPrescriptionFile.MAX-output.size())
                        output.write(buffer,0,n)
                    }
                    output.toByteArray()
                } finally { buffer.fill(0) }
            }
            if(PatientPrescriptionFile.extension(mime,bytes)==null) {bytes.fill(0);throw IOException("Format de document inconnu.")}
            mime to bytes
        }
        try { check(token==ops.auth.currentAccessToken()); doc }
        catch(e: Exception) { doc.second.fill(0); throw e }
    }

    suspend fun submit(pharmacy: String, mime: String, bytes: ByteArray, note: String) = withContext(Dispatchers.IO) {
        patient()
        val root = BuildConfig.SUPABASE_URL.toHttpUrl()
        val token = ops.auth.currentAccessToken()
        submitPatientPrescription(http,root,BuildConfig.SUPABASE_ANON_KEY,token,
            ops.profile.userId,pharmacy,mime,bytes,note) {
            token == ops.auth.currentAccessToken()
        }
    }
}

internal suspend fun submitPatientPrescription(
    http: OkHttpClient, root: okhttp3.HttpUrl, key: String, token: String,
    owner: String, pharmacy: String, mime: String, bytes: ByteArray, note: String,
    sessionUnchanged: suspend () -> Boolean
) {
    require(root.isHttps && isNaxaUuid(owner) && isNaxaUuid(pharmacy) && note.length<=2000)
    val ext=requireNotNull(PatientPrescriptionFile.extension(mime,bytes))
    val path=owner+"/"+pharmacy+"/"+UUID.randomUUID()+"."+ext
    fun request(url: okhttp3.HttpUrl) = Request.Builder().url(url)
        .header("apikey", key)
        .header("Authorization","Bearer "+token)
        .header("Cache-Control","no-store")
    val fileUrl = root.newBuilder().addPathSegments("storage/v1/object/naxa-client-prescriptions")
        .addPathSegments(path).build()
    http.newCall(request(fileUrl).header("x-upsert","false")
        .post(bytes.toRequestBody(mime.toMediaType())).build()).execute().use {
        if (!it.isSuccessful) throw IOException("Document non transmis.")
    }
    check(sessionUnchanged())
    val payload=JSONObject().put("p_pharmacie",pharmacy).put("p_document_path",path)
        .put("p_note",note.trim().takeIf(String::isNotBlank) ?: JSONObject.NULL)
    val rpc=root.newBuilder().addPathSegments("rest/v1/rpc/naxa_client_soumettre_ordonnance").build()
    http.newCall(request(rpc).post(payload.toString().toRequestBody("application/json".toMediaType())).build()).execute().use {
        // Never automatically retry or delete on an ambiguous submission. Consult the list first.
        if (!it.isSuccessful || !isNaxaUuid(it.body?.string().orEmpty().trim().trim('"'))) throw IOException("Transmission non confirmée.")
    }
}

@Composable
internal fun NativePatientPrescriptions(ops: NativeOperations) = key(ops) {
    val repo=remember(ops) { NativePatientPrescriptionRepository(ops) }
    val resolver=LocalContext.current.contentResolver
    val scope=rememberCoroutineScope()
    var historyState by remember { mutableStateOf(PrescriptionListState.LOADING) }
    var officeState by remember { mutableStateOf(PrescriptionListState.LOADING) }
    var records by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var offices by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var selected by remember { mutableStateOf<JSONObject?>(null) }
    var preview by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var uri by remember { mutableStateOf<Uri?>(null) }
    var note by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf("") }
    var uncertain by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    var refreshOffices by remember { mutableIntStateOf(0) }
    var displayName by remember(uri) { mutableStateOf<String?>(null) }
    LaunchedEffect(uri) {
        val document=uri ?: return@LaunchedEffect
        displayName=withContext(Dispatchers.IO) { PatientPrescriptionFile.displayName(resolver,document) }
    }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { result ->
        if (result != null && result.scheme == ContentResolver.SCHEME_CONTENT) uri = result
    }
    suspend fun reloadHistory(clearUncertainty: Boolean) {
        historyState=PrescriptionListState.LOADING
        try {
            records=repo.list()
            historyState=prescriptionListState(records.size)
            if(clearUncertainty && uncertain) {
                feedback=""
                uncertain=false
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { historyState=prescriptionListState(records.size, failed=true) }
    }
    LaunchedEffect(repo,refresh) { reloadHistory(clearUncertainty=true) }
    LaunchedEffect(repo,refreshOffices) {
        officeState=PrescriptionListState.LOADING
        try {
            offices=repo.offices()
            selected=currentPrescriptionOffice(offices,selected) { it.optString("id") }
            officeState=prescriptionListState(offices.size)
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) {
            offices=emptyList()
            selected=null
            officeState=prescriptionListState(0, failed=true)
        }
    }
    preview?.let { id -> PatientPrescriptionPreview(id,repo) { preview=null } }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp),
        contentPadding=PaddingValues(bottom=24.dp)) {
        item {
            Text("Mes ordonnances",style=MaterialTheme.typography.headlineSmall)
            Text("Choisissez la pharmacie qui pourra consulter votre document.")
            Box {
                OutlinedButton(onClick={menu=true},enabled=!busy && officeState==PrescriptionListState.READY) {
                    Text(selected?.optString("nom") ?: "Choisir la pharmacie")
                }
                DropdownMenu(menu,{menu=false}) {
                    offices.forEach { office ->
                        DropdownMenuItem(text={Text(listOf(office.optString("nom"),office.optString("ville"))
                            .filter(String::isNotBlank).joinToString(" · "))},onClick={selected=office;menu=false})
                    }
                }
            }
            when(officeState) {
                PrescriptionListState.LOADING -> Text("Chargement des pharmacies…")
                PrescriptionListState.EMPTY -> {
                    Text("Aucune pharmacie disponible pour recevoir une ordonnance.")
                    TextButton(onClick={officeState=PrescriptionListState.LOADING;refreshOffices++},enabled=!busy) {
                        Text("Actualiser les pharmacies")
                    }
                }
                PrescriptionListState.ERROR -> {
                    Text("Impossible de charger les pharmacies.",Modifier.semantics { liveRegion=LiveRegionMode.Polite })
                    TextButton(onClick={officeState=PrescriptionListState.LOADING;refreshOffices++},enabled=!busy) {
                        Text("Réessayer de charger les pharmacies")
                    }
                }
                PrescriptionListState.READY -> Unit
            }
            OutlinedButton(onClick={picker.launch(PatientPrescriptionFile.mimeTypes)},enabled=!busy && !uncertain) {
                Text(if(uri==null) "Joindre un PDF, JPEG ou PNG (10 Mo max.)" else "Remplacer le document joint")
            }
            if(uri!=null) {
                Text(displayName?.let { "Document joint : $it" } ?: "Document joint",
                    Modifier.semantics { liveRegion=LiveRegionMode.Polite })
                TextButton(onClick={uri=null},enabled=!busy && !uncertain) { Text("Retirer la pièce jointe") }
            }
            OutlinedTextField(note,{note=it.take(2000)},Modifier.fillMaxWidth(),enabled=!busy,label={Text("Note facultative")})
            Button(onClick={
                if(busy || uncertain || historyState==PrescriptionListState.LOADING || officeState!=PrescriptionListState.READY) return@Button
                val chosen=uri ?: return@Button
                val pharmacy=currentPrescriptionOffice(offices,selected) { it.optString("id") }
                    ?.optString("id") ?: return@Button
                val memo=note
                busy=true;feedback=""
                scope.launch {
                    try {
                        val (mime,bytes)=withContext(Dispatchers.IO) { PatientPrescriptionFile.read(resolver,chosen) }
                        try { repo.submit(pharmacy,mime,bytes,memo) } finally { bytes.fill(0) }
                        uri=null;note="";feedback="Ordonnance transmise."
                        // Refresh the actual server history, never create a second declaration.
                        reloadHistory(clearUncertainty=false)
                    } catch (e: CancellationException) { throw e }
                    catch (_: IllegalArgumentException) { feedback="Document refusé : PDF, JPEG ou PNG, 10 Mo maximum." }
                    catch (_: Exception) { uncertain=true;feedback="Transmission non confirmée. Actualisez votre liste avant un nouvel envoi." }
                    finally { busy=false }
                }
            },enabled=!busy && !uncertain && historyState!=PrescriptionListState.LOADING && officeState==PrescriptionListState.READY && uri!=null && selected!=null) { Text(if(busy) "Transmission…" else "Transmettre à la pharmacie") }
            OutlinedButton(onClick={
                if(busy || historyState==PrescriptionListState.LOADING) return@OutlinedButton
                historyState=PrescriptionListState.LOADING
                refresh++
            },enabled=!busy && historyState!=PrescriptionListState.LOADING) {
                Text(if(historyState==PrescriptionListState.ERROR) "Réessayer de charger les ordonnances" else "Actualiser mes ordonnances")
            }
            if(feedback.isNotBlank()) Text(feedback,Modifier.semantics { liveRegion=LiveRegionMode.Polite })
            when(historyState) {
                PrescriptionListState.LOADING -> {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("Chargement de vos ordonnances")
                }
                PrescriptionListState.EMPTY -> Text("Aucune ordonnance transmise.")
                PrescriptionListState.ERROR -> Text("Impossible d’actualiser vos ordonnances.",Modifier.semantics { liveRegion=LiveRegionMode.Polite })
                PrescriptionListState.READY -> Unit
            }
        }
        items(records,key={it.getString("id")}) { row ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(row.optString("pharmacie_nom"),style=MaterialTheme.typography.titleMedium)
                    Text(when {
                        row.optString("preparation_statut")=="complement_requis" -> "Complément demandé"
                        row.optString("statut")=="en_attente" -> "En attente du pharmacien"
                        row.optString("statut")=="validee" -> "Validée par le pharmacien"
                        row.optString("statut")=="rejetee" -> "Refusée"
                        row.optString("statut")=="expiree" -> "Expirée"
                        else -> "Statut à vérifier"
                    })
                    row.optString("created_at").takeIf { it.isNotBlank() && it != "null" }?.let { raw ->
                        val date = runCatching {
                            java.time.Instant.parse(raw).atZone(java.time.ZoneId.systemDefault())
                                .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy \'à\' HH:mm", java.util.Locale.FRENCH))
                        }.getOrDefault(raw)
                        Text("Enregistrée le " + date,style=MaterialTheme.typography.bodySmall)
                    }
                    for (field in listOf("motif_rejet","motif_complement")) {
                        if (!row.isNull(field)) row.optString(field).takeIf(String::isNotBlank)?.let { Text(it) }
                    }
                    val id=row.optString("id")
                    if(isNaxaUuid(id) && !row.isNull("document_ref") && row.optString("document_ref").isNotBlank()) {
                        OutlinedButton(onClick={preview=id},enabled=!busy) { Text("Ouvrir mon ordonnance") }
                    }
                }
            }
        }
    }
}

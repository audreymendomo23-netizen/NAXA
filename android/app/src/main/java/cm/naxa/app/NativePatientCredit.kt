package cm.naxa.app

import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.TimeUnit

internal object NativeCreditPolicy {
    const val MAX_BYTES = 10 * 1024 * 1024
    fun extension(mime: String?): String? = when (mime) {
        "application/pdf" -> "pdf"
        "image/jpeg" -> "jpg"
        "image/png" -> "png"
        "image/webp" -> "webp"
        else -> null
    }
    fun validProofPath(path: String): Boolean {
        val parts = path.split('/')
        return parts.size == 2 && isNaxaUuid(parts[0]) &&
            parts[1].matches(Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}[.](pdf|jpg|png|webp)"))
    }
    fun futureDate(value: String, today: LocalDate): Boolean =
        runCatching { LocalDate.parse(value).isAfter(today) }.getOrDefault(false)
    fun validPhone(value: String): Boolean = value.trim().matches(Regex("[+0-9][0-9 ()-]{7,23}"))
    fun validFile(mime: String, bytes: ByteArray): Boolean {
        if (bytes.isEmpty() || bytes.size > MAX_BYTES) return false
        fun starts(offset: Int, vararg values: Int): Boolean =
            bytes.size >= offset + values.size && values.indices.all { (bytes[offset + it].toInt() and 255) == values[it] }
        return when (mime) {
            "application/pdf" -> starts(0, 37, 80, 68, 70, 45)
            "image/jpeg" -> starts(0, 255, 216, 255)
            "image/png" -> starts(0, 137, 80, 78, 71, 13, 10, 26, 10)
            "image/webp" -> starts(0, 82, 73, 70, 70) && starts(8, 87, 69, 66, 80)
            else -> false
        }
    }
}
internal data class NativeCreditProof(val mime: String, val bytes: ByteArray)
internal class NativePatientCreditRepository(private val auth: AuthRepository) {
    private val http = OkHttpClient.Builder().callTimeout(45, TimeUnit.SECONDS)
        .followRedirects(false).followSslRedirects(false).build()
    private suspend fun request(resource: String, body: ByteArray? = null, mime: String = "application/json",
                                query: List<Pair<String, String>> = emptyList(), storage: Boolean = false): String {
        val token = auth.currentAccessToken()
        return withContext(Dispatchers.IO) {
            require(BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON_KEY.isNotBlank())
            val url = BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder().addPathSegments(resource)
                .apply { query.forEach { (k, v) -> addQueryParameter(k, v) } }.build()
            val req = Request.Builder().url(url).header("apikey", BuildConfig.SUPABASE_ANON_KEY)
                .header("Authorization", "Bearer $token").header("Cache-Control", "no-store")
            if (storage) req.header("x-upsert", "false")
            if (body == null) req.get() else req.post(body.toRequestBody(mime.toMediaType()))
            http.newCall(req.build()).execute().use {
                if (!it.isSuccessful) throw IOException("Opération crédit non confirmée. Vérifiez la demande avant de réessayer.")
                it.body?.string().orEmpty()
            }
        }
    }
    suspend fun readProof(resolver: ContentResolver, uri: Uri): NativeCreditProof = withContext(Dispatchers.IO) {
        val mime = resolver.getType(uri) ?: throw IOException("Format non identifié.")
        require(NativeCreditPolicy.extension(mime) != null) { "Justificatif non autorisé." }
        val output = ByteArrayOutputStream()
        resolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (output.size() + count > NativeCreditPolicy.MAX_BYTES) throw IOException("Justificatif supérieur à 10 Mo.")
                output.write(buffer, 0, count)
            }
        } ?: throw IOException("Justificatif illisible.")
        val bytes = output.toByteArray()
        require(NativeCreditPolicy.validFile(mime, bytes)) { "Contenu du justificatif invalide." }
        NativeCreditProof(mime, bytes)
    }
    fun newProofPath(clientId: String, mime: String): String {
        require(isNaxaUuid(clientId))
        return "$clientId/${UUID.randomUUID()}.${requireNotNull(NativeCreditPolicy.extension(mime))}"
    }
    suspend fun submit(pharmacyId: String, proofPath: String, proof: NativeCreditProof, items: List<NativeCartLine>,
                       phone: String, date: String): String {
        require(isNaxaUuid(pharmacyId) && NativeCreditPolicy.validProofPath(proofPath))
        require(items.size in 1..10 && items.all { it.pharmacyId == pharmacyId && it.isValid() })
        require(NativeCreditPolicy.validPhone(phone) && NativeCreditPolicy.futureDate(date, LocalDate.now(ZoneId.of("Africa/Douala"))))
        require(NativeCreditPolicy.validFile(proof.mime, proof.bytes))
        request("storage/v1/object/credit-marketplace-justificatifs/$proofPath", proof.bytes, proof.mime, storage = true)
        val lines = JSONArray().apply { items.forEach { put(JSONObject().put("produit_id", it.productId).put("quantite", it.quantity)) } }
        return call(pharmacyId, proofPath, lines, phone, date) ?: throw IOException("Référence de demande absente.")
    }
    suspend fun recover(pharmacyId: String, proofPath: String): String? =
        call(pharmacyId, proofPath, null, null, null)
    private suspend fun call(pharmacyId: String, proofPath: String, items: JSONArray?, phone: String?, date: String?): String? {
        require(isNaxaUuid(pharmacyId) && NativeCreditPolicy.validProofPath(proofPath))
        val body = JSONObject().put("p_pharmacie", pharmacyId).put("p_justificatif_path", proofPath)
            .put("p_items", items ?: JSONObject.NULL).put("p_telephone", phone ?: JSONObject.NULL)
            .put("p_date_remboursement", date ?: JSONObject.NULL)
        val result = JSONTokener(request("rest/v1/rpc/naxa_patient_credit_submit_once", body.toString().toByteArray())).nextValue()
        if (result == JSONObject.NULL) return null
        if (result is String && isNaxaUuid(result)) return result
        throw IOException("Réponse crédit illisible.")
    }
    suspend fun history(clientId: String): List<JSONArray> {
        require(isNaxaUuid(clientId))
        val common = listOf("client_id" to "eq.$clientId")
        val requests = request("rest/v1/client_credit_requests", query = common + listOf(
            "select" to "id,pharmacie_id,montant,statut,created_at,date_remboursement,reservation_id,origine",
            "origine" to "in.(marketplace,caisse)", "order" to "created_at.desc", "limit" to "100"))
        val accounts = request("rest/v1/client_credits", query = common + listOf(
            "select" to "id,pharmacie_id,plafond,solde,actif,updated_at", "order" to "updated_at.desc", "limit" to "100"))
        val operations = request("rest/v1/client_credit_operations", query = common + listOf(
            "select" to "id,pharmacie_id,nature,montant,reference,created_at", "nature" to "in.(credit,remboursement)",
            "order" to "created_at.desc", "limit" to "200"))
        return listOf(JSONArray(requests), JSONArray(accounts), JSONArray(operations))
    }
}

@Composable
internal fun NativeCreditDialog(pharmacyName: String, repository: NativePatientCreditRepository,
                                onSubmit: (NativeCreditProof, String, String) -> Unit, onClose: () -> Unit) {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var phone by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }
    var proof by remember { mutableStateOf<NativeCreditProof?>(null) }
    var reading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            reading = true; proof = null; error = null
            scope.launch {
                try { proof = repository.readProof(resolver, uri) }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { error = "Justificatif invalide : photo JPG, PNG, WebP ou PDF, 10 Mo maximum." }
                finally { reading = false }
            }
        }
    }
    AlertDialog(onDismissRequest = onClose, title = { Text("Achat à crédit · $pharmacyName") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("La demande est soumise à décision. Elle ne débite pas le stock et n’active pas le crédit à la soumission.")
                OutlinedTextField(phone, { phone = it.take(24) }, label = { Text("Téléphone") }, singleLine = true)
                OutlinedTextField(date, { date = it.take(10) }, label = { Text("Date de remboursement (AAAA-MM-JJ)") }, singleLine = true)
                OutlinedButton(enabled = !reading, onClick = { picker.launch(arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp")) }) {
                    Text(if (proof != null) "Remplacer le justificatif" else "Ajouter le justificatif")
                }
                if (proof != null) Text("Justificatif sélectionné")
                if (reading) CircularProgressIndicator()
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(enabled = !reading && proof != null && NativeCreditPolicy.validPhone(phone) &&
                NativeCreditPolicy.futureDate(date, LocalDate.now(ZoneId.of("Africa/Douala"))),
                onClick = { proof?.let { onSubmit(it, phone, date) } }) { Text("Soumettre la demande") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Retour") } })
}

@Composable
internal fun NativePatientCreditHistory(repository: NativePatientCreditRepository, clientId: String) {
    var expanded by remember(clientId) { mutableStateOf(false) }
    var refresh by remember(clientId) { mutableIntStateOf(0) }
    var data by remember(clientId) { mutableStateOf<List<JSONArray>?>(null) }
    var error by remember(clientId) { mutableStateOf(false) }
    LaunchedEffect(clientId, expanded, refresh) {
        if (expanded) {
            data = null; error = false
            try { data = repository.history(clientId) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = true }
        }
    }
    OutlinedButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Masquer mes crédits" else "Mes crédits et remboursements") }
    if (expanded) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { refresh++ }) { Text("Actualiser mes crédits") }
            if (error) Text("Suivi de crédit indisponible.", color = MaterialTheme.colorScheme.error)
            else if (data == null) CircularProgressIndicator()
            data?.let { rows ->
                val labels = listOf("Mes demandes", "Mes comptes de crédit", "Journal des opérations")
                rows.forEachIndexed { group, array ->
                    Text(labels[group], style = MaterialTheme.typography.titleMedium)
                    if (array.length() == 0) Text("Aucun élément enregistré.")
                    for (i in 0 until array.length()) {
                        val row = array.optJSONObject(i) ?: continue
                        val id = row.optString("id")
                        if (!isNaxaUuid(id)) continue
                        when (group) {
                            0 -> {
                                val status = when (row.optString("statut")) {
                                    "en_attente" -> "En attente de décision"
                                    "approuvee" -> "Approuvée"
                                    "rejetee" -> "Refusée"
                                    else -> "État à vérifier"
                                }
                                Text("Demande $id · $status · ${row.optLong("montant")} FCFA")
                                if (!row.isNull("date_remboursement")) Text("Échéance : ${row.optString("date_remboursement")}")
                            }
                            1 -> Text("Compte $id · Plafond ${row.optLong("plafond")} FCFA · Encours ${row.optLong("solde")} FCFA")
                            2 -> Text("${if (row.optString("nature") == "remboursement") "Remboursement" else "Achat à crédit"} · ${row.optLong("montant")} FCFA")
                        }
                    }
                }
            }
        }
    }
}

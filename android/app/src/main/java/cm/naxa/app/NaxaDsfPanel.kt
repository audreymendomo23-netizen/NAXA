package cm.naxa.app
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

@Composable
internal fun NaxaDsfPanel(ops: NativeOperations) {
    val pharmacy = ops.profile.activePharmacyId
    val scope = rememberCoroutineScope()
    var status by remember(pharmacy, ops.profile.userId) { mutableStateOf<JSONObject?>(null) }
    var result by remember(pharmacy, ops.profile.userId) { mutableStateOf<JSONObject?>(null) }
    var message by remember(pharmacy, ops.profile.userId) { mutableStateOf("") }
    var busy by remember(pharmacy, ops.profile.userId) { mutableStateOf(false) }
    var year by remember(pharmacy) { mutableStateOf(java.util.Calendar.getInstance().get(java.util.Calendar.YEAR).toString()) }
    var kind by remember(pharmacy) { mutableStateOf("dsf") }
    var username by remember(pharmacy, ops.profile.userId) { mutableStateOf("") }
    var password by remember(pharmacy, ops.profile.userId) { mutableStateOf("") }
    var confirmDisconnect by remember(pharmacy) { mutableStateOf(false) }
    var selectedPreparation by remember(pharmacy) { mutableStateOf<String?>(null) }
    val http = remember { OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).callTimeout(40, TimeUnit.SECONDS).build() }
    suspend fun call(body: JSONObject? = null): JSONObject {
        require(pharmacy != null && isNaxaUuid(pharmacy))
        val live = requireNotNull(ops.auth.restoreSession())
        require(live.userId == ops.profile.userId && live.effectiveRole == ops.profile.effectiveRole && live.activePharmacyId == pharmacy && live.effectiveRole in setOf("promoteur", "comptable"))
        val token = ops.auth.currentAccessToken()
        val url = BuildConfig.NAXA_BASE_URL.trimEnd('/').toHttpUrl().newBuilder().addPathSegments("api/v1/fiscal/dsf").addQueryParameter("pharmacy", pharmacy).build()
        require(url.isHttps)
        val data = withContext(Dispatchers.IO) {
            val req = Request.Builder().url(url).header("Authorization", "Bearer " + token).header("Cache-Control", "no-store")
            if (body != null) req.post(body.toString().toRequestBody("application/json".toMediaType()))
            http.newCall(req.build()).execute().use { r ->
                val json = JSONObject(requireNotNull(r.body).string())
                if (!r.isSuccessful) throw IllegalStateException(json.optString("code", "DSF_UNAVAILABLE"))
                json
            }
        }
        val after = requireNotNull(ops.auth.restoreSession())
        require(after.userId == live.userId && after.effectiveRole == live.effectiveRole && after.activePharmacyId == pharmacy)
        require(data.getString("pharmacy") == pharmacy)
        return data
    }
    fun action(name: String) {
        if (busy) return
        busy = true; message = ""; result = null
        scope.launch {
            try {
                val payload = JSONObject().put("action", name)
                if (name == "configure") { payload.put("username", username).put("password", password); password = "" }
                else if (name == "prepare" || name == "history") payload.put("year", requireNotNull(year.toIntOrNull())).put("type", kind)
                result = call(payload)
                if (name != "history") status = call()
                message = when (name) {
                    "configure" -> "Configuration enregistrée, connexion DGI non attestée."
                    "disconnect" -> "Configuration supprimée."
                    "prepare" -> "Préparation comptable enregistrée, non soumise."
                    else -> "Consultation DGI terminée."
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { message = when(e.message) {
                "DSF_HTTPS_NOT_QUALIFIED" -> "Connexion DGI suspendue : HTTPS à qualifier."
                "DSF_ACCOUNTING_INCOMPLETE" -> "Sources comptables incomplètes."
                "DSF_VAULT_NOT_CONFIGURED" -> "Coffre serveur non configuré."
                else -> "Opération indisponible ou refusée. Vérifiez les droits et la configuration."
            } } finally { busy = false; password = "" }
        }
    }
    var retry by remember(pharmacy,ops.profile.userId) { mutableIntStateOf(0) }
    LaunchedEffect(pharmacy, ops.profile.userId, ops.profile.effectiveRole,retry) {
        message=""
        busy = true
        try { status = call() } catch (e: CancellationException) { throw e }
        catch (_: Exception) { message = "Module DSF non disponible sur ce serveur." }
        finally { busy = false }
    }
    HorizontalDivider()
    Text("Déclaration statistique et fiscale", style = MaterialTheme.typography.titleLarge)
    Text("Préparation annuelle par officine. Aucune soumission automatique.")
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    val state = status
    if (message.isNotBlank()) {
        if(state==null && !busy) RecoveryNotice(message) { retry++ } else Text(message)
    }
    var excel by remember(pharmacy,ops.profile.userId) { mutableStateOf(false) }
    val showExcel = excel || (state==null && !busy)
    if(state!=null) DsfMethodSwitch(showExcel,!busy) { next ->
        if(excel!=next) { excel=next; password="" }
    }
    if (state != null) {
        // Keep the active editor mounted when consulting the alternate method.
        Column(dsfPane(!showExcel), verticalArrangement=Arrangement.spacedBy(12.dp)) {
        var details by remember{mutableStateOf(false)}
        OutlinedCard(Modifier.fillMaxWidth()){
            Column(Modifier.padding(12.dp)){
                Text("Télétransmission DGI",style=MaterialTheme.typography.titleMedium)
                Text("Dépôt officiel indisponible · préparation locale uniquement")
                TextButton(onClick={details=!details}){Text(if(details)"Masquer les contrôles" else "Voir les prérequis")}
                if(details){
                    Text(if(state.optBoolean("vaultReady"))"Clé du coffre configurée" else "Clé du coffre à configurer")
                    Text(if(state.optBoolean("configured"))"Identifiants API enregistrés" else "Identifiants API à enregistrer")
                    Text(if(state.optBoolean("liveReadEnabled"))"Lecture distante activée, connexion à vérifier" else "Lecture distante désactivée")
                    Text("À confirmer avant envoi : contrat de soumission, exercice accepté et accusé de réception. Seul le comptable habilité pourra valider le dépôt.")
                }
            }
        }
        var setup by remember(pharmacy,ops.profile.userId) { mutableStateOf(false) }
        if (state.optBoolean("canConfigure")) {
            OutlinedButton(onClick={setup=!setup; password=""},enabled=!busy) {
                Text(if(setup) "Fermer les paramètres DGI" else "Paramètres de connexion DGI")
            }
        }
        if (state.optBoolean("canConfigure") && setup) {
            OutlinedTextField(username, { username = it }, label = { Text("Identifiant API DGI") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(password, { password = it }, label = { Text("Mot de passe API dédié") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
            Button(onClick = { action("configure") }, enabled = !busy && state.optBoolean("vaultReady") && username.isNotBlank() && password.isNotBlank()) { Text("Enregistrer la configuration") }
            if (state.optBoolean("configured")) OutlinedButton(onClick = { confirmDisconnect = true }, enabled = !busy) { Text("Retirer la configuration") }
        }
        Text("Préparer l’exercice",style=MaterialTheme.typography.titleMedium)
        OutlinedTextField(year, { if(it.length <= 4 && it.all(Char::isDigit)) {year = it;result=null} },enabled=!busy, label = { Text("Exercice") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
        if(year.length==4 && (year.toIntOrNull() ?: 0) !in 2000..2100)
            Text("Choisissez un exercice entre 2000 et 2100.",color=MaterialTheme.colorScheme.error)
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("dsf", "dsfstp", "obnlpda").forEach { item ->
                FilterChip(selected = kind == item, onClick = { kind = item;result=null }, label = { Text(item.uppercase()) }, enabled = !busy)
            }
        }
        Text("Le régime et les rubriques officielles doivent être confirmés par le comptable.")
        Button(onClick = { action("prepare") }, enabled = !busy && state.optBoolean("canPrepare") && (year.toIntOrNull() ?: 0) in 2000..2100) { Text("Préparer depuis la comptabilité") }
        if (!state.optBoolean("canPrepare")) Text("Préparation réservée au comptable affecté disposant du droit d’écriture.")
        OutlinedButton(onClick = { action("history") }, enabled = !busy && state.optBoolean("configured") && state.optBoolean("liveReadEnabled") && (year.toIntOrNull() ?: 0) in 2000..2100) { Text("Consulter les déclarations DGI") }
        result?.takeIf { it.has("total") }?.let { Text("Déclarations DGI : " + it.optInt("total") + " (détails à qualifier)") }
        Text("Préparations locales", style = MaterialTheme.typography.titleMedium)
        val drafts = state.optJSONArray("preparations")
        if (drafts == null || drafts.length() == 0) Text("Aucune préparation")
        else for (i in 0 until drafts.length()) {
            val draft = drafts.optJSONObject(i) ?: continue
            val summary = draft.optJSONObject("summary") ?: continue
            OutlinedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
                Text(draft.optString("exercise") + " · " + draft.optString("declaration_type").uppercase(),style=MaterialTheme.typography.titleMedium)
                DetailFields(listOf("Écritures" to summary.valueOfField("entryCount"),
                    "Débit" to summary.valueOfField("totalDebitFcfa").takeIf { it.isNotBlank() }?.let { "$it FCFA" }.orEmpty()))
                val comparative = summary.optJSONArray("comparatives")
                if (comparative != null) for (j in 0 until comparative.length()) {
                    val row = comparative.optJSONObject(j) ?: continue
                    Text(row.optString("year") + " · Mouvements débit : " + row.optString("totalDebitFcfa") + " FCFA · " + if (row.optBoolean("periodsClosed")) "clôturé" else "à vérifier", style = MaterialTheme.typography.bodySmall)
                }
                val closure=summary.optJSONObject("closureEvidence")
                if(closure!=null){
                    Text(if(closure.optBoolean("attested"))"Contrôles comptables de fin d’exercice attestés" else "Contrôles de fin d’exercice à compléter : "+(closure.optJSONArray("missing")?.length()?:0)+"/7",style=MaterialTheme.typography.bodySmall)
                }
                Text("Non soumise · correspondance fiscale à valider")
                TextButton(onClick = { selectedPreparation = draft.optString("id") }, enabled = !busy && selectedPreparation==null) { Text(if(selectedPreparation==draft.optString("id")) "Rubriques ouvertes" else "Ouvrir les rubriques locales") }
            } }
        }
        selectedPreparation?.let { id -> key(id) { NaxaDsfPageEditor(id, state.optBoolean("canEdit"), ops.profile.effectiveRole == "comptable" && state.optBoolean("canEdit"), { payload -> call(payload) }, { selectedPreparation = null }) } }
        Text("Transmission, modification et suppression DGI verrouillées jusqu’à qualification.")
        }
    }
    key(pharmacy, ops.profile.userId, ops.profile.effectiveRole) {
        Column(dsfPane(showExcel)) {
            NaxaDsfWorkbookPanel(ops, state?.optBoolean("canPrepare")==true, state!=null)
        }
    }
    if (confirmDisconnect) AlertDialog(onDismissRequest = { confirmDisconnect = false }, title = { Text("Retirer les identifiants API ?") }, text = { Text("Les préparations locales restent conservées.") }, confirmButton = { TextButton(onClick = { confirmDisconnect = false; action("disconnect") }) { Text("Retirer") } }, dismissButton = { TextButton(onClick = { confirmDisconnect = false }) { Text("Annuler") } })
}

private fun dsfPane(visible:Boolean):Modifier = if(visible) Modifier.fillMaxWidth()
    else Modifier.height(0.dp).clipToBounds().clearAndSetSemantics {}

@Composable
internal fun DsfMethodSwitch(excel:Boolean,enabled:Boolean,select:(Boolean)->Unit) {
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            FilterChip(!excel,{select(false)},label={Text("Comptabilité")},enabled=enabled)
            FilterChip(excel,{select(true)},label={Text("Classeur Excel")},enabled=enabled)
        }
        Text(if(excel) "Téléchargez un modèle, remplissez-le et importez-le pour relecture."
             else "Partez des écritures de l’officine et vérifiez chaque rubrique avant validation.",
             style=MaterialTheme.typography.bodyMedium,color=NaxaMuted)
    }
}

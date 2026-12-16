package cm.naxa.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val AGENTS = "admin/support-agents"
private const val INBOX = "admin/messagerie"
private const val TICKET = "support-agent/ticket"
private const val VIEW = "ticket_view_assigned"
private const val NOTE = "ticket_internal_note"
private class StaffError(message: String, val reset: Boolean = false) : Exception(message)

// Agent identities have no profiles row. These routes authenticate an isolated SSR session.
private class StaffSession : CookieJar {
    private val jar = mutableListOf<Cookie>()
    private val http = OkHttpClient.Builder().cookieJar(this).followRedirects(false)
        .retryOnConnectionFailure(false).callTimeout(25, TimeUnit.SECONDS).build()
    @Synchronized override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        for (cookie in cookies) {
            jar.removeAll { it.name == cookie.name && it.path == cookie.path && it.domain == cookie.domain }
            if (cookie.expiresAt > System.currentTimeMillis()) jar.add(cookie)
        }
    }
    @Synchronized override fun loadForRequest(url: HttpUrl) =
        jar.filter { it.matches(url) && it.expiresAt > System.currentTimeMillis() }

    suspend fun request(path: String, body: JSONObject? = null, patch: Boolean = false) = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(BuildConfig.NAXA_BASE_URL.trimEnd('/') + "/api/" + path)
        if (body != null) request.method(if (patch) "PATCH" else "POST",
            body.toString().toRequestBody("application/json".toMediaType()))
        http.newCall(request.build()).execute().use { response ->
            val json = JSONObject(response.body?.string().orEmpty())
            if (!response.isSuccessful) throw StaffError(json.optString("error", "Action refusée."),
                response.code in setOf(401,403) && path != "auth/login")
            if (body != null && !json.optBoolean(if (path == "auth/login") "ok" else "success"))
                throw StaffError("Opération non confirmée.")
            json
        }
    }
}

internal fun validStaffPassword(password: String, confirmation: String, consent: Boolean) =
    consent && password == confirmation && password.length in 12..128 &&
        password.any { it in 'A'..'Z' } && password.any { it in 'a'..'z' } && password.any { it in '0'..'9' }

internal fun staffCanSend(admin: Boolean, type: String, status: String, permissions: Set<String>, note: Boolean): Boolean {
    if (admin) return !note && (status == "ouvert" ||
        type == "support_naxa" && status in setOf("en_cours","en_attente_client","resolu"))
    return type == "support_naxa" && status in setOf("ouvert","en_cours","en_attente_client") &&
        VIEW in permissions && (if (note) NOTE else "ticket_reply") in permissions
}

private fun JSONObject.grants(): Set<String> {
    val array = getJSONArray("permissions")
    return List(array.length()) { array.getString(it) }.toSet()
}

private enum class StaffView { LOGIN, ACTIVATE, HOME, AGENTS, INBOX, THREAD }

@Composable
internal fun StaffAgentLogin(back: () -> Unit) = StaffWorkspace(null, back)

@Composable
internal fun StaffSupportPage(ops: NativeOperations, back: () -> Unit) {
    if (NaxaNativeRole.supportsAdminWorkspace(ops.profile.effectiveRole, ops.profile.activeWorkspace))
        key(ops.profile.userId) { StaffWorkspace(ops, back) }
    else TextButton(back) { Text("Accès administrateur requis · Retour") }
}

@Composable
private fun StaffWorkspace(ops: NativeOperations?, back: () -> Unit) {
    val termsContext = LocalContext.current
    var showTerms by remember { mutableStateOf(false) }
    if (showTerms) NativeTermsSheet(onDismiss = { showTerms = false })
    val admin = ops != null
    val scope = rememberCoroutineScope()
    var session by remember { mutableStateOf(StaffSession()) }
    var view by remember { mutableStateOf(StaffView.LOGIN) }
    var grants by remember { mutableStateOf(emptySet<String>()) }
    var available by remember { mutableStateOf(false) }
    var rows by remember { mutableStateOf(emptyList<JSONObject>()) }
    var queue by remember { mutableStateOf(emptyList<JSONObject>()) }
    var calls by remember { mutableStateOf(emptyList<JSONObject>()) }
    var ticket by remember { mutableStateOf(JSONObject()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    var temporary by remember { mutableStateOf("") }
    var activationV2 by remember { mutableStateOf(false) }
    LaunchedEffect(admin) { if(admin)activationV2=ProfessionalActivationTransport().available() }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var consent by remember { mutableStateOf(false) }
    var doc by remember { mutableStateOf<String?>(null) }
    var backupOwner by remember { mutableStateOf<String?>(null) }

    fun run(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = ""
        notice = ""
        scope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (e: StaffError) {
                error = e.message.orEmpty()
                if (e.reset) {
                    view = StaffView.LOGIN
                    session = StaffSession()
                    temporary = ""
                    password = ""
                    confirmation = ""
                    consent = false
                    rows = emptyList()
                    queue = emptyList()
                    calls = emptyList()
                    grants = emptySet()
                    ticket = JSONObject()
                }
            } catch (_: Exception) { error = "Connexion interrompue. Actualisez avant de réessayer." }
            finally { busy = false }
        }
    }

    suspend fun load(target: StaffView, selected: JSONObject = ticket) {
        val id = selected.optString("id")
        if (target == StaffView.THREAD) require(isNaxaUuid(id))
        if (!admin) {
            val me = session.request("support-agent/session")
            val agent = me.getJSONObject("agent")
            check(agent.getString("status") == "active")
            if (agent.getBoolean("must_change_password") || agent.isNull("consent_accepted_at") || agent.optString("consent_accepted_at").isBlank()) {
                view = StaffView.ACTIVATE
                return
            }
            grants = me.grants()
            available = agent.getString("presence") == "available"
        }
        val records = when (target) {
            StaffView.AGENTS -> session.request(AGENTS).getJSONArray("agents").marketRecords()
            StaffView.INBOX -> {
                session.request(AGENTS) // Verify current administrator session before the RLS read.
                requireNotNull(ops).lookup("tickets_support","id,sujet,type,statut,reference_code,categorie,last_activity_at",
                    "order" to "last_activity_at.desc","limit" to "150")
            }
            StaffView.HOME -> if (admin) emptyList() else {
                queue = if ("queue_view" in grants) session.request("support-agent/queue")
                    .getJSONArray("tickets").marketRecords() else emptyList()
                calls = if ("audio_call" in grants && VIEW in grants) session.request("support-agent/calls")
                    .getJSONArray("calls").marketRecords() else emptyList()
                if (VIEW in grants) session.request("support-agent/assigned").getJSONArray("tickets").marketRecords() else emptyList()
            }
            StaffView.THREAD -> {
                val data = session.request((if (admin) INBOX else TICKET) + "?ticket_id=$id")
                val current = if (admin) requireNotNull(ops).lookup("tickets_support",
                    "id,sujet,type,statut,reference_code","id" to "eq.$id").single() else data.getJSONObject("ticket")
                check(current.getString("id") == id)
                val messages = data.getJSONArray("messages").marketRecords()
                check(messages.all { it.getString("ticket_id") == id })
                ticket = current
                messages.filter { admin || NOTE in grants || !it.getBoolean("interne") }
            }
            else -> emptyList()
        }
        rows = records
        view = target
    }
    fun leave() {
        if (doc != null) doc = null
        else if (!busy) when (view) {
            StaffView.THREAD -> run { load(if (admin) StaffView.INBOX else StaffView.HOME) }
            StaffView.AGENTS, StaffView.INBOX -> run { load(StaffView.HOME) }
            else -> back()
        }
    }

    val window = LocalView.current
    LaunchedEffect(view, window) {
        if (!admin && view == StaffView.HOME) {
            while (isActive) {
                delay(5000)
                if (window.hasWindowFocus() && !busy && error.isEmpty() && view == StaffView.HOME) {
                    run { load(StaffView.HOME) }
                }
            }
        }
    }
    val backup=backupOwner
    if(backup!=null){
        key(backup){
            NaxaPersonalBackupScreen(backup,back={backupOwner=null},snapshot={
                val agent=session.request("support-agent/session").getJSONObject("agent")
                check(agent.getString("user_id")==backup&&agent.getString("status")=="active"&&
                    !agent.getBoolean("must_change_password")&&!agent.isNull("consent_accepted_at")&&agent.optString("consent_accepted_at").isNotBlank())
                JSONObject().put("id",backup).put("first_name",agent.optString("first_name"))
                    .put("last_name",agent.optString("last_name"))
            })
        }
        return
    }
    BackHandler { leave() }
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().padding(16.dp)) {
        Row {
            TextButton({ leave() }, enabled = !busy) { Text(if (view == StaffView.HOME) "Quitter le support" else "Retour") }
            if (view !in setOf(StaffView.LOGIN, StaffView.ACTIVATE) && doc == null)
                TextButton({ run { load(view) } }, enabled = !busy) { Text("Actualiser") }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
        if (notice.isNotEmpty()) Text(notice)
        doc?.let { asset ->
            val context = LocalContext.current
            Text(remember(asset) { context.assets.open(asset).bufferedReader().use { it.readText() } },
                Modifier.verticalScroll(rememberScrollState()))
            return@Column
        }
        if (temporary.isNotEmpty()) AlertDialog(onDismissRequest = {}, title = { Text("Accès provisoires") },
            text = { Text("À transmettre de façon sécurisée. Affichage unique.\n$temporary") },
            confirmButton = { TextButton({ temporary = "" }) { Text("Masquer définitivement") } })
        key(view) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if(view==StaffView.LOGIN || view==StaffView.ACTIVATE) AccountBanner(R.drawable.naxa_record,
                    if (admin) "Administration du support" else "Service client NAXA")
                else if(view!=StaffView.THREAD) AccountHeading(if (admin) "Assistance" else "Service client",Icons.Rounded.HeadsetMic)
                when (view) {
                    StaffView.LOGIN, StaffView.ACTIVATE -> {
                        val activate = view == StaffView.ACTIVATE
                        if (activate) Text("Activation · 12 à 128 caractères avec majuscule, minuscule et chiffre.")
                        else if (admin) Text("Confirmez votre mot de passe administrateur pour ouvrir la session du support.")
                        else OutlinedTextField(username, { username = it }, enabled = !busy, label = { Text("Nom d’utilisateur Agent") })
                        StaffPassword(if (activate) "Nouveau mot de passe" else "Mot de passe", password, busy) { password = it }
                        if (activate) {
                            StaffPassword("Confirmation", confirmation, busy) { confirmation = it }
                            TextButton({ doc = "politique-confidentialite.txt" }) { Text("Politique de confidentialité") }
                            Row {
                                Checkbox(consent, { consent = it }, enabled = !busy)
                                Text("J’accepte la politique de confidentialité.")
                            }
                        }
                        NativeTermsNotice(onOpen = { showTerms = true })
                        Button({
                            recordNativeTermsContinuation(termsContext)
                            run {
                                if (activate) {
                                    session.request("support-agent/password", JSONObject().put("password",password)
                                        .put("confirmation",confirmation).put("consent_accepted",consent))
                                    notice = "Compte activé."
                                } else {
                                    val user = ops?.ownProfile()?.getString("username") ?: username.trim()
                                    session = StaffSession()
                                    val auth = session.request("auth/login", JSONObject().put("username",user)
                                        .put("password",password).put("remember",false))
                                    if (auth.getString("espace") != (if (admin) "admin" else "support_agent"))
                                        throw StaffError("Compte non autorisé dans cet espace.", true)
                                }
                                password = ""
                                confirmation = ""
                                view = StaffView.HOME
                                load(StaffView.HOME)
                            }
                        }, enabled = !busy && if (activate) validStaffPassword(password, confirmation, consent)
                            else (admin || username.isNotBlank()) && password.isNotEmpty()) {
                            Text(if (activate) "Activer mon compte" else "Se connecter")
                        }
                    }
                    StaffView.AGENTS -> StaffAgents(rows, busy, activationV2) { body, patch, done ->
                        run {
                            val result = session.request(AGENTS, body, patch)
                            if (!patch) temporary = if(result.optString("activation_protocol")=="v2")
                                "Identifiant : "+result.getJSONObject("agent").getString("username").uppercase()+"\nCode temporaire : "+result.getString("activation_code")
                                else result.getString("temporary_password")
                            done()
                            notice = if (patch) "Compte mis à jour." else "Agent créé."
                            load(view)
                        }
                    }
                    StaffView.HOME, StaffView.INBOX -> if (view == StaffView.HOME && admin) {
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                            listOf(StaffView.AGENTS to "Agents",StaffView.INBOX to "Messagerie").forEach { (target,label) ->
                                FilledTonalButton({run {load(target)}},Modifier.weight(1f).heightIn(min=104.dp),
                                    shape=MaterialTheme.shapes.large,enabled=!busy) {
                                    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
                                        Icon(if(target==StaffView.AGENTS)Icons.Rounded.Groups else Icons.Rounded.Forum,null)
                                        Text(label)
                                    }
                                }
                            }
                        }
                    } else {
                        if (!admin) {
                            Button({ run {
                                session.request("support-agent/presence", JSONObject().put("presence",
                                    if (available) "unavailable" else "available"), true)
                                load(view)
                            } }, enabled = !busy) { Text(if (available) "Passer indisponible" else "Me rendre disponible") }
                            TextButton(enabled=!busy,onClick={run{
                                val agent=session.request("support-agent/session").getJSONObject("agent")
                                check(agent.getString("status")=="active"&&!agent.getBoolean("must_change_password")&&!agent.isNull("consent_accepted_at"))
                                backupOwner=agent.getString("user_id").also{require(isNaxaUuid(it))}
                            }}){Text("Sauvegarde Google Drive")}
                            NativeReleaseSettingsButton()
                            if (calls.isNotEmpty()) Text("Appels entrants à traiter sur le Web")
                            calls.forEach { Text(it.getJSONObject("ticket").getString("sujet")) }
                        }
                        Text(if (admin) "Messagerie" else "Mes dossiers", style = MaterialTheme.typography.titleLarge)
                        var ticketSearch by remember { mutableStateOf("") }
                        val matchingTickets=rows.filter { it.summary().matchesNaxaQuery(ticketSearch) }
                        if(rows.size>4 || ticketSearch.isNotEmpty()) {
                            LocalSearch("Référence, sujet ou statut",ticketSearch) { ticketSearch=it }
                            if(ticketSearch.isNotBlank()) ResultCount(matchingTickets.size,rows.size) { ticketSearch="" }
                        }
                        if (rows.isEmpty() && !busy) Text("Aucun dossier.")
                        else if(matchingTickets.isEmpty() && !busy) WorkEmpty("Aucun dossier pour cette recherche.")
                        matchingTickets.forEach { item ->
                            HorizontalDivider()
                            TextButton({ run { load(StaffView.THREAD,item) } },Modifier.fillMaxWidth(),enabled=!busy) {
                                Text(item.summary(),Modifier.weight(1f),color=NaxaInk)
                                Icon(Icons.Rounded.ChevronRight,"Ouvrir")
                            }
                        }
                        if (!admin && "queue_view" in grants) {
                            Text("File centrale", style = MaterialTheme.typography.titleLarge)
                            if (queue.isEmpty()) Text("Aucune demande en attente.")
                            queue.forEach { item ->
                                Text(item.summary())
                                Button({ run {
                                    session.request("support-agent/claim", JSONObject().put("ticket_id",item.getString("id")))
                                    notice = "Dossier attribué."
                                    load(view)
                                } }, enabled = !busy && VIEW in grants) { Text("Prendre en charge") }
                            }
                        }
                    }
                    StaffView.THREAD -> StaffThread(ticket, rows, admin, grants, busy) { body, patch, done ->
                        run {
                            session.request(if (admin) INBOX else TICKET, body.put("ticket_id",ticket.getString("id")), patch)
                            done()
                            notice = if (patch) "Statut mis à jour." else "Message enregistré."
                            load(view)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaffPassword(title: String, value: String, busy: Boolean, change: (String) -> Unit) {
    OutlinedTextField(value, change, enabled = !busy, singleLine = true, label = { Text(title) },
        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
}

private fun JSONObject.summary() = listOf("reference_code","sujet","statut").mapNotNull {
    if (isNull(it)) null else getString(it).replace('_',' ')
}.joinToString(" · ")

private typealias StaffSubmit = (JSONObject, Boolean, () -> Unit) -> Unit

@Composable
private fun StaffThread(ticket: JSONObject, messages: List<JSONObject>, admin: Boolean, grants: Set<String>,
                        busy: Boolean, submit: StaffSubmit) {
    val type = if (admin) ticket.getString("type") else "support_naxa"
    val status = ticket.getString("statut")
    var content by remember { mutableStateOf("") }
    var note by remember { mutableStateOf(false) }
    val uri = LocalUriHandler.current
    var attachmentError by remember { mutableStateOf(false) }
    Text(ticket.summary(), style = MaterialTheme.typography.titleLarge)
    if (admin && type == "support_naxa") {
        mapOf("en_cours" to "Prendre en charge", "en_attente_client" to "Attendre le client",
            "resolu" to "Marquer résolu", "ferme" to "Clôturer").forEach { (key,label) ->
            if (status != key) OutlinedButton({ submit(JSONObject().put("statut",key), true) {} }, enabled = !busy) { Text(label) }
        }
    }
    if (messages.isEmpty()) Text("Aucun message.")
    messages.forEach { message ->
        HorizontalDivider()
        val author = if (message.optBoolean("interne")) "Note interne" else message.optString("authorLabel","Message")
        Surface(Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium,
            color=if(message.optBoolean("interne")) NaxaAmber else NaxaCard,
            contentColor=if(message.optBoolean("interne")) NaxaOnAmber else NaxaInk) {
            Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                Text("$author · " + message.optString("created_at"), style = MaterialTheme.typography.labelMedium)
                Text(message.optString("contenu"))
            }
        }
        val url = message.optString("attachmentUrl")
        if ((admin || "attachments_read" in grants) && url.startsWith(BuildConfig.SUPABASE_URL.trimEnd('/') + "/storage/v1/object/sign/")) {
            TextButton({ attachmentError = runCatching { uri.openUri(url) }.isFailure }) {
                Text(message.optString("piece_jointe_nom","Pièce jointe"))
            }
        }
    }
    if (attachmentError) Text("Impossible d’ouvrir la pièce jointe.")
    if (!admin && NOTE in grants) Row {
        Checkbox(note, { note = it }, enabled = !busy && content.isEmpty())
        Text("Note interne uniquement")
    }
    if (staffCanSend(admin,type,status,grants,note)) {
        OutlinedTextField(content, { if (it.length <= 2000) content = it }, enabled = !busy,
            label = { Text(if (note) "Note privée" else "Réponse au demandeur") })
        Button({
            submit(JSONObject().put("contenu",content.trim()).put("interne",note), false) { content = "" }
        }, enabled = !busy && content.isNotBlank()) { Text(if (note) "Ajouter la note" else "Envoyer la réponse") }
    } else Text("Réponse indisponible pour ce statut ou ces droits.")
}

private val staffRights = linkedMapOf(VIEW to "Lire les dossiers attribués", "queue_view" to "Consulter la file",
    "ticket_reply" to "Répondre", NOTE to "Notes internes", "attachments_read" to "Pièces jointes", "audio_call" to "Appels audio")

@Composable
private fun StaffAgents(agents: List<JSONObject>, busy: Boolean, activationV2:Boolean, submit: StaffSubmit) {
    var selected by remember { mutableStateOf<String?>(null) }
    Text("Agents du service client", style = MaterialTheme.typography.titleLarge)
    if (selected == null) {
        Button({ selected = "" }, enabled = !busy) { Text("Créer un agent") }
        if (agents.isEmpty()) Text("Aucun agent.")
        agents.forEach {
            OutlinedButton({ selected = it.getString("user_id") }, enabled = !busy) {
                Text(listOf("first_name","last_name","username","status","presence").joinToString(" · ") { k -> it.optString(k) })
            }
        }
        return
    }
    val agent = agents.singleOrNull { it.getString("user_id") == selected }
    TextButton({ selected = null }, enabled = !busy) { Text("Retour aux agents") }
    if (selected != "" && agent == null) { Text("Agent indisponible."); return }
    key(agent) {
        var rights by remember { mutableStateOf(agent?.grants() ?: setOf(VIEW,"queue_view","ticket_reply")) }
        val fields = remember { mutableStateMapOf<String,String>() }
        if (agent == null) {
            mapOf("username" to "Identifiant","email" to "Adresse e-mail","first_name" to "Prénom","last_name" to "Nom",
                "date_of_birth" to "Naissance (AAAA-MM-JJ)").forEach { (key,label) ->
                if(!activationV2 || key!="username") OutlinedTextField(fields[key].orEmpty(), { fields[key] = it }, enabled = !busy, label = { Text(label) })
            }
        } else {
            Text(agent.getString("username"))
            if (agent.optBoolean("must_change_password")) Text("Activation en attente")
            var confirm by remember { mutableStateOf(false) }
            fun update(field: String, value: String) = submit(JSONObject().put("user_id",selected).put(field,value),true) { selected = null }
            val active = agent.getString("status") == "active"
            val available = agent.getString("presence") == "available"
            if (active || agent.getString("status") == "suspended") OutlinedButton({ update("status", if (active) "suspended" else "active") }, enabled = !busy) {
                Text(if (active) "Suspendre" else "Réactiver")
            }
            if (active) OutlinedButton({ update("presence", if (available) "unavailable" else "available") }, enabled = !busy) {
                Text(if (available) "Rendre indisponible" else "Rendre disponible")
            }
            if (agent.getString("status") != "revoked") TextButton({ confirm = true }, enabled = !busy) { Text("Révoquer") }
            if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("Révoquer cet agent ?") },
                confirmButton = { TextButton({ confirm = false; update("status","revoked") }) { Text("Révoquer") } },
                dismissButton = { TextButton({ confirm = false }) { Text("Annuler") } })
        }
        staffRights.forEach { (code,label) ->
            Row {
                Checkbox(code in rights, { checked ->
                    rights = if (checked) rights + code else if (code == VIEW) emptySet() else rights - code
                }, enabled = !busy && (agent == null || agent.getString("status") == "active") && (if (code == VIEW) agent != null else VIEW in rights))
                Text(label)
            }
        }
        Button({
            val body = JSONObject().put("permissions",JSONArray(rights))
            if (agent == null) {
                fields.forEach { (name,value) -> body.put(name,value.trim()) }
                if(activationV2)body.put("activation_protocol","v2")
            }
            else body.put("user_id",selected)
            submit(body,agent != null) { selected = null }
        }, enabled = !busy && (if (agent == null) (if(activationV2) listOf("email","first_name","last_name","date_of_birth") else listOf("username","email","first_name","last_name","date_of_birth")).all { !fields[it].isNullOrBlank() } else agent.getString("status") == "active")) {
            Text(if (agent == null) "Créer le compte" else "Enregistrer les droits")
        }
    }
}

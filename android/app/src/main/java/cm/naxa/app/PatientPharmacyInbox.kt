package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

private class PatientInboxRepository(private val ops: NativeOperations) {
    private val user get() = ops.profile.userId
    private fun requireClient() {
        require(ops.profile.activeWorkspace == "client" && isNaxaUuid(user))
    }
    suspend fun threads(): List<JSONObject> {
        requireClient()
        return ops.lookup("fils_messages", "id,client_archived_at,created_at,pharmacies(nom,ville,quartier)",
            "client_id" to "eq.$user", "order" to "created_at.desc,id", "limit" to "100")
    }
    private suspend fun verify(thread: String) {
        requireClient()
        require(isNaxaUuid(thread))
        check(ops.lookup("fils_messages","id","id" to "eq.$thread","client_id" to "eq.$user","limit" to "2").single().getString("id")==thread)
    }
    suspend fun open(thread: String): List<JSONObject> {
        verify(thread)
        val messages = ops.lookup("messages_pharmacie","id,expediteur,corps,created_at,lu_le",
            "fil_id" to "eq.$thread","order" to "created_at.desc,id.desc","limit" to "100")
        ops.send("marquer_fil_lu", JSONObject().put("p_fil",thread))
        return messages.reversed()
    }
    suspend fun reply(thread: String, body: String) {
        require(body.length in 1..1000)
        verify(thread)
        ops.send("repondre_message",JSONObject().put("p_fil",thread).put("p_corps",body))
    }
    suspend fun archive(thread: String, archived: Boolean) {
        verify(thread)
        ops.send("archiver_conversation_client",JSONObject().put("p_fil",thread).put("p_archiver",archived))
    }
}

@Composable
internal fun PatientPharmacyInbox(ops: NativeOperations) {
    key(ops.profile.userId, ops.profile.activeWorkspace) {
        val repo=remember(ops){ PatientInboxRepository(ops) }
        val scope=rememberCoroutineScope()
        var rows by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
        var shown by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
        var active by remember { mutableStateOf<String?>(null) }
        var draft by remember { mutableStateOf("") }
        var archived by remember { mutableStateOf(false) }
        var busy by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf("") }
        var query by remember { mutableStateOf("") }

        fun work(fallback: String, block: suspend () -> Unit) {
            if (busy) return
            busy=true
            error=""
            scope.launch {
                try { block() }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { error=fallback }
                finally { busy=false }
            }
        }
        LaunchedEffect(repo) { work("Impossible de charger les conversations.") { rows=repo.threads() } }
        val thread=active
        LazyColumn(Modifier.fillMaxSize(), contentPadding=PaddingValues(16.dp), verticalArrangement=Arrangement.spacedBy(10.dp)) {
            item {
                Text("Messages avec mes pharmacies", style=MaterialTheme.typography.headlineSmall)
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
            }
            if (thread==null) {
                item {
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        FilterChip(!archived,{ archived=false },label={Text("Conversations")},enabled=!busy)
                        FilterChip(archived,{ archived=true },label={Text("Archivées")},enabled=!busy)
                    }
                    OutlinedTextField(query,{query=it.take(120)},Modifier.fillMaxWidth(),singleLine=true,label={Text("Rechercher une pharmacie")})
                    TextButton({ work("Impossible d’actualiser.") { rows=repo.threads() } },enabled=!busy){Text("Actualiser")}
                }
                val visible=rows.filter { (!it.isNull("client_archived_at")) == archived }.filter {
                    (it.optJSONObject("pharmacies")?.optString("nom").orEmpty()).contains(query.trim(),ignoreCase=true)
                }
                if (!busy && error.isBlank() && visible.isEmpty()) item { Text("Aucune conversation.") }
                items(visible,key={it.getString("id")}) { row ->
                    val id=row.getString("id")
                    OutlinedButton(onClick={
                        work("Conversation indisponible.") {
                            val opened=repo.open(id)
                            shown=opened
                            draft=""
                            active=id
                        }
                    },enabled=!busy,modifier=Modifier.fillMaxWidth()){
                        Text(row.optJSONObject("pharmacies")?.optString("nom").orEmpty().ifBlank { "Pharmacie" })
                    }
                }
            } else {
                item {
                    TextButton({ active=null; shown=emptyList(); draft=""; error="" },enabled=!busy){Text("Toutes les conversations")}
                    TextButton({ work("Impossible d’actualiser.") { shown=repo.open(thread) } },enabled=!busy){Text("Actualiser")}
                }
                items(shown,key={it.getString("id")}) { msg ->
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            val mine=msg.optString("expediteur")=="client"
                            Text(if(mine) "Vous" else "Pharmacie",style=MaterialTheme.typography.labelLarge)
                            Text(msg.optString("corps"))
                            if(mine && !msg.isNull("lu_le")) Text("Lu",style=MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                item {
                    OutlinedTextField(draft,{ draft=it.take(1000) },Modifier.fillMaxWidth(),enabled=!busy,label={Text("Votre message")})
                    Button(onClick={
                        val body=draft.trim()
                        work("Envoi non confirmé. Actualisez la conversation avant de réessayer.") {
                            repo.reply(thread,body)
                            draft=""
                            try { shown=repo.open(thread) }
                            catch (e: CancellationException) { throw e }
                            catch (_: Exception) { error="Message envoyé. Actualisez pour l’afficher." }
                        }
                    },enabled=!busy && draft.isNotBlank()){Text("Envoyer")}
                    TextButton(onClick={
                        work("Impossible de modifier l’archivage.") {
                            repo.archive(thread,!archived)
                            active=null
                            shown=emptyList()
                            draft=""
                            rows=repo.threads()
                        }
                    },enabled=!busy){Text(if(archived) "Désarchiver" else "Archiver")}
                }
            }
        }
    }
}

package cm.naxa.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

internal class PatientExamThreadRepository(
    private val user: String,
    private val allowed: Boolean,
    private val read: suspend (String,String,Array<out Pair<String,String>>) -> List<JSONObject>,
    private val write: suspend (String,JSONObject,Boolean) -> List<JSONObject>
) {
    constructor(ops: NativeOperations):this(
        ops.profile.userId,
        ops.profile.ageVerified && NaxaNativeRole.supportsClientWorkspace(ops.profile.effectiveRole,ops.profile.activeWorkspace),
        { table,cols,filters -> ops.lookup(table,cols,*filters) },
        { table,body,returnRow ->
            val request=Request.Builder().url(BuildConfig.SUPABASE_URL.trimEnd('/')+"/rest/v1/"+table)
                .header("Prefer",if(returnRow) "return=representation" else "return=minimal")
                .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            val raw=ops.execute(request)
            if(returnRow) JSONArray(raw).marketRecords() else emptyList()
        })
    private fun guard() { require(allowed && isNaxaUuid(user)) }
    private suspend fun get(table:String,columns:String,vararg filters:Pair<String,String>) = read(table,columns,filters)
    suspend fun appointments(id:String?=null):List<JSONObject> {
        guard()
        require(id==null || isNaxaUuid(id))
        val args=mutableListOf("client_id" to "eq.$user","order" to "created_at.desc,id","limit" to "100")
        if(id!=null) args.add("id" to "eq.$id")
        return get("exam_appointments","id,client_id,center_id,item_name,price_fcfa,status,ticket_code,exam_slots(starts_at),exam_centers(display_name,address_label)",*args.toTypedArray())
            .filter { it.optString("client_id")==user && isNaxaUuid(it.optString("id")) &&
                isNaxaUuid(it.optString("center_id")) && (id==null || it.optString("id")==id) }
    }
    suspend fun threads(id:String?=null):List<JSONObject> {
        guard()
        require(id==null || isNaxaUuid(id))
        val args=mutableListOf("client_id" to "eq.$user","order" to "updated_at.desc,id","limit" to "100")
        if(id!=null) args.add("id" to "eq.$id")
        return get("exam_conversations","id,client_id,center_id,appointment_id,subject,status",*args.toTypedArray())
            .filter { it.optString("client_id")==user && isNaxaUuid(it.optString("id")) && (id==null || it.optString("id")==id) }
    }
    suspend fun openOrCreate(appointment:String, subject:String):String {
        val target=appointments(appointment).single()
        val center=target.getString("center_id")
        require(subject.trim().length in 2..180)
        suspend fun existing() = get("exam_conversations","id,client_id,appointment_id,center_id,status",
            "client_id" to "eq.$user","appointment_id" to "eq.$appointment","center_id" to "eq.$center",
            "status" to "eq.open","order" to "updated_at.desc,id","limit" to "1").singleOrNull()
            ?.takeIf { matchesThread(it,appointment,center) }?.optString("id")
        existing()?.let { return it }
        require(target.optString("status") !in setOf("cancelled","expired"))
        return write("exam_conversations",JSONObject().put("center_id",center).put("client_id",user)
            .put("appointment_id",appointment).put("subject",subject.trim()).put("status","open"),true)
            .single().also { check(matchesThread(it,appointment,center)) }.getString("id")
    }
    private fun matchesThread(row:JSONObject,appointment:String,center:String) =
        row.optString("client_id")==user && row.optString("appointment_id")==appointment &&
        row.optString("center_id")==center && row.optString("status")=="open" && isNaxaUuid(row.optString("id"))
    suspend fun messages(id:String):Pair<JSONObject,List<JSONObject>> {
        val thread=threads(id).single()
        return thread to get("exam_messages","id,conversation_id,sender_id,body,created_at",
            "conversation_id" to "eq.$id","order" to "created_at.desc,id.desc","limit" to "300").filter {
            it.optString("conversation_id")==id && isNaxaUuid(it.optString("id"))
        }.reversed()
    }
    suspend fun send(id:String,body:String) {
        require(body.trim().length in 1..5000)
        val thread=threads(id).single()
        require(thread.optString("status")=="open")
        write("exam_messages",JSONObject().put("conversation_id",id).put("sender_id",user).put("body",body.trim()),false)
    }
    suspend fun notifications():List<JSONObject> {
        guard()
        return get("exam_notifications","id,user_id,appointment_id,title,body,read_at,created_at",
            "user_id" to "eq.$user","order" to "created_at.desc,id","limit" to "60")
            .filter { it.optString("user_id")==user && isNaxaUuid(it.optString("id")) }
    }
}

@Composable
internal fun NativePatientExamThreads(ops:NativeOperations, initialAppointment:String?=null) =
    key(ops.profile.userId, initialAppointment) {
        val repo=remember(ops) { PatientExamThreadRepository(ops) }
        val scope=rememberCoroutineScope()
        var tickets by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
        var threads by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
        var messages by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
        var active by rememberSaveable { mutableStateOf<String?>(null) }
        var selected by remember { mutableStateOf<JSONObject?>(null) }
        var subjectFor by rememberSaveable { mutableStateOf<String?>(null) }
        var subject by rememberSaveable { mutableStateOf("") }
        var draft by rememberSaveable { mutableStateOf("") }
        var busy by remember { mutableStateOf(true) }
        var error by remember { mutableStateOf("") }
        var uncertain by rememberSaveable { mutableStateOf(false) }

        suspend fun refresh() {
            if(active==null) {
                tickets=repo.appointments(initialAppointment)
                threads=repo.threads().filter { initialAppointment==null || it.optString("appointment_id")==initialAppointment }
                if(initialAppointment!=null && tickets.isEmpty()) error="Ce rendez-vous n’est plus accessible."
            } else {
                val (thread, items)=repo.messages(requireNotNull(active))
                selected=thread
                messages=items
            }
            uncertain=false
        }
        fun work(block:suspend ()->Unit) {
            if(busy) return
            busy=true
            error=""
            scope.launch {
                try { block() } catch(e:CancellationException) { throw e }
                catch(_:Exception) { error=if(uncertain) "Envoi non confirmé. Actualisez avant de réessayer." else "Impossible d’ouvrir cet échange. Réessayez." }
                finally { busy=false }
            }
        }
        BackHandler(enabled=active!=null && !busy) {
            work { active=null;selected=null;messages=emptyList();draft="";refresh() }
        }
        LaunchedEffect(repo) {
            try { refresh() } catch(e:CancellationException) { throw e }
            catch(_:Exception) { error="Impossible de charger les rendez-vous. Réessayez." }
            finally { busy=false }
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(10.dp),
            contentPadding=PaddingValues(bottom=24.dp)) {
            item {
                Text(if(active==null) "Mes rendez-vous" else selected?.optString("subject").orEmpty().ifBlank { "Conversation" },
                    style=MaterialTheme.typography.headlineSmall)
                if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if(error.isNotEmpty()) Text(error,color=MaterialTheme.colorScheme.error)
                TextButton(onClick={work { refresh() }},enabled=!busy) { Text("Actualiser") }
            }
            if(active==null) {
                if(!busy && error.isBlank() && tickets.isEmpty()) item { Text("Aucun rendez-vous enregistré.") }
                items(tickets,key={it.getString("id")}) { row ->
                    val id=row.getString("id")
                    val title=row.optString("item_name")
                    val open=threads.firstOrNull { it.optString("appointment_id")==id && it.optString("status")=="open" }
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text(title,style=MaterialTheme.typography.titleMedium)
                            row.optJSONObject("exam_centers")?.let {
                                Text(listOf(it.optString("display_name"),it.optString("address_label")).filter(String::isNotBlank).joinToString(" · "))
                            }
                            val start=row.optJSONObject("exam_slots")?.optString("starts_at").orEmpty()
                            runCatching { java.time.OffsetDateTime.parse(start).atZoneSameInstant(java.time.ZoneId.systemDefault())
                                .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm",java.util.Locale.FRENCH)) }
                                .getOrNull()?.let { Text(it) }
                            Text("Ticket : "+row.optString("ticket_code"))
                            Text(nativeCartMoney(row.optLong("price_fcfa")))
                            Text(readableStatus(row.optString("status")))
                            if(open!=null) TextButton(onClick={work { active=open.getString("id");refresh() }},enabled=!busy) {
                                Text("Ouvrir la conversation")
                            } else if(row.optString("status") !in setOf("cancelled","expired")) {
                                TextButton(onClick={subjectFor=id;subject=("Question · "+title).take(180)},enabled=!busy && !uncertain) {
                                    Text("Contacter le centre")
                                }
                            }
                            if(subjectFor==id) {
                                OutlinedTextField(subject,{subject=it.take(180)},Modifier.fillMaxWidth(),enabled=!busy,label={Text("Sujet")})
                                Button(onClick={work {
                                    uncertain=true
                                    active=repo.openOrCreate(id,subject)
                                    subjectFor=null
                                    refresh()
                                }},enabled=!busy && !uncertain && subject.trim().length>=2) { Text("Ouvrir l’échange") }
                            }
                        }
                    }
                }
                if(threads.isNotEmpty()) item { Text("Mes échanges avec les centres",style=MaterialTheme.typography.titleMedium) }
                items(threads,key={"thread-"+it.getString("id")}) { row ->
                    OutlinedButton(onClick={work { active=row.getString("id");refresh() }},enabled=!busy) { Text(row.optString("subject")) }
                }
            } else {
                item { TextButton(onClick={work { active=null;selected=null;messages=emptyList();draft="";refresh() }},enabled=!busy) {
                    Text("Revenir à mes rendez-vous")
                } }
                items(messages,key={it.getString("id")}) { row ->
                    Column {
                        Text(if(row.optString("sender_id")==ops.profile.userId) "Vous" else "Centre",
                            style=MaterialTheme.typography.labelMedium)
                        Text(row.optString("body"))
                    }
                }
                if(selected?.optString("status")=="open") item {
                    OutlinedTextField(draft,{draft=it.take(5000)},Modifier.fillMaxWidth(),enabled=!busy,label={Text("Votre message")})
                    Button(onClick={work {
                        uncertain=true;repo.send(requireNotNull(active),draft);draft="";refresh()
                    }},enabled=!busy && !uncertain && draft.isNotBlank()) { Text("Envoyer") }
                } else if(selected!=null) item { Text("Cette conversation est terminée.") }
            }
        }
    }

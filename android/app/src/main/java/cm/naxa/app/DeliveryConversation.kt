package cm.naxa.app

import android.Manifest
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
internal fun DeliveryConversation(
    reservation: String,
    mission: String?,
    rpc: suspend (String, JSONObject) -> JSONObject
) {
    var visible by remember(reservation) { mutableStateOf(false) }
    FilledTonalButton({ visible = true }, Modifier.fillMaxWidth().heightIn(min=56.dp)) {
        Icon(Icons.Rounded.ChatBubbleOutline,null)
        Spacer(Modifier.width(10.dp))
        Text(if (mission == null) "Écrire au livreur" else "Messages et suivi de la course")
    }
    if (!visible) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    var loaded by remember { mutableStateOf(false) }
    var messages by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var canSend by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var locating by remember { mutableStateOf(false) }
    var incident by remember { mutableStateOf(false) }
    val gps = remember { CancellationTokenSource() }
    DisposableEffect(Unit) { onDispose { gps.cancel() } }

    fun submit(action: String, args: JSONObject, success: String) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                rpc(action, args)
                if (action == "naxa_delivery_send_message") draft = ""
                notice = success
                refresh++
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { notice = "Envoi non confirmé. Vérifiez avant de réessayer." }
            finally { busy = false }
        }
    }

    fun share() {
        val granted = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
        if (!granted) {
            notice = "Localisation non autorisée."
            return
        }
        locating = true
        try {
            LocationServices.getFusedLocationProviderClient(context)
                .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, gps.token)
                .addOnCompleteListener { task ->
                    locating = false
                    if (gps.token.isCancellationRequested) return@addOnCompleteListener
                    val location = if (task.isSuccessful) task.result else null
                    if (location == null) notice = "Position indisponible."
                    else {
                        val args = JSONObject().put("p_latitude", location.latitude).put("p_longitude", location.longitude)
                            .put("p_accuracy_m", location.accuracy.toDouble())
                        if (mission == null) submit("naxa_delivery_send_location", args.put("p_reservation", reservation), "Position envoyée.")
                        else submit("naxa_delivery_add_location", args.put("p_mission", mission), "Position mise à jour.")
                    }
                }
        } catch (_: SecurityException) { locating = false; notice = "Autorisez la localisation." }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { share() }
    LaunchedEffect(reservation, refresh) {
        while (true) {
            try {
                val result = rpc("naxa_delivery_list_messages", JSONObject().put("p_reservation", reservation))
                val array = result.optJSONArray("messages")
                canSend = result.optBoolean("can_send")
                val next = List(array?.length() ?: 0) { array!!.getJSONObject(it) }
                val changed = next.lastOrNull()?.optString("id") != messages.lastOrNull()?.optString("id")
                messages = next
                if (changed && next.isNotEmpty()) list.scrollToItem(next.lastIndex)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { canSend = false; notice = "Conversation indisponible." }
            loaded=true
            delay(5000)
        }
    }
    Dialog(onDismissRequest = { if (!busy && !locating) visible = false },properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.widthIn(max=640.dp).fillMaxWidth().fillMaxHeight(.94f).imePadding().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text(if (mission==null) "Mon livreur" else "Client", style = MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
                    TextButton({ visible = false }, enabled = !busy && !locating) { Text("Fermer") }
                }
                if(!loaded) LinearProgressIndicator(Modifier.fillMaxWidth())
                else if(messages.isEmpty() && notice==null) Text("Aucun message",color=NaxaMuted)
                LazyColumn(Modifier.weight(1f), state = list, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(messages) { item ->
                        val mine = item.optString("sender_role") == if (mission == null) "client" else "livreur"
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
                            val location=item.optString("message_type")=="location"
                            Surface(Modifier.fillMaxWidth(if(location)1f else .86f),
                                color=if(mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                shape=RoundedCornerShape(18.dp,18.dp,if(mine)4.dp else 18.dp,if(mine)18.dp else 4.dp)) {
                                if (item.optString("message_type") == "location") {
                                    val lat = item.optDouble("latitude")
                                    val lng = item.optDouble("longitude")
                                    if (PatientOrderPolicy.validPosition(lat, lng)) NativePatientDeliveryMap(lat, lng, reservation)
                                } else Text(item.optString("body"), Modifier.padding(12.dp))
                            }
                        }
                    }
                }
                notice?.let { Text(it) }
                if (canSend) {
                    OutlinedTextField(draft, { draft = it.take(1000) }, enabled = !busy, maxLines = 3, label = { Text("Message") })
                    Button({
                        submit("naxa_delivery_send_message", JSONObject().put("p_reservation", reservation)
                            .put("p_body", draft.trim()), "Message envoyé.")
                    }, enabled = draft.isNotBlank() && !busy && !locating) { Text("Envoyer") }
                }
                if (canSend || mission != null) TextButton({
                    permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }, enabled = !busy && !locating) { Text(if (locating) "Localisation…" else "Partager ma position") }
                if (mission != null) {
                    TextButton({ incident = true }, enabled = !busy && !locating) { Text("Signaler une difficulté") }
                    DropdownMenu(expanded = incident, onDismissRequest = { incident = false }) {
                        mapOf("client_absent" to "Client absent", "adresse_introuvable" to "Adresse introuvable",
                            "incident_route" to "Incident sur le trajet").forEach { (reason, label) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = {
                                incident = false
                                submit("naxa_delivery_report_issue", JSONObject().put("p_mission", mission)
                                    .put("p_code", reason).put("p_note", JSONObject.NULL), "Difficulté signalée.")
                            })
                        }
                    }
                }

            }
        }
    }
}

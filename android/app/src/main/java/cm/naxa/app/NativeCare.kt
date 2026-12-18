package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

internal val incidentTypes = mapOf("cyber" to "Informatique","confidentialite" to "Confidentialité",
    "biologique" to "Biologique","materiel" to "Matériel","locaux" to "Locaux","qualite" to "Qualité","autre" to "Autre")
internal val severityLevels = mapOf("low" to "Faible","medium" to "Modérée","high" to "Élevée","critical" to "Critique")
internal val examWriters = setOf("directeur","accueil","caissier")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CareForm(offer: JSONObject, busy: Boolean, send: (String,String,String,String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var area by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    if (!open) {
        OutlinedButton(onClick = { open = true },enabled=!busy) { Text("Demander une intervention") }
        return
    }
    ModalBottomSheet(onDismissRequest={ if(!busy) open=false }) {
        Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal=20.dp)) {
            Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState()),
                verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text("Lieu de l’intervention",style=MaterialTheme.typography.headlineSmall)
                Text(offer.valueOfField("partner_name"),style=MaterialTheme.typography.titleMedium,color=NaxaGreen)
                OutlinedTextField(area,{ area=it.take(180) },Modifier.fillMaxWidth(),enabled=!busy,label={ Text("Quartier ou zone") })
                OutlinedTextField(address,{ address=it.take(500) },Modifier.fillMaxWidth(),enabled=!busy,label={ Text("Adresse précise") })
                OutlinedTextField(phone,{ phone=it.take(40) },Modifier.fillMaxWidth(),enabled=!busy,label={ Text("Téléphone") },
                    keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Phone))
                OutlinedTextField(note,{ note=it.take(500) },Modifier.fillMaxWidth(),enabled=!busy,label={ Text("Précisions facultatives") })
                val remaining=when {
                    area.trim().length<2 -> "Précisez le quartier ou la zone."
                    address.trim().length<5 -> "Précisez l’adresse de l’intervention."
                    phone.trim().length<7 -> "Complétez le numéro de téléphone."
                    else -> null
                }
                if(remaining!=null) Text(remaining,style=MaterialTheme.typography.bodyMedium,color=NaxaMuted)
                Text("Le professionnel confirmera l’horaire. Aucun paiement en ligne.")
                Spacer(Modifier.height(8.dp))
            }
            Button(enabled=!busy && area.trim().length>=2 && address.trim().length>=5 && phone.trim().length>=7,
                modifier=Modifier.fillMaxWidth().heightIn(min=52.dp),onClick={ open=false; send(area,address,phone,note) }) {
                Text("Envoyer la demande")
            }
            TextButton({ open=false },enabled=!busy) { Text("Fermer") }
        }
    }
}

internal fun appointmentInstant(input: String) = runCatching {
    LocalDateTime.parse(input,DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm").withResolverStyle(ResolverStyle.STRICT))
        .atZone(ZoneId.of("Africa/Douala")).toInstant()
}.getOrNull()

@Composable
internal fun CareActions(ops: NativeOperations, row: JSONObject, busy: Boolean, save: (suspend () -> Unit) -> Unit) {
    var time by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    val action = when (ops.profile.activeWorkspace to row.optString("status")) {
        "client" to "requested", "client" to "confirmed" -> "cancelled" to "Annuler l’intervention"
        "partner" to "requested" -> "confirmed" to "Confirmer le rendez-vous"
        "partner" to "confirmed" -> "completed" to "Clôturer l’intervention"
        else -> return
    }
    if (action.first == "confirmed") {
        Text("Heure de Douala · au moins cinq minutes à l’avance")
        OutlinedTextField(time,{ time = it },label={ Text("JJ/MM/AAAA HH:MM") })
    }
    val instant = appointmentInstant(time)
    Button(enabled = !busy && (action.first != "confirmed" || instant?.isAfter(java.time.Instant.now().plusSeconds(300)) == true),
        onClick = { confirm = true }) { Text(action.second) }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text(action.second+" ?") },
        text = { Text(row.optString("offer_name")+" "+time) },
        confirmButton = { Button(onClick = { confirm = false; save { ops.careAction(row.getString("id"),action.first,instant) } }) { Text("Confirmer") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Annuler") } })
}

@Composable
internal fun Choice(options: Map<String,String>, current: String, select: (String) -> Unit) {
    OptionPicker(options,current,select)
}

@Composable
internal fun IncidentForm(ops: NativeOperations, busy: Boolean, save: (suspend () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf("autre") }
    var severity by remember { mutableStateOf("medium") }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { open = !open }) { Text(if (open) "Fermer" else "Déclarer un incident") }
        if (open) {
            Choice(incidentTypes,category) { category = it }
            Choice(severityLevels,severity) { severity = it }
            OutlinedTextField(title,{ title = it.take(180) },label={ Text("Titre") })
            OutlinedTextField(description,{ description = it.take(5000) },label={ Text("Description") })
            Button(onClick = { save { ops.incident(category,severity,title,description); open = false; title = ""; description = "" } },
                enabled = !busy && title.trim().length >= 3 && description.trim().length >= 3) { Text("Enregistrer") }
        }
    }
}

@Composable
internal fun ExamThread(ops: NativeOperations, thread: String, busy: Boolean, save: (suspend () -> Unit) -> Unit) {
    var messages by remember(thread) { mutableStateOf<List<JSONObject>?>(null) }
    var text by remember { mutableStateOf("") }
    var retry by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(thread,retry) {
        failed = false
        try { messages = ops.messages(thread) }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { failed = true }
    }
    if (failed) TextButton(onClick = { retry++ }) { Text("Messages indisponibles · Réessayer") }
    else if (messages == null) NaxaLoadingRows(Modifier.fillMaxWidth())
    else {
        messages.orEmpty().forEach { message ->
            val mine = message.getString("sender_id") == ops.profile.userId
            Surface(shape = MaterialTheme.shapes.large, color = if (mine) MaterialTheme.colorScheme.primaryContainer else NaxaCard) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    Text(if (mine) "Moi" else "Correspondant",style = MaterialTheme.typography.labelSmall)
                    Text(message.getString("body"))
                    Text(message.getString("created_at"),style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        if (ops.profile.effectiveRole in examWriters) {
            OutlinedTextField(text,{ text = it.take(5000) },label={ Text("Réponse") })
            Button(onClick = { save { ops.reply(thread,text) } },enabled = !busy && text.isNotBlank()) { Text("Envoyer") }
        }
    }
}

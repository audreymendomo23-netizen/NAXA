package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
internal fun ProfessionalProfile(ops: NativeOperations, back: () -> Unit) {
    val scope=rememberCoroutineScope()
    var fields by remember { mutableStateOf<Map<String,String>>(emptyMap()) }
    var roles by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(true) }
    var retry by remember { mutableIntStateOf(0) }
    val labels=mapOf("username" to "Identifiant","first_name" to "Prénom","last_name" to "Nom","phone" to "Téléphone")
    val admin=NaxaNativeRole.supportsAdminWorkspace(ops.profile.effectiveRole,ops.profile.activeWorkspace)
    LaunchedEffect(retry) {
        busy=true
        message=""
        try {
            val data=ops.ownProfile()
            fields=labels.keys.associateWith { data.valueOfField(it) }
            if (ops.profile.activeWorkspace in setOf("livreur","pharmacy")) roles=ops.assignments()
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { message="Certaines informations sont indisponibles." }
        finally { busy=false }
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)) {
        TextButton(onClick=back) { Text("Retour") }
        Text("Mon profil",style=MaterialTheme.typography.headlineMedium)
        Surface(shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.primaryContainer) {
            Text(ops.profile.effectiveRole.replace('_',' '),Modifier.padding(horizontal=16.dp,vertical=8.dp),
                style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.onPrimaryContainer)
        }
        if (busy) NaxaLoadingRows(Modifier.fillMaxWidth())
        if (message.isNotBlank()) CareNotice(message)
        if (fields.isNotEmpty()) {
            labels.forEach { (key,label) ->
                if (!admin) {
                    Text(label,style=MaterialTheme.typography.labelLarge,color=NaxaMuted)
                    Text(fields.getValue(key).ifBlank { "Non renseigné" },style=MaterialTheme.typography.titleMedium)
                    HorizontalDivider()
                } else OutlinedTextField(fields.getValue(key),{ fields=fields+(key to it) },Modifier.fillMaxWidth(),
                    label={ Text(label) },singleLine=true,readOnly=!admin,enabled=!busy)
            }
            if (admin) Button(enabled=!busy,onClick={
                busy=true
                scope.launch {
                    try { ops.editAdmin(fields); message="Profil mis à jour" }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { message="Modification non confirmée" }
                    finally { busy=false }
                }
            }) { Text("Enregistrer") }
        }
        if (roles.isNotEmpty()) Text("Mes affectations",style=MaterialTheme.typography.titleLarge)
        roles.forEach { row ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(row.optJSONObject("pharmacies")?.valueOfField("nom").orEmpty(),style=MaterialTheme.typography.titleMedium)
                    Text(row.valueOfField("statut")+" · "+row.valueOfField("nature_affectation"))
                    Text(listOf("commence_at","expire_at","revoque_at").map { row.valueOfField(it).take(10) }.filter { it.isNotBlank() }.joinToString(" · "))
                }
            }
        }
        OutlinedButton(enabled=!busy,onClick={ retry++ }) { Text("Actualiser") }
    }
}

internal fun validHours(hours: List<String>) = hours.size in 1..8 && hours.distinct().size==hours.size &&
    hours.all { it.matches(Regex("([01][0-9]|2[0-3]):[0-5][0-9]")) }

internal fun intervalSchedule(start: String, interval: Int?, count: Int?): List<String> {
    if (!validHours(listOf(start)) || interval !in setOf(4,6,8,12,24) || count == null || count !in 1..8) return emptyList()
    val first = java.time.LocalTime.parse(start)
    val format = java.time.format.DateTimeFormatter.ofPattern("HH:mm", java.util.Locale.ROOT)
    return List(count) { first.plusHours(it * interval!!.toLong()).format(format) }
        .takeIf(::validHours).orEmpty()
}

@Composable
internal fun ScheduleForm(ops: NativeOperations, row: JSONObject?, busy: Boolean, save: (suspend () -> Unit) -> Unit) {
    var show by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(row?.valueOfField("medicament").orEmpty()) }
    var dose by remember { mutableStateOf(row?.valueOfField("dose").orEmpty()) }
    var unit by remember { mutableStateOf(row?.valueOfField("unite").orEmpty()) }
    var times by remember { mutableStateOf(row?.optJSONArray("heures")?.join(", ")?.replace("\"","").orEmpty()) }
    var reminders by remember { mutableStateOf(row?.optBoolean("rappels")==true) }
    var byInterval by remember { mutableStateOf(false) }
    var first by remember { mutableStateOf("") }
    var interval by remember { mutableStateOf("") }
    var count by remember { mutableStateOf("") }
    val hours = if (byInterval) intervalSchedule(first.trim(),interval.toIntOrNull(),count.toIntOrNull())
        else times.split(",").map { it.trim() }
    Column(Modifier.animateContentSize(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick={ show=!show }) { Text(if (show) "Fermer" else if (row==null) "Ajouter une posologie" else "Modifier") }
        if (show) {
            OutlinedTextField(name,{name=it.take(100)},label={ Text("Médicament") })
            OutlinedTextField(dose,{dose=it.take(40)},label={ Text("Dose prescrite") })
            OutlinedTextField(unit,{unit=it.take(40)},label={ Text("Unité") })
            OptionPicker(mapOf("fixe" to "Heures fixes", "intervalle" to "Intervalle"), if (byInterval) "intervalle" else "fixe") {
                byInterval = it == "intervalle"
            }
            if (byInterval) {
                OutlinedTextField(first,{first=it.take(5)},label={Text("Première heure prescrite · HH:MM")},singleLine=true)
                OptionPicker((listOf(4,6,8,12,24).associate { it.toString() to "$it h" }),interval) { interval=it }
                OutlinedTextField(count,{count=it.filter(Char::isDigit).take(1)},label={Text("Nombre de prises prescrit")},singleLine=true)
                Text("Vérifiez que les heures calculées correspondent exactement à votre prescription.")
                if (hours.isEmpty() && first.isNotBlank() && interval.isNotBlank() && count.isNotBlank())
                    Text("Les horaires doivent être valides, distincts et tenir sur une seule journée de rappels.")
            } else OutlinedTextField(times,{times=it},label={ Text("Heures de Douala · HH:MM, HH:MM") },isError=times.isNotEmpty() && !validHours(hours))
            if (!byInterval) Text(when {
                times.isBlank() -> "De 1 à 8 horaires distincts, séparés par des virgules."
                hours.size>8 -> "Vous pouvez indiquer huit horaires au maximum."
                hours.distinct().size!=hours.size -> "Un horaire est répété. Supprimez le doublon."
                !validHours(hours) -> "Saisissez chaque horaire au format HH:MM, avec deux chiffres pour les heures et les minutes."
                else -> "Horaires de Douala"
            },style=MaterialTheme.typography.bodyMedium)
            if(validHours(hours)) {
                hours.sorted().chunked(if(androidx.compose.ui.platform.LocalDensity.current.fontScale>1.2f) 2 else 3).forEach { group ->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        group.forEach { hour ->
                            Surface(color=MaterialTheme.colorScheme.primaryContainer,shape=MaterialTheme.shapes.large,modifier=Modifier.weight(1f)) {
                                Text(hour,Modifier.padding(10.dp),style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }
                }
            }
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Switch(checked=reminders,onCheckedChange={ reminders=it },enabled=!busy)
                Text("Rappels sur les appareils déjà abonnés")
            }
            Button(enabled=!busy && name.isNotBlank() && dose.isNotBlank() && unit.isNotBlank() && validHours(hours),onClick={
                save { ops.schedule(row?.getString("id"),name,dose,unit,hours,reminders)
                    show=false; name=""; dose=""; unit=""; times=""; reminders=false; byInterval=false; first=""; interval=""; count="" }
            }) { Text("Enregistrer") }
        }
        if (row!=null) {
            TextButton(enabled=!busy,onClick={ deleting=true }) { Text("Supprimer la posologie") }
            if (deleting) AlertDialog(onDismissRequest={ deleting=false },title={ Text("Supprimer ce schéma et ses rappels ?") },
                confirmButton={ Button(onClick={ deleting=false; save { ops.deleteSchedule(row.getString("id")) } }) { Text("Supprimer") } },
                dismissButton={ TextButton(onClick={ deleting=false }) { Text("Annuler") } })
        }
    }
}

package cm.naxa.app

import androidx.compose.foundation.layout.*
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
        Text(ops.profile.effectiveRole.replace('_',' '),color=NaxaGreen)
        if (busy) NaxaLoadingRows(Modifier.fillMaxWidth())
        if (message.isNotBlank()) Text(message)
        if (fields.isNotEmpty()) {
            labels.forEach { (key,label) ->
                OutlinedTextField(fields.getValue(key),{ fields=fields+(key to it) },Modifier.fillMaxWidth(),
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

@Composable
internal fun ScheduleForm(ops: NativeOperations, row: JSONObject?, busy: Boolean, save: (suspend () -> Unit) -> Unit) {
    var show by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(row?.valueOfField("medicament").orEmpty()) }
    var dose by remember { mutableStateOf(row?.valueOfField("dose").orEmpty()) }
    var unit by remember { mutableStateOf(row?.valueOfField("unite").orEmpty()) }
    var times by remember { mutableStateOf(row?.optJSONArray("heures")?.join(", ")?.replace("\"","").orEmpty()) }
    var reminders by remember { mutableStateOf(row?.optBoolean("rappels")==true) }
    val hours=times.split(",").map { it.trim() }
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick={ show=!show }) { Text(if (show) "Fermer" else if (row==null) "Ajouter une posologie" else "Modifier") }
        if (show) {
            OutlinedTextField(name,{name=it.take(100)},label={ Text("Médicament") })
            OutlinedTextField(dose,{dose=it.take(40)},label={ Text("Dose prescrite") })
            OutlinedTextField(unit,{unit=it.take(40)},label={ Text("Unité") })
            OutlinedTextField(times,{times=it},label={ Text("Heures de Douala · HH:MM, HH:MM") },isError=times.isNotEmpty() && !validHours(hours))
            Text("De 1 à 8 horaires distincts, séparés par des virgules.")
            Row {
                Checkbox(checked=reminders,onCheckedChange={ reminders=it })
                Text("Rappels sur les appareils déjà abonnés",Modifier.padding(top=10.dp))
            }
            Button(enabled=!busy && name.isNotBlank() && dose.isNotBlank() && unit.isNotBlank() && validHours(hours),onClick={
                save { ops.schedule(row?.getString("id"),name,dose,unit,hours,reminders)
                    show=false; name=""; dose=""; unit=""; times=""; reminders=false }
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

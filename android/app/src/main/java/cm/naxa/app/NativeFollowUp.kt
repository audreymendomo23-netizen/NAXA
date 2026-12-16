package cm.naxa.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
internal fun FollowUpPage(ops: NativeOperations, back: ()->Unit) = key(ops) {
    var patient by remember { mutableStateOf<String?>(null) }
    var agreement by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    val scope=rememberCoroutineScope()
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    fun leave() {
        if (busy) return
        notice=""
        if (agreement) agreement=false else if (patient!=null) patient=null else back()
    }
    BackHandler { leave() }
    val submit: FollowAction={ action ->
        if (!busy) {
            busy=true
            notice=""
            scope.launch {
                try { notice=action() }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { notice="Action non confirmée. Vérifiez les données, les droits et le statut avant de réessayer." }
                finally { refresh++; busy=false }
            }
        }
    }
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().padding(horizontal=16.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            TextButton(::leave,enabled=!busy) { Text("Retour") }
            TextButton({ refresh++; notice="" },enabled=!busy) { Text("Actualiser") }
        }
        if (notice.isNotEmpty()) CareNotice(notice)
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        else key(patient,agreement,refresh) {
            val id=patient
            var access by remember { mutableStateOf<FollowAccess?>(null) }
            var data by remember { mutableStateOf<FollowPatients?>(null) }
            var failed by remember { mutableStateOf(false) }
            LaunchedEffect(lifecycle) {
                lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    try {
                        while (true) {
                            val next=ops.followAccess()
                            val patients=if (!agreement && next.verified) ops.followPatients(id) else null
                            access=next
                            data=patients
                            failed=false
                            if (patients==null) break
                            delay(30000)
                        }
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { access=null; data=null; failed=true }
                    finally { if (data!=null) { data=null; access=null } }
                }
            }
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom=32.dp),
                verticalArrangement=Arrangement.spacedBy(12.dp)) {
                val current=access
                val patients=data
                when {
                    failed -> Text("Accès indisponible. Vérifiez la connexion, l’agrément et le rattachement professionnel, puis actualisez.")
                    current==null -> NaxaLoadingRows(Modifier.fillMaxWidth(),"Chargement du suivi")
                    agreement -> FollowAgreement(ops,submit)
                    else -> {
                        if (id==null) OutlinedButton({ agreement=true; notice="" }) { Text("Disponibilités et convention") }
                        if (!current.verified) FollowApplication(ops,current.application,submit)
                        else if (patients!=null && id==null) {
                            Text("Patients suivis",style=MaterialTheme.typography.headlineMedium)
                            Text("${patients.patients.size} dossiers partagés",color=NaxaMuted)
                            var search by remember { mutableStateOf("") }
                            LocalSearch("Rechercher par identifiant",search) { search=it }
                            val visible=patients.patients.filter { it.matchesNaxaQuery(search) || patientLabel(it).matchesNaxaQuery(search) }
                            if(search.isNotBlank()) ResultCount(visible.size,patients.patients.size) { search="" }
                            if (visible.isEmpty()) Text("Aucun patient partagé pour cette recherche.")
                            visible.forEach { uid ->
                                Surface(onClick={patient=uid; notice=""},modifier=Modifier.fillMaxWidth().heightIn(min=56.dp),shape=MaterialTheme.shapes.medium,color=NaxaCard) {
                                    Row(Modifier.padding(16.dp),horizontalArrangement=Arrangement.SpaceBetween) {
                                        Text(patientLabel(uid),Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                                        Text("Ouvrir",color=NaxaGreen)
                                    }
                                }
                            }
                        } else if (patients!=null && id!=null && id in patients.patients) {
                            Text(patientLabel(id),style=MaterialTheme.typography.titleLarge)
                            ClinicalCase(ops,id,patients,submit)
                            Text("Partages autorisés",style=MaterialTheme.typography.titleMedium)
                            if (patients.shares.isEmpty()) Text("Aucune mesure partagée.")
                            patients.shares.forEach { share ->
                                val rights=mapOf("allow_history" to "historique","allow_realtime" to "temps réel","allow_alerts" to "alertes")
                                Text(share.optString("measurement_type").replace('_',' ')+" • "+
                                    rights.filterKeys { share.opt(it)==true }.values.joinToString())
                            }
                            if (patients.state?.optString("case_status")=="active") SharedReadings(patients)
                            else Text("Un dossier actif est requis pour afficher les mesures, appareils et alertes.")
                        } else Text("Ce partage n’est plus accessible.")
                    }
                }
            }
        }
    }
}

private fun patientLabel(id: String)="Patient "+id.take(8).uppercase()

@Composable
private fun ClinicalCase(ops: NativeOperations, patient: String, data: FollowPatients, submit: FollowAction) {
    if (data.state?.opt("clinical_notes_access")!=true) {
        Text("Le patient n’a pas autorisé l’accès aux notes cliniques.")
        return
    }
    val row=data.clinical
    var text by remember(row?.optString("id")) { mutableStateOf("") }
    if (row==null) {
        var reason by remember { mutableStateOf("") }
        OutlinedTextField(text,{text=it.take(4000)},label={Text("Diagnostic ou motif initial")})
        OutlinedTextField(reason,{reason=it.take(2000)},label={Text("Motif du suivi (facultatif)")})
        Button(enabled=text.trim().length>=3,onClick={ submit {
            val result=ops.send("suivi_create_patient_case",JSONObject().put("p_patient_user_id",patient)
                .put("p_initial_diagnosis",text.trim()).put("p_monitoring_reason",reason.trim().ifEmpty { null } ?: JSONObject.NULL))
            check(isNaxaUuid(result.trim('"')))
            "Dossier créé."
        } }) { Text("Créer le dossier clinique") }
        return
    }
    val status=row.getString("status")
    Text("Diagnostic actuel • "+when (status) { "active" -> "Actif"; "paused" -> "En pause"; else -> "Clôturé" })
    Text(row.valueOfField("initial_diagnosis")+"\n"+row.valueOfField("monitoring_reason"))
    val caseId=row.getString("id")
    fun change(target: String) = submit {
        ops.send("suivi_set_patient_case_status",JSONObject().put("p_case_id",caseId).put("p_status",target))
        "Statut du dossier mis à jour."
    }
    if (status !in listOf("active","paused")) return
    var confirm by remember(caseId) { mutableStateOf(false) }
    Row {
        OutlinedButton({ change(if (status=="active") "paused" else "active") }) {
            Text(if (status=="active") "Mettre en pause" else "Reprendre")
        }
        TextButton({ confirm=true }) { Text("Clôturer") }
    }
    if (confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("Clôturer définitivement ce dossier ?")},
        text={Text("Vous ne pourrez plus le réactiver.")},
        confirmButton={TextButton({confirm=false;change("closed")}) {Text("Clôturer")}},
        dismissButton={TextButton({confirm=false}) {Text("Annuler")}})
    if (status!="active") return
    var kind by remember { mutableStateOf("observation") }
    val labels=mapOf("observation" to "Observation","follow_up" to "Compte rendu de suivi","diagnosis" to "Diagnostic")
    FollowChoice(labels,kind) { kind=it }
    OutlinedTextField(text,{text=it.take(6000)},Modifier.fillMaxWidth(),label={Text("Nouvelle entrée clinique")})
    Button(enabled=text.trim().length>=3,onClick={ submit {
        ops.send("suivi_add_clinical_entry",JSONObject().put("p_case_id",caseId).put("p_entry_type",kind).put("p_content",text.trim()))
        "Entrée enregistrée."
    } }) { Text("Enregistrer") }
    var expanded by remember { mutableStateOf(false) }
    TextButton({expanded=!expanded}) { Text("Historique clinique ("+data.entries.size+")") }
    if (expanded) data.entries.forEach {
        Text((labels[it.optString("entry_type")] ?: "Mesure")+" • "+it.valueOfField("created_at")+"\n"+it.valueOfField("content"))
    }
}

@Composable
private fun SharedReadings(data: FollowPatients) {
    Text("Appareils partagés",style=MaterialTheme.typography.titleMedium)
    if (data.devices.isEmpty()) Text("Aucun appareil actif.")
    data.devices.forEach { row ->
        Text(listOf("device_name","device_brand","device_model","connection_state","last_measurement_at")
            .map { row.valueOfField(it) }.filter { it.isNotBlank() }.joinToString(" • "))
    }
    var type by remember { mutableStateOf("") }
    val types=data.shares.map { it.getString("measurement_type") }
    FollowChoice(mapOf("" to "Toutes les mesures")+types.associateWith { it.replace('_',' ') },type) { type=it }
    val alerts=data.alerts.filter { type.isEmpty() || it.getString("measurement_type")==type }
    Text("Alertes ("+alerts.size+")",style=MaterialTheme.typography.titleMedium)
    alerts.forEach {
        Text(it.optString("created_at")+" • "+it.optString("measurement_type").replace('_',' ')+" • "+
            it.optString("observed_value")+if (it.optString("alert_kind")=="above_user_range") " au-dessus du seuil" else " sous le seuil")
    }
    var period by remember { mutableStateOf("month") }
    var from by remember { mutableStateOf("") }
    var until by remember { mutableStateOf("") }
    FollowChoice(mapOf("day" to "Aujourd’hui","month" to "Ce mois","year" to "Cette année","custom" to "Période libre"),period) { period=it }
    val now=LocalDate.now()
    val dates=if (period=="custom") {
        OutlinedTextField(from,{from=it.take(10)},label={Text("Du (AAAA-MM-JJ)")})
        OutlinedTextField(until,{until=it.take(10)},label={Text("Au (AAAA-MM-JJ)")})
        runCatching { (if (from.isBlank()) LocalDate.MIN else LocalDate.parse(from)) to
            (if (until.isBlank()) LocalDate.MAX else LocalDate.parse(until)) }.getOrNull()
    } else when (period) {
        "day" -> now to now
        "month" -> now.withDayOfMonth(1) to now.withDayOfMonth(now.lengthOfMonth())
        else -> now.withDayOfYear(1) to now.withDayOfYear(now.lengthOfYear())
    }
    if (dates==null || dates.first>dates.second) { Text("Vérifiez les dates."); return }
    val rows=remember(data,dates,type) { data.readings.filter {
        (type.isEmpty() || it.getString("measurement_type")==type) &&
            Instant.parse(it.getString("measured_at")).atZone(ZoneId.systemDefault()).toLocalDate() in dates.first..dates.second
    } }
    Text("Mesures ("+rows.size+")",style=MaterialTheme.typography.titleMedium)
    val trend=rows.firstOrNull { !it.isNull("value_numeric") }
    if (trend!=null) {
        val points=rows.filter { it.optString("measurement_type")==trend.optString("measurement_type") &&
            it.optString("unit")==trend.optString("unit") }.mapNotNull { it.valueOfField("value_numeric").toFloatOrNull() }
            .filter { it.isFinite() }.take(20).reversed()
        if (points.size>1) {
            val min=points.min()
            val max=points.max()
            Text(trend.optString("measurement_type").replace('_',' ')+" • Min $min • Max $max "+trend.valueOfField("unit"))
            CareTrend(points,min,max,trend.valueOfField("unit"))
        }
    }
    var limit by remember(dates,type) { mutableIntStateOf(30) }
    rows.take(limit).forEach { row ->
        Text(listOf("measured_at","measurement_type","value_numeric","value_text","unit","source","note")
            .map { row.valueOfField(it) }.filter { it.isNotBlank() }.joinToString(" • "))
    }
    if (rows.size>limit) TextButton({limit+=30}) { Text("Afficher davantage") }
}

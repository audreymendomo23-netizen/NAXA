package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal enum class PatientSection(val title: String, val source: Register) {
    PROFILE("Mes informations", Register.PROFILE),
    FAVORITES("Mes favoris", Register.FAVORITES),
    REMINDERS("Mes rappels", Register.REMINDERS),
    PRESCRIPTIONS("Mes ordonnances", Register.SCRIPTS),
    APPOINTMENTS("Mes rendez-vous", Register.APPOINTMENTS),
    RESULTS("Mes résultats", Register.RESULTS)
}

@Composable
internal fun PatientShortcuts(open: (PatientSection) -> Unit) {
    PatientSection.entries.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pair.forEach { section ->
                val icon = when (section) {
                    PatientSection.PROFILE -> Icons.Rounded.Person
                    PatientSection.FAVORITES -> Icons.Rounded.Favorite
                    PatientSection.REMINDERS -> Icons.Rounded.Notifications
                    PatientSection.PRESCRIPTIONS -> Icons.Rounded.Description
                    PatientSection.APPOINTMENTS -> Icons.Rounded.CalendarMonth
                    PatientSection.RESULTS -> Icons.Rounded.Science
                }
                Card(onClick = { open(section) }, modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(icon, null, tint = NaxaGreen)
                        Text(section.title, style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
    }
}

@Composable
internal fun PatientFilePage(ops: NativeOperations, section: PatientSection, back: () -> Unit) {
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
        TextButton(back) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, null)
            Text("Mon compte")
        }
        if (section == PatientSection.PROFILE) EditPatientName(ops)
        else RegisterPage(ops, section.source, section.title)
    }
}

@Composable
private fun EditPatientName(ops: NativeOperations) {
    val scope = rememberCoroutineScope()
    var first by remember { mutableStateOf("") }
    var last by remember { mutableStateOf("") }
    var handle by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var loaded by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(ops, refresh) {
        loading = true
        try {
            val row = ops.read(Register.PROFILE, 0).single()
            check(row.getString("id") == ops.profile.userId)
            first = row.optString("first_name", "")
            last = row.optString("last_name", "")
            handle = row.optString("username", "")
            phone = row.optString("phone", "")
            loaded = true
            notice = ""
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { notice = "Impossible de consulter votre profil." }
        finally { loading = false }
    }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Mes informations", style = MaterialTheme.typography.headlineMedium)
        if (loading) LinearProgressIndicator()
        if (loaded) {
            Text(listOf(handle, phone).filter { it.isNotBlank() }.joinToString(" · "))
            OutlinedTextField(first, { first = it.take(80) }, Modifier.fillMaxWidth(), label = { Text("Prénom") }, enabled = !loading)
            OutlinedTextField(last, { last = it.take(80) }, Modifier.fillMaxWidth(), label = { Text("Nom") }, enabled = !loading)
            Button({
                loading = true
                scope.launch {
                    try {
                        ops.rename(first, last)
                        notice = "Profil enregistré."
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { notice = "Modification non confirmée. Actualisez le profil." }
                    finally { loading = false }
                }
            }, enabled = !loading && first.trim().length >= 2 && last.trim().length >= 2) { Text("Enregistrer") }
        }
        if (notice.isNotBlank()) Text(notice)
        TextButton({ refresh++ }, enabled = !loading) { Text("Actualiser") }
    }
}

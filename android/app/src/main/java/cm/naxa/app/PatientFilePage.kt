package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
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
    ADDRESS("Adresse de livraison", Register.PROFILE),
    DOSAGE("Mes posologies", Register.DOSAGE),
    CARE("Mes soins à domicile", Register.HOME_REQUESTS),
    RESULTS("Mes résultats", Register.RESULTS)
}

@Composable
internal fun PatientShortcuts(open: (PatientSection) -> Unit) {
    val groups = remember { listOf(
        "Ma santé" to listOf(PatientSection.PRESCRIPTIONS,PatientSection.DOSAGE,PatientSection.REMINDERS,PatientSection.RESULTS),
        "Mes soins" to listOf(PatientSection.APPOINTMENTS,PatientSection.CARE),
        "Mon compte" to listOf(PatientSection.PROFILE,PatientSection.ADDRESS,PatientSection.FAVORITES)
    ) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    val haptic = LocalHapticFeedback.current
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        groups.forEachIndexed { i,group ->
            FilterChip(index==i, { if(index!=i) {
                index=i
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            } },label={Text(group.first)})
        }
    }
    AnimatedContent(index,label="Rubriques du dossier") { i ->
        Column(Modifier.fillMaxWidth()) {
            groups[i].second.forEach { section ->
                val icon = when (section) {
                    PatientSection.PROFILE -> Icons.Rounded.Person
                    PatientSection.FAVORITES -> Icons.Rounded.Favorite
                    PatientSection.REMINDERS -> Icons.Rounded.Notifications
                    PatientSection.PRESCRIPTIONS -> Icons.Rounded.Description
                    PatientSection.APPOINTMENTS -> Icons.Rounded.CalendarMonth
                    PatientSection.ADDRESS -> Icons.Rounded.Place
                    PatientSection.DOSAGE -> Icons.Rounded.Medication
                    PatientSection.CARE -> Icons.Rounded.Home
                    PatientSection.RESULTS -> Icons.Rounded.Science
                }
                Surface(onClick={ open(section) },modifier=Modifier.fillMaxWidth(),color=NaxaBackground) {
                    Row(Modifier.padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                        Surface(color=MaterialTheme.colorScheme.primaryContainer,shape=MaterialTheme.shapes.medium) {
                            Icon(icon,null,Modifier.padding(10.dp),tint=NaxaGreen)
                        }
                        Text(section.title,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                        Icon(Icons.Rounded.ChevronRight,null,tint=NaxaMuted)
                    }
                }
                HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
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
        else if (section == PatientSection.ADDRESS) DeliveryAddress(ops)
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
        CareHero(R.drawable.naxa_profile,"Mes informations","Mon profil")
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
        if (notice.isNotBlank()) CareNotice(notice)
        TextButton({ refresh++ }, enabled = !loading) { Text("Actualiser") }
    }
}

@Composable
private fun DeliveryAddress(ops: NativeOperations) {
    var address by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var area by remember { mutableStateOf("") }
    var landmark by remember { mutableStateOf("") }
    var pinned by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var notice by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(retry) {
        notice = ""
        try {
            val data = ops.address()
            address = data.valueOfField("adresse_defaut")
            city = data.valueOfField("ville_defaut")
            area = data.valueOfField("quartier")
            landmark = data.valueOfField("repere_defaut")
            pinned = !data.isNull("latitude_defaut") || !data.isNull("longitude_defaut")
            loaded = true
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { notice = "Adresse indisponible" }
    }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("Adresse de livraison",style=MaterialTheme.typography.headlineSmall)
        if (notice.isNotEmpty()) CareNotice(notice)
        if (!loaded) {
            if (notice.isEmpty()) NaxaLoadingRows(Modifier.fillMaxWidth())
            else TextButton(onClick={ retry++ }) { Text("Réessayer") }
        } else {
            OutlinedTextField(address,{ address=it.take(200) },Modifier.fillMaxWidth(),enabled=!busy,label={ Text("Adresse complète") })
            OutlinedTextField(city,{ city=it.take(100) },Modifier.fillMaxWidth(),enabled=!busy,label={ Text("Ville") })
            OutlinedTextField(area,{ area=it.take(100) },Modifier.fillMaxWidth(),enabled=!busy,label={ Text("Quartier") })
            OutlinedTextField(landmark,{ landmark=it.take(180) },Modifier.fillMaxWidth(),enabled=!busy,label={ Text("Repère") })
            var replacePin by remember(address,city,area,landmark) { mutableStateOf(false) }
            if (pinned) Row(verticalAlignment=Alignment.CenterVertically) {
                Checkbox(replacePin,{replacePin=it},enabled=!busy)
                Text("Je confirme le remplacement de la position GPS par cette adresse.",Modifier.weight(1f))
            }
            Button(enabled=!busy && (!pinned || replacePin) && address.trim().length >= 5 && city.trim().length >= 2,onClick={
                busy=true
                scope.launch {
                    try { ops.saveAddress(address,city,area,landmark); pinned=false; notice="Adresse enregistrée" }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { notice="Adresse non confirmée. Vérifiez votre connexion." }
                    finally { busy=false }
                }
            },modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)) { Text("Enregistrer l’adresse") }
        }
    }
}

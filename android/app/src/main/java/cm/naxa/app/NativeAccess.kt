package cm.naxa.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import java.net.URI
import org.json.JSONObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal class StaffInvitation(val center: Boolean,val token: String)
internal fun invitationLink(text: String, base: String): StaffInvitation? = runCatching {
    val url=URI(text.trim())
    val origin=URI(base)
    require(url.scheme=="https" && url.rawAuthority==origin.rawAuthority && url.userInfo==null && url.fragment==null)
    require(url.rawPath in setOf("/invitation/livreur","/invitation/personnel-examen"))
    require(url.rawQuery.startsWith("token="))
    val token=url.rawQuery.removePrefix("token=")
    require(isNaxaUuid(token) && token[14] in '1'..'8' && token[19].lowercaseChar() in "89ab")
    StaffInvitation(url.rawPath.endsWith("personnel-examen"),token)
}.getOrNull()

@Composable
internal fun InvitationScreen(ops: NativeOperations, back: ()->Unit, initial:String="", accepted:(NaxaProfile)->Unit) {
    var url by remember(initial) { mutableStateOf(initial) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val scope=rememberCoroutineScope()
    val link=invitationLink(url,BuildConfig.NAXA_BASE_URL)
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        TextButton(onClick=back,enabled=!busy) { Text("Retour") }
        AccountBanner(R.drawable.naxa_record,"Invitation professionnelle")
        Text("Utilisez le compte qui a reçu l’invitation de l’officine ou du centre d’examens.")
        OutlinedTextField(url,{ url=it.take(1024) },Modifier.fillMaxWidth(),label={ Text("Coller le lien d’invitation") },
            singleLine=true,visualTransformation=PasswordVisualTransformation(),enabled=!busy)
        if (link==null && url.isNotEmpty()) Text("Lien d’invitation non reconnu.")
        if (message.isNotBlank()) Text(message)
        if (link!=null) {
            val role=if (link.center) "Personnel du centre d’examens" else "Livreur"
            Button(enabled=!busy,onClick={ confirm=true }) { Text("Accepter · $role") }
            if (confirm) AlertDialog(onDismissRequest={ confirm=false },title={ Text("Accepter cette affectation ?") },
                text={ Text(role) },confirmButton={ Button(onClick={
                    busy=true; confirm=false
                    scope.launch {
                        try { val result=ops.acceptInvitation(link); url=""; accepted(result) }
                        catch (e: CancellationException) { throw e }
                        catch (_: Exception) { message="Affectation non confirmée. Vérifiez le compte, le lien et les affectations actives." }
                        finally { busy=false }
                    }
                }) { Text("Accepter") } },dismissButton={ TextButton(onClick={ confirm=false }) { Text("Annuler") } })
        }
    }
}

internal fun JSONObject.canSubmitFee(amount: Long,channel: String) =
    amount>0 && amount==optLong("monthly_fee_fcfa",-1) && optString("dossier_status")=="validated" &&
        channel in setOf("orange_money","mtn_momo") &&
        optJSONArray("payments")?.marketRecords()?.none { it.optString("status")=="pending" }==true &&
        optJSONArray("destinations")?.marketRecords()?.any { it.optString("canal")==channel }==true

@Composable
internal fun SubscriptionPage(ops: NativeOperations) {
    val admin=ops.profile.activeWorkspace=="admin"
    var rows by remember(ops) { mutableStateOf<List<JSONObject>>(emptyList()) }
    var busy by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf("") }
    var retry by remember { mutableIntStateOf(0) }
    val scope=rememberCoroutineScope()
    LaunchedEffect(ops,retry) {
        busy=true
        rows=emptyList()
        try { rows=ops.subscriptions() }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { message="Abonnement indisponible. Vérifiez les droits du compte." }
        finally { busy=false }
    }
    fun submit(block:suspend ()->Unit) {
        if (busy) return
        busy=true
        scope.launch {
            try { block(); message=if (admin) "Décision enregistrée." else "Déclaration envoyée pour vérification."; retry++ }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { message="Enregistrement non confirmé. Actualisez avant de réessayer."; busy=false }
        }
    }
    LazyColumn(Modifier.fillMaxSize().imePadding(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            AccountHeading(if (admin) "Règlements à vérifier" else "Mon abonnement",Icons.Rounded.ReceiptLong)
            TextButton(onClick={ retry++; message="" },enabled=!busy) { Text("Actualiser") }
            if (message.isNotBlank()) Text(message)
            if (busy) NaxaLoadingRows(Modifier.fillMaxWidth())
            else if (rows.isEmpty() && message.isBlank()) Text("Aucun règlement en attente.")
        }
        items(rows,key={ it.getString(if(admin) "id" else "partner_id") }) { row ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text(row.optString("partner_name"),style=MaterialTheme.typography.titleLarge)
                    if (admin) FeeReview(row,busy,ops,::submit) else FeeForm(row,busy,ops,::submit)
                }
            }
        }
    }
}

@Composable
private fun FeeReview(row:JSONObject,busy:Boolean,ops:NativeOperations,submit:(suspend ()->Unit)->Unit) {
    var checked by remember(row) { mutableStateOf(false) }
    var reason by remember(row) { mutableStateOf("") }
    var confirm by remember(row) { mutableStateOf(false) }
    Text(row.optString("amount_fcfa")+" FCFA",style=MaterialTheme.typography.headlineMedium)
    Text(when(val channel=row.optString("canal")){"orange_money"->"Orange Money";"mtn_momo"->"MTN MoMo";else->channel})
    Text(row.optString("payer_account")+" · "+row.optString("transaction_reference"))
    Text(row.optString("paid_at"))
    Row { Checkbox(checked,{ checked=it },enabled=!busy && reason.isBlank()); Text("Encaissement vérifié") }
    if (!checked) OutlinedTextField(reason,{reason=it.take(500)},label={Text("Motif en cas de refus")},enabled=!busy)
    val label=if (checked) "Confirmer l’encaissement" else "Refuser"
    Button(enabled=!busy && (checked || reason.trim().length>=5),onClick={ confirm=true }) { Text(label) }
    if (confirm) AlertDialog(onDismissRequest={confirm=false},title={Text(label+" ?")},
        text={Text(row.optString("partner_name")+" · "+row.optString("amount_fcfa")+" FCFA\n"+row.optString("transaction_reference"))},
        confirmButton={ Button(onClick={ confirm=false; submit { ops.reviewFee(row,checked,if(checked) "" else reason) } }) { Text("Confirmer") } },
        dismissButton={TextButton(onClick={confirm=false}) {Text("Retour")}})
}

@Composable
private fun FeeForm(row:JSONObject,busy:Boolean,ops:NativeOperations,submit:(suspend ()->Unit)->Unit) {
    val amount=row.optLong("monthly_fee_fcfa")
    val sub=row.optJSONObject("subscription")
    Text(if(row.isNull("monthly_fee_fcfa")) "Montant à confirmer" else "$amount FCFA / mois",style=MaterialTheme.typography.titleLarge)
    Text("Échéance · "+sub?.valueOfField("due_date").orEmpty())
    val history=row.optJSONArray("payments")?.marketRecords().orEmpty()
    val channels=row.optJSONArray("destinations")?.marketRecords().orEmpty().filter { row.canSubmitFee(amount,it.optString("canal")) }
        .associateBy { it.getString("canal") }
    if (channels.isNotEmpty()) {
        var mode by remember(row) { mutableStateOf(channels.keys.first()) }
        var payer by remember { mutableStateOf("") }
        var reference by remember { mutableStateOf("") }
        var date by remember { mutableStateOf("") }
        Choice(channels.keys.associateWith { if (it=="orange_money") "Orange Money" else "MTN MoMo" },mode) { mode=it }
        val destination=channels.getValue(mode)
        Text(destination.valueOfField("beneficiaire")+" · "+destination.valueOfField("reference_destination"))
        Text(destination.valueOfField("instructions"))
        OutlinedTextField(payer,{payer=it.take(120)},label={Text("Compte payeur")},enabled=!busy)
        OutlinedTextField(reference,{reference=it.take(160)},label={Text("Référence")},enabled=!busy)
        OutlinedTextField(date,{date=it.take(16)},label={Text("JJ/MM/AAAA HH:MM · Douala")},enabled=!busy)
        val at=appointmentInstant(date)
        if(payer.isNotEmpty() && payer.trim().length<3) Text("Précisez le compte payeur.",color=NaxaMuted)
        if(reference.isNotEmpty() && reference.trim().length<5) Text("La référence doit comporter au moins cinq caractères.",color=NaxaMuted)
        if(date.isNotEmpty() && at==null) Text("Vérifiez la date et l’heure de Douala.",color=NaxaMuted)
        Button(enabled=!busy && payer.trim().length>=3 && reference.trim().length>=5 && at!=null,onClick={
            submit { ops.submitSubscription(amount,mode,payer,reference,requireNotNull(at)) }
        }) { Text("Déclarer le règlement") }
    } else Text(when {
        row.optString("dossier_status")!="validated" -> "Validation du dossier requise"
        history.any { it.optString("status")=="pending" } -> "Règlement en cours de vérification"
        else -> "Aucun canal de règlement disponible"
    })
    history.forEach {
        HorizontalDivider()
        Text(it.valueOfField("paid_at")+" · "+it.valueOfField("amount_fcfa")+" FCFA")
        Text(listOf("status","receipt_number","refusal_reason").map { k->if (k=="status") readableStatus(it.valueOfField(k)) else it.valueOfField(k) }.filter(String::isNotBlank).joinToString(" · "))
    }
}

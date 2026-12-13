package cm.naxa.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import okhttp3.FormBody
import okhttp3.Request
import org.json.JSONObject

internal val closingChecks = linkedMapOf("dotations" to "Dotations et amortissements","paie" to "Paie",
    "tva" to "TVA enregistrée","stock" to "Stock et valorisation","rapprochements" to "Rapprochements",
    "regularisations" to "Régularisations annuelles","a_nouveaux" to "À-nouveaux")
private val outcomes = mapOf("a_controler" to "À contrôler","valide" to "Contrôlé avec preuve","non_applicable" to "Non applicable")
internal fun validControl(code:String,state:String,proof:String,reason:String) =
    code in closingChecks && state in outcomes && proof.length<=200 && reason.length<=500 &&
    (state!="valide" || proof.isNotBlank()) && (state!="non_applicable" || reason.isNotBlank())

private suspend fun NativeOperations.closingReview(period:String):Map<String,JSONObject> {
    require(profile.effectiveRole=="comptable" && profile.activeWorkspace=="pharmacy" && isNaxaUuid(period))
    return lookup("compta_controles_cloture","controle_code,statut,reference_preuve,motif,controle_le",
        "pharmacie_id" to "eq."+scopeId(),"periode_id" to "eq.$period").associateBy { it.getString("controle_code") }
}

private suspend fun NativeOperations.commitReview(period:String,fields:Map<String,String>) {
    val office=scopeId()
    require(isNaxaUuid(office) && isNaxaUuid(period) && profile.effectiveRole=="comptable" &&
        profile.activeWorkspace=="pharmacy" && BuildConfig.NAXA_BASE_URL.startsWith("https://"))
    val form=FormBody.Builder().add("pharmacie_id",office).add("periode",period)
    fields.forEach { (k,v)->form.add(k,v) }
    val result=JSONObject(execute(Request.Builder().url(BuildConfig.NAXA_BASE_URL.trimEnd('/')+
        "/api/v1/pharmacie/comptable/clotures").post(form.build()))).getString("result")
    if(fields["action"]=="cloturer") {
        check(result=="periode_cloturee")
        check(lookup("compta_periodes","statut","pharmacie_id" to "eq.$office","id" to "eq.$period")
            .single().getString("statut")=="cloturee")
    } else {
        check(result=="controle_enregistre")
        val control=closingReview(period).getValue(fields.getValue("controle_code"))
        check(listOf("statut","reference_preuve","motif").all { control.valueOfField(it)==fields[it] })
    }
}

@Composable internal fun PeriodReview(ops:NativeOperations,row:JSONObject,reload:()->Unit) {
    val id=row.getString("id")
    var show by remember(id) { mutableStateOf(false) }
    var checks by remember(id) { mutableStateOf<Map<String,JSONObject>?>(null) }
    var failed by remember(id) { mutableStateOf(false) }
    var busy by remember(id) { mutableStateOf(false) }
    var code by remember(id) { mutableStateOf("dotations") }
    var pending by remember(id) { mutableStateOf<Map<String,String>?>(null) }
    val scope=rememberCoroutineScope()
    TextButton(enabled=!busy,onClick={show=!show; checks=null; failed=false}) {
        Text(if(show)"Masquer les contrôles" else "Vérifier la période")
    }
    if(!show) return
    LaunchedEffect(ops,id) {
        try { checks=ops.closingReview(id) }
        catch(e:CancellationException){throw e}
        catch(_:Exception){failed=true}
    }
    if(failed) { Text("État non confirmé. Actualisez le plan avant de poursuivre.",color=MaterialTheme.colorScheme.error); return }
    val records=checks
    if(records==null || busy) { NaxaLoadingRows(Modifier.fillMaxWidth());return }
    val ready=closingChecks.keys.count { records[it]?.valueOfField("statut") in setOf("valide","non_applicable") }
    WorkProgress("Contrôles renseignés",ready,closingChecks.size)
    Choice(closingChecks,code) {code=it}
    val writable=row.valueOfField("statut")=="ouverte"
    key(code) {
        val current=records[code]
        var state by remember {mutableStateOf(current?.valueOfField("statut")?:"a_controler")}
        var proof by remember {mutableStateOf(current?.valueOfField("reference_preuve").orEmpty())}
        var reason by remember {mutableStateOf(current?.valueOfField("motif").orEmpty())}
        if(writable) Choice(outcomes,state) {state=it} else Text(outcomes[state].orEmpty())
        OutlinedTextField(proof,{proof=it.take(200)},enabled=writable,label={Text("Référence de preuve")})
        OutlinedTextField(reason,{reason=it.take(500)},enabled=writable,label={Text("Motif")})
        current?.valueOfField("controle_le")?.takeIf(String::isNotBlank)?.let { Text(workDate(it)) }
        if(writable) {
            Button(enabled=validControl(code,state,proof,reason),onClick={
                pending=mapOf("action" to "controle","controle_code" to code,"statut" to state,
                    "reference_preuve" to proof.trim(),"motif" to reason.trim())
            }) { Text("Enregistrer le contrôle") }
            OutlinedButton(enabled=ready==closingChecks.size && current!=null &&
                current.valueOfField("statut")==state && current.valueOfField("reference_preuve")==proof &&
                current.valueOfField("motif")==reason,onClick={pending=mapOf("action" to "cloturer")}) {
                Text("Clôturer définitivement")
            }
        }
    }
    pending?.let { fields ->
        AlertDialog(onDismissRequest={pending=null},title={Text(if(fields["action"]=="cloturer")
            "Clôturer définitivement cette période ?" else "Enregistrer ce contrôle ?")},
            text={Text(row.valueOfField("date_debut")+" — "+row.valueOfField("date_fin"))},
            dismissButton={TextButton(onClick={pending=null}) { Text("Annuler") }},
            confirmButton={Button(onClick={
                if(busy || pending!==fields) return@Button
                busy=true
                pending=null
                scope.launch {
                    try { ops.commitReview(id,fields); reload() }
                    catch(e:CancellationException){throw e}
                    catch(_:Exception){failed=true}
                    finally {busy=false}
                }
            }) { Text("Confirmer") }})
    }
}

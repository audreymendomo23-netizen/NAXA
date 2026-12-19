package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

internal val cashWithdrawalCategories=linkedMapOf(
    "depense" to "Dépense de caisse", "remise_coffre" to "Remise au coffre",
    "appoint" to "Appoint / transfert de fonds", "autre" to "Autre sortie justifiée"
)

internal suspend fun NativeOperations.cashWithdrawal(
    till:String, session:String, amount:Int, category:String, reason:String, proof:String, pin:String
):String {
    require(profile.activeWorkspace=="pharmacy" && profile.effectiveRole=="caisse")
    require(isNaxaUuid(session) && amount>0 && category in cashWithdrawalCategories &&
        reason.length in 5..500 && proof.length<=200 && pin.matches(Regex("[0-9]{6,8}")))
    require(counterState(till).session?.getString("id")==session)
    val authRequest=JSONObject().put("action","authorize-pin").put("sessionId",session).put("pin",pin)
    val authResponse=JSONObject(execute(Request.Builder()
        .url(BuildConfig.NAXA_BASE_URL.trimEnd('/')+"/api/caisse/security")
        .post(authRequest.toString().toRequestBody("application/json".toMediaType()))))
    val grant=authResponse.getString("grantId")
    require(authResponse.optString("method")=="pin" && isNaxaUuid(grant))
    val args=JSONObject().put("p_session",session).put("p_montant",amount)
        .put("p_categorie",category).put("p_motif",reason)
        .put("p_justificatif_ref",proof.ifBlank{ null }?:JSONObject.NULL).put("p_auth_grant",grant)
    val id=JSONArray("["+send("caisse_decaisser",args)+"]").getString(0)
    check(isNaxaUuid(id))
    val row=lookup("caisse_decaissements","id,pharmacie_id,caisse_session_id,montant,categorie,motif,justificatif_ref,created_by",
        "id" to "eq.$id","pharmacie_id" to "eq."+scopeId(),"caisse_session_id" to "eq.$session",
        "created_by" to "eq."+profile.userId).single()
    check(row.getString("id")==id && row.getString("pharmacie_id")==scopeId() &&
        row.getString("caisse_session_id")==session && row.getString("created_by")==profile.userId &&
        row.getInt("montant")==amount && row.getString("categorie")==category && row.getString("motif")==reason &&
        (if(row.isNull("justificatif_ref"))"" else row.getString("justificatif_ref"))==proof)
    return id
}

@Composable
internal fun CashWithdrawalButton(
    sessionId:String, enabled:Boolean,
    submit:(Int,String,String,String,String)->Unit,
) {
    var form by remember(sessionId){mutableStateOf(false)}
    var menu by remember(sessionId){mutableStateOf(false)}
    var amount by remember(sessionId){mutableStateOf("")}
    var category by remember(sessionId){mutableStateOf("depense")}
    var reason by remember(sessionId){mutableStateOf("")}
    var proof by remember(sessionId){mutableStateOf("")}
    var pin by remember(sessionId){mutableStateOf("")}
    val valid=amount.toIntOrNull()?.takeIf{it>0}
    fun dismiss(){form=false;pin=""}
    OutlinedButton({form=true},enabled=enabled){Text("Enregistrer une sortie de caisse")}
    if(form) AlertDialog(onDismissRequest={dismiss()},title={Text("Confirmer le décaissement")},
        text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("La sortie sera enregistrée en ligne et déduite du solde de cette caisse.")
                OutlinedTextField(amount,{amount=it.filter{c->c in '0'..'9'}.take(10)},Modifier.fillMaxWidth(),
                    label={Text("Montant (FCFA)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),singleLine=true)
                Box {
                    OutlinedButton({menu=true}){Text(cashWithdrawalCategories.getValue(category))}
                    DropdownMenu(menu,{menu=false}) { cashWithdrawalCategories.forEach { (key,label) ->
                        DropdownMenuItem(text={Text(label)},onClick={category=key;menu=false})
                    } }
                }
                OutlinedTextField(reason,{reason=it.take(500)},Modifier.fillMaxWidth(),label={Text("Motif")})
                OutlinedTextField(proof,{proof=it.take(200)},Modifier.fillMaxWidth(),label={Text("Référence justificative (facultative)")},singleLine=true)
                OutlinedTextField(pin,{pin=it.filter{c->c in '0'..'9'}.take(8)},Modifier.fillMaxWidth(),
                    label={Text("PIN de caisse")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.NumberPassword),
                    visualTransformation=PasswordVisualTransformation(),singleLine=true)
            }
        },confirmButton={Button(onClick={
            val money=valid?:return@Button
            val confirmationPin=pin
            dismiss()
            submit(money,category,reason.trim(),proof.trim(),confirmationPin)
            amount="";reason="";proof=""
        },enabled=enabled&&valid!=null&&reason.trim().length>=5&&pin.length>=6){Text("Confirmer la sortie")}},
        dismissButton={TextButton({dismiss()}){Text("Annuler")}})
}

@Composable
internal fun CashWithdrawalHistory(ops:NativeOperations,sessionId:String,enabled:Boolean) {
    var open by remember(sessionId){mutableStateOf(false)}
    OutlinedButton({open=true},enabled=enabled){Text("Historique des sorties")}
    if(!open)return
    var rows by remember(sessionId){mutableStateOf<List<JSONObject>?>(null)}
    var failure by remember(sessionId){mutableStateOf(false)}
    LaunchedEffect(ops,sessionId){
        try {
            rows=ops.lookup("caisse_decaissements","id,montant,categorie,motif",
                "caisse_session_id" to "eq.$sessionId","pharmacie_id" to "eq."+ops.scopeId(),
                "created_by" to "eq."+ops.profile.userId,"order" to "created_at.desc,id.desc","limit" to "100")
        }catch(e:kotlinx.coroutines.CancellationException){throw e}
        catch(_:Exception){failure=true}
    }
    AlertDialog(onDismissRequest={open=false},title={Text("Historique des sorties")},text={
        val entries=rows
        when {
            failure -> Text("Historique indisponible. Vérifiez la connexion avant de réessayer.")
            entries==null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            entries.isEmpty() -> Text("Aucune sortie enregistrée dans cette session.")
            else -> androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxWidth().heightIn(max=320.dp)){
                items(entries.size){ index ->
                    val row=entries[index]
                    Text(row.optString("montant")+" FCFA · "+row.optString("id").take(8).uppercase(java.util.Locale.ROOT))
                    Text(row.optString("motif"),style=MaterialTheme.typography.bodySmall)
                    HorizontalDivider()
                }
            }
        }
    },confirmButton={TextButton({open=false}){Text("Fermer")}})
}

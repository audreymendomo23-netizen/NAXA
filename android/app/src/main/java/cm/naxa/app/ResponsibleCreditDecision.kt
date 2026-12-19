package cm.naxa.app

import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

private suspend fun NativeOperations.pendingResponsibleCredit(id:String):JSONObject {
    require(profile.activeWorkspace=="pharmacy"&&profile.effectiveRole=="responsable"&&isNaxaUuid(id))
    val site=scopeId()
    val me=lookup("profiles","actif,role,fonction_interne,niveau_interne","id" to "eq."+profile.userId).single()
    check(me.optBoolean("actif")&&me.optString("role")=="pharmacie"&&
        me.optString("fonction_interne")=="responsable"&&me.optInt("niveau_interne")==2)
    check(send("naxa_active_role_pharmacy",JSONObject()).trim().trim('"')==site)
    val pending=lookup("client_credit_requests","id,statut,montant,origine","id" to "eq.$id",
        "pharmacie_id" to "eq.$site","statut" to "eq.en_attente","origine" to "in.(caisse,marketplace)").single()
    val amount=pending.getLong("montant")
    require(amount>0)
    check(send("naxa_can_approve_client_credit",JSONObject().put("p_pharmacie",site).put("p_montant",amount))=="true")
    return pending
}

@Composable
internal fun ResponsibleCreditDecision(ops:NativeOperations,row:JSONObject,busy:Boolean,save:(suspend ()->Unit)->Unit){
    if(row.optString("statut")!="en_attente")return
    val id=row.getString("id")
    var allowed by remember(ops,id){mutableStateOf<JSONObject?>(null)}
    var unavailable by remember(ops,id){mutableStateOf(false)}
    var approve by remember(ops,id){mutableStateOf<Boolean?>(null)}
    LaunchedEffect(ops,id){
        try {allowed=ops.pendingResponsibleCredit(id)}
        catch(e:CancellationException){throw e}catch(_:Exception){unavailable=true}
    }
    if(unavailable)Text("La décision n’est pas disponible pour ce poste ou cette demande.")
    val pending=allowed?:return
    val counter=pending.optString("origine")=="caisse"
    Button(onClick={approve=true},enabled=!busy){Text(if(counter)"Approuver le crédit comptoir" else "Approuver le crédit Marketplace")}
    OutlinedButton(onClick={approve=false},enabled=!busy){Text("Refuser le crédit")}
    val decision=approve?:return
    AlertDialog(onDismissRequest={approve=null},title={Text(if(decision)"Approuver cette demande ?" else "Refuser cette demande ?")},
        text={Text(if(!decision)"Aucun stock n’est débité." else if(counter)"La caisse pourra reprendre la vente. Aucun retrait n’est confirmé ici."
            else "Le serveur vérifiera le stock et la limite de crédit avant de valider la demande.")},
        confirmButton={Button(onClick={
            approve=null
            save {
                val current=ops.pendingResponsibleCredit(id)
                check(current.getLong("montant")==pending.getLong("montant") &&
                    current.getString("origine")==pending.getString("origine"))
                ops.send("client_credit_demande_decider",JSONObject().put("p_demande",id).put("p_approuver",decision))
                val actual=ops.lookup("client_credit_requests","statut","id" to "eq.$id",
                    "pharmacie_id" to "eq."+ops.scopeId()).single().getString("statut")
                check(actual==(if(decision)"approuvee" else "rejetee"))
            }
        },enabled=!busy){Text("Confirmer")}},dismissButton={TextButton(onClick={approve=null}){Text("Annuler")}})
}

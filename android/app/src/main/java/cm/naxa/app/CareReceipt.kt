package cm.naxa.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

internal suspend fun NativeOperations.careReceipt(id:String):JSONObject {
    require(profile.ageVerified && NaxaNativeRole.supportsClientWorkspace(profile.effectiveRole,profile.activeWorkspace))
    require(isNaxaUuid(id))
    val row=JSONArray(send("get_home_service_request_receipt",JSONObject().put("p_request_id",id))).marketRecords().single()
    require(row.getString("request_id")==id)
    return row.put("id",id)
}

@Composable internal fun CareReceipt(ops:NativeOperations,id:String,back:()->Unit) = key(ops,id) {
    val scope=rememberCoroutineScope()
    var row by remember { mutableStateOf<JSONObject?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(reload) {
        error=""
        busy=true
        try { row=ops.careReceipt(id) }
        catch(e:CancellationException){throw e}
        catch(_:Exception){row=null;error="Demande indisponible pour ce compte."}
        finally { busy=false }
    }
    Column(Modifier.fillMaxSize().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            TextButton(onClick=back,enabled=!busy){Text("Retour")}
            TextButton(onClick={reload++},enabled=!busy){Text("Actualiser")}
        }
        if(busy) NaxaLoadingRows(Modifier.fillMaxWidth())
        if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
        row?.let { r ->
            CareHero(R.drawable.naxa_health,r.valueOfField("offer_name"),"Soins à domicile")
            Text(readableStatus(r.valueOfField("status")),style=MaterialTheme.typography.titleLarge)
            r.valueOfField("price_fcfa").toLongOrNull()?.let { Text("$it FCFA",style=MaterialTheme.typography.headlineMedium) }
            mapOf("partner_name" to "Prestataire","category" to "Catégorie","service_area_label" to "Zone",
                "created_at" to "Demande envoyée","preferred_at" to "Créneau souhaité","exact_address" to "Adresse",
                "contact_phone" to "Téléphone","client_note" to "Note").forEach { (field,label) ->
                r.valueOfField(field).takeIf { it.isNotBlank() }?.let {
                    FinanceRow(label,if(field.endsWith("_at"))workDate(it) else it)
                }
            }
            if(!busy) CareActions(ops,r,busy) { action ->
                if(!busy) {
                    busy=true
                    scope.launch {
                        try { action(); reload++ }
                        catch(e:CancellationException){throw e}
                        catch(_:Exception){row=null;error="Annulation non confirmée. Actualisez la demande.";busy=false}
                    }
                }
            }
        }
    }
}

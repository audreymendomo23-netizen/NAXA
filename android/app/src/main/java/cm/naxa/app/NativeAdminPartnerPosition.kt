package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

internal suspend fun NativeOperations.changeAdminPartnerPosition(id:String,latitude:String,longitude:String) {
    require(NaxaNativeRole.supportsAdminWorkspace(profile.effectiveRole,profile.activeWorkspace) && isNaxaUuid(id))
    require(validAdminPartnerPosition(latitude,longitude))
    val url=BuildConfig.NAXA_BASE_URL.trimEnd('/')+"/api/v1/admin/partner-position"
    val params=JSONObject().put("partner_id",id).put("latitude",latitude.trim()).put("longitude",longitude.trim())
    val response=JSONObject(execute(Request.Builder().url(url)
        .post(params.toString().toRequestBody("application/json".toMediaType()))))
    require(response.opt("ok")==true && response.getString("partner_id")==id)
}
private fun validAdminPartnerPosition(latitude:String,longitude:String) =
    latitude.trim().toDoubleOrNull()?.let { it in -90.0..90.0 } == true &&
        longitude.trim().toDoubleOrNull()?.let { it in -180.0..180.0 } == true

@Composable
internal fun AdminPartnerPositionForm(initialLatitude:String,initialLongitude:String,enabled:Boolean,
    save:(String,String)->Unit) {
    var open by remember { mutableStateOf(false) }
    var lat by remember(initialLatitude) { mutableStateOf(initialLatitude) }
    var lng by remember(initialLongitude) { mutableStateOf(initialLongitude) }
    OutlinedButton(onClick={open=true},enabled=enabled) { Text("Modifier la position de référence") }
    if(open) AlertDialog(onDismissRequest={open=false},title={Text("Position de référence")},
        text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("La position renseignée par le professionnel reste prioritaire.")
                OutlinedTextField(lat,{lat=it.take(40)},Modifier.fillMaxWidth(),singleLine=true,
                    keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),label={Text("Latitude")})
                OutlinedTextField(lng,{lng=it.take(40)},Modifier.fillMaxWidth(),singleLine=true,
                    keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),label={Text("Longitude")})
            }
        },
        confirmButton={TextButton(onClick={open=false;save(lat,lng)},enabled=enabled && validAdminPartnerPosition(lat,lng)) {
            Text("Enregistrer")
        }},
        dismissButton={TextButton(onClick={open=false}) { Text("Annuler") }})
}

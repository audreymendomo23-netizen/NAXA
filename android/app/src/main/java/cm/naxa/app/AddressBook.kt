package cm.naxa.app

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

// The first entry is the only default. Secondary addresses stay on this device.
@Serializable internal data class AddressEntry(
    val id:String=UUID.randomUUID().toString(),val label:String="Maison",
    val street:String="",val district:String="",val city:String="",val landmark:String="",
    val lat:Double?=null,val lng:Double?=null
) {
    fun valid()=listOf(street,district,city).all {it.isNotBlank()} &&
        ((lat==null && lng==null) || (lat!=null && lng!=null && PatientOrderPolicy.validPosition(lat,lng)))
    fun formatted()=listOf(street,city).filter(String::isNotBlank).joinToString(", ").take(200)
}

internal fun List<AddressEntry>.upsertAddress(row:AddressEntry,primary:Boolean):List<AddressEntry> {
    val rest=filterNot {it.id==row.id}
    if(primary || rest.isEmpty()) return listOf(row)+rest
    return if(first().id==row.id || none {it.id==row.id}) rest+row else map {if(it.id==row.id) row else it}
}

private suspend fun NativeOperations.pushDefault(row:AddressEntry?) {
    require(profile.ageVerified && NaxaNativeRole.supportsClientWorkspace(profile.effectiveRole,profile.activeWorkspace))
    val user=scopeId()
    val body=JSONObject().put("user_id",user).put("updated_at",java.time.Instant.now().toString())
        .put("adresse_defaut",row?.formatted() ?: JSONObject.NULL)
        .put("ville_defaut",row?.city ?: JSONObject.NULL).put("quartier",row?.district ?: JSONObject.NULL)
        .put("repere_defaut",row?.landmark?.ifBlank {null} ?: JSONObject.NULL)
        .put("latitude_defaut",row?.lat ?: JSONObject.NULL).put("longitude_defaut",row?.lng ?: JSONObject.NULL)
    val url=BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder().addPathSegments("rest/v1/client_preferences")
        .addQueryParameter("on_conflict","user_id").addQueryParameter("select","user_id,adresse_defaut").build()
    val result=execute(Request.Builder().url(url).header("Prefer","resolution=merge-duplicates,return=representation")
        .post(body.toString().toRequestBody("application/json".toMediaType())))
    val saved=JSONArray(result).marketRecords().single()
    check(saved.getString("user_id")==user && saved.valueOfField("adresse_defaut")==row?.formatted().orEmpty())
}

@Composable internal fun AddressBook(ops:NativeOperations)=key(ops) {
    val context=LocalContext.current.applicationContext
    val name="addresses."+ops.scopeId()
    val scope=rememberCoroutineScope()
    var entries by remember { mutableStateOf<List<AddressEntry>?>(null) }
    var draft by remember { mutableStateOf<AddressEntry?>(null) }
    var primary by remember { mutableStateOf(false) }
    var remove by remember { mutableStateOf<AddressEntry?>(null) }
    var busy by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var syncFailed by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    LaunchedEffect(retry) {
        message=""
        try {
            val raw=withContext(Dispatchers.IO){SecureTokenStore(context).preference(name)}
            if(raw!=null) entries=Json.decodeFromString<List<AddressEntry>>(raw)
            else {
                val r=ops.address()
                val city=r.valueOfField("ville_defaut")
                val row=AddressEntry(city=city,street=r.valueOfField("adresse_defaut").removeSuffix(", $city"),
                    district=r.valueOfField("quartier"),landmark=r.valueOfField("repere_defaut"),
                    lat=r.valueOfField("latitude_defaut").toDoubleOrNull(),lng=r.valueOfField("longitude_defaut").toDoubleOrNull())
                entries=if(row.street.isBlank() && row.district.isBlank()) emptyList() else listOf(row)
            }
        } catch(e:CancellationException){ throw e }
        catch(_:Exception){ message="Carnet indisponible. Vérifiez la connexion." }
    }
    fun save(next:List<AddressEntry>,force:Boolean=false){
        if(busy) return
        val upload=force || syncFailed || next.firstOrNull()!=entries?.firstOrNull()
        busy=true
        scope.launch {
            try {
                withContext(Dispatchers.IO){SecureTokenStore(context).sealPreference(name,Json.encodeToString(next))}
                entries=next
                draft=null
                message="Carnet enregistré sur cet appareil."
                if(upload){
                    syncFailed=true
                    ops.pushDefault(next.firstOrNull())
                    syncFailed=false
                    message="Adresse par défaut synchronisée."
                }
            } catch(e:CancellationException){throw e}
            catch(_:Exception){message=if(syncFailed)"Synchronisation du compte non confirmée." else "Enregistrement local impossible."}
            finally {busy=false}
        }
    }
    val gps=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if(grants.values.none{it}) {message="Autorisation refusée. Saisissez l’adresse.";busy=false}
        else scope.launch {
            try {
                val pin=withTimeoutOrNull(12000){PharmacyRepository(context).currentLocation()}
                if(pin==null) message="Position indisponible."
                else {draft=draft?.copy(lat=pin.latitude,lng=pin.longitude);message="Position obtenue. Vérifiez l’adresse."}
            }catch(e:CancellationException){throw e}
            catch(_:Exception){message="Position indisponible."}
            finally {busy=false}
        }
    }
    androidx.activity.compose.BackHandler(draft!=null){if(!busy)draft=null}
    Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        Text("Mes adresses",style=MaterialTheme.typography.headlineMedium)
        if(message.isNotBlank()) CareNotice(message)
        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        val rows=entries
        val row=draft
        if(rows==null){
            if(message.isBlank()) NaxaLoadingRows(Modifier.fillMaxWidth())
            else TextButton({retry++}){Text("Réessayer")}
        } else if(row==null){
            Text("Seule l’adresse par défaut est synchronisée avec le compte.",style=MaterialTheme.typography.bodyMedium)
            if(syncFailed || rows.isNotEmpty()) TextButton({save(rows,true)},enabled=!busy){Text("Synchroniser le compte")}
            Button({primary=rows.isEmpty();draft=AddressEntry();message=""},enabled=!busy){Text("Ajouter une adresse")}
            rows.forEachIndexed {i,a ->
                HorizontalDivider()
                Text(a.label+if(i==0)" · Par défaut" else "",style=MaterialTheme.typography.titleLarge)
                Text(listOf(a.street,a.district,a.city,a.landmark).filter(String::isNotBlank).joinToString(", "))
                if(a.lat!=null) Text("Position GPS associée")
                if(i>0) OutlinedButton({save(rows.upsertAddress(a,true))},enabled=!busy){Text("Définir par défaut")}
                Row {
                    TextButton({primary=i==0;draft=a;message=""},enabled=!busy){Text("Modifier")}
                    TextButton({remove=a},enabled=!busy){Text("Supprimer",color=MaterialTheme.colorScheme.error)}
                }
            }
        } else {
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                listOf("Maison","Travail","Autre").forEach { value ->
                    FilterChip(row.label==value,{draft=row.copy(label=value)},label={Text(value)},enabled=!busy)
                }
            }
            OutlinedTextField(row.city,{draft=row.copy(city=it.take(100))},Modifier.fillMaxWidth(),label={Text("Ville")},enabled=!busy)
            OutlinedTextField(row.district,{draft=row.copy(district=it.take(100))},Modifier.fillMaxWidth(),label={Text("Quartier")},enabled=!busy)
            OutlinedTextField(row.street,{draft=row.copy(street=it.take(200))},Modifier.fillMaxWidth(),label={Text("Rue")},enabled=!busy)
            OutlinedTextField(row.landmark,{draft=row.copy(landmark=it.take(180))},Modifier.fillMaxWidth(),label={Text("Repère facultatif")},enabled=!busy)
            if(row.lat!=null) TextButton({draft=row.copy(lat=null,lng=null)},enabled=!busy){Text("Retirer la position GPS")}
            OutlinedButton({busy=true;gps.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION))},enabled=!busy){Text("Associer ma position actuelle")}
            FilterChip(primary,{primary=!primary},enabled=!busy && rows.any{it.id!=row.id},label={Text("Adresse par défaut")})
            Button({save(rows.upsertAddress(row.copy(city=row.city.trim(),district=row.district.trim(),street=row.street.trim(),landmark=row.landmark.trim()),primary))},enabled=!busy && row.valid()){Text("Enregistrer")}
            TextButton({draft=null},enabled=!busy){Text("Annuler")}
        }
    }
    remove?.let { a ->
        AlertDialog(onDismissRequest={remove=null},title={Text("Supprimer cette adresse ?")},text={Text(a.formatted())},
            dismissButton={TextButton({remove=null}){Text("Annuler")}},
            confirmButton={TextButton({remove=null;save(entries.orEmpty().filterNot{it.id==a.id})}){Text("Supprimer")}})
    }
}

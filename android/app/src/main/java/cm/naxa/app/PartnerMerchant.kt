package cm.naxa.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private val merchantChannels = mapOf("mtn_momo" to "MTN MoMo", "orange_money" to "Orange Money")

internal fun partnerMerchantAllowed(p: NaxaProfile) =
    p.ageVerified && p.activeWorkspace == "partner" && p.effectiveRole in setOf("owner", "manager") &&
        isNaxaUuid(p.userId) && isNaxaUuid(p.activePartnerId.orEmpty())

internal data class MerchantDestination(
    val channel:String, val name:String="", val phone:String="", val code:String="", val active:Boolean=false
) {
    fun valid() = channel in merchantChannels && name.trim().length in 2..120 &&
        phone.trim().length <= 32 && phone.count { it in '0'..'9' } in 8..15 &&
        phone.matches(Regex("[+]?[0-9 ().-]+")) && code.matches(Regex("[0-9]{6}"))

    fun payload(partner:String): JSONObject {
        require(isNaxaUuid(partner) && valid())
        return JSONObject().put("partner_id",partner).put("canal",channel).put("merchant_name",name.trim())
            .put("merchant_phone",phone.trim()).put("merchant_code",code).put("is_active",active)
    }
}

internal fun merchantResponse(data: JSONObject, partner: String): Map<String,MerchantDestination> {
    require(isNaxaUuid(partner) && data.get("ok")==true && data.get("partner_id")==partner)
    val rows=data.getJSONArray("destinations")
    require(rows.length()<=merchantChannels.size)
    return buildMap {
        repeat(rows.length()) {
            val row=rows.getJSONObject(it)
            require(row.get("partner_id")==partner)
            val d=MerchantDestination(row.get("canal") as String,row.get("merchant_name") as String,
                row.get("merchant_phone") as String,row.get("merchant_code") as String,row.get("is_active") as Boolean)
            require(d.valid() && !containsKey(d.channel))
            put(d.channel,d)
        }
    }
}

private data class MerchantAccount(val name:String, val records:Map<String,MerchantDestination>)

private val merchantClient by lazy {
    OkHttpClient.Builder().callTimeout(25,TimeUnit.SECONDS).followRedirects(false)
        .retryOnConnectionFailure(false).build()
}

// No access to privileged tables from Android. The API must authenticate, authorize and audit each change.
private suspend fun NativeOperations.merchantAccount(
    change:MerchantDestination?=null, initial:MerchantAccount?=null
):MerchantAccount = withContext(Dispatchers.IO) {
    require(partnerMerchantAllowed(profile))
    val partner=scopeId()
    val row=lookup("partner_members","partner_id,member_role,partners!inner(id,name,status)",
        "user_id" to "eq."+profile.userId,"partner_id" to "eq.$partner","partners.status" to "eq.active").single()
    val owner=row.getJSONObject("partners")
    require(row.getString("member_role")==profile.effectiveRole && row.getString("partner_id")==partner &&
        owner.getString("id")==partner && owner.getString("status")=="active")
    val name=owner.getString("name")
    val url=BuildConfig.NAXA_BASE_URL.toHttpUrl().newBuilder()
        .addPathSegments("api/v1/partenaire/paiements").addQueryParameter("partner_id",partner).build()
    require(url.isHttps || (BuildConfig.DEBUG && url.host=="10.0.2.2"))
    suspend fun call(d:MerchantDestination?=null): Map<String,MerchantDestination> {
        val request=Request.Builder().url(url).header("Authorization","Bearer "+auth.currentAccessToken())
            .header("Accept","application/json").header("Cache-Control","no-store")
        if(d!=null) request.put(d.payload(partner).toString().toRequestBody("application/json".toMediaType()))
        return merchantClient.newCall(request.build()).execute().use { response ->
            check(response.isSuccessful && response.body?.contentType()?.subtype=="json")
            merchantResponse(JSONObject(requireNotNull(response.body).string()),partner)
        }
    }
    val before=MerchantAccount(name, call())
    if(change==null) return@withContext before
    check(before==initial)
    check(call(change)[change.channel]==change)
    val saved=call()
    check(saved[change.channel]==change)
    MerchantAccount(name,saved)
}

@Composable
internal fun PartnerMerchantPage(ops:NativeOperations, back:()->Unit) = key(ops) {
    var account by remember { mutableStateOf<MerchantAccount?>(null) }
    var notice by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var subscription by remember { mutableStateOf(false) }
    var version by remember { mutableIntStateOf(0) }
    var channel by remember { mutableStateOf("mtn_momo") }
    val scope=rememberCoroutineScope()
    val allowed=partnerMerchantAllowed(ops.profile)
    suspend fun load(change: MerchantDestination?=null) {
        if(busy || !allowed) return
        busy=true
        notice=""
        try {
            account=ops.merchantAccount(change,account)
            if(change!=null) notice="Coordonnées enregistrées."
        } catch(e:CancellationException) { throw e }
        catch(_:Exception) {
            account=null
            notice=if(change==null) "Coordonnées indisponibles. Vérifiez votre accès et réessayez."
                else "Enregistrement non confirmé. Relisez les coordonnées avant de réessayer."
        } finally { busy=false }
    }
    LaunchedEffect(version) { load() }
    BackHandler(subscription) { subscription=false }
    if(subscription) {
        Column(Modifier.fillMaxSize()) {
            TextButton({ subscription=false }) { Text("Retour") }
            SubscriptionPage(ops)
        }
    } else {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                TextButton(back) { Text("Retour") }
                if(allowed && ops.profile.effectiveRole=="owner")
                    TextButton({ subscription=true },enabled=!busy) { Text("Abonnement") }
            }
            Text("Paiements marchands",style=MaterialTheme.typography.headlineMedium)
            Text("Les clients vérifient le nom, le téléphone et le code du bénéficiaire avant de payer.")
            if(!allowed) Text("Sélectionnez un établissement actif dont vous êtes propriétaire ou gestionnaire.")
            if(notice.isNotBlank()) Text(notice)
            if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if(allowed && account==null && !busy) OutlinedButton({version++}) { Text("Réessayer") }
            account?.let { current ->
                Text(current.name,style=MaterialTheme.typography.titleLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    merchantChannels.forEach { (id,title) ->
                        FilterChip(channel==id,{channel=id},{ FinanceProvider(id,title) },enabled=!busy)
                    }
                }
                key(current) {
                    for (id in merchantChannels.keys) {
                        val initial=current.records[id] ?: MerchantDestination(id)
                        var draft by remember(id) { mutableStateOf(initial) }
                        if(channel==id) MerchantForm(initial,draft,busy,{draft=it}) { change ->
                            scope.launch { load(change) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MerchantForm(initial:MerchantDestination, draft:MerchantDestination, busy:Boolean,
    edit:(MerchantDestination)->Unit, save:(MerchantDestination)->Unit) {
    var confirm by remember { mutableStateOf(false) }
    val normalized=draft.copy(name=draft.name.trim(),phone=draft.phone.trim())
    Card(shape=RoundedCornerShape(24.dp)) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text(if(initial.active) "Canal actif" else "Canal désactivé",style=MaterialTheme.typography.titleMedium)
            if (initial!=normalized) Text("Modifications non enregistrées",style=MaterialTheme.typography.labelLarge)
            OutlinedTextField(draft.name,{edit(draft.copy(name=it.take(120)))},Modifier.fillMaxWidth(),enabled=!busy,
                label={Text("Nom exact du bénéficiaire")},singleLine=true)
            OutlinedTextField(draft.phone,{edit(draft.copy(phone=it.take(32)))},Modifier.fillMaxWidth(),enabled=!busy,
                label={Text("Téléphone marchand")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Phone))
            OutlinedTextField(draft.code,{ edit(draft.copy(code=it.filter { c -> c in '0'..'9' }.take(6))) },
                Modifier.fillMaxWidth(),enabled=!busy,label={Text("Code marchand à 6 chiffres")},singleLine=true,
                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
            Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                Switch(draft.active,{edit(draft.copy(active=it))},enabled=!busy)
                Spacer(Modifier.width(10.dp))
                Text("Activer ce moyen de paiement")
            }
            Button({confirm=true},Modifier.fillMaxWidth().heightIn(min=52.dp),
                enabled=!busy && normalized.valid() && initial!=normalized) { Text("Enregistrer") }
        }
    }
    if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("Confirmer les coordonnées")},
        text={Text(listOf(merchantChannels.getValue(draft.channel),normalized.name,normalized.phone,normalized.code,
            if(draft.active) "Activer" else "Désactiver").joinToString("\n"))},
        dismissButton={TextButton({confirm=false}) {Text("Annuler")}},
        confirmButton={Button({confirm=false; save(normalized)},enabled=!busy) {Text("Confirmer")}})
}

package cm.naxa.app

import androidx.compose.material3.*
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private fun JSONObject.payload()=toString().toRequestBody("application/json".toMediaType())

@Composable
internal fun OriginalPrescription(ops:NativeOperations,reference:String):Boolean {
    val handler=LocalUriHandler.current
    val scope=rememberCoroutineScope()
    var opened by remember(reference) { mutableStateOf(false) }
    var failed by remember(reference) { mutableStateOf(false) }
    var busy by remember(reference) { mutableStateOf(false) }
    OutlinedButton(enabled=!busy,onClick={
        busy=true
        failed=false
        scope.launch {
            try {
                val base=BuildConfig.SUPABASE_URL.toHttpUrl()
                val builder=base.newBuilder().addPathSegments("storage/v1/object/sign/naxa-client-prescriptions")
                reference.split('/').forEach {
                    require(it.isNotBlank() && it!="." && it!="..")
                    builder.addPathSegment(it)
                }
                val response=ops.execute(Request.Builder().url(builder.build()).post(JSONObject().put("expiresIn",300).payload()))
                val path=JSONObject(response).getString("signedURL")
                require(path.startsWith("/object/sign/naxa-client-prescriptions/"))
                val url=(BuildConfig.SUPABASE_URL.trimEnd('/')+"/storage/v1"+path).toHttpUrl()
                check(url.isHttps && url.host==base.host && url.encodedPath==builder.build().encodedPath)
                handler.openUri(url.toString())
                opened=true
            } catch(e:CancellationException){ throw e } catch(_:Exception){ failed=true }
            finally { busy=false }
        }
    }) { Text("Ouvrir l’original sécurisé · 5 min") }
    if(failed) Text("Document inaccessible.")
    var checked by remember(reference) { mutableStateOf(false) }
    if(opened) {
        Text("J’ai contrôlé le document original")
        Checkbox(checked,{ checked=it })
    }
    return checked
}

// These routes require an SSR session. Keep cookies in this one call only.
private suspend fun promoteurRequest(username:String,password:String,replacement:String?,office:String):String=withContext(Dispatchers.IO) {
    val root=BuildConfig.NAXA_BASE_URL.toHttpUrl()
    require(root.isHttps && username.isNotBlank() && password.isNotBlank() && isNaxaUuid(office))
    val cookies=mutableMapOf<String,Cookie>()
    val client=OkHttpClient.Builder().retryOnConnectionFailure(false).followRedirects(false)
        .callTimeout(25,TimeUnit.SECONDS).cookieJar(object:CookieJar {
            override fun saveFromResponse(url:HttpUrl,cookies:List<Cookie>){
                cookies.forEach { cookie -> if(cookie.matches(root)) saveCookie(cookie) }
            }
            private fun saveCookie(cookie:Cookie){ cookies[cookie.name]=cookie }
            override fun loadForRequest(url:HttpUrl)=cookies.values.filter { it.matches(url) && it.expiresAt>System.currentTimeMillis() }
        }).build()
    fun request(path:String,body:JSONObject?=null):JSONObject {
        val builder=Request.Builder().url(root.newBuilder().encodedPath(path).build())
        if(body!=null) builder.post(body.payload())
        return client.newCall(builder.build()).execute().use {
            check(it.isSuccessful)
            JSONObject(it.body!!.string()).also { data -> check(data.getBoolean("ok")) }
        }
    }
    try {
        val login=request("/api/auth/login",JSONObject().put("username",username).put("password",password)
            .put("remember",false).put("espace","pharmacie"))
        check(login.getString("espace")=="pharmacie" && cookies.isNotEmpty())
        if(replacement!=null) {
            require(replacement.length in 8..1024 && replacement!=password)
            request("/api/auth/update-promoteur-password",JSONObject().put("currentPassword",password).put("newPassword",replacement))
            "Mot de passe mis à jour."
        } else {
            val policies=request("/api/security/high-surveillance").getJSONArray("policies")
            (0 until policies.length()).map { policies.getJSONObject(it) }.filter { it.getString("pharmacyId")==office }
                .joinToString("\n") { p ->
                    val windows=p.getJSONArray("windows")
                    listOf(p.getString("pharmacyName"),if(p.getBoolean("enabled")) "Calendrier activé" else "Calendrier désactivé",
                        p.getString("timezone"),"Version "+p.getInt("version"),"Validité · "+p.valueOfField("expiresAt"),
                        (0 until windows.length()).joinToString("\n") { i ->
                            val w=windows.getJSONObject(i)
                            "Jours "+w.getJSONArray("days")+" · "+w.getString("start")+" – "+w.getString("end")
                        }).joinToString("\n")
                }.ifBlank { "Aucun calendrier renvoyé pour cette officine." }
        }
    } finally { cookies.clear(); client.connectionPool.evictAll() }
}

@Composable
internal fun PromoteurTools(row:JSONObject,tool:PharmacyTool,office:String) {
    val scope=rememberCoroutineScope()
    var current by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val settings=tool==PharmacyTool.SETTINGS
    if(settings) {
        Text("Organisation · "+row.valueOfField("architecture_code").ifBlank { "Non renseignée" },style=MaterialTheme.typography.titleMedium)
        Text("Niveau · "+row.valueOfField("niveau_interne").ifBlank { "Non renseigné" })
    } else Text("Calendrier de haute surveillance · lecture seule")
    Text("Confirmez votre identité · "+row.valueOfField("username"))
    OutlinedTextField(current,{ current=it.take(1024) },modifier=Modifier.fillMaxWidth(),enabled=!busy,label={ Text("Mot de passe actuel") },singleLine=true,visualTransformation=PasswordVisualTransformation())
    if(settings) {
        OutlinedTextField(next,{ next=it.take(1024) },modifier=Modifier.fillMaxWidth(),enabled=!busy,label={ Text("Nouveau · 8 caractères minimum") },singleLine=true,visualTransformation=PasswordVisualTransformation())
        OutlinedTextField(confirmation,{ confirmation=it.take(1024) },modifier=Modifier.fillMaxWidth(),enabled=!busy,label={ Text("Confirmer le mot de passe") },singleLine=true,visualTransformation=PasswordVisualTransformation())
        if(confirmation.isNotEmpty() && next!=confirmation) Text("Les mots de passe diffèrent.")
    }
    Button(enabled=!busy && current.isNotBlank() && (!settings || (next.length>=8 && next==confirmation && next!=current)),onClick={
        busy=true
        message=""
        scope.launch {
            try { message=promoteurRequest(row.getString("username"),current,if(settings) next else null,office) }
            catch(e:CancellationException){ throw e }
            catch(_:Exception){ message="Opération non confirmée. Vérifiez vos identifiants et vos autorisations." }
            finally { current=""; next=""; confirmation=""; busy=false }
        }
    }) { Text(if(busy) "Vérification…" else if(settings) "Changer le mot de passe" else "Consulter le calendrier") }
    if(message.isNotEmpty()) Text(message)
}

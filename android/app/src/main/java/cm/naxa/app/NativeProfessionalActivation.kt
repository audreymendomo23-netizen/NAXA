package cm.naxa.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

internal class ProfessionalActivationTransport {
    private val http=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false).callTimeout(25,TimeUnit.SECONDS).build()
    private val url=BuildConfig.NAXA_BASE_URL.trimEnd('/')+"/api/v1/auth/professional-activation"
    suspend fun available():Boolean=withContext(Dispatchers.IO) {
        if(!url.startsWith("https://")) return@withContext false
        try {
            http.newCall(Request.Builder().url(url).get().build()).execute().use {
                it.isSuccessful && JSONObject(it.body?.string().orEmpty()).optBoolean("available")
            }
        } catch(e:CancellationException){throw e}
        catch(_:Exception){false}
    }
    suspend fun submit(body:JSONObject):JSONObject=withContext(Dispatchers.IO) {
        require(url.startsWith("https://"))
        http.newCall(Request.Builder().url(url)
            .post(body.toString().toRequestBody("application/json".toMediaType())).build()).execute().use {
            val result=runCatching{JSONObject(it.body?.string().orEmpty())}.getOrDefault(JSONObject())
            if(!it.isSuccessful || !result.optBoolean("ok")) {
                throw IOException(result.optString("message").ifBlank { "Opération non confirmée. Réessayez." })
            }
            result
        }
    }
}

@Composable
internal fun NativeProfessionalActivationPage(back:()->Unit, completed:()->Unit) {
    val transport=remember { ProfessionalActivationTransport() }
    val scope=rememberCoroutineScope()
    val context=LocalContext.current
    var initial by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var challenge by remember { mutableStateOf("") }
    var grant by remember { mutableStateOf("") }
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var consent by remember { mutableStateOf(false) }
    var terms by remember { mutableStateOf(false) }
    var privacy by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var done by remember { mutableStateOf(false) }
    fun leave(){
        if(busy)return
        if(privacy){privacy=false;return}
        initial="";code="";challenge="";grant="";password="";confirmation=""
        back()
    }
    BackHandler { leave() }
    if(terms)NativeTermsSheet(onDismiss={terms=false})
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().padding(20.dp)
        .verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
        TextButton(::leave,enabled=!busy){Text(if(privacy)"Retour au formulaire" else "Retour à la connexion")}
        if(privacy){
            Text(remember { context.assets.open("politique-confidentialite.txt").bufferedReader().use{it.readText()} })
            return@Column
        }
        if(done){
            Text("Vos accès sont personnalisés",style=MaterialTheme.typography.headlineSmall)
            Text("Connectez-vous avec votre nouvel identifiant et votre mot de passe.")
            Button(completed,Modifier.fillMaxWidth()){Text("Se connecter")}
            return@Column
        }
        val setup=grant.isNotEmpty()
        Text(if(setup)"Personnalisez vos accès" else "Première connexion",style=MaterialTheme.typography.headlineSmall)
        Text(if(setup)"Choisissez votre identifiant et votre mot de passe personnel." else "Saisissez les accès transmis par votre administration.")
        if(!setup){
            OutlinedTextField(initial,{initial=it.take(30)},Modifier.fillMaxWidth(),label={Text("Identifiant provisoire")},singleLine=true,enabled=!busy)
            OutlinedTextField(code,{code=it.filter{c->c in '0'..'9'}.take(6)},Modifier.fillMaxWidth(),label={Text("Code temporaire")},singleLine=true,enabled=!busy,
                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.NumberPassword),visualTransformation=PasswordVisualTransformation())
        }else{
            OutlinedTextField(identifier,{identifier=it.take(30)},Modifier.fillMaxWidth(),label={Text("Nouvel identifiant")},singleLine=true,enabled=!busy)
            OutlinedTextField(password,{password=it.take(64)},Modifier.fillMaxWidth(),label={Text("Nouveau mot de passe")},singleLine=true,enabled=!busy,
                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),visualTransformation=PasswordVisualTransformation())
            OutlinedTextField(confirmation,{confirmation=it.take(64)},Modifier.fillMaxWidth(),label={Text("Confirmer le mot de passe")},singleLine=true,enabled=!busy,
                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),visualTransformation=PasswordVisualTransformation())
            TextButton({privacy=true},enabled=!busy){Text("Politique de confidentialité")}
            Row(verticalAlignment=Alignment.CenterVertically){
                Checkbox(consent,{consent=it},enabled=!busy)
                Text("J’accepte la politique de confidentialité.")
            }
        }
        if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        NativeTermsNotice(onOpen={terms=true})
        Button(onClick={
            recordNativeTermsContinuation(context)
            busy=true;error=""
            scope.launch {
                try{
                    if(!setup){
                        val response=transport.submit(JSONObject().put("action","exchange").put("identifier",initial.trim()).put("code",code))
                        val nextChallenge=response.getString("challengeId")
                        val nextGrant=response.getString("setupGrant")
                        require(isNaxaUuid(nextChallenge) && Regex("[A-Za-z0-9_-]{43}").matches(nextGrant))
                        challenge=nextChallenge;grant=nextGrant;code="";initial=""
                    }else{
                        val fields=JSONObject().put("identifier",identifier.trim()).put("password",password).put("confirmation",confirmation)
                        val response=transport.submit(JSONObject().put("action","complete").put("challengeId",challenge)
                            .put("setupGrant",grant).put("fields",fields).put("consent_accepted",consent))
                        require(response.optBoolean("completed"))
                        challenge="";grant="";password="";confirmation="";done=true
                    }
                }catch(e:CancellationException){throw e}
                catch(e:Exception){error=e.message ?: "Opération non confirmée."}
                finally{busy=false}
            }
        },enabled=!busy && if(!setup)initial.trim().length>=3 && code.length==6 else
            Regex("[a-zA-Z0-9][a-zA-Z0-9._-]{2,29}").matches(identifier.trim()) &&
            validStaffPassword(password,confirmation,consent) && password.toByteArray(Charsets.UTF_8).size<=72,
            modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)){
            Text(if(setup)"Valider et continuer" else "Vérifier mes accès")
        }
    }
}

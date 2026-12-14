package cm.naxa.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import kotlinx.coroutines.*
import org.json.JSONObject

internal fun googleChallenge(verifier:String):String = Base64.getUrlEncoder().withoutPadding()
    .encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))

internal fun verifiedGoogleCode(uri:java.net.URI, scheme:String):String? {
    if (uri.scheme!=scheme || uri.rawAuthority!="oauth" || uri.rawPath!="/google" || uri.fragment!=null) return null
    return uri.rawQuery.orEmpty().split('&').filter { it.startsWith("code=") }.singleOrNull()
        ?.substringAfter('=')?.takeIf { Regex("[a-zA-Z0-9_-]{16,256}").matches(it) }
}

internal fun googleCountry(phone:String):String? {
    val country = mapOf("+237" to "CM","+236" to "CF","+235" to "TD","+242" to "CG",
        "+243" to "CD","+240" to "GQ","+241" to "GA","+239" to "ST","+244" to "AO",
        "+257" to "BI","+250" to "RW")[phone.take(4)] ?: return null
    val size = when(country) { "CF","TD","GA","BI" -> 8; "ST" -> 7; else -> 9 }
    return country.takeIf { phone.length==4+size && phone.drop(4).all { it in '0'..'9' } }
}

internal fun googleFormIssue(username:String,first:String,last:String,phone:String,birth:String,consent:Boolean,
                             today:LocalDate = LocalDate.now()):String? = when {
    !Regex("[a-z0-9][a-z0-9._-]{2,29}").matches(username.trim().lowercase()) -> "Choisissez un identifiant de 3 à 30 caractères."
    first.trim().length !in 2..80 || last.trim().length !in 2..80 -> "Vérifiez votre nom et votre prénom."
    googleCountry(phone)==null -> "Vérifiez votre numéro et son indicatif international."
    !runCatching { LocalDate.parse(birth) <= today.minusYears(18) }.getOrDefault(false) ->
        "Les informations du compte ne permettent pas de poursuivre."
    !consent -> "Votre accord est nécessaire pour continuer."
    else -> null
}

internal fun autonomousGoogleAlias(userId:String, email:String, existing:String):String {
    require(isNaxaUuid(userId))
    val alias=existing.trim().lowercase()
    val provisional=email.substringBefore('@').lowercase()+"_"+userId.take(4).lowercase()
    return alias.takeIf { Regex("[a-z0-9][a-z0-9._-]{2,29}").matches(it) && it!=provisional }
        ?: ("c"+userId.replace("-","").lowercase().take(29))
}

internal class GoogleGrant(val access:String,val refresh:String,val info:JSONObject,val userId:String)

@Composable
internal fun GoogleProfilePage(auth:AuthRepository,callback:Uri?,consume:()->Unit,
                               authenticated:(NaxaProfile)->Unit,back:()->Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var grant by remember { mutableStateOf<GoogleGrant?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var first by remember { mutableStateOf("") }
    var last by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("+237") }
    var birth by remember { mutableStateOf("") }
    var consent by remember { mutableStateOf(false) }
    var document by remember { mutableStateOf<String?>(null) }
    var showTerms by remember { mutableStateOf(false) }
    if (showTerms) NativeTermsSheet(onDismiss = { showTerms = false })
    fun leave() {
        if (busy) return
        if (document!=null) document=null else {
            busy=true
            scope.launch {
                try { auth.abandonGoogle(grant) } finally { back() }
            }
        }
    }
    BackHandler { leave() }
    LaunchedEffect(callback) {
        if (callback!=null) {
            busy=true
            try {
                val code = requireNotNull(verifiedGoogleCode(java.net.URI(callback.toString()),context.packageName))
                val pending = auth.exchangeGoogle(code)
                grant=pending
                val data=pending.info
                if (!data.optBoolean("incomplete")) authenticated(auth.finishGoogle(pending,null))
                else {
                    first=data.valueOfField("first_name")
                    last=data.valueOfField("last_name")
                    phone=data.valueOfField("phone").ifBlank { "+237" }
                    birth=data.valueOfField("date_of_birth")
                }
            } catch(e:CancellationException) { throw e }
            catch(_:Exception) { grant=null; error="Connexion Google non confirmée. Relancez la connexion." }
            finally { busy=false; consume() }
        }
    }
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().padding(20.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)) {
        TextButton(::leave,enabled=!busy) { Text(if(document==null)"Retour à la connexion" else "Retour au formulaire") }
        val asset=document
        if(asset!=null) {
            Text(remember(asset) { context.assets.open(asset).bufferedReader().use { it.readText() } },
                Modifier.verticalScroll(rememberScrollState()))
            return@Column
        }
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            if(grant==null) AccountBanner(R.drawable.naxa_profile,"Mon profil Google")
            else AccountHeading("Compléter mon profil",Icons.Rounded.Person)
            if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            val session=grant
            if(session==null) {
                Text("Sélectionnez votre compte Google. Si votre profil est incomplet, vous pourrez le compléter à votre retour.")
                NativeTermsNotice(onOpen = { showTerms = true })
                Button({
                    recordNativeTermsContinuation(context)
                    busy=true
                    error=""
                    scope.launch {
                        try {
                            val verifier=Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(48).also { SecureRandom().nextBytes(it) })
                            auth.startGoogle(verifier)
                            val uri=Uri.parse(BuildConfig.SUPABASE_URL.trimEnd('/')+"/auth/v1/authorize").buildUpon()
                                .appendQueryParameter("provider","google")
                                .appendQueryParameter("redirect_to",context.packageName+"://oauth/google")
                                .appendQueryParameter("code_challenge",googleChallenge(verifier))
                                .appendQueryParameter("code_challenge_method","s256").build()
                            check(uri.scheme=="https")
                            context.startActivity(Intent(Intent.ACTION_VIEW,uri).addCategory(Intent.CATEGORY_BROWSABLE))
                        } catch(e:CancellationException) { throw e }
                        catch(_:Exception) { error="Connexion indisponible. Réessayez plus tard." }
                        finally { busy=false }
                    }
                },enabled=!busy,modifier=Modifier.fillMaxWidth()) { Text("Choisir mon compte Google") }
            } else if(session.info.optBoolean("incomplete")) {
                @Composable fun field(label:String,value:String,type:KeyboardType=KeyboardType.Text,change:(String)->Unit) {
                    OutlinedTextField(value,change,Modifier.fillMaxWidth(),label={Text(label)},enabled=!busy,singleLine=true,
                        keyboardOptions=KeyboardOptions(keyboardType=type))
                }
                field("Prénom",first) { first=it.take(80) }
                field("Nom",last) { last=it.take(80) }
                field("Téléphone avec indicatif",phone,KeyboardType.Phone) { phone=it.filterNot(Char::isWhitespace) }
                field("Naissance · AAAA-MM-JJ",birth) { birth=it.take(10) }
                listOf("politique-confidentialite" to "Confidentialité",
                    "politique-securite" to "Sécurité et protection des données").forEach { (file,title) ->
                    TextButton({document="$file.txt"},enabled=!busy) { Text(title) }
                }
                Row { Checkbox(consent,{consent=it},enabled=!busy); Text("J’accepte les deux politiques ci-dessus.") }
                NativeTermsNotice(onOpen = { showTerms = true })
                Button({
                    val username = autonomousGoogleAlias(session.userId,session.info.optString("auth_email"),session.info.valueOfField("username"))
                    val issue=googleFormIssue(username,first,last,phone,birth,consent)
                    if(issue!=null) error=issue else {
                        recordNativeTermsContinuation(context)
                        busy=true
                        scope.launch {
                            try {
                                val data=JSONObject().put("p_username",username.trim().lowercase())
                                    .put("p_first_name",first.trim()).put("p_last_name",last.trim()).put("p_phone",phone)
                                    .put("p_phone_country",googleCountry(phone)).put("p_date_of_birth",birth).put("p_consent_accepted",consent)
                                authenticated(auth.finishGoogle(session,data))
                            } catch(e:CancellationException) { throw e }
                            catch(_:Exception) { error="Enregistrement non confirmé. Vérifiez vos informations puis reconnectez-vous." }
                            finally { busy=false }
                        }
                    }
                },enabled=!busy && consent,modifier=Modifier.fillMaxWidth()) { Text("Valider et continuer") }
            }
            if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
internal fun SuspendedPharmacy(back:()->Unit) {
    BackHandler { back() }
    Column(Modifier.fillMaxSize().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement=Arrangement.spacedBy(18.dp)) {
        AccountHeading("Pharmacie temporairement suspendue",Icons.Rounded.PauseCircle)
        Card {
            Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Text("Si la validité mensuelle a expiré",style=MaterialTheme.typography.titleLarge)
                Text("Les accès Promoteur et Caisse et la disponibilité des produits pour les clients sont suspendus.")
                Text("Le promoteur vérifie le règlement de l’abonnement. Après sa validation, l’administrateur NAXA réactive la pharmacie et ses comptes.")
            }
        }
        Button(back,Modifier.fillMaxWidth().heightIn(min=52.dp)) { Text("Retour à la connexion") }
    }
}

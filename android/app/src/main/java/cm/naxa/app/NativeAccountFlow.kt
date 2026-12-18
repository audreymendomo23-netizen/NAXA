package cm.naxa.app

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.semantics.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.time.LocalDate
import java.util.concurrent.TimeUnit

private class AccountFailure(message: String) : Exception(message)

// OTP cookies live only for this form. A password update revokes the OTP session.
private class AccountSession : CookieJar {
    private val cookies = mutableListOf<Cookie>()
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        for (cookie in cookies) {
            this.cookies.removeAll { it.name == cookie.name && it.path == cookie.path && it.domain == cookie.domain }
            this.cookies.add(cookie)
        }
    }
    override fun loadForRequest(url: HttpUrl) = cookies.filter { it.matches(url) && it.expiresAt > System.currentTimeMillis() }
    private val client = OkHttpClient.Builder().cookieJar(this).followRedirects(false)
        .retryOnConnectionFailure(false).callTimeout(30, TimeUnit.SECONDS).build()

    suspend fun post(path: String, data: JSONObject, bearer: String? = null): JSONObject = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(BuildConfig.NAXA_BASE_URL.trimEnd('/') + "/api/auth/" + path)
            .post(data.toString().toRequestBody("application/json".toMediaType()))
        if (bearer != null) request.header("Authorization", "Bearer " + bearer)
        client.newCall(request.build()).execute().use { response ->
            val result = JSONObject(response.body?.string().orEmpty())
            if (!response.isSuccessful || !result.optBoolean("ok", true)) {
                val code = result.optString("error_code", result.optString("code"))
                val message = result.optString("error", "Vérifiez vos informations.")
                throw AccountFailure(if (code == "AGE_VERIFICATION_REQUIRED" || message.contains("majorité", ignoreCase = true) || message.contains("18 ans"))
                    "Les informations du compte ne permettent pas de poursuivre." else message)
            }
            result
        }
    }
}

private enum class AccountStep { DETAILS, CODE, PASSWORD, FINALIZE, DONE }

@Composable
internal fun NativeAccountFlow(signup: Boolean, auth: AuthRepository, exit: () -> Unit) {
    val termsContext = LocalContext.current
    val session = remember { AccountSession() }
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(AccountStep.DETAILS) }
    var email by remember { mutableStateOf("") }
    var first by remember { mutableStateOf("") }
    var last by remember { mutableStateOf("") }
    var birth by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("+237") }
    var consent by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var cooldown by remember { mutableIntStateOf(0) }
    var contact by remember { mutableStateOf(false) }
    var document by remember { mutableStateOf<String?>(null) }
    var showTerms by remember { mutableStateOf(false) }
    if (showTerms) NativeTermsSheet(onDismiss = { showTerms = false })
    val country = mapOf("+237" to "CM", "+236" to "CF", "+235" to "TD", "+242" to "CG",
        "+243" to "CD", "+240" to "GQ", "+241" to "GA", "+239" to "ST", "+244" to "AO",
        "+257" to "BI", "+250" to "RW").entries.firstOrNull { phone.startsWith(it.key) }?.value
    val details = JSONObject().put("email", email.trim().lowercase())
        .put("first_name", first.trim()).put("last_name", last.trim()).put("date_of_birth", birth)
        .put("phone", phone).put("phone_country", country).put("consent_accepted", consent)

    fun runStep(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (e: AccountFailure) { error = e.message }
            catch (_: Exception) { error = "Connexion interrompue. Vérifiez le réseau et réessayez." }
            finally { busy = false }
        }
    }
    fun requestCode() = runStep {
        if (signup) {
            val date = runCatching { LocalDate.parse(birth) }.getOrNull()
            if (date == null || date.plusYears(18) > LocalDate.now()) throw AccountFailure("Les informations du compte ne permettent pas de poursuivre. Consultez les conditions d’utilisation.")
            val digits = when (country) {
                "CF", "TD", "GA", "BI" -> 8
                "ST" -> 7
                null -> throw AccountFailure("Indicatif du pays non pris en charge.")
                else -> 9
            }
            if (phone.length != digits + 4 || !phone.drop(1).all { it.isDigit() }) throw AccountFailure("Numéro de téléphone invalide.")
            session.post("signup-availability", JSONObject().put("email", details.getString("email")).put("phone", phone))
            session.post("signup-otp", details)
        } else session.post("forgot-password", JSONObject().put("email", details.getString("email")))
        cooldown = 60
        code = ""
        step = AccountStep.CODE
    }
    LaunchedEffect(cooldown) { if (cooldown > 0) { delay(1000); cooldown-- } }
    fun back() {
        if (busy) return
        if (document!=null) document=null
        else if(step==AccountStep.DETAILS && contact) { contact=false; error=null }
        else exit()
    }
    BackHandler { back() }
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().padding(horizontal=20.dp)) {
        TextButton(::back, enabled = !busy) {
            Text(when { document!=null -> "Retour au formulaire"
                step==AccountStep.DETAILS && contact -> "Retour à mon identité"
                else -> "Retour à la connexion" })
        }
        val asset = document
        if (asset != null) {
            val context = LocalContext.current
            val copy = remember(asset) { context.assets.open(asset).bufferedReader().use { it.readText() } }
            Text(copy, Modifier.verticalScroll(rememberScrollState()))
            return@Column
        }
        val scroll=rememberScrollState()
        LaunchedEffect(step,contact) { scroll.scrollTo(0) }
        Box {
            Column(Modifier.verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val count=if(signup) 4 else 3
                val position=when(step){
                    AccountStep.DETAILS -> if(contact)2 else 1
                    AccountStep.CODE -> count-1
                    else -> count
                }
                if(step!=AccountStep.DONE) AccountStages(position,count)
                AnimatedContent(step to contact,label="Étape du compte") { (screen,second) ->
                    when(screen) {
                        AccountStep.DETAILS -> if(signup && !second) AccountBanner(R.drawable.naxa_profile,"Créer mon compte")
                            else if(second) AccountHeading("Mes coordonnées",Icons.Rounded.ContactMail)
                            else AccountHeading("Retrouver mon compte",Icons.Rounded.LockReset)
                        AccountStep.CODE -> AccountHeading("Vérifier mon adresse",Icons.Rounded.MarkEmailUnread)
                        AccountStep.PASSWORD -> AccountHeading("Mon mot de passe",Icons.Rounded.Lock,"Code vérifié")
                        AccountStep.FINALIZE -> AccountHeading("Mon profil",Icons.Rounded.Person)
                        AccountStep.DONE -> AccountResult()
                    }
                }
                when (step) {
                    AccountStep.DETAILS -> {
                        if (!signup) AccountField("Adresse e-mail", email, busy, KeyboardType.Email) { email = it }
                        if (signup && !contact) {
                            AccountField("Prénom", first, busy,next=true) { first = it }
                            AccountField("Nom", last, busy,next=true) { last = it }
                            AccountField("Naissance (AAAA-MM-JJ)", birth, busy) { birth = it }
                            Button({
                                if (runCatching { LocalDate.parse(birth).plusYears(18) <= LocalDate.now() }.getOrDefault(false)) {
                                    contact=true; error=null
                                } else error="Les informations du compte ne permettent pas de poursuivre. Consultez les conditions d’utilisation."
                            },Modifier.fillMaxWidth().heightIn(min=52.dp),enabled=first.isNotBlank() && last.isNotBlank() && birth.isNotBlank()) {
                                Text("Continuer")
                            }
                        }
                        if (signup && contact) {
                            AccountField("Adresse e-mail", email, busy, KeyboardType.Email,next=true) { email = it }
                            AccountField("Téléphone avec indicatif", phone, busy, KeyboardType.Phone) { phone = it.filterNot(Char::isWhitespace) }
                            TextButton({ document = "politique-confidentialite.txt" }) { Text("Politique de confidentialité") }
                            Row {
                                Checkbox(consent, { consent = it }, enabled = !busy)
                                Text("J’accepte la politique de confidentialité.")
                            }
                        }
                        if (signup && contact) NativeTermsNotice(onOpen = { showTerms = true })
                        if (!signup || contact) Button({
                            if (signup) recordNativeTermsContinuation(termsContext)
                            requestCode()
                        }, Modifier.fillMaxWidth().heightIn(min=52.dp), enabled = !busy && email.contains("@") && (!signup || consent)) { Text("Recevoir mon code") }
                    }
                    AccountStep.CODE -> {
                        Text("Saisissez les six chiffres reçus par e-mail.")
                        AccountOtp(code,busy,error!=null) { code=it;error=null }
                        Button({
                            runStep {
                                val field = "email"
                                session.post(if (signup) "signup-otp/verify" else "forgot-password/verify",
                                    JSONObject().put(field, details.getString(field)).put("token", code))
                                code = ""
                                step = AccountStep.PASSWORD
                            }
                        }, Modifier.fillMaxWidth().heightIn(min=52.dp), enabled = !busy && code.length == 6) { Text("Vérifier mon code") }
                        TextButton(::requestCode, enabled = !busy && cooldown == 0) {
                            Text(if (cooldown == 0) "Renvoyer le code" else "Nouvel envoi dans $cooldown s")
                        }
                    }
                    AccountStep.PASSWORD, AccountStep.FINALIZE -> {
                        if (step == AccountStep.PASSWORD) {
                            Text("Au moins six caractères avec une majuscule, un chiffre et un caractère spécial.")
                            AccountField("Mot de passe", password, busy, KeyboardType.Password,next=true) { password = it }
                            AccountField("Confirmation", confirmation, busy, KeyboardType.Password) { confirmation = it }
                        } else Text("Mot de passe enregistré. Finalisez votre profil.")
                        Button({
                            runStep {
                                if (step == AccountStep.PASSWORD) {
                                    val result = session.post("update-user-password", JSONObject().put("password", password))
                                    step = if (signup) AccountStep.FINALIZE else AccountStep.DONE
                                    if (!result.optBoolean("sessionsRevoked", true)) throw AccountFailure(result.optString("warning"))
                                }
                                if (signup) auth.completeRegistration(details, password)
                                password = ""
                                confirmation = ""
                                step = AccountStep.DONE
                            }
                        }, Modifier.fillMaxWidth().heightIn(min=52.dp), enabled = !busy && password.length >= 6 && password == confirmation) {
                            Text(if (signup) "Finaliser mon compte" else "Modifier mon mot de passe")
                        }
                    }
                    AccountStep.DONE -> {
                        Text(if (signup) "Compte créé. Connectez-vous avec votre adresse e-mail." else "Votre mot de passe a été modifié.")
                        Button(exit,Modifier.fillMaxWidth().heightIn(min=52.dp)) { Text("Se connecter") }
                    }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it,Modifier.semantics { liveRegion=LiveRegionMode.Polite },color = MaterialTheme.colorScheme.error) }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun AccountField(label: String, value: String, busy: Boolean, type: KeyboardType = KeyboardType.Text, next: Boolean = false, update: (String) -> Unit) {
    val focus=androidx.compose.ui.platform.LocalFocusManager.current
    OutlinedTextField(value, update, Modifier.fillMaxWidth(), label = { Text(label) }, enabled = !busy,
        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = type,
            imeAction=if(next) androidx.compose.ui.text.input.ImeAction.Next else androidx.compose.ui.text.input.ImeAction.Done),
        keyboardActions=androidx.compose.foundation.text.KeyboardActions(
            onNext={ focus.moveFocus(androidx.compose.ui.focus.FocusDirection.Next) },onDone={ focus.clearFocus() }),
        visualTransformation = if (type == KeyboardType.Password) PasswordVisualTransformation() else VisualTransformation.None)
}

package cm.naxa.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

internal data class PaymentChoice(val method: String = "mtn_momo", val mtn: String = "", val orange: String = "") {
    fun number(key: String) = when(key) {
        "orange_money" -> orange
        "mtn_momo" -> mtn
        else -> ""
    }
    fun valid() = when(method) {
        "mtn_momo" -> Regex("(?:6[78]\\d|65[1-4])\\d{6}").matches(mtn)
        "orange_money" -> Regex("(?:6[94]\\d|65[5-9])\\d{6}").matches(orange)
        "cash" -> true
        else -> false
    }
}

internal suspend fun loadPayment(context: Context, user: String) = withContext(Dispatchers.IO) {
    runCatching {
        val (method,mtn,orange) = SecureTokenStore(context).preference("payment.$user")!!.split('|')
        PaymentChoice(method,mtn,orange).takeIf { it.valid() }
    }.getOrNull() ?: PaymentChoice()
}

@Composable
internal fun ClientPreferences(user: String, page: String, back: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("client_language", Context.MODE_PRIVATE) }
    var en by remember(user) { mutableStateOf(prefs.getBoolean(user, false)) }
    val language = page == "language"
    var saved by remember { mutableStateOf<PaymentChoice?>(null) }
    var choice by remember { mutableStateOf(PaymentChoice()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(user) {
        if (!language) {
            choice = loadPayment(context,user)
            saved = choice
        }
    }
    fun tr(fr:String,eng:String) = if (en) eng else fr
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TextButton(back) { Text(tr("Retour","Back")) }
        AccountHeading(if (language) tr("Langue","Language") else tr("Moyen de paiement","Payment method"),
            if(language) Icons.Rounded.Translate else Icons.Rounded.Payments)
        if (!language && saved == null) {
            LinearProgressIndicator()
            return@Column
        }
        val options = if (language) mapOf("fr" to "Français", "en" to "English")
            else mapOf("mtn_momo" to "MTN MoMo", "orange_money" to "Orange Money", "cash" to tr("Espèces","Cash"))
        options.forEach { (key, label) ->
            val selected = if (language) en == (key == "en") else choice.method == key
            val tone by androidx.compose.animation.animateColorAsState(if(selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface,label="Sélection")
            Surface(shape = RoundedCornerShape(24.dp), color = tone,contentColor=NaxaInk,
                border=androidx.compose.foundation.BorderStroke(if(selected)2.dp else 1.dp,if(selected)NaxaGreen else MaterialTheme.colorScheme.outlineVariant)) {
                Row(Modifier.fillMaxWidth().selectable(selected, !busy, Role.RadioButton) {
                    message = ""
                    if (language) {
                        en = key == "en"
                        prefs.edit().putBoolean(user,en).apply()
                    } else choice = requireNotNull(saved).copy(method = key)
                }.padding(18.dp),verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected, null)
                    Spacer(Modifier.width(14.dp))
                    Text(label,style = MaterialTheme.typography.titleMedium,modifier=Modifier.weight(1f))
                    if(!language) Icon(if(key=="cash") Icons.Rounded.Payments else Icons.Rounded.PhoneAndroid,null)
                }
            }
        }
        if (language) {
            Text(tr("Certains écrans restent en français.","Some screens remain in French."))
        } else {
            if (choice.method != "cash") {
                OutlinedTextField(choice.number(choice.method), {
                    val digits = it.filter(Char::isDigit).removePrefix("237").take(9)
                    choice = if (choice.method == "mtn_momo") choice.copy(mtn = digits) else choice.copy(orange = digits)
                    message = ""
                },enabled = !busy, label = { Text(tr("Numéro payeur","Payer number")) },
                    prefix = { Text("+237 ") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    isError = choice.number(choice.method).length == 9 && !choice.valid())
            }
            Text(tr("Ce choix ne modifie aucune commande en cours.","This choice does not change pending orders."))
            Button(onClick = {
                busy = true
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            SecureTokenStore(context).sealPreference("payment.$user",listOf(choice.method,choice.mtn,choice.orange).joinToString("|"))
                        }
                        saved = choice
                        message = tr("Préférence enregistrée","Preference saved")
                    } catch (e:CancellationException) { throw e }
                    catch (_:Exception) { message = tr("Enregistrement impossible","Could not save") }
                    finally { busy = false }
                }
            },enabled = choice.valid() && !busy, modifier = Modifier.fillMaxWidth().heightIn(min=52.dp)) {
                Text(tr("Enregistrer","Save"))
            }
            Text(message)
        }
    }
}

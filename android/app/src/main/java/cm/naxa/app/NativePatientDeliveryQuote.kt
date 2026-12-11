package cm.naxa.app

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.KeyboardType
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.concurrent.TimeUnit

internal data class NativePatientDeliveryQuote(val id: String, val fee: Long, val expiresAt: Instant)

internal data class NativeDeliveryAddress(
    val city: String = "",
    val district: String = "",
    val street: String = "",
    val phone: String = "",
    val landmark: String = ""
) {
    val complete: Boolean
        get() = city.isNotBlank() && district.isNotBlank() && street.isNotBlank() && phone.count(Char::isDigit) >= 6

    fun asJson(): JSONObject = JSONObject()
        .put("ville", city.trim()).put("quartier", district.trim()).put("rue", street.trim())
        .put("telephone", phone.trim()).put("repere", landmark.trim())
}

internal class NativePatientDeliveryQuoteRepository(private val auth: AuthRepository) {
    private val http = OkHttpClient.Builder()
        .callTimeout(20, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .build()

    suspend fun submit(
        pharmacyId: String,
        quoteId: String,
        lines: List<NativeCartLine>,
        address: NativeDeliveryAddress
    ): String = deliveryRequest(pharmacyId, quoteId, lines, address)
        ?: throw IOException("La référence de commande n’a pas été reçue.")

    suspend fun recover(pharmacyId: String, quoteId: String): String? = deliveryRequest(pharmacyId, quoteId)

    private suspend fun deliveryRequest(
        pharmacyId: String,
        quoteId: String,
        lines: List<NativeCartLine>? = null,
        address: NativeDeliveryAddress? = null
    ): String? = withContext(Dispatchers.IO) {
        val url = BuildConfig.SUPABASE_URL.trimEnd('/').toHttpUrl().newBuilder()
            .addPathSegments("rest/v1/rpc/naxa_patient_delivery_once").build()
        check(url.isHttps)
        val payload = JSONObject().put("p_pharmacie", pharmacyId).put("p_devis", quoteId)
        if (lines != null && address != null) {
            val items = JSONArray()
            lines.forEach { line ->
                items.put(JSONObject().put("produit_id", line.productId).put("quantite", line.quantity))
            }
            payload.put("p_items", items).put("p_adresse", address.asJson())
        }
        val request = Request.Builder().url(url)
            .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
            .header("Authorization", "Bearer ${auth.currentAccessToken()}")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Le statut de la demande n’a pas pu être confirmé.")
            val json = JSONObject(response.body?.string().orEmpty())
            if (json.has("id") && json.isNull("id")) return@withContext null
            json.optString("id").takeIf(::isNaxaUuid)
                ?: throw IOException("La référence de commande n’a pas été reçue.")
        }
    }

    suspend fun calculate(pharmacyId: String, position: NaxaCoordinates): NativePatientDeliveryQuote =
        withContext(Dispatchers.IO) {
            val url = BuildConfig.NAXA_BASE_URL.trimEnd('/').toHttpUrl().newBuilder()
                .addPathSegments("api/livraison/devis")
                .build()
            val replayEmulator = BuildConfig.DEBUG && url.host == "10.0.2.2" && url.port == 3000
            check(url.isHttps || replayEmulator)
            val body = JSONObject()
                .put("pharmacieId", pharmacyId)
                .put("latitude", position.latitude)
                .put("longitude", position.longitude)
                .toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder().url(url)
                .header("Authorization", "Bearer ${auth.currentAccessToken()}")
                .post(body).build()
            http.newCall(request).execute().use { response ->
                val json = response.body?.string()?.let { runCatching { JSONObject(it) }.getOrNull() }
                if (!response.isSuccessful || json?.optBoolean("ok") != true) {
                    val message = when (response.code) {
                        401 -> "Reconnectez-vous pour calculer les frais de livraison."
                        403 -> "Vérifiez votre compte client pour calculer les frais de livraison."
                        409, 422 -> "Cette pharmacie ne peut pas livrer à cette position."
                        else -> "Le devis est momentanément indisponible. Réessayez dans un instant."
                    }
                    throw IOException(message)
                }
                val id = json.optString("quoteId")
                val fee = json.optLong("frais", -1)
                val expiresAt = try {
                    Instant.parse(json.optString("expireLe"))
                } catch (_: DateTimeParseException) {
                    throw IOException("Le devis reçu est invalide.")
                }
                if (!isNaxaUuid(id) || fee < 0 || !expiresAt.isAfter(Instant.now())) {
                    throw IOException("Le devis reçu est invalide ou expiré.")
                }
                NativePatientDeliveryQuote(id, fee, expiresAt)
            }
        }
}

@Composable
internal fun NativePatientDeliveryQuoteDialog(
    pharmacyId: String,
    pharmacyName: String,
    quotes: NativePatientDeliveryQuoteRepository,
    pharmacies: PharmacyRepository,
    onSubmit: (NativePatientDeliveryQuote, NativeDeliveryAddress) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val permissions = remember {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var quote by remember { mutableStateOf<NativePatientDeliveryQuote?>(null) }
    var address by remember { mutableStateOf(NativeDeliveryAddress()) }

    fun calculate() {
        if (busy) return
        busy = true
        quote = null
        status = null
        scope.launch {
            try {
                val position = withTimeout(15_000L) { pharmacies.currentLocation() }
                quote = quotes.calculate(pharmacyId, position)
            } catch (_: TimeoutCancellationException) {
                status = "Position GPS indisponible. Activez la localisation et réessayez."
            } catch (error: CancellationException) {
                throw error
            } catch (error: IOException) {
                status = error.message?.takeIf { it.startsWith("Le devis") || it.startsWith("Cette pharmacie") ||
                    it.startsWith("Reconnectez-vous") || it.startsWith("Vérifiez votre compte") }
                    ?: "Calcul impossible. Vérifiez le GPS et votre connexion, puis réessayez."
            } catch (_: Exception) {
                status = "Calcul impossible. Réessayez dans un instant."
            } finally {
                busy = false
            }
        }
    }

    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) calculate()
        else status = "Autorisez la localisation pour calculer les frais de livraison."
    }

    LaunchedEffect(quote) {
        val current = quote ?: return@LaunchedEffect
        delay((current.expiresAt.toEpochMilli() - System.currentTimeMillis()).coerceAtLeast(0))
        quote = null
        status = "Le devis a expiré. Demandez un nouveau calcul."
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Livraison · $pharmacyName") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val current = quote
                if (current == null) {
                    Text("Calculez les frais depuis votre position actuelle.")
                    if (busy) Text("Calcul de l’itinéraire…")
                } else {
                    Text("Frais de livraison : ${nativeCartMoney(current.fee)}", style = MaterialTheme.typography.titleMedium)
                    Text("Saisissez l’adresse correspondant à la position utilisée pour le devis. Le paiement se choisit après confirmation par la pharmacie.")
                    OutlinedTextField(address.city, { address = address.copy(city = it.take(80)) }, label = { Text("Ville") }, singleLine = true)
                    OutlinedTextField(address.district, { address = address.copy(district = it.take(80)) }, label = { Text("Quartier") }, singleLine = true)
                    OutlinedTextField(address.street, { address = address.copy(street = it.take(200)) }, label = { Text("Rue et adresse") }, singleLine = true)
                    OutlinedTextField(address.phone, { address = address.copy(phone = it.take(30)) }, label = { Text("Téléphone joignable") },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                    OutlinedTextField(address.landmark, { address = address.copy(landmark = it.take(200)) }, label = { Text("Repère facultatif") }, singleLine = true)
                }
                status?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            val current = quote
            if (current == null) {
                TextButton(enabled = !busy, onClick = {
                    val allowed = permissions.any {
                        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
                    }
                    if (allowed) calculate() else permissionRequest.launch(permissions)
                }) { Text("Calculer avec le GPS") }
            } else {
                TextButton(enabled = address.complete, onClick = {
                    if (current.expiresAt.isAfter(Instant.now())) onSubmit(current, address)
                    else {
                        quote = null
                        status = "Le devis a expiré. Demandez un nouveau calcul."
                    }
                }) { Text("Envoyer la demande") }
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Fermer") } }
    )
}

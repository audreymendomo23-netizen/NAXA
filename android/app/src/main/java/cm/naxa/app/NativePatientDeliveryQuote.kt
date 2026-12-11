package cm.naxa.app

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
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
import org.json.JSONObject
import java.io.IOException
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.concurrent.TimeUnit

internal data class NativePatientDeliveryQuote(val id: String, val fee: Long, val expiresAt: Instant)

internal class NativePatientDeliveryQuoteRepository(private val auth: AuthRepository) {
    private val http = OkHttpClient.Builder()
        .callTimeout(20, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .build()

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
            Column {
                Text("Calculez les frais depuis votre position actuelle.")
                Spacer(Modifier.height(8.dp))
                if (busy) Text("Calcul de l’itinéraire…")
                quote?.let {
                    Text("Frais de livraison : ${nativeCartMoney(it.fee)}", style = MaterialTheme.typography.titleMedium)
                    Text("Devis valable 10 minutes à compter du calcul.")
                }
                status?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && quote == null, onClick = {
                val allowed = permissions.any {
                    ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
                }
                if (allowed) calculate() else permissionRequest.launch(permissions)
            }) { Text("Calculer avec le GPS") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Fermer") } }
    )
}

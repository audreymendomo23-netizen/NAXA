package cm.naxa.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

@Serializable
internal data class NativeReservationDraft(
    val id: String,
    val pharmacyId: String,
    val lines: List<NativeCartLine>
)

internal data class NativeReservationReceipt(val id: String)

internal class NativePatientReservationRepository(private val auth: AuthRepository) {
    private val client = OkHttpClient.Builder()
        .callTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()

    suspend fun reserve(draft: NativeReservationDraft): NativeReservationReceipt {
        val token = auth.currentAccessToken()
        return withContext(Dispatchers.IO) {
            val body = JSONObject()
                .put("p_request_id", draft.id)
                .put("p_pharmacie", draft.pharmacyId)
                .put("p_items", JSONArray().apply {
                    draft.lines.forEach { line ->
                        put(JSONObject().put("produit_id", line.productId).put("quantite", line.quantity))
                    }
                })
            val request = Request.Builder()
                .url("${BuildConfig.SUPABASE_URL.trimEnd('/')}/rest/v1/rpc/naxa_patient_reserve_once")
                .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
                .header("Authorization", "Bearer $token")
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val error = runCatching { JSONObject(raw) }.getOrNull()
                    if (response.code == 400 && error != null && error.optString("code") == "P0001" && error.optString("message")?.contains("Stock insuffisant", true) == true) {
                        throw NativeReservationStockUnavailable()
                    }
                    throw IOException("La réservation n’a pas pu être confirmée. Reprenez la même demande.")
                }
                val id = runCatching { JSONObject(raw).optString("id") }.getOrNull()?.takeIf(::isNaxaUuid)
                    ?: throw IOException("Référence non reçue. Reprenez la même demande.")
                NativeReservationReceipt(id)
            }
        }
    }
}

internal class NativeReservationStockUnavailable : IOException("Les disponibilités ont changé.")

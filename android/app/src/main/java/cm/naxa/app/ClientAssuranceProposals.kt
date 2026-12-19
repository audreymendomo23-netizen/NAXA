package cm.naxa.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

internal data class ClientAssuranceProposal(
    val id: String, val status: String, val insurerAmount: Long, val clientAmount: Long, val reason: String
)

internal class ClientAssuranceProposals(
    private val token: () -> String?,
    private val baseUrl: String = BuildConfig.SUPABASE_URL,
    private val anonKey: String = BuildConfig.SUPABASE_ANON_KEY,
    private val http: OkHttpClient = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build()
) {
    suspend fun read(owner: String, reservation: String): List<ClientAssuranceProposal> = withContext(Dispatchers.IO) {
        require(isNaxaUuid(owner) && isNaxaUuid(reservation))
        val url = url("assurance_montant_propositions")
            .addQueryParameter("select", "id,client_id,reservation_id,statut,montant_assureur_fcfa,montant_client_fcfa,motif")
            .addQueryParameter("client_id", "eq.$owner").addQueryParameter("reservation_id", "eq.$reservation")
            .addQueryParameter("order", "version.desc").addQueryParameter("limit", "30").build()
        http.newCall(request().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Propositions indisponibles.")
            parseClientAssuranceProposals(JSONArray(response.body?.string().orEmpty()), owner, reservation)
        }
    }

    suspend fun decide(id: String, accept: Boolean) = withContext(Dispatchers.IO) {
        require(isNaxaUuid(id))
        val payload = JSONObject().put("p_proposition", id).put("p_accepter", accept)
        http.newCall(request().url(url("rpc/assurance_repondre_proposition_montant").build())
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("La décision n’a pas pu être enregistrée.")
        }
    }

    private fun url(path: String) = baseUrl.trimEnd('/').toHttpUrl().newBuilder().addPathSegments("rest/v1/$path")
    private fun request(): Request.Builder {
        val access = token()?.takeIf { it.isNotBlank() } ?: throw IOException("Reconnectez-vous pour consulter votre assurance.")
        if (anonKey.isBlank()) throw IOException("Propositions indisponibles.")
        return Request.Builder().header("apikey", anonKey).header("Authorization", "Bearer $access")
            .header("Accept", "application/json").header("Cache-Control", "no-store")
    }
}

internal fun parseClientAssuranceProposals(rows: JSONArray, owner: String, reservation: String): List<ClientAssuranceProposal> =
    buildList {
        for (index in 0 until rows.length()) {
            val row = rows.optJSONObject(index) ?: continue
            val id = row.optString("id")
            val state = row.optString("statut")
            if (!isNaxaUuid(id) || row.optString("client_id") != owner || row.optString("reservation_id") != reservation ||
                state !in setOf("proposee", "acceptee", "refusee", "remplacee")) continue
            val insurer = row.optLong("montant_assureur_fcfa", -1)
            val client = row.optLong("montant_client_fcfa", -1)
            if (insurer < 0 || client < 0 || any { it.id == id }) continue
            add(ClientAssuranceProposal(id, state, insurer, client, row.optString("motif")))
        }
    }

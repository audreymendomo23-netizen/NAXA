package cm.naxa.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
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

internal val publicMarketUniverses = listOf(Market.PARA, Market.BABY, Market.EXAMS, Market.HOME)
internal fun Market.publicUniverseSlug(): String = when (this) {
    Market.PARA, Market.BABY -> slug
    Market.EXAMS -> "examens"
    Market.HOME -> "prestations"
    else -> error("Univers non public")
}

// Legacy catalog has different owner fields. Never invent an owner or enable checkout
// on a fallback whose transactional contract has not been qualified.
internal fun legacyPublicCatalog(rows: List<JSONObject>, market: Market): List<JSONObject> =
    rows.mapNotNull { source ->
        val pharmacy = source.optString("pharmacie_id").takeIf(::isNaxaUuid)
        // The legacy RPC joins partner_products to a partner for every row, including
        // products additionally linked to a pharmacy. Preserve both returned IDs.
        val partner = source.optString("partner_id").takeIf(::isNaxaUuid) ?: return@mapNotNull null
        if (market == Market.BABY && pharmacy == null) return@mapNotNull null
        val row = JSONObject(source.toString())
            .put("owner_type", if (pharmacy != null) "pharmacie" else "parapharmacie")
            .put("owner_id", pharmacy ?: partner)
            .put("native_read_only", true)
        row.takeIf { it.eligible(market) }
    }

// Public, anonymous, read-only access. No user token, personal records or mutation methods.
internal class NativePublicUniversesRepository {
    private val http = OkHttpClient.Builder().callTimeout(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false).build()
    private suspend fun read(builder: Request.Builder): List<JSONObject> = withContext(Dispatchers.IO) {
        require(BuildConfig.SUPABASE_URL.startsWith("https://") && BuildConfig.SUPABASE_ANON_KEY.isNotBlank())
        val request = builder.header("apikey", BuildConfig.SUPABASE_ANON_KEY).build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Catalogue indisponible.")
            JSONArray(response.body?.string().orEmpty()).marketRecords()
        }
    }
    private suspend fun rpc(name: String, body: JSONObject = JSONObject()): List<JSONObject> {
        val url = BuildConfig.SUPABASE_URL.trimEnd('/').toHttpUrl().newBuilder()
            .addPathSegments("rest/v1/rpc").addPathSegment(name).build()
        return read(Request.Builder().url(url).post(body.toString().toRequestBody("application/json".toMediaType())))
    }
    private suspend fun table(name: String, columns: String): List<JSONObject> {
        val url = BuildConfig.SUPABASE_URL.trimEnd('/').toHttpUrl().newBuilder()
            .addPathSegments("rest/v1").addPathSegment(name)
            .addQueryParameter("select", columns).addQueryParameter("status", "eq.active")
            .addQueryParameter("limit", "100").build()
        return read(Request.Builder().url(url))
    }
    suspend fun browse(market: Market): List<JSONObject> {
        require(market in publicMarketUniverses)
        val enabled = rpc("get_universe_public_status").singleOrNull { it.optString("slug") == market.publicUniverseSlug() }
        if (enabled?.opt("enabled") != true) throw ClosedMarket()
        return when (market) {
            Market.PARA, Market.BABY -> legacyPublicCatalog(rpc("get_universe_catalog", JSONObject().put("p_universe_slug", market.slug)), market)
            Market.HOME -> rpc("get_home_service_catalog")
            Market.EXAMS -> {
                val centers = table("exam_centers", "id,display_name,city,address_label").associateBy { it.getString("id") }
                listOf("exam_services", "exam_packs").flatMap { name ->
                    table(name, "id,center_id,name,description,price_fcfa").mapNotNull { row ->
                        val center = centers[row.optString("center_id")] ?: return@mapNotNull null
                        row.put("partner_name", center.optString("display_name")).put("city", center.optString("city"))
                    }
                }
            }
            else -> error("Univers non public")
        }
    }
}

@Composable
internal fun NativePublicUniversePage(market: Market?, back: () -> Unit, signIn: () -> Unit) {
    BackHandler { back() }
    val repo = remember { NativePublicUniversesRepository() }
    var query by rememberSaveable(market) { mutableStateOf("") }
    var reload by remember { mutableIntStateOf(0) }
    var rows by remember(market, reload) { mutableStateOf<List<JSONObject>?>(null) }
    var unavailable by remember(market, reload) { mutableStateOf(false) }
    var closed by remember(market, reload) { mutableStateOf(false) }
    LaunchedEffect(market, reload) {
        if (market != null) {
            try { rows = repo.browse(market) }
            catch (e: CancellationException) { throw e }
            catch (_: ClosedMarket) { closed = true }
            catch (_: Exception) { unavailable = true }
        }
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Retour") }
            Text(market?.label ?: "Dispositifs connectés", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        }
        if (market == null) {
            CareHero(R.drawable.naxa_record, "Suivi de santé connecté", "NAXA+")
            Text("Retrouvez votre suivi et associez vos appareils depuis votre espace personnel.")
            Button(signIn, Modifier.fillMaxWidth()) { Text("Se connecter") }
        } else {
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Rechercher") }, singleLine = true)
            if (closed) Text("Cet univers est temporairement indisponible.")
            else if (unavailable) OutlinedButton(onClick = { reload++ }) { Text("Réessayer") }
            else if (rows == null) CircularProgressIndicator()
            else {
                val visible = rows.orEmpty().filter { row ->
                    listOf("name", "category", "partner_name", "city").joinToString(" ") { row.optString(it) }.contains(query.trim(), true)
                }
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (visible.isEmpty()) item { Text("Aucune offre disponible actuellement.") }
                    items(visible) { row ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(row.optString("name"), style = MaterialTheme.typography.titleMedium)
                                Text(listOf("partner_name", "city").map { row.optString(it) }.filter { it.isNotBlank() }.joinToString(" · "))
                                if (!row.isNull("price_fcfa")) Text(nativeCartMoney(row.optLong("price_fcfa")))
                                if (!row.isNull("description")) Text(row.optString("description"))
                            }
                        }
                    }
                }
            }
            Button(signIn, Modifier.fillMaxWidth()) { Text("Se connecter pour poursuivre") }
        }
    }
}

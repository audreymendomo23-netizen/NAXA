package cm.naxa.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.rounded.*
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
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                CareHero(R.drawable.naxa_record, "Suivi de santé connecté", "NAXA+")
                Text("Retrouvez votre suivi et associez vos appareils depuis votre espace personnel.")
            }
            Button(signIn, Modifier.fillMaxWidth().heightIn(min=52.dp)) { Text("Se connecter") }
        } else {
            val list = rememberLazyListState()
            LaunchedEffect(query, market) { list.scrollToItem(0) }
            val visible = remember(rows,query) {
                rows.orEmpty().filter { row ->
                    listOf("name","category","partner_name","city").joinToString(" ") { row.optString(it) }.contains(query.trim(),true)
                }
            }
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Rechercher") },
                leadingIcon={ Icon(Icons.Rounded.Search,null) }, shape=MaterialTheme.shapes.extraLarge,
                trailingIcon={ if(query.isNotEmpty()) IconButton({query=""}) { Icon(Icons.Rounded.Close,"Effacer la recherche") } },
                singleLine=true)
            LazyColumn(Modifier.weight(1f),state=list,verticalArrangement=Arrangement.spacedBy(10.dp)) {
                if(query.isBlank()) item {
                    val (photo,headline) = when(market) {
                        Market.EXAMS -> R.drawable.naxa_record to "Choisir mon examen"
                        Market.HOME -> R.drawable.naxa_welcome to "Des soins chez vous"
                        Market.BABY -> R.drawable.naxa_cart to "Bébé & Maman"
                        else -> R.drawable.naxa_market to "Parapharmacie"
                    }
                    CareHero(photo,headline,"NAXA+") { list.firstVisibleItemScrollOffset }
                }
                when {
                    closed -> item { CareNotice("Cet univers est temporairement indisponible.") }
                    unavailable -> item {
                        CareNotice("Catalogue indisponible. Vérifiez votre connexion.")
                        OutlinedButton(onClick={reload++}) { Text("Réessayer") }
                    }
                    rows==null -> item { NaxaLoadingRows(Modifier.fillMaxWidth()) }
                    visible.isEmpty() -> item {
                        WorkEmpty(if(query.isBlank()) "Aucune offre disponible actuellement." else "Aucun résultat pour cette recherche.")
                        if(query.isNotBlank()) TextButton({query=""}) { Text("Effacer la recherche") }
                    }
                    else -> items(visible) { row -> PublicOfferSummary(row) }
                }
            }
            Button(signIn, Modifier.fillMaxWidth().heightIn(min=52.dp)) { Text("Se connecter pour poursuivre") }
        }
    }
}

@Composable
internal fun PublicOfferSummary(row: JSONObject) {
    val provider = listOf("partner_name","city").map { row.valueOfField(it) }.filter { it.isNotBlank() }.joinToString(" · ")
    val price = row.valueOfField("price_fcfa").toLongOrNull()?.takeIf { it>=0L }
    Column(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        if(provider.isNotBlank()) Text(provider,style=MaterialTheme.typography.labelLarge,color=NaxaGreen)
        Text(row.valueOfField("name"),style=MaterialTheme.typography.titleLarge)
        row.valueOfField("description").takeIf { it.isNotBlank() }?.let { Text(it,style=MaterialTheme.typography.bodyMedium) }
        if(price!=null) {
            Surface(shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.primaryContainer) {
                Text(nativeCartMoney(price),Modifier.padding(horizontal=12.dp,vertical=6.dp),style=MaterialTheme.typography.titleMedium)
            }
        } else Text("Tarif à confirmer",color=NaxaMuted,style=MaterialTheme.typography.bodyMedium)
    }
    HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
}

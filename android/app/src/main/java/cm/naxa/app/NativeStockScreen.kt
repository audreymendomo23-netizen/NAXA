package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

internal data class NativeStockItem(
    val id: String,
    val name: String,
    val quantity: Int,
    val expiry: LocalDate?,
    val location: String?
)

internal class NativeStockRepository(private val auth: AuthRepository) {
    private val http = OkHttpClient.Builder().callTimeout(24, TimeUnit.SECONDS).build()

    suspend fun page(pharmacyId: String, offset: Int): List<NativeStockItem> = withContext(Dispatchers.IO) {
        require(isNaxaUuid(pharmacyId) && offset >= 0)
        val accessToken = auth.currentAccessToken()
        val url = BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder()
            .addPathSegments("rest/v1/stocks")
            .addQueryParameter("select", "produit_id,quantite,date_peremption,emplacement,produits(nom)")
            .addQueryParameter("pharmacie_id", "eq.$pharmacyId")
            .addQueryParameter("order", "quantite.asc,produit_id.asc")
            .addQueryParameter("limit", PAGE_SIZE.toString())
            .addQueryParameter("offset", offset.toString())
            .build()
        val request = Request.Builder().url(url)
            .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
            .header("Authorization", "Bearer $accessToken")
            .header("Accept", "application/json")
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                if (response.code == 401 || response.code == 403) {
                    throw IOException("Cette session ne peut pas consulter le stock de l’officine.")
                }
                throw IOException("Le stock est momentanément indisponible.")
            }
            val rows = JSONArray(response.body?.string().orEmpty())
            buildList {
                for (index in 0 until rows.length()) {
                    val row = rows.getJSONObject(index)
                    val itemId = row.getString("produit_id")
                    val expiry = if (row.isNull("date_peremption")) null else {
                        runCatching { LocalDate.parse(row.getString("date_peremption")) }.getOrNull()
                    }
                    add(
                        NativeStockItem(
                            id = itemId,
                            name = row.optJSONObject("produits")?.optString("nom")?.takeIf(String::isNotBlank)
                                ?: "Article sans libellé",
                            quantity = row.getInt("quantite"),
                            expiry = expiry,
                            location = if (row.isNull("emplacement")) null else row.optString("emplacement")
                        )
                    )
                }
            }
        }
    }

    companion object { const val PAGE_SIZE = 40 }
}

@Composable
internal fun NativeStockScreen(repository: NativeStockRepository, pharmacyId: String) {
    var page by rememberSaveable(pharmacyId) { mutableIntStateOf(0) }
    var query by rememberSaveable(pharmacyId) { mutableStateOf("") }
    var selectedId by rememberSaveable(pharmacyId) { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var rows by remember { mutableStateOf<List<NativeStockItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(repository, pharmacyId, page, retry) {
        loading = true
        rows = emptyList()
        error = null
        try {
            rows = repository.page(pharmacyId, page * NativeStockRepository.PAGE_SIZE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Le stock est indisponible."
        } finally {
            loading = false
        }
    }

    val filtered = rows.filter { it.name.contains(query.trim(), ignoreCase = true) }
    val selected = filtered.firstOrNull { it.id == selectedId }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val expanded = maxWidth >= 650.dp
        Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text("Stock de l’officine", style = MaterialTheme.typography.headlineSmall)
                    OutlinedTextField(
                        value = query, onValueChange = { query = it },
                        label = { Text("Filtrer cette page") },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
                if (loading) item { NaxaLoadingRows(Modifier.fillMaxWidth()) }
                error?.let { message ->
                    item {
                        Text(message, color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = { retry++ }) { Text("Réessayer") }
                    }
                }
                if (!loading && error == null && filtered.isEmpty()) item { Text("Aucun article sur cette page.") }
                items(filtered, key = { it.id }) { item ->
                    Card(
                        onClick = { selectedId = if (selectedId == item.id) null else item.id },
                        colors = CardDefaults.cardColors(containerColor = NaxaCard),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        StockItemDetails(item, showDetails = !expanded && selectedId == item.id)
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { page--; selectedId = null }, enabled = page > 0 && !loading) {
                            Text("Précédente")
                        }
                        TextButton(
                            onClick = { page++; selectedId = null },
                            enabled = rows.size == NativeStockRepository.PAGE_SIZE && !loading
                        ) { Text("Suivante") }
                    }
                }
            }
            if (expanded) {
                Surface(Modifier.weight(.75f), color = NaxaCard, shape = MaterialTheme.shapes.large) {
                    if (selected != null) StockItemDetails(selected, showDetails = true)
                    else Text("Sélectionnez un article pour consulter sa date et son emplacement.", Modifier.padding(16.dp))
                }
            }
        }
    }
}

@Composable
private fun StockItemDetails(item: NativeStockItem, showDetails: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val today = LocalDate.now(ZoneId.of("Africa/Douala"))
    val expired = item.expiry?.isBefore(today) == true
    val status = when {
        expired -> "Date dépassée"
        item.quantity <= 0 -> "Rupture"
        item.quantity <= 5 -> "Stock faible"
        else -> "Disponible"
    }
    val indicator = when {
        expired || item.quantity <= 0 -> NaxaCoral
        item.quantity <= 5 -> scheme.tertiary
        else -> scheme.primary
    }
    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(item.name, style = MaterialTheme.typography.titleMedium)
        Text("$status · ${item.quantity} en stock", style = MaterialTheme.typography.bodyMedium)
        LinearProgressIndicator(
            progress = { if (expired) 1f else (item.quantity / 10f).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(), color = indicator
        )
        if (showDetails) {
            Text(item.expiry?.let { "Péremption · $it" } ?: "Péremption non renseignée")
            Text(item.location?.takeIf(String::isNotBlank)?.let { "Emplacement · $it" } ?: "Emplacement non renseigné")
        }
    }
}

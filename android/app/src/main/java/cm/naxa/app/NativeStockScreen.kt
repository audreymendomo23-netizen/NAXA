package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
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

internal class NativeStockRepository(internal val auth: AuthRepository) {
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
    var importOpen by remember(pharmacyId) { mutableStateOf(false) }
    if(importOpen){
        androidx.activity.compose.BackHandler { importOpen=false }
        NativeStockImport(repository.auth,pharmacyId,onBack={importOpen=false;retry++},onImported={retry++})
        return
    }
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

    val today = LocalDate.now(ZoneId.of("Africa/Douala"))
    var status by rememberSaveable(page,pharmacyId) { mutableStateOf<String?>(null) }
    val labels=rows.map { it.stockLabel(today) }
    val active=status?.takeIf { it in labels }
    val filtered = rows.filter { (active==null || it.stockLabel(today)==active) && it.name.contains(query.trim(), ignoreCase = true) }
    val selected = filtered.firstOrNull { it.id == selectedId }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val expanded = maxWidth >= 650.dp
        Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { WorkHeadline("Stock de l’officine","Page "+(page+1)) }
                        FilledTonalIconButton({ retry++ },enabled=!loading) { Icon(Icons.Rounded.Refresh,"Actualiser") }
                    }
                    OutlinedButton({importOpen=true},modifier=Modifier.fillMaxWidth()){Text("Importer un fichier de stock")}
                    WorkStockOverview(labels,active) { status=it; selectedId=null }
                    OutlinedTextField(
                        value = query, onValueChange = { query = it },
                        label = { Text("Filtrer cette page") },
                        leadingIcon = { Icon(Icons.Rounded.Search,null) },
                        trailingIcon = { if(query.isNotEmpty()) IconButton({query=""}) { Icon(Icons.Rounded.Close,"Effacer") } },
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
                if (!loading && error == null && filtered.isEmpty()) item { WorkEmpty("Aucun article sur cette page.") }
                items(filtered, key = { it.id }) { item ->
                    Card(
                        onClick = { selectedId = if (selectedId == item.id) null else item.id },
                        colors = CardDefaults.cardColors(containerColor = if(selectedId==item.id) MaterialTheme.colorScheme.primaryContainer else NaxaBackground),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        StockItemDetails(item, showDetails = !expanded && selectedId == item.id)
                    }
                    HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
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
                    if (selected != null) Column(Modifier.verticalScroll(rememberScrollState())) { StockItemDetails(selected, showDetails = true) }
                    else Text("Sélectionnez un article pour consulter sa date et son emplacement.", Modifier.padding(16.dp))
                }
            }
        }
    }
}

@Composable
private fun StockItemDetails(item: NativeStockItem, showDetails: Boolean) {
    val status=item.stockLabel(LocalDate.now(ZoneId.of("Africa/Douala")))
    val symbol=when(status) {
        "Rupture","Date dépassée" -> Icons.Rounded.Warning
        "Stock faible" -> Icons.Rounded.Inventory2
        else -> Icons.Rounded.CheckCircle
    }
    val tint=when(status) {
        "Rupture","Date dépassée" -> MaterialTheme.colorScheme.error
        "Stock faible" -> NaxaStockAmber
        else -> NaxaGreen
    }
    Column(Modifier.fillMaxWidth().animateContentSize().padding(12.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            Icon(symbol,null,tint=tint)
            Column(Modifier.weight(1f)) {
                Text(item.name,style=MaterialTheme.typography.titleMedium)
                Text(status,style=MaterialTheme.typography.bodyMedium,color=NaxaMuted)
            }
            Text(item.quantity.toString(),style=MaterialTheme.typography.titleLarge,
                modifier=Modifier.widthIn(max=100.dp))
        }
        if (showDetails) {
            Text("Quantité en stock · "+item.quantity)
            Text(item.expiry?.let { "Péremption · "+workDate(it.toString()) } ?: "Péremption non renseignée")
            Text(item.location?.takeIf(String::isNotBlank)?.let { "Emplacement · $it" } ?: "Emplacement non renseigné")
        }
    }
}

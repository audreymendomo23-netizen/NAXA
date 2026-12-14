package cm.naxa.app

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import kotlinx.coroutines.delay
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
    val location: String?,
    val dosage: String = ""
)
internal data class NativeStockLot(val number: String, val quantity: Int, val expiry: LocalDate?, val location: String?, val blocked: Boolean)
internal fun stockSearchTerms(query: String): List<String> =
    Regex("[\\p{L}\\p{N}]+").findAll(query.take(160)).map { it.value }.take(8).toList()

internal fun stockSearchFilter(query: String): String? {
    val terms = stockSearchTerms(query)
    if (terms.isEmpty()) return null
    return terms.joinToString(",", prefix="(", postfix=")") { word ->
        "or(nom.ilike.*$word*,dosage.ilike.*$word*,reference_catalogue.ilike.*$word*,code_barre.ilike.*$word*)"
    }
}
internal fun priorityStockLot(lots: List<NativeStockLot>, today: LocalDate): NativeStockLot? =
    lots.filter { !it.blocked && it.quantity > 0 && it.expiry != null && !it.expiry.isBefore(today) }
        .minWithOrNull(compareBy<NativeStockLot> { it.expiry }.thenBy { it.number })

internal class NativeStockRepository(internal val auth: AuthRepository) {
    private val http = OkHttpClient.Builder().callTimeout(24, TimeUnit.SECONDS).build()

    suspend fun page(pharmacyId: String, offset: Int, search: String = ""): List<NativeStockItem> = withContext(Dispatchers.IO) {
        require(isNaxaUuid(pharmacyId) && offset >= 0)
        val accessToken = auth.currentAccessToken()
        val filter = stockSearchFilter(search)
        if (search.isNotBlank() && filter == null) return@withContext emptyList()
        val urlBuilder = BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder()
            .addPathSegments("rest/v1/stocks")
            .addQueryParameter("select", if(filter == null)
                "produit_id,quantite,date_peremption,emplacement,produits(nom,dosage)"
                else "produit_id,quantite,date_peremption,emplacement,produits!inner(nom,dosage)")
            .addQueryParameter("pharmacie_id", "eq.$pharmacyId")
            .addQueryParameter("order", "quantite.asc,produit_id.asc")
            .addQueryParameter("limit", PAGE_SIZE.toString())
            .addQueryParameter("offset", offset.toString())
        if (filter != null) urlBuilder.addQueryParameter("produits.and", filter)
        val request = Request.Builder().url(urlBuilder.build())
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
                            location = if (row.isNull("emplacement")) null else row.optString("emplacement"),
                            dosage = row.optJSONObject("produits")?.optString("dosage")?.takeUnless { it == "null" }.orEmpty()
                        )
                    )
                }
            }
        }
    }

    suspend fun lots(pharmacyId: String, productId: String): List<NativeStockLot> = withContext(Dispatchers.IO) {
        require(isNaxaUuid(pharmacyId) && isNaxaUuid(productId))
        val accessToken = auth.currentAccessToken()
        val all = mutableListOf<NativeStockLot>()
        var offset = 0
        do {
            val url = BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder().addPathSegments("rest/v1/stocks_lots")
                .addQueryParameter("select","numero_lot,quantite,date_peremption,emplacement,bloque")
                .addQueryParameter("pharmacie_id","eq.$pharmacyId").addQueryParameter("produit_id","eq.$productId")
                .addQueryParameter("order","date_peremption.asc.nullslast,id.asc")
                .addQueryParameter("limit","100").addQueryParameter("offset",offset.toString()).build()
            val req=Request.Builder().url(url).header("apikey",BuildConfig.SUPABASE_ANON_KEY)
                .header("Authorization","Bearer $accessToken").build()
            val count=http.newCall(req).execute().use { response ->
                if (!response.isSuccessful) throw IOException("Lots indisponibles.")
                val rows=JSONArray(response.body?.string().orEmpty())
                for(i in 0 until rows.length()) {
                    val row=rows.getJSONObject(i)
                    all.add(NativeStockLot(row.optString("numero_lot"),row.getInt("quantite"),
                        runCatching { LocalDate.parse(row.optString("date_peremption")) }.getOrNull(),
                        row.optString("emplacement").takeUnless { it.isBlank() || it=="null" },
                        row.optBoolean("bloque",true)))
                }
                rows.length()
            }
            offset += count
            if (count < 100) break
            if (offset >= 2000) throw IOException("Trop de lots à afficher. Affinez la recherche.")
        } while(true)
        all
    }
    companion object { const val PAGE_SIZE = 40 }
}

@Composable
internal fun NativeStockScreen(repository: NativeStockRepository, pharmacyId: String) {
    var page by rememberSaveable(pharmacyId) { mutableIntStateOf(0) }
    var query by rememberSaveable(pharmacyId) { mutableStateOf("") }
    var globalSearch by rememberSaveable(pharmacyId) { mutableStateOf(false) }
    var voiceNotice by remember(pharmacyId) { mutableStateOf<String?>(null) }
    var selectedId by rememberSaveable(pharmacyId) { mutableStateOf<String?>(null) }
    var status by rememberSaveable(page,pharmacyId) { mutableStateOf<String?>(null) }
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val phrase = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()?.trim()?.take(160).orEmpty()
            if (stockSearchTerms(phrase).isNotEmpty()) {
                globalSearch=true; query=phrase; page=0; selectedId=null; status=null; voiceNotice=null
            } else voiceNotice="Aucun médicament reconnu. Réessayez ou utilisez le clavier."
        }
    }
    var retry by remember { mutableIntStateOf(0) }
    var importOpen by remember(pharmacyId) { mutableStateOf(false) }
    if(importOpen){
        NativeStockImport(repository.auth,pharmacyId,onBack={importOpen=false;retry++},onImported={retry++})
        return
    }
    var rows by remember { mutableStateOf<List<NativeStockItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    val serverQuery = if(globalSearch) query.trim() else ""
    LaunchedEffect(repository, pharmacyId, page, retry, globalSearch, serverQuery) {
        loading = true
        rows = emptyList()
        error = null
        try {
            if (globalSearch && serverQuery.isNotBlank()) delay(300)
            rows = repository.page(pharmacyId, page * NativeStockRepository.PAGE_SIZE, serverQuery)
            if (globalSearch && serverQuery.isNotBlank() && page == 0 && rows.size == 1) selectedId=rows.single().id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Le stock est indisponible."
        } finally {
            loading = false
        }
    }

    val today = LocalDate.now(ZoneId.of("Africa/Douala"))
    val labels=rows.map { it.stockLabel(today) }
    val active=status?.takeIf { it in labels }
    val filtered = rows.filter { (active==null || it.stockLabel(today)==active) && (globalSearch || it.name.contains(query.trim(), ignoreCase = true)) }
    val selected = filtered.firstOrNull { it.id == selectedId }
    var lots by remember(pharmacyId,selectedId) { mutableStateOf<List<NativeStockLot>?>(null) }
    var lotError by remember(pharmacyId,selectedId) { mutableStateOf(false) }
    LaunchedEffect(repository,pharmacyId,selected?.id,retry) {
        lots=null; lotError=false
        val product=selected ?: return@LaunchedEffect
        try { lots=repository.lots(pharmacyId,product.id) }
        catch(e:CancellationException) { throw e }
        catch(_:Exception) { lotError=true }
    }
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
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected=!globalSearch, onClick={globalSearch=false; page=0; selectedId=null; status=null},label={Text("Cette page")})
                        FilterChip(selected=globalSearch, onClick={globalSearch=true; page=0; selectedId=null; status=null},label={Text("Tout le stock")})
                    }
                    voiceNotice?.let { Text(it, color=MaterialTheme.colorScheme.error) }
                    OutlinedTextField(
                        value = query, onValueChange = { query = it.take(160); if(globalSearch){page=0; selectedId=null; status=null} },
                        label = { Text(if(globalSearch) "Rechercher dans tout le stock" else "Filtrer cette page") },
                        leadingIcon = { Icon(Icons.Rounded.Search,null) },
                        trailingIcon = {
                            Row(verticalAlignment=Alignment.CenterVertically) {
                                if(query.isNotEmpty()) IconButton({query="";if(globalSearch){page=0;selectedId=null;status=null}}) { Icon(Icons.Rounded.Close,"Effacer") }
                                IconButton(onClick={
                                    voiceNotice=null
                                    try {
                                        voice.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"fr-FR")
                                            .putExtra(RecognizerIntent.EXTRA_PROMPT,"Quel médicament recherchez-vous ?")
                                            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
                                            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3))
                                    } catch(_:Exception) { voiceNotice="Recherche vocale indisponible sur cet appareil. Utilisez le clavier." }
                                }) { Icon(Icons.Rounded.Mic,"Rechercher vocalement") }
                            }
                        },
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
                if (!loading && error == null && filtered.isEmpty()) item { WorkEmpty(if(globalSearch) "Aucun article correspondant." else "Aucun article sur cette page.") }
                items(filtered, key = { it.id }) { item ->
                    Card(
                        onClick = { selectedId = if (selectedId == item.id) null else item.id },
                        colors = CardDefaults.cardColors(containerColor = if(selectedId==item.id) MaterialTheme.colorScheme.primaryContainer else NaxaBackground),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        StockItemDetails(item, showDetails = globalSearch || (!expanded && selectedId == item.id))
                        if(!expanded && selectedId==item.id) StockLotDetails(lots,lotError,today)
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
                    if (selected != null) Column(Modifier.verticalScroll(rememberScrollState())) { StockItemDetails(selected, showDetails = true); StockLotDetails(lots,lotError,today) }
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
                Text(listOf(item.name,item.dosage).filter(String::isNotBlank).joinToString(" "),style=MaterialTheme.typography.titleMedium)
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

@Composable
private fun StockLotDetails(lots: List<NativeStockLot>?, error: Boolean, today: LocalDate) {
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement=Arrangement.spacedBy(6.dp)) {
        Text("Emplacements par lot",style=MaterialTheme.typography.titleMedium)
        when {
            error -> Text("Emplacements par lot indisponibles.",color=MaterialTheme.colorScheme.error)
            lots==null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            lots.isEmpty() -> Text("Aucun lot renseigné.")
            else -> {
                priorityStockLot(lots,today)?.let { lot ->
                    Text("À prélever en priorité · "+lot.number+" · "+(lot.location ?: "Emplacement non renseigné"),
                        color=MaterialTheme.colorScheme.primary)
                }
                lots.forEach { lot ->
                    Text(lot.number+" · "+lot.quantity+" unités · "+(lot.location ?: "Emplacement non renseigné"))
                    Text(listOfNotNull(lot.expiry?.let { "Péremption : "+workDate(it.toString()) },
                        if(lot.blocked) "Bloqué" else if(lot.expiry?.isBefore(today)==true) "Périmé" else null).joinToString(" · "),
                        style=MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

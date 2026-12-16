package cm.naxa.app

import android.content.Context
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.*

/** Retained for the existing external-map URL contract. No WebView is used. */
internal object NativeDeliveryMapUrl {
    fun build(lat: Double, lng: Double): String {
        require(PatientOrderPolicy.validPosition(lat, lng))
        fun coord(v: Double) = String.format(Locale.ROOT, "%.6f", v)
        val bbox = listOf((lng - 0.008).coerceAtLeast(-180.0), (lat - 0.008).coerceAtLeast(-85.0),
            (lng + 0.008).coerceAtMost(180.0), (lat + 0.008).coerceAtMost(85.0)).joinToString(",") { coord(it) }
        require(lat in -84.99..84.99)
        return Uri.Builder().scheme("https").authority("www.openstreetmap.org")
            .path("/export/embed.html").appendQueryParameter("bbox", bbox)
            .appendQueryParameter("layer", "mapnik").appendQueryParameter("marker", "${coord(lat)},${coord(lng)}").build().toString()
    }
    fun allowedPage(uri: Uri): Boolean = uri.scheme == "https" &&
        uri.host == "www.openstreetmap.org" && uri.path == "/export/embed.html"
}


internal data class DeliveryTile(val z: Int, val x: Int, val y: Int, val left: Int, val top: Int)
internal object DeliveryTilePlan {
    fun visible(lat: Double, lng: Double, zoom: Int, viewport: IntSize, tilePixels: Int): List<DeliveryTile> {
        require(PatientOrderPolicy.validPosition(lat, lng) && lat in -84.99..84.99)
        require(zoom in 14..18 && viewport.width > 0 && viewport.height > 0 && tilePixels > 0)
        val n = 1 shl zoom
        val x = (lng + 180.0) / 360.0 * n
        val rad = Math.toRadians(lat)
        val y = (1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0 * n
        val left = x - viewport.width / (2.0 * tilePixels)
        val top = y - viewport.height / (2.0 * tilePixels)
        val right = left + viewport.width.toDouble() / tilePixels
        val bottom = top + viewport.height.toDouble() / tilePixels
        return buildList {
            for (ty in floor(top).toInt() until ceil(bottom).toInt()) {
                if (ty !in 0 until n) continue
                for (tx in floor(left).toInt() until ceil(right).toInt()) {
                    add(DeliveryTile(zoom, Math.floorMod(tx, n), ty,
                        ((tx - left) * tilePixels).roundToInt(), ((ty - top) * tilePixels).roundToInt()))
                }
            }
        }
    }
}

private object DeliveryTileClient {
    @Volatile private var client: OkHttpClient? = null
    private fun http(context: Context): OkHttpClient = client ?: synchronized(this) {
        client ?: OkHttpClient.Builder()
            .cache(Cache(File(context.applicationContext.cacheDir, "delivery-map-http"), 24L * 1024 * 1024))
            .followRedirects(false).followSslRedirects(false)
            .connectTimeout(12, TimeUnit.SECONDS).callTimeout(20, TimeUnit.SECONDS)
            .build().also { client = it }
    }
    fun load(context: Context, tile: DeliveryTile): ImageBitmap {
        val url = "https://tile.openstreetmap.org/${tile.z}/${tile.x}/${tile.y}.png"
        val request = Request.Builder().url(url)
            .header("User-Agent", "NAXA-Android/0.1 (https://naxa.cm; cm.naxa.app)")
            .header("Accept", "image/png").build()
        return http(context).newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("tile_http_${response.code}")
            val body = response.body ?: throw IOException("tile_empty")
            if (body.contentType()?.toString()?.startsWith("image/png") != true) throw IOException("tile_type")
            val source = body.source()
            if (source.request(1024L * 1024 + 1)) throw IOException("tile_too_large")
            val bytes = source.readByteArray()
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: throw IOException("tile_decode")
            if (bitmap.width != 256 || bitmap.height != 256) throw IOException("tile_dimensions")
            bitmap.asImageBitmap()
        }
    }
}

private data class DeliveryMapFrame(val tiles: List<Pair<DeliveryTile, ImageBitmap>>, val failed: Boolean)

/** Native Compose raster map, centered on the actual courier coordinate.
 * Fetch only tiles intersecting the visible viewport, after explicit consent.
 * HTTP caching honors OSM expiry headers; no prefetch or session data in requests. */
@Composable
internal fun NativePatientDeliveryMap(lat: Double, lng: Double, orderId: String) {
    val context = LocalContext.current
    var expanded by remember(orderId) { mutableStateOf(false) }
    var enabled by remember(orderId) { mutableStateOf(false) }
    var zoom by remember(orderId) { mutableIntStateOf(16) }
    var retry by remember(orderId) { mutableIntStateOf(0) }
    var viewport by remember(orderId) { mutableStateOf(IntSize.Zero) }
    val tilePixels = with(LocalDensity.current) { 256.dp.roundToPx() }.coerceAtLeast(1)
    val valid = PatientOrderPolicy.validPosition(lat, lng) && lat in -84.99..84.99
    if (!valid) { Text("Carte indisponible pour cette position."); return }
    Column(Modifier.fillMaxWidth()) {
        if (!enabled) {
            Text("La carte OpenStreetMap nécessite de transmettre la zone de la position du livreur au fournisseur de carte.")
            OutlinedButton(onClick = { enabled = true }) { Text("Afficher la carte dans NAXA") }
        } else {
            val frame by key(lat, lng, zoom, viewport, retry, tilePixels) { produceState<DeliveryMapFrame?>(null) {
                value = null
                if (viewport.width <= 0 || viewport.height <= 0) return@produceState
                try {
                    val tiles = DeliveryTilePlan.visible(lat, lng, zoom, viewport, tilePixels)
                    val images = withContext(Dispatchers.IO) {
                        tiles.map { tile ->
                            ensureActive()
                            tile to DeliveryTileClient.load(context, tile)
                        }
                    }
                    value = DeliveryMapFrame(images, images.isEmpty())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.w("NaxaDeliveryMap", "tile_failure " + (e.message?.takeIf { it.matches(Regex("tile_[a-z0-9_]+")) } ?: e.javaClass.simpleName))
                    value = DeliveryMapFrame(emptyList(), true)
                }
            } }
            val loaded = frame?.let { !it.failed && it.tiles.isNotEmpty() } == true
            val description = if (loaded) "Carte chargée, position du livreur, zoom $zoom" else "Carte non chargée"
            val accent=MaterialTheme.colorScheme.primary
            val paper=MaterialTheme.colorScheme.surfaceVariant
            val halo=remember(orderId) { Animatable(0f) }
            LaunchedEffect(lat,lng,loaded) {
                if (loaded) {
                    halo.snapTo(0f)
                    halo.animateTo(1f,tween(460))
                }
            }
            // Resize only on demand. Animated tile viewport changes would restart the network load on each frame.
            val screenHeight = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp
            val mapHeight = if (expanded) (screenHeight * .66f).coerceIn(360f,620f).dp else 300.dp
            Box(Modifier.fillMaxWidth().height(mapHeight).clip(MaterialTheme.shapes.large)) {
            Canvas(Modifier.fillMaxSize().clipToBounds().onSizeChanged { viewport = it }
                .semantics { contentDescription = description }) {
                drawRect(paper)
                frame?.tiles?.forEach { (tile, bitmap) ->
                    drawImage(bitmap, dstOffset = IntOffset(tile.left, tile.top),
                        dstSize = IntSize(tilePixels, tilePixels))
                }
                if (loaded) {
                    // The map stays centred on the last reported fix. Only the halo animates.
                    drawCircle(accent.copy(alpha=.27f-.12f*halo.value),radius=(15f+15f*halo.value).dp.toPx())
                    drawCircle(Color.White, radius = 13.dp.toPx())
                    drawCircle(accent, radius = 10.dp.toPx())
                    drawCircle(Color.White, radius = 3.dp.toPx())
                }
            }
            if (frame == null) LinearProgressIndicator(Modifier.align(Alignment.Center).fillMaxWidth(.65f))
            if (loaded) Surface(Modifier.align(Alignment.TopStart).padding(10.dp),shape=MaterialTheme.shapes.large,
                color=MaterialTheme.colorScheme.surface.copy(alpha=.94f),shadowElevation=2.dp) {
                Text("Livreur · Dernier signal",Modifier.padding(horizontal=14.dp,vertical=8.dp),style=MaterialTheme.typography.labelLarge)
            }
            Surface(Modifier.align(Alignment.BottomStart),color=MaterialTheme.colorScheme.surface.copy(alpha=.95f),
                shape=MaterialTheme.shapes.medium) {
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.openstreetmap.org/copyright"))) }
                }) { Text("© OpenStreetMap contributors",style=MaterialTheme.typography.labelSmall) }
            }
            }
            if (frame?.failed == true) {
                Text("Carte momentanément indisponible.")
                OutlinedButton(onClick = { retry++ }) { Text("Réessayer") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled = zoom > 14, onClick = { zoom-- }) { Text("Zoom −") }
                OutlinedButton(enabled = zoom < 18, onClick = { zoom++ }) { Text("Zoom +") }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                TextButton(onClick = { expanded = !expanded },modifier=Modifier.weight(1f)) {
                    Text(if(expanded) "Réduire la carte" else "Agrandir la carte")
                }
                TextButton(onClick = { enabled = false; expanded=false },modifier=Modifier.weight(1f)) { Text("Masquer la carte") }
            }
        }
    }
}

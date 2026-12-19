package cm.naxa.app

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

internal fun verifiedPhotoUrl(product: JSONObject, origin: String): String? {
    if (listOf("photo_path","photo_licence","photo_verifiee_le").any {
        product.valueOfField(it).trim().let { s -> s.isEmpty() || s.equals("null",true) }
    }) return null
    val path = product.getString("photo_path")
    if (path.length > 512 || path.split('/').any { it.isBlank() || it == "." || it == ".." } ||
        path.any { it in "\\:%?#" || it.isISOControl() }) return null
    val host = origin.toHttpUrlOrNull()?.takeIf { it.isHttps && it.username.isEmpty() && it.password.isEmpty() } ?: return null
    return host.newBuilder().encodedPath("/storage/v1/object/public/medicaments/")
        .query(null).fragment(null).addPathSegments(path).build().toString()
}

private val pictures by lazy {
    OkHttpClient.Builder().followRedirects(false).callTimeout(12,TimeUnit.SECONDS).build()
}

private suspend fun picture(url: String) = withContext(Dispatchers.IO) {
    pictures.newCall(Request.Builder().url(url).build()).execute().use { response ->
        val body = requireNotNull(response.body)
        require(response.isSuccessful && body.contentType()?.type == "image")
        val limit = 6L * 1024 * 1024
        require(body.contentLength() <= limit && !body.source().request(limit+1))
        val bytes = body.bytes()
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)
        require(options.outWidth > 0 && options.outHeight > 0)
        while (maxOf(options.outWidth,options.outHeight) / options.inSampleSize.coerceAtLeast(1) > 1600)
            options.inSampleSize = options.inSampleSize.coerceAtLeast(1)*2
        options.inJustDecodeBounds = false
        requireNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)).asImageBitmap()
    }
}

@Composable internal fun VerifiedPhoto(product: JSONObject) {
    val url = verifiedPhotoUrl(product, BuildConfig.SUPABASE_URL)
    if (url == null) {
        Text("Photo non disponible", style=MaterialTheme.typography.bodySmall, color=NaxaMuted)
        return
    }
    key(url) {
        var zoom by rememberSaveable { mutableStateOf(false) }
        var retry by remember { mutableIntStateOf(0) }
        var failed by remember { mutableStateOf(false) }
        val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, retry) {
            failed=false
            try { value=picture(url) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { failed=true }
        }
        val image = bitmap
        val height = (LocalConfiguration.current.screenHeightDp * .38f).coerceIn(160f,420f).dp
        when {
            failed -> TextButton(onClick={ retry++ }) { Text("Photo indisponible · Réessayer") }
            image == null -> NaxaLoadingRows(Modifier.fillMaxWidth().height(height))
            else -> {
                androidx.activity.compose.BackHandler(zoom) { zoom=false }
                val motion = android.animation.ValueAnimator.areAnimatorsEnabled()
                val duration = if(motion) 360 else 0
                val photoHeight by animateDpAsState(if(zoom) height*1.8f else height,tween(duration),label="Photo produit")
                val corner by animateDpAsState(if(zoom) 4.dp else 24.dp,tween(duration),label="Cadre produit")
                Surface(onClick={ zoom=!zoom }, shape=RoundedCornerShape(corner),color=NaxaPalette.white) {
                    Image(image,product.valueOfField("nom")+if(zoom)" · Réduire" else " · Agrandir",
                        Modifier.fillMaxWidth().height(photoHeight).padding(corner/2),
                        contentScale=ContentScale.Fit)
                }
            }
        }
    }
}

internal fun currentOffer(stock: JSONObject, pharmacy: String): NativePartnerOffer? {
    val office = stock.optJSONObject("office") ?: return null
    if (office.valueOfField("id") != pharmacy || !isNaxaUuid(pharmacy)) return null
    val name = office.valueOfField("nom").takeIf { it.isNotBlank() } ?: return null
    val quantity = stock.valueOfField("quantite").toIntOrNull()?.takeIf { it > 0 } ?: return null
    val price = stock.valueOfField("prix").toLongOrNull()?.takeIf { it in 1..Int.MAX_VALUE.toLong() } ?: return null
    return NativePartnerOffer(pharmacy,name,quantity.coerceAtMost(NativeCartLimit),price)
}

@Composable internal fun ProductPage(route: ProductRoute, ops: NativeOperations, cart: NativeCartState,
    back: () -> Unit, openCart: () -> Unit, search: (String) -> Unit) {
    var attempt by remember(route) { mutableIntStateOf(0) }
    var product by remember(route,attempt) { mutableStateOf<JSONObject?>(null) }
    var offer by remember(route,attempt) { mutableStateOf<NativePartnerOffer?>(null) }
    var failure by remember(route,attempt) { mutableStateOf(false) }
    var checking by remember(route,attempt) { mutableStateOf(true) }
    LaunchedEffect(route,ops,attempt) {
        try {
            val row=ops.product(route.id)
            require(row.valueOfField("id")==route.id && row.valueOfField("nom").isNotBlank())
            product=row
            route.pharmacy?.let { offer=currentOffer(ops.offer(route.id,it),it) }
        } catch(e:CancellationException) { throw e }
        catch(_:Exception) { failure=true }
        finally { checking=false }
    }
    NaxaReadingPane(Modifier.fillMaxSize().navigationBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement=Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    TextButton(onClick=back) { Text("Retour") }
                    TextButton(onClick=openCart) { Text("Panier · "+cart.lines.sumOf { it.quantity }) }
                }
                product?.let { row ->
                    val name = row.getString("nom")
                    VerifiedPhoto(row)
                    Text(name,style=MaterialTheme.typography.headlineLarge)
                    NativeProductFavorite(ops,row)
                    Text(listOf("dci","forme").map { row.valueOfField(it) }.filter { it.isNotBlank() }.joinToString(" · "))
                    offer?.let { current ->
                        val medicine=NativeMedicine(route.id,name,null,null,null,"disponible",1,
                            current.unitPrice,emptyList(),route.id,listOf(current))
                        NativeProductOfferActions(medicine,cart,openCart,{},false,ops)
                    }
                    if (!checking && !failure && route.pharmacy!=null && offer==null)
                        Text("Aucune offre disponible à un prix vérifié.")
                    ProductFacts(row)
                    row.valueOfField("description").takeIf { it.isNotBlank() }?.let { Text(it) }
                }
                if (checking) NaxaLoadingRows(Modifier.fillMaxWidth())
                else {
                    if (failure) Text(if(product==null)"Fiche indisponible." else "Offre non vérifiée.",color=MaterialTheme.colorScheme.error)
                    TextButton(onClick={attempt++}) { Text(if(failure)"Réessayer" else "Actualiser") }
                }
            }
            product?.let { row ->
                val name = row.getString("nom")
                Button(onClick={ search(name) },modifier=Modifier.fillMaxWidth().padding(horizontal=18.dp,vertical=8.dp).heightIn(min=52.dp)) {
                    Text("Rechercher les pharmacies")
                }
            }
        }
    }
}

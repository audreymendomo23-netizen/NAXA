package cm.naxa.app

import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceError
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.util.Locale

/** Reuses the Web OSM embed in an isolated in-app view. Explicit opt-in is
 * required before sending a courier's position to the external map provider. */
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

@Composable
internal fun NativePatientDeliveryMap(lat: Double, lng: Double, orderId: String) {
    var enabled by remember(orderId) { mutableStateOf(false) }
    var loading by remember(orderId) { mutableStateOf(false) }
    var failed by remember(orderId) { mutableStateOf(false) }
    var retry by remember(orderId) { mutableIntStateOf(0) }
    val url = remember(lat, lng) { runCatching { NativeDeliveryMapUrl.build(lat, lng) }.getOrNull() }
    if (url == null) { Text("Carte indisponible pour cette position."); return }
    Column(Modifier.fillMaxWidth()) {
        if (!enabled) {
            Text("La carte OpenStreetMap nécessite de transmettre la position du livreur au fournisseur de carte.")
            OutlinedButton(onClick = { failed = false; loading = true; enabled = true }) { Text("Afficher la carte dans NAXA") }
        } else {
            AndroidView(factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.loadsImagesAutomatically = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.domStorageEnabled = false
                    settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                            request.isForMainFrame && !NativeDeliveryMapUrl.allowedPage(request.url)
                        override fun onPageFinished(view: WebView, url: String) {
                            loading = false
                        }
                        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                            if (request.isForMainFrame) { failed = true; loading = false }
                            if (request.isForMainFrame || request.url.host?.endsWith(".tile.openstreetmap.org") == true)
                                android.util.Log.w("NaxaDeliveryMap", "resource_error code=${error.errorCode} main=${request.isForMainFrame}")
                        }
                        override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                            if (request.isForMainFrame) { failed = true; loading = false }
                            if (request.isForMainFrame || request.url.host?.endsWith(".tile.openstreetmap.org") == true)
                                android.util.Log.w("NaxaDeliveryMap", "http_error status=${response.statusCode} main=${request.isForMainFrame}")
                        }
                    }
                }
            }, modifier = Modifier.fillMaxWidth().height(260.dp), update = { view ->
                val requestKey = url to retry
                if (view.tag != requestKey) { view.tag = requestKey; failed = false; loading = true; view.loadUrl(url) }
            }, onReset = null, onRelease = { view -> view.stopLoading(); view.destroy() })
            if (loading) Text("Chargement de la carte…")
            if (failed) {
                Text("Carte momentanément indisponible.")
                OutlinedButton(onClick = { retry++ }) { Text("Réessayer") }
            }
            Text("© OpenStreetMap contributors")
            OutlinedButton(onClick = { enabled = false }) { Text("Masquer la carte") }
        }
    }
}

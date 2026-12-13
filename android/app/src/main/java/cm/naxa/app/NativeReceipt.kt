package cm.naxa.app

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Alignment
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.math.BigDecimal

private fun JSONObject.amount(key: String) = get(key).toString().toBigDecimal().also { require(it.signum()>=0) }
private fun BigDecimal.agrees(other: BigDecimal) = subtract(other).abs()<=BigDecimal.ONE

internal fun JSONObject.matchesReceipt(id: String) = runCatching {
    val sale=getJSONObject("sale")
    val lines=getJSONArray("items").marketRecords()
    val payments=getJSONArray("payments").marketRecords()
    require(isNaxaUuid(id) && getJSONObject("reservation").getString("reservation_id")==id)
    require(getString("receipt_type")=="cashier_ticket" && sale.getString("statut")=="payee" && isNaxaUuid(sale.getString("vente_id")))
    require(lines.isNotEmpty() && payments.isNotEmpty())
    val paid=payments.sumOf { it.amount("montant") }
    val gross=sale.amount("total_brut")
    require(lines.sumOf { it.amount("total_ligne") }.agrees(gross) && paid.agrees(sale.amount("total_net")))
    if (!isNull("assurance")) {
        val cover=getJSONObject("assurance")
        val insurer=payments.filter { it.optString("reference").startsWith("ASSURANCE:") }.sumOf { it.amount("montant") }
        val customer=cover.amount("montant_client_fcfa")
        val share=cover.amount("montant_assureur_fcfa")
        require(cover.amount("montant_brut_fcfa").agrees(gross) && share.agrees(insurer) &&
            customer.agrees(paid-insurer) && (share+customer).agrees(cover.amount("montant_brut_fcfa")))
    }
    true
}.getOrDefault(false)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ClientReceipt(api: NativePatientOrderActionsRepository, order: ClientReservationHistory) {
    var show by remember(order.id) { mutableStateOf(false) }
    var data by remember(order.id) { mutableStateOf<JSONObject?>(null) }
    var qr by remember(order.id) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(order.id) { mutableStateOf(false) }
    OutlinedButton(onClick={ show=!show }) { Text(if (show) "Fermer le reçu" else "Consulter le reçu de caisse") }
    if (!show) return
    LaunchedEffect(order.id) {
        failed=false
        data=null
        qr=null
        try {
            val receipt=api.receipt(order.id)
            check(receipt.matchesReceipt(order.id))
            qr=withContext(Dispatchers.Default) {
                val url=BuildConfig.NAXA_BASE_URL.trimEnd('/')+"/reservation/"+order.id+"/recu"
                val matrix=QRCodeWriter().encode(url,BarcodeFormat.QR_CODE,512,512)
                Bitmap.createBitmap(IntArray(512*512) { if (matrix[it%512,it/512]) 0xff000000.toInt() else 0xffffffff.toInt() },
                    512,512,Bitmap.Config.ARGB_8888)
            }
            data=receipt
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { failed=true }
    }
    ModalBottomSheet(onDismissRequest={show=false}) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                Text("Reçu de caisse",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                TextButton({show=false}) { Text("Fermer") }
            }
            if (failed) Text("Aucun reçu vérifiable pour cette réservation.",color=MaterialTheme.colorScheme.error)
            else if (data==null) NaxaLoadingRows(Modifier.fillMaxWidth())
            data?.let { ticket ->
                val sale=ticket.getJSONObject("sale")
                Surface(Modifier.fillMaxWidth().animateContentSize(),color=MaterialTheme.colorScheme.surface) {
                    Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text(order.pharmacy,style=MaterialTheme.typography.titleLarge)
                        Text(sale.optString("total_net")+" FCFA",style=MaterialTheme.typography.headlineLarge,color=NaxaGreen)
                        Text("Total net réglé",style=MaterialTheme.typography.labelLarge)
                        HorizontalDivider()
                        Text("Ticket "+sale.valueOfField("numero_vente")+" · "+sale.valueOfField("paid_at"))
                        ticket.getJSONArray("items").marketRecords().forEach {
                            Text(it.valueOfField("produit_nom")+" "+it.valueOfField("produit_dosage")+" × "+it.optString("quantite")+" · "+it.optString("total_ligne")+" FCFA")
                        }
                        HorizontalDivider()
                        Text("Règlements",style=MaterialTheme.typography.titleMedium)
                        ticket.getJSONArray("payments").marketRecords().forEach { Text(it.optString("mode")+" · "+it.optString("montant")+" FCFA") }
                        ticket.optJSONObject("assurance")?.let { Text(it.valueOfField("assureur_nom")+" · "+it.optString("montant_assureur_fcfa")+" FCFA") }
                        qr?.let { Image(it.asImageBitmap(),"Code du reçu",Modifier.align(Alignment.CenterHorizontally).size(212.dp)) }
                        Text("Code · "+(order.id.takeLast(8).toLong(16)%1000000).toString().padStart(6,'0'))
                    }
                }
            }
        }
    }
}

@Composable
internal fun ProductInformation(ops: NativeOperations, id: String) {
    var row by remember(id) { mutableStateOf<JSONObject?>(null) }
    var failed by remember(id) { mutableStateOf(false) }
    var attempt by remember(id) { mutableIntStateOf(0) }
    LaunchedEffect(id,attempt) {
        failed=false
        try { row=ops.product(id) }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { failed=true }
    }
    if (failed) TextButton(onClick={ attempt++ }) { Text("Fiche indisponible · Réessayer") }
    else if (row == null) NaxaLoadingRows(Modifier.fillMaxWidth())
    row?.let { product ->
        VerifiedPhoto(product)
        ProductFacts(product)
    }
}

@Composable
internal fun ProductFacts(product: JSONObject) {
        if (product.optBoolean("sur_ordonnance")) Text("Ordonnance requise",color=NaxaGreen)
        mapOf("dosage" to "Dosage","fabricant" to "Fabricant","indications" to "Indications",
            "precautions" to "Précautions","source_fiche" to "Source","fiche_maj" to "Mise à jour").forEach { (key,label) ->
            val value=product.valueOfField(key)
            if (value.isNotBlank()) {
                Text(label,style=MaterialTheme.typography.labelLarge)
                Text(value)
            }
        }
}

@Composable
internal fun OfferDetails(ops: NativeOperations, medicine: NativeMedicine, offer: NativePartnerOffer, block: (Boolean) -> Unit) {
    val product=medicine.localProductId ?: return
    var show by remember(product,offer.pharmacyId) { mutableStateOf(false) }
    var stock by remember(product,offer.pharmacyId) { mutableStateOf<JSONObject?>(null) }
    var failed by remember(product,offer.pharmacyId) { mutableStateOf(false) }
    TextButton(onClick={ if (!show) block(true); show=!show }) { Text(if (show) "Fermer l’offre" else "Vérifier cette offre") }
    if (show) {
        LaunchedEffect(product,offer.pharmacyId) {
            failed=false
            stock=null
            block(true)
            try {
                val latest=ops.offer(product,offer.pharmacyId)
                stock=latest
                val now=currentOffer(latest,offer.pharmacyId)
                block(now==null || now.unitPrice!=offer.unitPrice || now.maxQuantity<offer.maxQuantity)
            }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { failed=true }
        }
        if (failed) Text("Offre non vérifiée. Actualisez la recherche.")
        else if (stock==null) NaxaLoadingRows(Modifier.fillMaxWidth())
        stock?.let { article ->
            val office=article.getJSONObject("office")
            Text(office.valueOfField("quartier")+" · "+office.valueOfField("adresse"))
            Text("Quantité disponible · "+article.optInt("quantite"))
            article.valueOfField("prix").toLongOrNull()?.takeIf { it > 0 }?.let { Text("Prix en cours · $it FCFA") }
            if (currentOffer(article,offer.pharmacyId)?.let { it.unitPrice==offer.unitPrice && it.maxQuantity>=offer.maxQuantity } != true)
                Text("Offre modifiée. Relancez la recherche avant de commander.",color=MaterialTheme.colorScheme.error)
        }
    }
}

package cm.naxa.app

import android.content.Context
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import okhttp3.Request
import org.json.JSONObject
import java.io.OutputStream
import java.text.NumberFormat
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class PromoterReceipt(val id:String, val number:String, val amount:String,
    val fields:List<Pair<String,String>>)

internal fun receiptAccess(p:NaxaProfile) = p.ageVerified && p.role=="promoteur" &&
    p.activeWorkspace=="pharmacy" && p.effectiveRole=="promoteur" && isNaxaUuid(p.userId)

private fun JSONObject.receiptText(field:String, required:Boolean=true):String {
    val text = (opt(field) as? String)?.trim().orEmpty()
    require((!required || text.isNotEmpty()) && text.length<=256 && text.none(Char::isISOControl))
    return text
}

internal fun parsePromoterReceipts(owner:String, data:JSONObject):List<PromoterReceipt> {
    require(isNaxaUuid(owner) && data.getString("promoteur_id")==owner)
    val name = data.receiptText("nom")
    val names = data.getJSONArray("pharmacies")
    val offices = List(names.length()) { (names.get(it) as String).trim().also { label ->
        require(label.length in 1..256 && label.none(Char::isISOControl))
    }}.distinct()
    val date = DateTimeFormatter.ofPattern("dd MMMM yyyy",Locale.FRENCH)
    val timestamp = DateTimeFormatter.ofPattern("dd MMMM yyyy, HH:mm",Locale.FRENCH).withZone(ZoneId.of("Africa/Douala"))
    val channels = mapOf("especes" to "Espèces","orange_money" to "Orange Money",
        "mtn_momo" to "MTN Mobile Money","virement" to "Virement bancaire",
        "depot_bancaire" to "Dépôt bancaire","autre" to "Autre")
    val rows = data.getJSONArray("recus")
    require(rows.length()<=100)
    val ids = mutableSetOf<String>()
    val numbers = mutableSetOf<String>()
    return List(rows.length()) { index ->
        val row = rows.getJSONObject(index)
        require(row.getString("promoteur_id")==owner && row.getString("statut")=="confirme")
        val id = row.getString("id")
        val number = row.receiptText("numero_recu")
        require(isNaxaUuid(id) && ids.add(id) && numbers.add(number))
        val value = row.get("montant")
        require((value is Int || value is Long) && row.getLong("montant") in 1L..Int.MAX_VALUE.toLong())
        val amount = NumberFormat.getIntegerInstance(Locale.FRANCE).format(row.getLong("montant"))+" FCFA"
        val start = LocalDate.parse(row.getString("periode_du"))
        val end = LocalDate.parse(row.getString("periode_au"))
        require(end.isAfter(start))
        val channel = channels.getValue(row.getString("canal"))
        val extra = row.receiptText("canal_autre", false)
        PromoterReceipt(id,number,amount,listOf(
            "Identifiant du paiement" to row.receiptText("identifiant_paiement"),
            "Promoteur" to name,
            "Pharmacies rattachées" to offices.joinToString(", ").ifEmpty { "Aucune pharmacie rattachée" },
            "Canal" to if (extra.isEmpty()) channel else "$channel · $extra",
            "Compte payeur" to row.receiptText("compte_payeur",false).ifBlank { "Non renseigné" },
            "Référence" to row.receiptText("reference",false).ifBlank { "Non renseignée" },
            "Paiement déclaré" to timestamp.format(Instant.parse(row.getString("paye_le"))),
            "Validation administrative" to timestamp.format(Instant.parse(row.getString("confirme_le"))),
            "Début de période" to date.format(start),
            "Prochaine échéance" to date.format(end)
        ))
    }
}

// This bearer endpoint requires server-side owner filtering. Never read the privileged table directly.
private suspend fun NativeOperations.confirmedReceipts():List<PromoterReceipt> {
    require(receiptAccess(profile))
    val body = execute(Request.Builder().url(BuildConfig.NAXA_BASE_URL.trimEnd('/')+"/api/promoteur/paiements/recus")
        .header("Accept","application/json").header("Cache-Control","no-store"))
    return parsePromoterReceipts(profile.userId,JSONObject(body))
}

private fun PromoterReceipt.pdfLines():List<String> {
    val paint = TextPaint().apply { textSize=12f }
    return fields.flatMap { (title,value) ->
        val text = "$title  ·  $value"
        val layout = StaticLayout.Builder.obtain(text,0,text.length,paint,500)
            .setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE).build()
        List(layout.lineCount) { text.substring(layout.getLineStart(it),layout.getLineEnd(it)) }
    }
}

private fun PromoterReceipt.pdf(output:OutputStream, ranges:Array<out PageRange> = arrayOf(PageRange.ALL_PAGES)) {
    val doc = PdfDocument()
    val paint = TextPaint().apply { isAntiAlias=true }
    try {
        pdfLines().chunked(29).forEachIndexed { i, lines ->
            if (ranges.any { i in it.start..it.end }) {
                val page = doc.startPage(PdfDocument.PageInfo.Builder(595,842,i+1).create())
                try {
                    paint.color = 0xff006b47.toInt()
                    paint.textSize = 20f
                    page.canvas.drawText("NAXA+    Reçu de paiement",42f,54f,paint)
                    paint.textSize = 12f
                    paint.textScaleX = minOf(1f,500f / paint.measureText("N° $number"))
                    page.canvas.drawText("N° $number",42f,82f,paint)
                    paint.textScaleX = 1f
                    page.canvas.drawText("Abonnement mensuel Promoteur   ·   $amount",42f,108f,paint)
                    paint.color = 0xff0f292e.toInt()
                    lines.forEachIndexed { n,line -> page.canvas.drawText(line,42f,150f+21f*n,paint) }
                    page.canvas.drawText("Copie du reçu confirmé par NAXA   ·   Heure de Douala   ·   Page ${i+1}",42f,797f,paint)
                } finally { doc.finishPage(page) }
            }
        }
        doc.writeTo(output)
    } finally { doc.close() }
}

private class ReceiptPrint(private val receipt:PromoterReceipt):PrintDocumentAdapter() {
    override fun onLayout(oldAttributes:PrintAttributes?, newAttributes:PrintAttributes, signal:CancellationSignal,
                          result:LayoutResultCallback, extras:Bundle?) {
        if(signal.isCanceled) result.onLayoutCancelled()
        else result.onLayoutFinished(PrintDocumentInfo.Builder("Reçu NAXA.pdf")
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(receipt.pdfLines().chunked(29).size).build(),oldAttributes!=newAttributes)
    }
    override fun onWrite(pages:Array<out PageRange>, destination:ParcelFileDescriptor, signal:CancellationSignal,
                         result:WriteResultCallback) {
        if(signal.isCanceled) { result.onWriteCancelled(); return }
        try {
            ParcelFileDescriptor.AutoCloseOutputStream(destination).use { receipt.pdf(it,pages) }
            if(signal.isCanceled) result.onWriteCancelled() else result.onWriteFinished(pages)
        } catch (_:Exception) { result.onWriteFailed("Impression impossible.") }
    }
}

@Composable
internal fun PromoterReceiptPage(ops:NativeOperations,back:()->Unit) = key(ops) {
    var version by remember { mutableIntStateOf(0) }
    var receipts by remember { mutableStateOf<List<PromoterReceipt>?>(null) }
    var current by remember { mutableStateOf<PromoterReceipt?>(null) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(true) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val export = rememberLauncherForActivityResult(CreateDocument("application/pdf")) { uri ->
        val item = current
        if (uri!=null && item!=null) scope.launch {
            busy=true
            try {
                check(ops.confirmedReceipts().single { it.id==item.id }==item)
                withContext(Dispatchers.IO) {
                    requireNotNull(context.contentResolver.openOutputStream(uri,"wt")).use { item.pdf(it) }
                }
                message="PDF enregistré."
            } catch(e:CancellationException) { throw e }
            catch (_:Exception) { message="Export impossible. Actualisez vos reçus." }
            finally { busy=false }
        }
    }
    LaunchedEffect(version) {
        busy=true
        message=""
        receipts=null
        try { receipts=ops.confirmedReceipts() }
        catch (e:CancellationException) { throw e }
        catch (_:Exception) { message="Les reçus sont indisponibles pour le moment. Réessayez plus tard." }
        finally { busy=false }
    }
    val selected=current
    val leave:()->Unit={ if(selected==null) back() else { current=null; message="" } }
    BackHandler(onBack=leave)
    val history=androidx.compose.foundation.lazy.rememberLazyListState()
    val detail=androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(selected?.id) { if(selected!=null) detail.scrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize(),state=if(selected==null) history else detail,contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        item {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                TextButton(leave) { Text("Retour") }
                if(selected==null) TextButton({ version++ },enabled=!busy) { Text("Actualiser") }
            }
            Text(if(selected==null) "Reçus de paiement" else "Reçu n° "+selected.number,
                style=MaterialTheme.typography.headlineSmall)
            Text("Abonnement mensuel Promoteur")
            if(busy && receipts==null) NaxaLoadingRows(label="Recherche des reçus") else if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if(message.isNotBlank()) Text(message)
        }
        if(selected==null) {
            if(receipts?.isEmpty()==true) item { Text("Aucun reçu confirmé.") }
            items(receipts.orEmpty(),key={it.id}) { receipt ->
                Card(onClick={ current=receipt },modifier=Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp)) {
                        Text(receipt.amount,style=MaterialTheme.typography.titleLarge)
                        Text("N° "+receipt.number)
                        Text(receipt.fields.last().let { it.first+" · "+it.second })
                    }
                }
            }
        } else {
            item {
                FinanceTotals("Encaissement confirmé par NAXA",selected.amount,"Heure de Douala")
            }
            items(selected.fields) { (label,value) ->
                FinanceRow(label,value)
            }
            item {
                Button({ export.launch("Recu-NAXA.pdf") },enabled=!busy,modifier=Modifier.fillMaxWidth()) { Text("Enregistrer en PDF") }
                OutlinedButton({
                    try {
                        val manager=context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                        manager.print("Reçu NAXA",ReceiptPrint(selected),PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
                    } catch (_:Exception) { message="Impression indisponible." }
                },enabled=!busy,modifier=Modifier.fillMaxWidth()) { Text("Imprimer") }
            }
        }
    }
}

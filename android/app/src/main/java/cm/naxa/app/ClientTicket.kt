package cm.naxa.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.io.OutputStream

internal data class ClientTicket(val total:String,val rows:List<Pair<String,String>>,val manual:String)

private fun JSONObject.moneyField(key:String) = valueOfField(key).toBigDecimalOrNull()
    ?.takeIf { it.signum() >= 0 }?.let { "${it.toPlainString()} FCFA" } ?: "—"

private fun ticketDate(raw:String) = runCatching {
    Instant.parse(raw).atZone(ZoneId.of("Africa/Douala")).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
}.getOrDefault("—")

internal fun JSONObject.clientTicket(id:String, pharmacy:String):ClientTicket {
    require(matchesReceipt(id))
    val sale=getJSONObject("sale")
    val reserve=getJSONObject("reservation")
    val payments=getJSONArray("payments").marketRecords()
    val insurance=optJSONObject("assurance")
    val manual=(id.takeLast(8).toLong(16)%1000000).toString().padStart(6,'0')
    val customer=payments.filterNot { it.valueOfField("reference").startsWith("ASSURANCE:") }
        .sumOf { it.get("montant").toString().toBigDecimal() }
    val rows=buildList<Pair<String,String>> {
        fun field(k:String,v:String) {
            add(k to v.replace(Regex("[\\p{Cntrl}]+")," ").trim().ifBlank { "—" })
        }
        field("Pharmacie",pharmacy)
        field("Ticket",sale.valueOfField("numero_vente").ifBlank { reserve.valueOfField("ticket_numero_snapshot") })
        field("Réservation",id.uppercase())
        field("Caisse",sale.valueOfField("caisse_nom").ifBlank {
            sale.valueOfField("caisse_id").takeIf(String::isNotBlank)?.let { "Caisse "+it.take(8).uppercase() }
                ?: sale.valueOfField("caisse_session_id").takeIf(String::isNotBlank)?.let { "Session "+it.take(8).uppercase() }
                ?: "Non renseignée"
        })
        field("Vente créée",ticketDate(sale.valueOfField("created_at")))
        field("Vente payée",ticketDate(sale.valueOfField("paid_at").ifBlank { reserve.valueOfField("paiement_valide_at") }))
        field("Mode enregistré",sale.valueOfField("mode_paiement").ifBlank {
            payments.map { it.valueOfField("mode") }.filter(String::isNotBlank).joinToString(", ")
        })
        field("Référence de paiement",sale.valueOfField("paiement_ref"))
        getJSONArray("items").marketRecords().forEach {
            field(it.valueOfField("quantite").ifBlank { "—" }+" × "+it.valueOfField("produit_nom").ifBlank { "Produit" }+
                " "+it.valueOfField("produit_dosage"),it.moneyField("total_ligne"))
        }
        field("Montant brut",sale.moneyField("total_brut"))
        field("Remise",sale.moneyField("remise"))
        insurance?.let {
            field("Assureur",it.valueOfField("assureur_nom"))
            field("Part assureur · créance non encaissée",it.moneyField("montant_assureur_fcfa"))
            field("Part client",it.moneyField("montant_client_fcfa"))
            field("Accord client",if(it.optBoolean("valide_client")) "Accepté" else "Non confirmé")
            field("Justificatifs",when(it.valueOfField("controle_documents_statut")){
                "conforme" -> "Conformes"
                "non_conforme" -> "Non conformes"
                else -> "À contrôler"
            })
            field("Décision de l’officine",when(val status=it.valueOfField("statut_dossier")){
                "accepte","clos" -> "Prise en charge confirmée"
                else -> status.replace('_',' ')
            })
            field("Remboursement reçu",it.moneyField("montant_rembourse_fcfa"))
            field("État du remboursement",it.valueOfField("statut_remboursement").replace('_',' '))
        }
        field("Règlements client enregistrés",customer.toPlainString()+" FCFA")
        payments.forEach { p ->
            val receivable=p.valueOfField("reference").startsWith("ASSURANCE:")
            field(if(receivable) "Créance assureur · non encaissée" else "Règlement client · "+p.valueOfField("mode"),
                p.moneyField("montant"))
            if(!p.isNull("montant_percu")) field("Montant perçu",p.moneyField("montant_percu"))
            if(!p.isNull("monnaie_rendue")) field("Monnaie rendue",p.moneyField("monnaie_rendue"))
            field("Enregistré le",ticketDate(p.valueOfField("created_at")))
        }
    }
    return ClientTicket(sale.moneyField("total_net"),rows,manual)
}

internal class ClientTicketPrint(private val ticket:ClientTicket,private val qr:Bitmap,private val referenceLabel:String="Code de réservation"):PrintDocumentAdapter() {
    private val ink=Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize=12f }
    private val sheets=ticket.rows.flatMap { (k,v) ->
        val text="$k    $v"
        buildList {
            var offset=0
            while(offset<text.length){
                val n=ink.breakText(text,offset,text.length,true,490f,null).coerceAtLeast(1)
                add(text.substring(offset,offset+n))
                offset+=n
            }
        }
    }.chunked(30)

    override fun onLayout(old:PrintAttributes?,new:PrintAttributes,signal:CancellationSignal,
        result:LayoutResultCallback,extras:Bundle?) {
        if(signal.isCanceled) result.onLayoutCancelled()
        else result.onLayoutFinished(PrintDocumentInfo.Builder("Ticket-NAXA.pdf")
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(sheets.size).build(),old!=new)
    }

    internal fun renderSheets(pages:Array<out PageRange>,signal:CancellationSignal,
        withPage:(Int,(Canvas)->Unit)->Unit) {
        sheets.forEachIndexed { index,lines ->
            signal.throwIfCanceled()
            if(pages.none { index in it.start..it.end }) return@forEachIndexed
            withPage(index) { canvas ->
                val title=Paint(ink).apply { textSize=18f; color=0xff096d35.toInt(); isFakeBoldText=true }
                canvas.drawText("NAXA+   /   Ticket de caisse",48f,60f,title)
                canvas.drawText("Total net   "+ticket.total,48f,90f,title)
                lines.forEachIndexed { row,line -> canvas.drawText(line,48f,122f+row*18,ink) }
                canvas.drawBitmap(qr,null,Rect(45,668,169,792),null)
                canvas.drawText(referenceLabel+"   "+ticket.manual,185f,725f,ink)
                canvas.drawText("Page ${index+1} / ${sheets.size}",185f,750f,ink)
            }
        }
    }

    internal fun writePdf(out:OutputStream,pages:Array<out PageRange>,signal:CancellationSignal) {
        signal.throwIfCanceled()
        val doc=PdfDocument()
        try {
            renderSheets(pages,signal) { index,draw ->
                val sheet=doc.startPage(PdfDocument.PageInfo.Builder(595,842,index+1).create())
                try { draw(sheet.canvas) } finally { doc.finishPage(sheet) }
            }
            signal.throwIfCanceled()
            doc.writeTo(out)
        } finally { doc.close() }
    }

    override fun onWrite(pages:Array<out PageRange>,destination:ParcelFileDescriptor,signal:CancellationSignal,
        result:WriteResultCallback) {
        try {
            ParcelFileDescriptor.AutoCloseOutputStream(destination).use { writePdf(it,pages,signal) }
            if(signal.isCanceled) result.onWriteCancelled() else result.onWriteFinished(pages)
        } catch(_:Exception) {
            if(signal.isCanceled) result.onWriteCancelled() else result.onWriteFailed("Impossible de préparer le ticket.")
        }
    }
}

@Composable internal fun ClientTicketActions(ticket:ClientTicket,qr:Bitmap,verify:suspend ()->ClientTicket) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var busy by remember(ticket){mutableStateOf(false)}
    var notice by remember(ticket){mutableStateOf("")}
    Button(onClick={
        if(!busy) {
            busy=true
            notice=""
            scope.launch {
                try {
                    val current=verify()
                    if(current!=ticket) notice="Le ticket a changé. Fermez puis rouvrez le reçu."
                    else {
                        val manager=context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                        manager.print("Ticket NAXA",ClientTicketPrint(current,qr),
                            PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
                    }
                } catch(e:CancellationException) { throw e }
                catch(_:Exception) { notice="Ticket non vérifié ou impression indisponible. Réessayez." }
                finally { busy=false }
            }
        }
    },enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=50.dp)) {
        Text(if(busy) "Vérification du ticket…" else "Imprimer ou enregistrer en PDF")
    }
    if(notice.isNotBlank()) Text(notice,color=MaterialTheme.colorScheme.error)
}

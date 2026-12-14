package cm.naxa.app

import android.content.Context
import android.graphics.Bitmap
import android.print.PrintAttributes
import android.print.PrintManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal fun verifiedExpressReceipt(rows:JSONArray, sale:String, pharmacy:String):ClientTicket {
    require(isNaxaUuid(sale)&&isNaxaUuid(pharmacy)&&rows.length()>0)
    val items=(0 until rows.length()).map{rows.getJSONObject(it)}
    val first=items.first()
    val number=first.getString("numero_vente")
    val total=first.getLong("total_net")
    val gross=first.getLong("total_brut")
    val discount=first.getLong("remise")
    require(number.isNotBlank() && total>0 && discount>=0 && gross-discount==total)
    require(items.all{it.getString("vente_id")==sale && it.getString("pharmacie_id")==pharmacy &&
        it.getString("statut")=="payee" && it.getString("numero_vente")==number &&
        it.getLong("total_net")==total && it.getLong("total_brut")==gross && it.getLong("remise")==discount &&
        !it.isNull("produit_id") && it.getInt("quantite")>0 && it.getLong("total_ligne")>=0})
    require(items.sumOf{it.getLong("total_ligne")}==gross)
    val fields=buildList {
        add("Ticket" to number);add("Officine" to pharmacy)
        items.forEach{add((it.getInt("quantite").toString()+" × "+it.optString("produit_nom")+" "+it.optString("produit_dosage").orEmpty()) to (it.getLong("total_ligne").toString()+" FCFA"))}
        add("Remise" to "$discount FCFA");add("Total" to "$total FCFA")
    }
    return ClientTicket("$total FCFA",fields,number)
}

@Composable
internal fun ExpressPaidReceipt(ops:NativeOperations,sale:String,onClose:()->Unit) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var ticket by remember(sale){mutableStateOf<ClientTicket?>(null)}
    var qr by remember(sale){mutableStateOf<Bitmap?>(null)}
    var error by remember(sale){mutableStateOf("")}
    var retry by remember(sale){mutableIntStateOf(0)}
    var printing by remember(sale){mutableStateOf(false)}
    suspend fun load()=verifiedExpressReceipt(JSONArray(ops.counterCall("vente_ticket",JSONObject().put("p_vente",sale))),sale,ops.scopeId())
    LaunchedEffect(sale,retry) {
        error="";ticket=null;qr=null
        try{
            val verified=load()
            val bitmap=withContext(Dispatchers.Default) {
                // QR encodes the actual ticket reference, not a public payment verification URL.
                val m=QRCodeWriter().encode("NAXA+ "+verified.manual,BarcodeFormat.QR_CODE,320,320)
                Bitmap.createBitmap(IntArray(320*320){if(m[it%320,it/320]) 0xff000000.toInt() else 0xffffffff.toInt()},320,320,Bitmap.Config.ARGB_8888)
            }
            qr=bitmap;ticket=verified
        }catch(e:CancellationException){throw e}catch(_:Exception){error="Ticket non vérifié. Rechargez sans réencaisser."}
    }
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false)){
        Surface(Modifier.fillMaxSize()){
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){Text("Ticket de caisse",style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f));TextButton(onClose){Text("Fermer")}}
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    if(error.isNotBlank()){Text(error,color=MaterialTheme.colorScheme.error);TextButton({retry++}){Text("Recharger le ticket")}}
                    else if(ticket==null)LinearProgressIndicator(Modifier.fillMaxWidth())
                    ticket?.let{t->
                        Text("Encaissement confirmé",color=MaterialTheme.colorScheme.primary)
                        t.rows.forEach{(label,value)->Row(Modifier.fillMaxWidth()){Text(label,Modifier.weight(1f));Text(value)}}
                        HorizontalDivider()
                        qr?.let{Image(it.asImageBitmap(),"QR de référence du ticket",Modifier.align(Alignment.CenterHorizontally).size(160.dp))}
                        Text(t.total,style=MaterialTheme.typography.headlineMedium,modifier=Modifier.align(Alignment.End))
                    }
                }
                Button(onClick={
                    val expected=ticket;val image=qr
                    if(expected!=null&&image!=null&&!printing){
                        printing=true
                        scope.launch{
                            try{
                                val actual=load();check(actual==expected)
                                (context.getSystemService(Context.PRINT_SERVICE) as PrintManager).print("Ticket NAXA+",ClientTicketPrint(actual,image,"Référence ticket"),
                                    PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
                            }catch(e:CancellationException){throw e}catch(_:Exception){error="Impression indisponible ou ticket modifié."}finally{printing=false}
                        }
                    }
                },enabled=ticket!=null&&qr!=null&&!printing,modifier=Modifier.fillMaxWidth().heightIn(min=56.dp)){Text("Imprimer le ticket")}
            }
        }
    }
}

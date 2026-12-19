package cm.naxa.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.time.LocalDate
import java.util.concurrent.TimeUnit

private val exportTypes = linkedMapOf("ventes" to "Ventes","depenses" to "Dépenses","tresorerie" to "Trésorerie",
    "ecritures" to "Écritures","grand_livre" to "Grand livre","balance" to "Balance")
private val exportFormats = linkedMapOf("csv" to "text/csv","xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet","pdf" to "application/pdf")
private const val MAX_EXPORT_BYTES = 16 * 1024 * 1024
private data class AccountingDocument(val name:String,val bytes:ByteArray,val partial:Boolean)
private class ReportExportFailure(message:String):IOException(message)
private val exportHttp=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
    .retryOnConnectionFailure(false).callTimeout(40,TimeUnit.SECONDS).build()

private suspend fun NativeOperations.getAccountingDocument(
    type:String,format:String,period:Pair<LocalDate,LocalDate>
):AccountingDocument=withContext(Dispatchers.IO) {
    require(profile.activeWorkspace=="pharmacy" && profile.effectiveRole=="comptable")
    val office=scopeId()
    require(isNaxaUuid(office) && type in exportTypes && format in exportFormats && period.first<=period.second)
    val origin=BuildConfig.NAXA_BASE_URL.toHttpUrl()
    require(origin.isHttps || (BuildConfig.DEBUG && origin.host in setOf("127.0.0.1","10.0.2.2")))
    val url=origin.newBuilder().encodedPath("/api/v1/pharmacie/comptable/exports")
        .query(null).addQueryParameter("type",type).addQueryParameter("format",format)
        .addQueryParameter("debut",period.first.toString()).addQueryParameter("fin",period.second.toString())
        .addQueryParameter("pharmacie_id",office).build()
    val request=Request.Builder().url(url).header("Authorization","Bearer "+auth.currentAccessToken())
        .header("Accept",exportFormats.getValue(format)).header("Cache-Control","no-store").build()
    exportHttp.newCall(request).execute().use { response ->
        if(!response.isSuccessful) throw ReportExportFailure(when(response.code){
            401->"Reconnectez-vous pour continuer."
            403->"Export non autorisé pour ce poste ou cette officine."
            409->"La source est incomplète. Resserrez la période et réessayez."
            else->"Export indisponible. Aucune copie enregistrée."
        })
        val body=requireNotNull(response.body)
        val mime=response.header("Content-Type")?.substringBefore(';')?.trim()
        require(mime==exportFormats[format] && body.contentLength()<=MAX_EXPORT_BYTES)
        val expected=response.header("X-NAXA-Export-SHA256").orEmpty()
        require(expected.matches(Regex("[a-f0-9]{64}")))
        val out=ByteArrayOutputStream()
        body.byteStream().use { input ->
            val chunk=ByteArray(8192)
            while(true) {
                val read=input.read(chunk)
                if(read<0) break
                require(out.size()+read<=MAX_EXPORT_BYTES)
                out.write(chunk,0,read)
            }
        }
        val bytes=out.toByteArray()
        val actual=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it.toInt() and 0xff)}
        require(bytes.isNotEmpty() && expected==actual)
        AccountingDocument("naxa-${type}-${period.first}-${period.second}.${format}",bytes,
            response.header("X-NAXA-Export-Truncated")=="true" || format=="pdf")
    }
}

@Composable
internal fun AccountingExportPanel(ops:NativeOperations,period:Pair<LocalDate,LocalDate>?) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var type by remember(ops){ mutableStateOf("ventes") }
    var format by remember(ops){ mutableStateOf("xlsx") }
    var pending by remember(ops){ mutableStateOf<AccountingDocument?>(null) }
    var busy by remember(ops){ mutableStateOf(false) }
    var message by remember(ops){ mutableStateOf("") }
    val save=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val document=pending
        pending=null
        val uri=result.data?.data
        if(result.resultCode==android.app.Activity.RESULT_OK && uri!=null && document!=null) {
            scope.launch {
                try {
                    require(ops.auth.restoreSession()?.userId==ops.profile.userId)
                    withContext(Dispatchers.IO){
                        requireNotNull(context.contentResolver.openOutputStream(uri,"w")).use{it.write(document.bytes)}
                    }
                    message=if(document.partial) "Copie enregistrée. Ce fichier n’est pas exhaustif." else "Copie enregistrée."
                } catch(e:CancellationException){throw e}
                catch(_:Exception){message="Enregistrement non confirmé. Vérifiez le fichier de destination."}
                finally{document.bytes.fill(0);busy=false}
            }
        } else {
            document?.bytes?.fill(0)
            message="Enregistrement annulé."
            busy=false
        }
    }
    Text("Créer un export",style=MaterialTheme.typography.titleMedium)
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        exportTypes.forEach{(id,label)->FilterChip(type==id,{type=id},label={Text(label)},enabled=!busy)}
    }
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        exportFormats.keys.forEach{id->FilterChip(format==id,{format=id},label={Text(id.uppercase())},enabled=!busy)}
    }
    if(format=="pdf") Text("Le PDF est un résumé. Pour le détail, choisissez CSV ou Excel.")
    Button(onClick={
        val selected=period ?: return@Button
        busy=true
        message=""
        scope.launch {
            try{
                val doc=ops.getAccountingDocument(type,format,selected)
                pending=doc
                val intent=android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(android.content.Intent.CATEGORY_OPENABLE).setType(exportFormats.getValue(format))
                    .putExtra(android.content.Intent.EXTRA_TITLE,doc.name)
                save.launch(intent)
            }catch(e:CancellationException){throw e}
            catch(e:Exception){
                pending?.bytes?.fill(0)
                pending=null
                busy=false
                message=if(e is ReportExportFailure) e.message?:"Export indisponible." else "Fichier non confirmé. Aucune copie enregistrée."
            }
        }
    },enabled=!busy && period!=null){Text(if(busy) "Préparation…" else "Créer et enregistrer")}
    if(message.isNotBlank()) Text(message)
}

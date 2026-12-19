package cm.naxa.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

private data class PreviewPage(val bitmap: Bitmap,val count: Int)

private fun renderPrescription(cache: File, mime: String, bytes: ByteArray, index: Int): PreviewPage {
    require(PatientPrescriptionFile.extension(mime,bytes)!=null)
    if (mime != "application/pdf") {
        val options=BitmapFactory.Options().apply { inJustDecodeBounds=true }
        BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)
        require(options.outWidth>0 && options.outHeight>0)
        var sample=1
        while(max(options.outWidth,options.outHeight)/sample>1600) sample*=2
        options.inSampleSize=sample
        options.inJustDecodeBounds=false
        return PreviewPage(requireNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)),1)
    }
    val file=File.createTempFile("rx-preview-",".pdf",cache)
    try {
        file.writeBytes(bytes)
        val fd=ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY)
        val existing=file.delete()
        if(!existing) { fd.close(); error("Aperçu privé indisponible.") }
        val renderer=try { PdfRenderer(fd) } catch(e: Exception) { fd.close();throw e }
        renderer.use { pdf ->
            require(index in 0 until pdf.pageCount)
            pdf.openPage(index).use { page ->
                val factor=minOf(1f,1600f/max(page.width,page.height))
                val bitmap=Bitmap.createBitmap((page.width*factor).roundToInt().coerceAtLeast(1),
                    (page.height*factor).roundToInt().coerceAtLeast(1),Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(Color.WHITE)
                page.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                return PreviewPage(bitmap,pdf.pageCount)
            }
        }
    } finally { if(file.exists()) file.delete() }
}

@Composable
internal fun PatientPrescriptionPreview(id:String, repo:NativePatientPrescriptionRepository, close:()->Unit) = key(id,repo) {
    PatientPrivateFilePreview("Mon ordonnance", { repo.open(id) }, close)
}

@Composable
internal fun PatientPrivateFilePreview(title:String, open:suspend ()->Pair<String,ByteArray>, close:()->Unit) {
    val cache=LocalContext.current.cacheDir
    var index by remember { mutableIntStateOf(0) }
    var count by remember { mutableIntStateOf(1) }
    var page by remember { mutableStateOf<Bitmap?>(null) }
    var error by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(index,retry) {
        page=null;error=false
        try {
            // A fresh authenticated read also rechecks the active session when paging.
            val ready=withContext(Dispatchers.IO) {
                val (mime,bytes)=open()
                try { renderPrescription(cache,mime,bytes,index) } finally { bytes.fill(0) }
            }
            count=ready.count;page=ready.bitmap
        } catch(e: CancellationException) { throw e }
        catch(_: Exception) { error=true }
    }
    Dialog(onDismissRequest=close,properties=DialogProperties(securePolicy=SecureFlagPolicy.SecureOn)) {
        Surface(shape=MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text(title,style=MaterialTheme.typography.titleLarge)
                if(error) {
                    Text("Impossible d’ouvrir ce document depuis votre session.")
                    TextButton(onClick={retry++}) { Text("Réessayer") }
                } else if(page==null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("Ouverture du document")
                } else {
                    page?.let { bitmap -> Image(bitmap.asImageBitmap(),"Page "+(index+1)+" du document",
                        Modifier.fillMaxWidth().heightIn(min=120.dp,max=400.dp),contentScale=ContentScale.Fit) }
                    if(count>1) {
                        Text("Page "+(index+1)+" sur "+count)
                        Row {
                            TextButton(onClick={index--},enabled=index>0) { Text("Précédente") }
                            TextButton(onClick={index++},enabled=index<count-1) { Text("Suivante") }
                        }
                    }
                }
                TextButton(onClick=close) { Text("Fermer") }
            }
        }
    }
}

package cm.naxa.app

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.input.key.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import org.json.JSONObject
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

// A stationary box must never add itself repeatedly. A new presentation of the same code is valid.
internal class ExpressFrameGate {
    private var last: String?=null
    private var absentSince: Long?=null
    private var candidate: String?=null
    private var count=0
    fun accept(code:String?, now:Long, enabled:Boolean):Boolean {
        if(code.isNullOrBlank()) {
            if(absentSince==null) absentSince=now
            if(now-(absentSince?:now)>=650L) last=null
            candidate=null;count=0;return false
        }
        absentSince=null
        if(!enabled || code==last) {candidate=null;count=0;return false}
        if(candidate==code) count++ else {candidate=code;count=1}
        if(count<2) return false
        last=code;candidate=null;count=0;return true
    }
}

private fun Context.expressLifecycle():LifecycleOwner? = when(this) {
    is LifecycleOwner -> this
    is ContextWrapper -> baseContext.expressLifecycle()
    else -> null
}

private fun decodeExpressFrame(frame:ImageProxy,reader:MultiFormatReader):String? {
    val plane=frame.planes.firstOrNull()?:return null
    val w=frame.width; val h=frame.height
    val buffer=plane.buffer.duplicate()
    val base=buffer.position()
    val bytes=ByteArray(w*h)
    for(y in 0 until h) for(x in 0 until w) {
        val i=base+y*plane.rowStride+x*plane.pixelStride
        if(i>=buffer.limit())return null
        bytes[y*w+x]=buffer.get(i)
    }
    val source=PlanarYUVLuminanceSource(bytes,w,h,0,0,w,h,false)
    return try {
        reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
    } catch(_:ReaderException) { null }
    finally {reader.reset()}
}

@Composable
private fun ExpressLiveCamera(enabled:Boolean,onCode:(String)->Unit,modifier:Modifier=Modifier) {
    val context=LocalContext.current
    var granted by remember {mutableStateOf(ContextCompat.checkSelfPermission(context,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted=it}
    val currentCode by rememberUpdatedState(onCode)
    val currentEnabled by rememberUpdatedState(enabled)
    val armed=remember {AtomicBoolean(enabled)}
    SideEffect { armed.set(enabled) }
    var camera by remember {mutableStateOf<Camera?>(null)}
    var failed by remember {mutableStateOf(false)}
    var torch by remember {mutableStateOf(false)}
    val view=remember(context) {PreviewView(context).apply { implementationMode=PreviewView.ImplementationMode.COMPATIBLE;scaleType=PreviewView.ScaleType.FILL_CENTER }}
    val owner=context.expressLifecycle()
    DisposableEffect(granted,owner,view) {
        if(!granted || owner==null) onDispose {}
        else {
            val executor=Executors.newSingleThreadExecutor()
            val main=ContextCompat.getMainExecutor(context)
            val future=ProcessCameraProvider.getInstance(context)
            val active=AtomicBoolean(true)
            val gate=ExpressFrameGate()
            val reader=MultiFormatReader().apply {
                setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.EAN_13,BarcodeFormat.EAN_8,BarcodeFormat.DATA_MATRIX),DecodeHintType.TRY_HARDER to true))
            }
            var provider:ProcessCameraProvider?=null
            var preview:Preview?=null
            var analysis:ImageAnalysis?=null
            var lastFrame=0L
            future.addListener({
                if(active.get()) try {
                    val p=future.get();provider=p
                    val pv=Preview.Builder().build().also {it.setSurfaceProvider(view.surfaceProvider)};preview=pv
                    val a=ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build();analysis=a
                    a.setAnalyzer(executor){frame ->
                        try {
                            val now=SystemClock.elapsedRealtime()
                            if(now-lastFrame>=120L) {
                                lastFrame=now
                                val code=decodeExpressFrame(frame,reader)
                                if(gate.accept(code,now,armed.get()) && code!=null && armed.compareAndSet(true,false))
                                    main.execute { if(active.get() && currentEnabled) currentCode(code) }
                            }
                        } catch(_:Exception) {} finally {frame.close()}
                    }
                    camera=p.bindToLifecycle(owner,CameraSelector.DEFAULT_BACK_CAMERA,pv,a)
                } catch(_:Exception) {failed=true}
            },main)
            onDispose {
                active.set(false);analysis?.clearAnalyzer()
                val useCases=listOfNotNull(preview,analysis).toTypedArray()
                if(useCases.isNotEmpty()) runCatching {provider?.unbind(*useCases)}
                executor.shutdown();camera=null
            }
        }
    }
    Box(modifier,contentAlignment=Alignment.Center) {
        if(granted && !failed && owner!=null) {
            AndroidView(factory={view},modifier=Modifier.fillMaxSize())
            Canvas(Modifier.fillMaxSize()) {
                val x=size.width*.14f;val y=size.height*.23f
                val r=size.width-x;val b=size.height-y;val l=size.width*.12f
                val color=if(enabled) Color(0xFF6DF2A0) else Color(0xFFFFD166)
                listOf(Triple(x,y,1),Triple(r,y,-1),Triple(x,b,1),Triple(r,b,-1)).forEach{(cx,cy,dir)->
                    drawLine(color,Offset(cx,cy),Offset(cx+dir*l,cy),4.dp.toPx(),StrokeCap.Round)
                    drawLine(color,Offset(cx,cy),Offset(cx,cy+if(cy==y)l else -l),4.dp.toPx(),StrokeCap.Round)
                }
            }
            if(camera?.cameraInfo?.hasFlashUnit()==true) FilledTonalIconButton(onClick={
                val next=!torch;camera?.cameraControl?.enableTorch(next);torch=next
            },modifier=Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                Icon(if(torch) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,"Lampe")
            }
            Text(if(enabled) "Présentez le code-barres" else "Vérification du produit…",color=Color.White,
                modifier=Modifier.align(Alignment.BottomCenter).padding(10.dp))
        } else Column(horizontalAlignment=Alignment.CenterHorizontally) {
            Text(if(!granted) "Autorisez la caméra pour scanner" else "Caméra indisponible")
            if(!granted) Button({permission.launch(Manifest.permission.CAMERA)}) {Text("Activer la caméra")}
            CounterBarcodeCapture(label="Scanner une boîte",onCode={if(enabled)onCode(it)})
        }
    }
}

internal data class ExpressLine(val id:String,val name:String,val qty:Int,val amount:Long)
internal fun expressLines(draft:JSONObject):List<ExpressLine> {
    val lines=draft.getJSONArray("vente_lignes")
    return (0 until lines.length()).map {lines.getJSONObject(it)}.groupBy {it.getString("produit_id")}.map { (id,rows) ->
        val product=rows.first().optJSONObject("produits")
        ExpressLine(id,listOf(product?.optString("nom").orEmpty(),product?.optString("dosage").orEmpty()).joinToString(" ").trim(),
            rows.sumOf{it.getInt("quantite")},rows.sumOf{it.getLong("total_ligne")})
    }
}

@Composable
internal fun ExpressScanDialog(draft:JSONObject,busy:Boolean,notice:String?,onCode:(String)->Unit,onClose:()->Unit,onCheckout:()->Unit,onRemove:(String)->Unit) {
    val rows=expressLines(draft)
    var remove by remember {mutableStateOf<ExpressLine?>(null)}
    var fallback by remember {mutableStateOf(false)}
    var codeInput by remember {mutableStateOf("")}
    Dialog(onDismissRequest={if(!busy)onClose()},properties=DialogProperties(usePlatformDefaultWidth=false,dismissOnBackPress=!busy,dismissOnClickOutside=false)) {
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically) {
                    IconButton(onClose,enabled=!busy){Icon(Icons.Rounded.ArrowBack,"Ticket classique")}
                    Text("Ticket express",style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
                    IconButton({fallback=!fallback},enabled=!busy){Icon(Icons.Rounded.QrCodeScanner,"Scanner alternatif")}
                }
                if(fallback) {
                    if(!busy) CounterBarcodeCapture(label="Scanner une boîte",onCode={onCode(it)})
                    OutlinedTextField(codeInput,{if(!busy)codeInput=it.take(512)},readOnly=busy,
                        singleLine=true,label={Text("Lecteur de codes-barres · Entrée")},
                        modifier=Modifier.fillMaxWidth().padding(horizontal=12.dp).onPreviewKeyEvent{event->
                            if((event.key==Key.Enter||event.key==Key.NumPadEnter)&&event.type==KeyEventType.KeyUp){
                                if(!busy&&codeInput.isNotBlank()){val value=codeInput;codeInput="";onCode(value)};true
                            }else false
                        },
                        keyboardOptions=KeyboardOptions(imeAction=ImeAction.Done),
                        keyboardActions=KeyboardActions(onDone={if(!busy&&codeInput.isNotBlank()){val value=codeInput;codeInput="";onCode(value)}}),
                        trailingIcon={IconButton({val value=codeInput;codeInput="";onCode(value)},enabled=!busy&&codeInput.isNotBlank()){Icon(Icons.Rounded.Check,"Ajouter le code lu")}})
                } else ExpressLiveCamera(enabled=!busy && remove==null,onCode=onCode,modifier=Modifier.fillMaxWidth().weight(.38f))
                Surface(Modifier.fillMaxWidth().weight(.62f),shape=MaterialTheme.shapes.extraLarge,color=MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(Modifier.fillMaxSize().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Articles scannés",style=MaterialTheme.typography.titleMedium)
                                Text("${rows.sumOf{it.qty}} unités",style=MaterialTheme.typography.bodySmall)
                            }
                            AnimatedContent(targetState=draft.getLong("total_net"),label="express-total",
                                transitionSpec={ (slideInVertically(tween(220)){it/3}+fadeIn(tween(220))).togetherWith(fadeOut(tween(100))) }) {total->
                                Text("$total FCFA",style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.primary)
                            }
                        }
                        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        notice?.let{Text(it,style=MaterialTheme.typography.bodySmall)}
                        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                            if(rows.isEmpty())item {
                                Box(Modifier.fillMaxWidth().padding(32.dp),contentAlignment=Alignment.Center) {
                                    Column(horizontalAlignment=Alignment.CenterHorizontally){
                                        Icon(Icons.Rounded.ShoppingCart,null)
                                        Text("Liste vide")
                                        Text("Scannez un médicament pour commencer",style=MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                            items(rows,key={it.id}){line->
                                var appeared by remember(line.id){mutableStateOf(false)}
                                LaunchedEffect(line.id){appeared=true}
                                androidx.compose.animation.AnimatedVisibility(appeared,enter=slideInVertically(tween(220)){it/3}+fadeIn(tween(220))){
                                    Card(Modifier.fillMaxWidth().animateContentSize()){
                                        Row(Modifier.padding(10.dp),verticalAlignment=Alignment.CenterVertically){
                                            Column(Modifier.weight(1f)){
                                                Text(line.name,style=MaterialTheme.typography.titleSmall)
                                                Text("${line.amount} FCFA",style=MaterialTheme.typography.bodySmall)
                                            }
                                            AnimatedContent(line.qty,label="express-quantity"){qty->Text("× $qty")}
                                            IconButton({remove=line},enabled=!busy){Icon(Icons.Rounded.DeleteOutline,"Retirer toutes les unités")}
                                        }
                                    }
                                }
                            }
                        }
                        Button(onCheckout,enabled=!busy && rows.isNotEmpty() && draft.getLong("total_net")>0,
                            modifier=Modifier.fillMaxWidth().heightIn(min=56.dp)){
                            Icon(Icons.Rounded.ReceiptLong,null);Spacer(Modifier.width(8.dp));Text("Vérifier et encaisser")
                        }
                    }
                }
            }
            remove?.let{line->
                AlertDialog(onDismissRequest={remove=null},title={Text("Retirer ${line.name} ?")},
                    text={Text("Toutes les unités de ce produit seront retirées.")},
                    confirmButton={Button({remove=null;onRemove(line.id)},enabled=!busy){Text("Retirer")}},
                    dismissButton={TextButton({remove=null}){Text("Annuler")}})
            }
        }
    }
}

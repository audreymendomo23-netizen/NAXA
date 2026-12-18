package cm.naxa.app

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

internal data class NaxaRelease(val code:Long,val version:String,val notes:List<String>,val bytes:Long,val digest:String,val path:String)
internal object NaxaAppUpdate {
    private val http=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false).connectTimeout(15,TimeUnit.SECONDS).readTimeout(30,TimeUnit.SECONDS)
        .callTimeout(8,TimeUnit.MINUTES).build()
    private const val maximum=250L*1024*1024
    private val downloadLock=Mutex()
    private val base=BuildConfig.NAXA_BASE_URL.trimEnd('/')
    // The exported launcher may receive arbitrary intents. Only a one-time
    // nonce created for an actual notification action starts a download.
    fun issueDownloadNonce(context:Context):String=java.util.UUID.randomUUID().toString().also{
        context.getSharedPreferences("naxa_update_action",0).edit().putString("nonce",it).apply()
    }
    @Synchronized fun consumeDownloadNonce(context:Context,intent:Intent?):Boolean{
        val supplied=intent?.getStringExtra("officialUpdateNonce")?:return false
        val prefs=context.getSharedPreferences("naxa_update_action",0)
        if(prefs.getString("nonce",null)!=supplied)return false
        return prefs.edit().remove("nonce").commit()
    }
    internal fun parse(raw:JSONObject,installed:Long,packageName:String):NaxaRelease? {
        if(packageName!="cm.naxa.app"||raw.optString("packageName")!=packageName)return null
        val code=raw.optLong("versionCode",-1)
        val version=raw.optString("versionName")
        val size=raw.optLong("sizeBytes",-1)
        val hash=raw.optString("sha256")
        val path=raw.optString("apkPath")
        val notes=raw.optJSONArray("notes")?:return null
        if(code<=installed||version.length>40||!Regex("[0-9]+\\.[0-9]+\\.[0-9]+(?:[-.][A-Za-z0-9.]+)?").matches(version)||
            size !in 1024L..maximum||!Regex("[a-f0-9]{64}").matches(hash)||
            !Regex("/downloads/android/naxa-[A-Za-z0-9._-]+\\.apk").matches(path)||notes.length() !in 1..12)return null
        val items=(0 until notes.length()).map{notes.opt(it) as? String?:return null}
        if(items.any{it.isBlank()||it.length>240})return null
        val highlights=items.map { naxaPushText(it,240,"") }.filter(String::isNotBlank)
        return NaxaRelease(code,version,highlights.ifEmpty { listOf("Améliorations de l’application.") },size,hash,path)
    }
    @Suppress("DEPRECATION")
    private fun version(info:android.content.pm.PackageInfo):Long=if(Build.VERSION.SDK_INT>=28)info.longVersionCode else info.versionCode.toLong()
    private fun signatures(info:android.content.pm.PackageInfo):Set<String>{
        @Suppress("DEPRECATION")
        val all=if(Build.VERSION.SDK_INT>=28)info.signingInfo?.apkContentsSigners else info.signatures
        return all.orEmpty().map{sha(it.toByteArray())}.toSet()
    }
    private fun sha(data:ByteArray)=MessageDigest.getInstance("SHA-256").digest(data).joinToString(""){"%02x".format(it)}
    @Suppress("DEPRECATION")
    private fun flags()=if(Build.VERSION.SDK_INT>=28)PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
    suspend fun latest(context:Context):NaxaRelease?=withContext(Dispatchers.IO){
        if(!base.startsWith("https://")||context.packageName!="cm.naxa.app")return@withContext null
        @Suppress("DEPRECATION")
        val installed=version(context.packageManager.getPackageInfo(context.packageName,0))
        http.newCall(Request.Builder().url(base+"/api/v1/android-release").build()).execute().use{
            if(!it.isSuccessful)return@withContext null
            val input=it.body?.byteStream()?:return@withContext null
            val out=java.io.ByteArrayOutputStream()
            input.use{stream->val buf=ByteArray(4096);while(true){val n=stream.read(buf);if(n<0)break;require(out.size()+n<=65536);out.write(buf,0,n)}}
            val release=JSONObject(out.toString("UTF-8")).optJSONObject("release")?:return@withContext null
            parse(release,installed,context.packageName)
        }
    }
    @Suppress("DEPRECATION")
    private fun verified(context:Context,release:NaxaRelease,file:File):Boolean{
        if(!file.isFile||file.length()!=release.bytes)return false
        val digest=MessageDigest.getInstance("SHA-256")
        file.inputStream().use{stream->val b=ByteArray(65536);while(true){val n=stream.read(b);if(n<0)break;digest.update(b,0,n)}}
        if(digest.digest().joinToString(""){"%02x".format(it)}!=release.digest)return false
        val manager=context.packageManager
        val current=manager.getPackageInfo(context.packageName,flags())
        val candidate=manager.getPackageArchiveInfo(file.absolutePath,flags())?:return false
        val installedSigners=signatures(current)
        return candidate.packageName==context.packageName&&version(candidate)==release.code&&version(candidate)>version(current)&&
            installedSigners.isNotEmpty()&&installedSigners==signatures(candidate)
    }
    suspend fun download(context:Context,release:NaxaRelease,progress:(Int)->Unit):File=downloadLock.withLock { withContext(Dispatchers.IO){
        require(base.startsWith("https://")&&Regex("/downloads/android/naxa-[A-Za-z0-9._-]+\\.apk").matches(release.path))
        val folder=File(context.cacheDir,"updates").apply{mkdirs()}
        val file=File(folder,"naxa-"+release.code+".apk")
        if(runCatching{verified(context,release,file)}.getOrDefault(false)){progress(100);return@withContext file}
        folder.listFiles()?.forEach{it.delete()}
        val part=File(folder,"download.part")
        try{
            http.newCall(Request.Builder().url(base+release.path).build()).execute().use{response->
                if(!response.isSuccessful)throw IOException("Téléchargement indisponible.")
                val body=requireNotNull(response.body)
                if(body.contentLength()>=0)require(body.contentLength()==release.bytes)
                var total=0L
                body.byteStream().use{input->part.outputStream().use{output->
                    val buffer=ByteArray(65536)
                    while(true){ensureActive();val n=input.read(buffer);if(n<0)break;total+=n;require(total<=release.bytes);output.write(buffer,0,n);progress((total*100/release.bytes).toInt())}
                }}
                require(total==release.bytes)
            }
            require(part.renameTo(file))
            require(verified(context,release,file))
            file
        }catch(e:Exception){part.delete();file.delete();throw e}
    }
    }
    suspend fun install(context:Context,release:NaxaRelease,file:File){
        require(withContext(Dispatchers.IO){verified(context,release,file)})
        if(!context.packageManager.canRequestPackageInstalls()){
            context.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+context.packageName)))
            return
        }
        val uri=FileProvider.getUriForFile(context,context.packageName+".fileprovider",file)
        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
}

@Composable
internal fun NativeUpdateNotice(request:Int){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var release by remember{mutableStateOf<NaxaRelease?>(null)}
    var visible by remember{mutableStateOf(false)}
    var busy by remember{mutableStateOf(false)}
    var progress by remember{mutableIntStateOf(0)}
    var message by remember{mutableStateOf("")}
    var file by remember{mutableStateOf<File?>(null)}
    suspend fun start(item:NaxaRelease){
        busy=true;message=""
        try{
            val downloaded=file?:NaxaAppUpdate.download(context,item){p->progress=p}
            file=downloaded
            NaxaAppUpdate.install(context,item,downloaded)
            message=if(context.packageManager.canRequestPackageInstalls())"Confirmez l’installation dans Android." else "Autorisez l’installation, revenez puis appuyez sur Installer."
        }catch(e:CancellationException){throw e}
        catch(_:Exception){file=null;message="Mise à jour non confirmée. Le fichier doit être complet, signé et compatible."}
        finally{busy=false}
    }
    LaunchedEffect(request){
        try{
            val next=NaxaAppUpdate.latest(context)
            release=next;visible=next!=null||request>0;file=null;message=if(next==null)"Aucune nouvelle version disponible." else ""
            // Odd requests originate from the user's explicit notification download action.
            if(next!=null&&request%2==1)start(next)
        }catch(e:CancellationException){throw e}
        catch(_:Exception){if(request>0){visible=true;message="Vérification momentanément indisponible."}}
    }
    if(visible)AlertDialog(onDismissRequest={if(!busy)visible=false},
        title={Text(release?.let{"Nouvelle version "+it.version} ?: "Mise à jour NAXA+")},
        text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            release?.let{item->item.notes.forEach{Text("• "+it)};Text("%.1f Mo".format(item.bytes/1048576.0))}
            if(busy){LinearProgressIndicator(progress={progress/100f},modifier=Modifier.fillMaxWidth());Text("$progress %")}
            if(message.isNotBlank())Text(message)
        }},
        confirmButton={release?.let{item->Button(enabled=!busy,onClick={
            scope.launch{start(item)}
        }){Text(if(file==null)"Télécharger la mise à jour" else "Installer")}}},
        dismissButton={TextButton({visible=false},enabled=!busy){Text("Plus tard")}})
}

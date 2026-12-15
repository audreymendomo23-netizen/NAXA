package cm.naxa.app

// Transport reused from LOYABLE OwnerDrive.kt, 20d37a37, blob ae3b8af5f5176b35d8d0dbdf693504cecf1d4ea7.
// Separate OAuth grant, folder, format and application namespace.

import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import org.json.JSONObject
import java.io.InputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

// Only an app-scoped, short-lived Google authorization; never a NAXA+ login.
internal const val naxaBackupDriveScope="https://www.googleapis.com/auth/drive.file"
internal suspend fun <T> Task<T>.naxaBackupAwait():T = suspendCancellableCoroutine { c ->
    addOnCompleteListener { result ->
        if(c.isActive) {
            if(result.isSuccessful) c.resume(result.result)
            else if(result.isCanceled) c.cancel()
            else c.resumeWithException(result.exception ?: IllegalStateException("Authorization"))
        }
    }
}
internal fun validateNaxaDriveGrant(needsResolution:Boolean,scopes:Collection<String>,accessToken:String?):String {
    require(!needsResolution && scopes.contains(naxaBackupDriveScope)) { "Google Drive consent required" }
    return requireNotNull(accessToken).also { require(it.isNotBlank()&&it.length<=8192&&!it.any{c->c.isWhitespace()}) }
}
internal fun naxaBackupDriveToken(result:AuthorizationResult):String =
    validateNaxaDriveGrant(result.hasResolution(),result.grantedScopes,result.accessToken)
internal data class NaxaBackupDriveFile(val id:String,val name:String,val size:Long,val created:String)
internal class NaxaBackupDriveExpired:IllegalStateException("Google authorization expired")
internal class NaxaBackupDriveQuota:IllegalStateException("Google Drive quota")
internal class NaxaBackupDriveTemporary:java.io.IOException("Google Drive temporarily unavailable")
internal class NaxaBackupDriveConflict:IllegalStateException("Google Drive file already exists")
internal data class NaxaPendingUpload(val driveAccount:String,val parent:String,val id:String,val name:String,val archive:ByteArray)
internal fun driveRetryableRead(method:String,status:Int)=method=="GET" && (status==408||status==429||status in 500..599)
internal open class NaxaBackupDriveClient(owner:String,private val connection:(URL)->HttpURLConnection={it.openConnection() as HttpURLConnection},private val pause:(Long)->Unit={Thread.sleep(it)}) {
    init { require(isNaxaUuid(owner)) }
    private val namespace=java.security.MessageDigest.getInstance("SHA-256").digest(owner.lowercase().toByteArray()).joinToString(""){"%02x".format(it)}
    private val folderMarker="backup-folder-v1-"+namespace
    private val archiveMarker="encrypted-archive-v1-"+namespace
    private val base="https://www.googleapis.com/drive/v3/files"
    private val upload="https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name,createdTime"
    private val limit=NaxaPersonalArchive.MAX_ENVELOPE_BYTES
    private val folderQuery="trashed = false and mimeType = 'application/vnd.google-apps.folder' and appProperties has { key='naxa_plus' and value='$folderMarker' }"
    internal fun safeId(id:String):String { require(id.matches(Regex("[A-Za-z0-9_-]{1,200}")));return id }
    private fun enc(s:String)=URLEncoder.encode(s,"UTF-8")
    internal fun bounded(input:InputStream,max:Int):ByteArray=input.use { stream ->
        require(max>0)
        val out=ByteArrayOutputStream();val buf=ByteArray(8192)
        while(true){val n=stream.read(buf);if(n<0)break;require(out.size()+n<=max);out.write(buf,0,n)}
        out.toByteArray()
    }
    private fun request(token:String,url:String,method:String="GET",type:String?=null,body:ByteArray?=null,max:Int=2*1024*1024):ByteArray {
        require(token.isNotBlank()&&token.length<=8192&&!token.any{it.isWhitespace()})
        var attempt=0
        while(true){
        val c=connection(URL(url))
        try {
            c.instanceFollowRedirects=false;c.connectTimeout=15000;c.readTimeout=30000;c.requestMethod=method
            c.setRequestProperty("Authorization","Bearer "+token)
            if(body!=null){c.doOutput=true;c.setRequestProperty("Content-Type",requireNotNull(type));c.setFixedLengthStreamingMode(body.size);c.outputStream.use{it.write(body)}}
            val status=c.responseCode
            if(status==401)throw NaxaBackupDriveExpired()
            if(status==409)throw NaxaBackupDriveConflict()
            if(status==403){
                val detail=c.errorStream?.let{runCatching{bounded(it,65536).toString(Charsets.UTF_8)}.getOrNull()}.orEmpty()
                if(listOf("storageQuotaExceeded","dailyLimitExceeded","quotaExceeded").any{detail.contains(it)})throw NaxaBackupDriveQuota()
                if(detail.contains("rateLimitExceeded")||detail.contains("userRateLimitExceeded"))throw NaxaBackupDriveTemporary()
            }
            if(driveRetryableRead(method,status)||status==429||status in 500..599)throw NaxaBackupDriveTemporary()
            require(status in 200..299)
            return bounded(c.inputStream,max)
        }catch(e:java.io.IOException){
            if(method!="GET"||attempt>=2)throw e
            attempt++
        }finally{c.disconnect()}
        pause(attempt*1000L)
        }
    }
    private fun json(token:String,url:String,method:String="GET",type:String?=null,body:ByteArray?=null)=JSONObject(request(token,url,method,type,body).toString(Charsets.UTF_8))
    private fun query(token:String,q:String):List<JSONObject>{
        var page="";val all=mutableListOf<JSONObject>();val seen=mutableSetOf<String>()
        do {
            val url=base+"?q="+enc(q)+"&fields="+enc("nextPageToken,files(id,name,createdTime,size,mimeType,appProperties)")+"&pageSize=100&spaces=drive&orderBy="+enc("createdTime desc")+(if(page.isEmpty())"" else "&pageToken="+enc(page))
            val j=json(token,url);val rows=j.getJSONArray("files")
            for(i in 0 until rows.length()){all.add(rows.getJSONObject(i));require(all.size<=2000)}
            page=j.optString("nextPageToken","");require(page.isEmpty()||seen.add(page));require(seen.size<=20)
        }while(page.isNotEmpty())
        return all
    }
    private fun folder(token:String,create:Boolean):String?{
        val rows=query(token,folderQuery);require(rows.size<=1)
        if(rows.isNotEmpty())return safeId(rows[0].getString("id"))
        if(!create)return null
        val meta=JSONObject().put("name","NAXA+ — Sauvegardes").put("mimeType","application/vnd.google-apps.folder").put("appProperties",JSONObject().put("naxa_plus",folderMarker))
        return safeId(json(token,base+"?fields=id","POST","application/json",meta.toString().toByteArray()).getString("id"))
    }
    fun list(token:String):List<NaxaBackupDriveFile>{
        val parent=folder(token,false)?:return emptyList()
        return query(token,"trashed = false and '"+safeId(parent)+"' in parents and appProperties has { key='naxa_plus' and value='$archiveMarker' }").map {
            NaxaBackupDriveFile(safeId(it.getString("id")),it.getString("name"),it.optLong("size",-1),it.optString("createdTime"))
        }
    }
    fun account(token:String):String {
        // Stable Drive-specific permission ID; does not require a wider OAuth scope.
        val id=json(token,"https://www.googleapis.com/drive/v3/about?fields=user(permissionId)").getJSONObject("user").getString("permissionId")
        require(id.matches(Regex("[A-Za-z0-9_-]{1,200}")))
        return id
    }
    fun prepare(token:String,archive:ByteArray):NaxaPendingUpload{
        require(archive.size in 1..limit)
        val a=JSONObject(archive.toString(Charsets.UTF_8));require(a.getString("format")=="NAXA-PERSONAL-1"&&a.getString("ciphertext").isNotBlank()&&a.getString("kdf")=="PBKDF2-SHA256"&&a.getInt("iterations")==600000&&java.util.Base64.getDecoder().decode(a.getString("salt")).size==16&&java.util.Base64.getDecoder().decode(a.getString("iv")).size==12&&java.util.Base64.getDecoder().decode(a.getString("ciphertext")).size>=16)
        val account=account(token)
        val parent=requireNotNull(folder(token,true))
        val ids=json(token,base+"/generateIds?count=1&space=drive&type=files").getJSONArray("ids")
        require(ids.length()==1)
        val id=safeId(ids.getString(0))
        val name="NAXA+-"+java.time.Instant.now().toString().replace(':','-').replace('.','-')+".naxabackup"
        return NaxaPendingUpload(account,parent,id,name,archive)
    }
    fun put(token:String,archive:ByteArray):String=finish(token,prepare(token,archive))
    fun finish(token:String,pending:NaxaPendingUpload):String{
        val archive=pending.archive
        require(archive.size in 1..limit)
        require(account(token)==pending.driveAccount){"Wrong Google account"}
        val parent=requireNotNull(folder(token,false))
        require(parent==safeId(pending.parent))
        val id=safeId(pending.id)
        require(pending.name.matches(Regex("NAXA[+]-[A-Za-z0-9_-]+[.]naxabackup")))
        fun verified():String?{
            val saved=list(token).singleOrNull{it.id==id}?:return null
            require(saved.size==archive.size.toLong()&&saved.name==pending.name)
            val returned=request(token,base+"/"+id+"?alt=media",max=archive.size)
            require(java.security.MessageDigest.isEqual(returned,archive)){"Archive différente après envoi"}
            return saved.name
        }
        verified()?.let{return it}
        val boundary="naxa_plus_"+UUID.randomUUID()
        val meta=JSONObject().put("id",id).put("name",pending.name).put("parents",org.json.JSONArray().put(parent))
            .put("mimeType","application/json").put("appProperties",JSONObject().put("naxa_plus",archiveMarker))
        val out=ByteArrayOutputStream()
        out.write(("--"+boundary+"\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n"+meta+"\r\n--"+boundary+"\r\nContent-Type: application/json\r\n\r\n").toByteArray())
        out.write(archive);out.write(("\r\n--"+boundary+"--\r\n").toByteArray())
        try{
            val j=json(token,upload,"POST","multipart/related; boundary="+boundary,out.toByteArray())
            require(safeId(j.getString("id"))==id)
        }catch(_:NaxaBackupDriveConflict){
            // Same preallocated ID: success only if the bytes and owner marker verify.
        }
        return verified()?:throw NaxaBackupDriveTemporary()
    }
    fun get(token:String,id:String):ByteArray{
        val f=list(token).singleOrNull{it.id==safeId(id)}?:error("Archive")
        require(f.size in 1..limit.toLong())
        return request(token,base+"/"+safeId(id)+"?alt=media",max=f.size.toInt()).also{require(it.size.toLong()==f.size)}
    }
    // Token revocation does not require expanding scopes to obtain a Google account identity.
    fun revoke(token:String){
        require(token.isNotBlank()&&token.length<=8192&&!token.any{it.isWhitespace()})
        val c=connection(URL("https://oauth2.googleapis.com/revoke"))
        try{
            c.instanceFollowRedirects=false;c.connectTimeout=15000;c.readTimeout=15000;c.requestMethod="POST";c.doOutput=true
            c.setRequestProperty("Content-Type","application/x-www-form-urlencoded")
            val data=("token="+enc(token)).toByteArray();c.setFixedLengthStreamingMode(data.size);c.outputStream.use{it.write(data)}
            require(c.responseCode==200)
        }finally{c.disconnect()}
    }
}

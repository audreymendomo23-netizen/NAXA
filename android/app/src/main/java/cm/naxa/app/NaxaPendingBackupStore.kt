package cm.naxa.app

import android.content.Context
import android.util.AtomicFile
import org.json.JSONObject
import java.io.File
import java.util.Base64

/** Durable local queue. Stores only already encrypted archives, never a password or access token. */
internal class NaxaPendingBackupStore(context:Context,private val owner:String,private val lane:String="manual"){
    init{require(isNaxaUuid(owner)&&lane in setOf("manual","scheduled"))}
    private val directory=File(context.noBackupFilesDir,"naxa-drive-pending").apply{mkdirs()}
    private val file=AtomicFile(File(directory,owner.lowercase()+"-"+lane+".json"))
    fun load():NaxaPendingUpload?{
        if(!file.baseFile.exists())return null
        require(file.baseFile.length() in 1..NaxaPersonalArchive.MAX_QUEUE_BYTES)
        val j=JSONObject(file.readFully().toString(Charsets.UTF_8))
        require(j.getString("owner")==owner)
        val raw=j.getString("archive")
        require(raw.length<=NaxaPersonalArchive.MAX_QUEUE_BASE64_CHARS)
        val archive=Base64.getDecoder().decode(raw)
        require(archive.size in 1..NaxaPersonalArchive.MAX_ENVELOPE_BYTES)
        return NaxaPendingUpload(j.getString("account"),j.getString("parent"),j.getString("id"),j.getString("name"),archive)
    }
    fun save(value:NaxaPendingUpload){
        require(value.archive.size in 1..NaxaPersonalArchive.MAX_ENVELOPE_BYTES)
        check(load()==null){"Finish or discard pending archive first"}
        val raw=JSONObject().put("owner",owner).put("account",value.driveAccount).put("parent",value.parent).put("id",value.id)
            .put("name",value.name).put("archive",Base64.getEncoder().encodeToString(value.archive)).toString().toByteArray()
        require(raw.size<=NaxaPersonalArchive.MAX_QUEUE_BYTES)
        val output=file.startWrite()
        try{output.write(raw);file.finishWrite(output)}catch(e:Exception){file.failWrite(output);throw e}
    }
    fun clear(){file.delete()}
}

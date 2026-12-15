package cm.naxa.app
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Base64

/** Original personal prescription: no external URL, no server-side import. */
internal object NaxaBackupPrescription {
    const val MAX=3*1024*1024
    private fun sha(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}
    fun safePath(path:String,owner:String,pharmacy:String):List<String> {
        require(isNaxaUuid(owner)&&isNaxaUuid(pharmacy))
        val parts=path.split('/')
        require(parts.size==3&&parts[0]==owner&&parts[1]==pharmacy)
        require(parts[2].matches(Regex("[A-Za-z0-9_-]{1,120}\\.(pdf|jpg|jpeg|png)",RegexOption.IGNORE_CASE)))
        return parts
    }
    private fun check(bytes:ByteArray,mime:String,max:Int) {
        require(max in MAX..NaxaBackupExamFile.MAX)
        require(bytes.size in 12..max)
        when(mime){
            "application/pdf"->{
                require(bytes.copyOfRange(0,5).contentEquals("%PDF-".toByteArray(Charsets.US_ASCII)))
                require(bytes.takeLast(1024).toByteArray().toString(Charsets.US_ASCII).trimEnd().endsWith("%%EOF"))
            }
            "image/jpeg"->require(bytes[0]==0xff.toByte()&&bytes[1]==0xd8.toByte()&&bytes[bytes.lastIndex-1]==0xff.toByte()&&bytes.last()==0xd9.toByte())
            "image/png"->require(bytes.copyOfRange(0,8).contentEquals(byteArrayOf(0x89.toByte(),0x50,0x4e,0x47,0x0d,0x0a,0x1a,0x0a)))
            else->error("Unsupported original document")
        }
    }
    fun pack(id:String,mime:String,bytes:ByteArray,max:Int=MAX):JSONObject {
        require(isNaxaUuid(id));check(bytes,mime,max)
        return JSONObject().put("prescription_id",id).put("mime",mime).put("size",bytes.size).put("sha256",sha(bytes)).put("data",Base64.getEncoder().encodeToString(bytes))
    }
    fun bytes(doc:JSONObject,max:Int=MAX):ByteArray {
        require(max in MAX..NaxaBackupExamFile.MAX)
        require(doc.keys().asSequence().toSet()==setOf("prescription_id","mime","size","sha256","data"))
        require(isNaxaUuid(doc.getString("prescription_id")))
        val size=doc.getInt("size");require(size in 12..max)
        val raw=doc.getString("data");require(raw.length<=((max+2)/3)*4)
        val bytes=Base64.getDecoder().decode(raw)
        require(bytes.size==size&&doc.getString("sha256")==sha(bytes))
        check(bytes,doc.getString("mime"),max);return bytes
    }
    fun validate(doc:JSONObject):JSONObject{bytes(doc);return doc}
}

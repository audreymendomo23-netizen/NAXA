package cm.naxa.app

import org.json.JSONObject
import java.security.MessageDigest
import java.util.Base64

/** A personal copy of a verified paid cashier ticket; never a financial import. */
internal object NaxaBackupReceipt {
    private const val maxBytes=2*1024*1024
    private fun sha(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}
    private fun validPdf(bytes:ByteArray) {
        require(bytes.size in 12..maxBytes)
        require(bytes.copyOfRange(0,5).contentEquals("%PDF-".toByteArray(Charsets.US_ASCII)))
        require(bytes.takeLast(1024).toByteArray().toString(Charsets.US_ASCII).trimEnd().endsWith("%%EOF"))
    }
    fun pack(id:String,bytes:ByteArray):JSONObject {
        require(isNaxaUuid(id));validPdf(bytes)
        return JSONObject().put("reservation_id",id).put("mime","application/pdf")
            .put("size",bytes.size).put("sha256",sha(bytes)).put("pdf",Base64.getEncoder().encodeToString(bytes))
    }
    fun validate(doc:JSONObject):JSONObject { bytes(doc);return doc }
    fun bytes(doc:JSONObject):ByteArray {
        require(doc.keys().asSequence().toSet()==setOf("reservation_id","mime","size","sha256","pdf"))
        require(isNaxaUuid(doc.getString("reservation_id"))&&doc.getString("mime")=="application/pdf")
        val size=doc.getInt("size");require(size in 12..maxBytes)
        val encoded=doc.getString("pdf");require(encoded.length<=((maxBytes+2)/3)*4)
        val bytes=Base64.getDecoder().decode(encoded)
        require(bytes.size==size&&doc.getString("sha256")==sha(bytes))
        validPdf(bytes);return bytes
    }
}

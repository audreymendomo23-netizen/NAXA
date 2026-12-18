package cm.naxa.app

import org.json.JSONObject

/** Strict client ownership, published state, private storage path and original bytes.
 * Reuse the existing bounded PDF/JPEG/PNG validator; never reconstruct a result. */
internal object NaxaBackupExamFile {
    // Matches the exam-results bucket and exam_result_files size_bytes contract.
    const val MAX=10*1024*1024
    fun authorize(file:JSONObject,result:JSONObject,fileId:String,owner:String):List<String>{
        require(isNaxaUuid(fileId)&&isNaxaUuid(owner))
        val center=file.getString("center_id");val resultId=file.getString("result_id")
        require(isNaxaUuid(center)&&isNaxaUuid(resultId))
        require(file.getString("id")==fileId&&result.getString("id")==resultId&&result.getString("center_id")==center)
        require(result.getString("client_id")==owner&&result.getString("status")=="published")
        require(file.getLong("size_bytes") in 12L..MAX.toLong())
        require(file.getString("content_type") in setOf("application/pdf","image/jpeg","image/png"))
        val parts=file.getString("storage_path").split('/')
        require(parts.size==3&&parts[0]==center&&parts[1]==resultId)
        require(parts[2].matches(Regex("[0-9a-fA-F-]{36}_[A-Za-z0-9._-]{1,120}"))&&isNaxaUuid(parts[2].take(36)))
        return parts
    }
    fun pack(fileId:String,resultId:String,mime:String,bytes:ByteArray):JSONObject{
        require(isNaxaUuid(resultId))
        val doc=NaxaBackupPrescription.pack(fileId,mime,bytes,MAX)
        doc.remove("prescription_id")
        return doc.put("file_id",fileId).put("result_id",resultId)
    }
    fun bytes(doc:JSONObject):ByteArray{
        require(doc.keys().asSequence().toSet()==setOf("file_id","result_id","mime","size","sha256","data"))
        require(isNaxaUuid(doc.getString("result_id")))
        val copy=JSONObject()
        for(key in listOf("mime","size","sha256","data"))copy.put(key,doc.get(key))
        copy.put("prescription_id",doc.getString("file_id"))
        return NaxaBackupPrescription.bytes(copy,MAX)
    }
}

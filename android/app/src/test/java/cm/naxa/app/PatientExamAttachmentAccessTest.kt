package cm.naxa.app
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class PatientExamAttachmentAccessTest {
    private val owner="11111111-1111-4111-8111-111111111111"
    private val other="22222222-2222-4222-8222-222222222222"
    private val result="33333333-3333-4333-8333-333333333333"
    private val center="44444444-4444-4444-8444-444444444444"
    private val file="55555555-5555-4555-8555-555555555555"
    private val path="$center/$result/${file}_fictif.pdf"
    @Test fun onlyOwnPublishedResultAuthorizesItsPrivateAttachment() {
        val meta=JSONObject().put("id",file).put("center_id",center).put("result_id",result)
            .put("content_type","application/pdf").put("size_bytes",200).put("storage_path",path)
        fun row(client:String,status:String)=JSONObject().put("id",result).put("center_id",center)
            .put("client_id",client).put("status",status)
        assertEquals(path.split('/'),NaxaBackupExamFile.authorize(meta,row(owner,"published"),file,owner))
        assertTrue(runCatching{NaxaBackupExamFile.authorize(meta,row(other,"published"),file,owner)}.isFailure)
        assertTrue(runCatching{NaxaBackupExamFile.authorize(meta,row(owner,"draft"),file,owner)}.isFailure)
        assertTrue(runCatching{NaxaBackupExamFile.authorize(meta,row(owner,"withdrawn"),file,owner)}.isFailure)
        val bad=JSONObject(meta.toString()).put("storage_path","$center/$result/../fictif.pdf")
        assertTrue(runCatching{NaxaBackupExamFile.authorize(bad,row(owner,"published"),file,owner)}.isFailure)
    }
    @Test fun onlyValidIdentifiersBecomeActionsAndStoragePathIsNotProjected() {
        fun f(id:String)=JSONObject().put("id",id).put("file_name","Fictif.pdf")
        val rows=JSONArray().put(f(file)).put(f(file)).put(f("https://fixture.invalid"))
        assertEquals(listOf(PatientExamAttachment(file,"Fictif.pdf")),PatientExamResultsProjection.fileActions(rows))
        assertFalse(PatientExamResultsProjection.columns.contains("storage_path"))
    }
}

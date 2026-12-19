package cm.naxa.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NativePatientExamResultsProjectionTest {
    private val owner="11111111-1111-4111-8111-111111111111"
    private val other="22222222-2222-4222-8222-222222222222"
    private val result="33333333-3333-4333-8333-333333333333"

    private fun fixture(client: String=owner,status: String="published") =
        JSONObject().put("id",result).put("client_id",client).put("status",status)
            .put("title","Examen fictif").put("published_at","2026-12-19T11:20:00Z")
            .put("exam_result_contents",JSONObject().put("report_text","Compte rendu fictif")
                .put("conclusion",JSONObject.NULL).put("methodology","Méthode fictive"))
            .put("exam_result_files", JSONArray().put(JSONObject().put("file_name","pièce.pdf")))

    @Test fun projectsPublishedOwnResultWithoutStorageLink() {
        val projection = PatientExamResultsProjection
        val filters = projection.filters(owner).toMap()
        assertEquals("eq."+owner,filters["client_id"])
        assertEquals("eq.published",filters["status"])
        assertFalse(projection.columns.contains("storage_path"))
        val row = projection.decode(listOf(fixture()),owner).single()
        assertEquals("Compte rendu fictif",row.report)
        assertEquals("",row.conclusion)
        assertEquals("Méthode fictive",row.methodology)
        assertEquals(listOf("pièce.pdf"),row.fileNames)
    }

    @Test fun rejectsOtherPatientDraftWithdrawnAndDuplicates() {
        val projection = PatientExamResultsProjection
        for(row in listOf(fixture(client=other),fixture(status="draft"),fixture(status="withdrawn")))
            assertTrue(runCatching { projection.decode(listOf(row),owner) }.isFailure)
        assertTrue(runCatching { projection.decode(listOf(fixture(),fixture()),owner) }.isFailure)
    }
}

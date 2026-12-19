package cm.naxa.app

import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class PatientPrescriptionTransportTest {
    private val owner="41c7c975-bf55-4c52-92ff-daa252cc262d"
    private val pharmacy="8fff324a-70e5-4898-baa4-37563c072996"
    private val row="8807c044-da82-4b6d-8959-e2ac6ff4b174"
    private val root="https://fixture.invalid".toHttpUrl()
    private val pdf="%PDF-1.7\nfixture".toByteArray()
    private fun client(seen:MutableList<Request>, codes:List<Int>)=OkHttpClient.Builder().addInterceptor { chain ->
        val request=chain.request()
        seen.add(request)
        val n=seen.size
        val status=codes[n-1]
        Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
            .code(status).message("fixture")
            .body((if(n==1) "{}" else "\""+row+"\"").toResponseBody("application/json".toMediaType()))
            .build()
    }.build()
    private fun body(request:Request)=Buffer().apply { request.body!!.writeTo(this) }.readUtf8()
    @Test fun submitsPrivateOwnedFileThenExistingRpcWithSameSession() = runBlocking {
        val seen=mutableListOf<Request>()
        submitPatientPrescription(client(seen,listOf(200,200)),root,"fixture-key","fixture-token",
            owner,pharmacy,"application/pdf",pdf,"  note fictive  ") { true }
        assertEquals(2,seen.size)
        val upload=seen[0]
        assertEquals("POST",upload.method)
        assertEquals("application/pdf",upload.body!!.contentType().toString())
        assertEquals("false",upload.header("x-upsert"))
        assertEquals(String(pdf),body(upload))
        val prefix="/storage/v1/object/naxa-client-prescriptions/"
        assertTrue(upload.url.encodedPath.startsWith(prefix+owner+"/"+pharmacy+"/"))
        val submit=seen[1]
        assertEquals("/rest/v1/rpc/naxa_client_soumettre_ordonnance",submit.url.encodedPath)
        val json=JSONObject(body(submit))
        assertEquals(pharmacy,json.getString("p_pharmacie"))
        assertEquals(upload.url.encodedPath.removePrefix(prefix),json.getString("p_document_path"))
        assertEquals("note fictive",json.getString("p_note"))
        assertTrue(seen.all { it.header("Authorization")=="Bearer fixture-token" &&
            it.header("apikey")=="fixture-key" && it.url.host=="fixture.invalid" })
    }
    @Test fun refusedUploadNeverCallsRpc() = runBlocking {
        val seen=mutableListOf<Request>()
        val error=runCatching {
            submitPatientPrescription(client(seen,listOf(403)),root,"key","token",
                owner,pharmacy,"application/pdf",pdf,"") { true }
        }.exceptionOrNull()
        assertTrue(error is IOException)
        assertEquals(1,seen.size)
    }
    @Test fun changedSessionNeverCallsRpc() = runBlocking {
        val seen=mutableListOf<Request>()
        val error=runCatching {
            submitPatientPrescription(client(seen,listOf(200)),root,"key","token",
                owner,pharmacy,"application/pdf",pdf,"") { false }
        }.exceptionOrNull()
        assertTrue(error is IllegalStateException)
        assertEquals(1,seen.size)
    }
}

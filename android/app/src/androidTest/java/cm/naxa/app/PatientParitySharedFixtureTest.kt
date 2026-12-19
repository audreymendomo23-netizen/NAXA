package cm.naxa.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONObject
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class PatientParitySharedFixtureTest {
    private val http=OkHttpClient()
    private val user="11111111-1111-4111-8111-111111111111"
    private val thread="22222222-2222-4222-8222-222222222222"
    private val alien="44444444-4444-4444-8444-444444444444"
    private val base="http://10.0.2.2:8765/"
    private fun access(path:String, filters:Map<String,String>, json:JSONObject?=null):String {
        val u=base.toHttpUrl().newBuilder().addPathSegments("rest/v1/"+path)
        filters.forEach { (key,value) -> u.addQueryParameter(key,value) }
        val req=Request.Builder().url(u.build()).header("Authorization","Bearer owner")
        if(json!=null) req.post(json.toString().toRequestBody("application/json".toMediaType()))
        return http.newCall(req.build()).execute().use{
            if(!it.isSuccessful) throw IOException("Fixture HTTP ${it.code}")
            requireNotNull(it.body).string()
        }
    }
    private fun read(table:String,columns:String,filters:Array<out Pair<String,String>>):List<JSONObject> {
        val a=JSONArray(access(table,filters.toMap()+("select" to columns)))
        return List(a.length()){ a.getJSONObject(it) }
    }
    @Test fun androidReadsWebReplyThenWritesSharedStateAndRefusesForeignRows() = runBlocking {
        val repo=PatientInboxRepository(user,"client",::read,{name,args->access("rpc/"+name,emptyMap(),args)})
        assertEquals(listOf(thread),repo.threads(false).map{it.getString("id")})
        assertTrue(repo.open(thread).any{it.getString("corps")=="Web fictif"})
        assertTrue(runCatching { repo.reply(alien,"Refus attendu") }.isFailure)
        repo.reply(thread,"Android fictif")
        repo.archive(thread,true)
        assertEquals(listOf(thread),repo.threads(true).map{it.getString("id")})
        val projection=PatientExamResultsProjection
        val rows=read("exam_results",projection.columns,projection.filters(user))
        assertEquals("Rapport fictif",projection.decode(rows,user).single().report)
        assertTrue(read("exam_results",projection.columns,arrayOf("id" to "eq."+alien)).isEmpty())
        assertTrue(read("exam_results",projection.columns,arrayOf("id" to "eq."+thread,"status" to "eq.draft")).isEmpty())
    }
}

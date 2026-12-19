package cm.naxa.app

import kotlinx.coroutines.runBlocking
import okhttp3.Request
import okio.Buffer
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class NativeFavoritesTransportTest {
    private val clientA="11111111-1111-4111-8111-111111111111"
    private val clientB="22222222-2222-4222-8222-222222222222"
    private val product="33333333-3333-4333-8333-333333333333"

    private class Fixture {
        val saved=mutableMapOf<Pair<String,String>,JSONObject>()
        var requests=0
        fun authenticated(subject: String, declaredUser: String = subject) =
            NativeFavoritesTransport("https://example.invalid",declaredUser) { builder ->
                val request=builder.header("Authorization","Bearer fixture:$subject").build()
                respond(subject,request)
            }
        private fun respond(subject: String, request: Request): String {
            requests++
            assertEquals("/rest/v1/favoris_client",request.url.encodedPath)
            assertEquals("Bearer fixture:$subject",request.header("Authorization"))
            val accountFilter=request.url.queryParameter("user_id")
            val ref=request.url.queryParameter("produit_ref")?.removePrefix("eq.")
            return when (request.method) {
                "POST" -> {
                    val buffer=Buffer()
                    requireNotNull(request.body).writeTo(buffer)
                    val row=JSONObject(buffer.readUtf8())
                    if(row.getString("user_id")!=subject) throw IOException("403")
                    assertEquals("user_id,produit_ref",request.url.queryParameter("on_conflict"))
                    assertEquals("resolution=ignore-duplicates,return=minimal",request.header("Prefer"))
                    assertEquals(row.getString("produit_id"),row.getString("produit_ref"))
                    saved.putIfAbsent(subject to row.getString("produit_ref"),row)
                    ""
                }
                "GET" -> {
                    if (accountFilter!="eq.$subject") throw IOException("403")
                    JSONArray(saved.filterKeys { it.first==subject && (ref==null || it.second==ref) }.values).toString()
                }
                "DELETE" -> {
                    if (accountFilter!="eq.$subject") throw IOException("403")
                    saved.remove(subject to requireNotNull(ref))
                    ""
                }
                else -> error("unexpected HTTP method")
            }
        }
    }

    @Test fun favoriteIsIdempotentAndRemovalIsAccountScoped() = runBlocking {
        val server=Fixture()
        val a=server.authenticated(clientA)
        val b=server.authenticated(clientB)
        val medicine=JSONObject().put("id",product).put("nom","Produit synthétique")
        a.add(medicine)
        a.add(medicine)
        assertEquals(listOf(product),a.read().map { it.getString("produit_ref") })
        assertTrue(b.read().isEmpty())
        b.add(medicine)
        a.remove(product)
        a.remove(product)
        assertTrue(a.read(product).isEmpty())
        assertEquals(product,b.read(product).single().getString("produit_ref"))
        assertEquals(1,server.saved.size)
    }

    @Test fun rejectedAccountCannotWriteReadOrRemoveAnothersFavorite() = runBlocking {
        val server=Fixture()
        val a=server.authenticated(clientA)
        val denied=server.authenticated(clientB,clientA)
        val medicine=JSONObject().put("id",product).put("nom","Produit synthétique")
        a.add(medicine)
        suspend fun assertDenied(block: suspend () -> Unit) {
            try { block(); fail("expected a 403") }
            catch (e: IOException) { assertEquals("403",e.message) }
        }
        assertDenied { denied.add(medicine) }
        assertDenied { denied.read(product) }
        assertDenied { denied.remove(product) }
        assertEquals(product,a.read(product).single().getString("produit_ref"))
        assertEquals(1,server.saved.size)
    }
}

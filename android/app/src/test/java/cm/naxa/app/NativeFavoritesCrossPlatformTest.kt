package cm.naxa.app
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class NativeFavoritesCrossPlatformTest {
    @Test fun realClientAdaptersShareAuthoritativeFixture() = runBlocking {
        val root=System.getenv("NAXA_CROSS_FAV_ROOT")
        assumeTrue("recette CI isolée : runner Node 22 requis", !root.isNullOrBlank())
        val account="11111111-1111-4111-8111-111111111111"
        val other="22222222-2222-4222-8222-222222222222"
        val product="33333333-3333-4333-8333-333333333333"
        val rows=linkedMapOf<Pair<String,String>,JSONObject>()
        var writes=0
        val server=HttpServer.create(InetSocketAddress("127.0.0.1",0),0)
        val temp=Files.createTempDirectory("naxa-favorites")
        server.createContext("/rest/v1/favoris_client") { q ->
            var code=200
            val response=try {
                val subject=q.requestHeaders.getFirst("Authorization").removePrefix("Bearer ")
                val params=q.requestURI.query.orEmpty().split("&").filter { "=" in it }.associate { it.substringBefore("=") to it.substringAfter("=") }
                val ref=params["produit_ref"]?.removePrefix("eq.")
                synchronized(rows) {
                    when (q.requestMethod) {
                        "POST" -> {
                            val body=JSONObject(q.requestBody.bufferedReader().use { it.readText() })
                            if (subject!=body.getString("user_id") || subject !in listOf(account,other)) throw SecurityException()
                            check(params["on_conflict"]=="user_id,produit_ref")
                            writes++
                            rows.putIfAbsent(subject to body.getString("produit_ref"),body)
                            "{}"
                        }
                        "GET" -> {
                            if (params["user_id"]!="eq.$subject" || subject !in listOf(account,other)) throw SecurityException()
                            JSONArray(rows.filterKeys { it.first==subject && (ref==null || it.second==ref) }.values).toString()
                        }
                        "DELETE" -> {
                            if (params["user_id"]!="eq.$subject" || subject !in listOf(account,other)) throw SecurityException()
                            rows.remove(subject to requireNotNull(ref))
                            "{}"
                        }
                        else -> error("méthode imprévue")
                    }
                }
            } catch (_: SecurityException) { code=403; "{}" }
              catch (_: Exception) { code=500; "{}" }
            val bytes=response.toByteArray()
            q.responseHeaders.set("Content-Type","application/json")
            q.sendResponseHeaders(code,bytes.size.toLong())
            q.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val endpoint="http://127.0.0.1:"+server.address.port
            val client=OkHttpClient()
            fun transport(subject: String, expected: String=subject) = NativeFavoritesTransport(endpoint,expected) { request ->
                client.newCall(request.header("Authorization","Bearer $subject").build()).execute().use {
                    if (!it.isSuccessful) throw java.io.IOException("HTTP "+it.code)
                    requireNotNull(it.body).string()
                }
            }
            fun web(user: String, step: String) {
                val log=Files.createTempFile(temp,"node",".log").toFile()
                val process=ProcessBuilder("node","scripts/qa-favorites-cross-platform.cjs",endpoint,user,step,
                    temp.resolve("same-browser-cache.json").toString(),product).directory(Path.of(requireNotNull(root)).toFile())
                    .redirectErrorStream(true).redirectOutput(log).start()
                if (!process.waitFor(18,TimeUnit.SECONDS)) { process.destroyForcibly(); fail("Node timeout") }
                assertEquals(log.readText(),0,process.exitValue())
            }
            val android=transport(account)
            web(account,"add")
            assertEquals(product,android.read(product).single().getString("produit_ref"))
            assertTrue(transport(other).read().isEmpty())
            try { transport(other,account).remove(product); fail("suppression hors compte acceptée") }
            catch (e: java.io.IOException) { assertEquals("HTTP 403",e.message) }
            assertEquals(1,android.read().size)
            android.remove(product)
            web(account,"absent")
            synchronized(rows) { assertEquals(1,writes) }
            web(account,"add")
            web(account,"add")
            assertEquals(1,android.read().size)
            synchronized(rows) { assertEquals(2,writes) }
            web(other,"absent")
            assertEquals(1,android.read().size)
        } finally {
            server.stop(0)
            temp.toFile().deleteRecursively()
        }
        Unit
    }
}

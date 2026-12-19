package cm.naxa.app
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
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
        val temp=Files.createTempDirectory("naxa-favorites")
        val portFile=temp.resolve("ready-port")
        val nodeLog=temp.resolve("server.log").toFile()
        val server=ProcessBuilder("node","scripts/qa-favorites-http-fixture.cjs",portFile.toString(),account,other)
            .directory(Path.of(requireNotNull(root)).toFile()).redirectErrorStream(true).redirectOutput(nodeLog).start()
        try {
            val deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(10)
            while (!Files.exists(portFile) && server.isAlive && System.nanoTime()<deadline) Thread.sleep(50)
            assertTrue(nodeLog.readText(),Files.exists(portFile))
            val endpoint="http://127.0.0.1:"+Files.readString(portFile).trim()
            val client=OkHttpClient()
            fun writes() = client.newCall(okhttp3.Request.Builder().url("$endpoint/__writes").build()).execute().use {
                check(it.isSuccessful)
                requireNotNull(it.body).string().toInt()
            }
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
            assertEquals(1,writes())
            web(account,"add")
            web(account,"add")
            assertEquals(1,android.read().size)
            assertEquals(2,writes())
            web(other,"absent")
            assertEquals(1,android.read().size)
        } finally {
            server.destroyForcibly()
            server.waitFor(5,TimeUnit.SECONDS)
            temp.toFile().deleteRecursively()
        }
        Unit
    }
}

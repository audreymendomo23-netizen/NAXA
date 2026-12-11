package cm.naxa.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class NativePatientReplayAuthTest {
    @Test fun realSessionAndRouteIsolation() = runBlocking {
        assertEquals("https://pwfftcsjyeibxxqhwysw.supabase.co", BuildConfig.SUPABASE_URL)
        assertEquals("http://10.0.2.2:3000", BuildConfig.NAXA_BASE_URL)
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val fixtureFile = File(ctx.filesDir, "bulk02-replay-session.json")
        val fixture = JSONObject(fixtureFile.readText())
        assertTrue(fixtureFile.delete())
        val store = SecureTokenStore(ctx)
        store.clear()
        val auth = AuthRepository(store)
        try {
            val session = auth.signIn(fixture.getString("email"), fixture.getString("password"))
            assertEquals(fixture.getString("id"), session.profile.userId)
            assertEquals("client", session.profile.effectiveRole)
            assertEquals("client", session.profile.activeWorkspace)
            assertTrue(session.profile.ageVerified)
            assertEquals(session.profile.userId, auth.restoreSession()?.userId)
            val token = auth.currentAccessToken()
            val http = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).build()
            val nonexistent = UUID.randomUUID().toString()
            fun check(path: String, bearer: String?, status: Int, post: JSONObject? = null) {
                val req = Request.Builder().url(BuildConfig.NAXA_BASE_URL + path)
                if (bearer != null) req.header("Authorization", "Bearer " + bearer)
                if (post == null) req.get() else req.post(post.toString().toRequestBody("application/json".toMediaType()))
                http.newCall(req.build()).execute().use { assertEquals(path.substringBeforeLast('/'), status, it.code) }
            }
            val confirmation = "/api/client/paiements/livraison/confirmation/$nonexistent"
            val pay = "/api/pay/$nonexistent"
            check(confirmation, token, 404)
            check(pay, token, 404)
            check(confirmation, "invalid-lab-token", 401)
            check(pay, "invalid-lab-token", 401)
            check("/api/client/paiements/livraison/share", token, 409, JSONObject()
                .put("reservationId", nonexistent).put("canal", "mtn_momo").put("smsText", "LAB"))
            check("/api/v1/auth/session", token, 200)
            auth.signOut()
            assertNull(store.read())
            assertNull(auth.restoreSession())
        } finally {
            auth.signOut()
            fixtureFile.delete()
        }
        Unit
    }
}

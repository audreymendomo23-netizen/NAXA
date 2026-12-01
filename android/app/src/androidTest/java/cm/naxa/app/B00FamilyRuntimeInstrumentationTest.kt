package cm.naxa.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

@RunWith(AndroidJUnit4::class)
class B00FamilyRuntimeInstrumentationTest {
    @Test fun actualGatewayAndEncryptedSessionLifecycle() = runBlocking {
        assertEquals("http://10.0.2.2:3000", BuildConfig.NAXA_BASE_URL)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = SecureTokenStore(context)
        val auth = AuthRepository(store)
        store.clear()
        try {
            val first = auth.signIn("b00-runtime@example.invalid", "B00LocalFixtureOnly!2026")
            assertTrue(first.refreshToken.startsWith("naxa_"))
            assertEquals(first.profile.userId, auth.restoreSession()?.userId)
            // Deliberately unusable access JWT, valid real refresh token, forces actual repository renewal.
            store.save("expired-fixture-token", first.refreshToken)
            assertEquals(first.profile.userId, auth.restoreSession()?.userId)
            val renewed = requireNotNull(store.read())
            assertTrue(renewed.second.startsWith("naxa_"))
            assertNotEquals(first.refreshToken, renewed.second)
            val request = Request.Builder()
                .url(BuildConfig.NAXA_BASE_URL + "/api/v1/auth/family?operation=logout%3Alocal")
                .header("Authorization", "Bearer " + renewed.first)
                .post("".toRequestBody(null)).build()
            OkHttpClient().newCall(request).execute().use { assertEquals(204, it.code) }
            assertNull(auth.restoreSession())
            assertNull(store.read())
            val second = auth.signIn("b00-runtime@example.invalid", "B00LocalFixtureOnly!2026")
            assertEquals(first.profile.userId, second.profile.userId)
            auth.signOut()
            assertNull(store.read())
        } finally { store.clear() }
    }
}

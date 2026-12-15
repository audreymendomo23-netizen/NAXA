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
        assertEquals("http://127.0.0.1:3000", BuildConfig.NAXA_BASE_URL)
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
            // Actual authenticated PostgREST restore, using only the disposable Replay owner.
            val operations=NativeOperations(auth,session.profile)
            operations.saveAddress("Adresse initiale de recette","Douala","Laboratoire","")
            val expected=operations.backupAddressForRestore()
            val archived=JSONObject().put("adresse_defaut","Adresse restaurée de recette")
                .put("ville_defaut","Yaoundé").put("quartier","Laboratoire").put("repere_defaut","")
            operations.restoreBackupAddress(expected,archived)
            val restored=operations.backupAddressForRestore()
            assertEquals("Adresse restaurée de recette",restored.getString("adresse_defaut"))
            assertEquals("Yaoundé",restored.getString("ville_defaut"))
            assertTrue("A stale preview must be rejected",runCatching{
                operations.restoreBackupAddress(expected,archived)
            }.isFailure)
            assertEquals("Adresse restaurée de recette",operations.backupAddressForRestore().getString("adresse_defaut"))
            val wrongOwner=JSONObject(restored.toString()).put("user_id",UUID.randomUUID().toString())
            assertTrue("Cross-owner restore must be rejected",runCatching{
                operations.restoreBackupAddress(wrongOwner,archived)
            }.isFailure)
            operations.saveAddress("Adresse concurrente de recette","Douala","","")
            assertTrue("A concurrent update must not be overwritten",runCatching{
                operations.restoreBackupAddress(restored,archived)
            }.isFailure)
            assertEquals("Adresse concurrente de recette",operations.backupAddressForRestore().getString("adresse_defaut"))
            android.util.Log.i("NaxaBulk02Replay","DRIVE_ADDRESS_RESTORE_CONFLICT_OWNER_PASS")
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
            // Real recipient-side endpoints must not confuse an authenticated Patient with an enrolled Pharmacy.
            val deviceId = UUID.randomUUID().toString()
            val deviceToken = "synthetic-test-token-not-enrolled-00000000"
            val registration = JSONObject().put("workspace", "pharmacie").put("installationId", UUID.randomUUID().toString()).put("deviceName", "BULK02 LAB")
            val consent = JSONObject().put("deviceId", deviceId).put("deviceToken", deviceToken).put("enabled", true)
            val merchant = JSONObject().put("deviceId", deviceId).put("deviceToken", deviceToken).put("canal", "mtn_momo")
                .put("senderOriginAddress", "MobileMoney").put("smsText", "SMS bénéficiaire synthétique de recette")
                .put("smsReceivedAt", java.time.Instant.now().toString())
            val recipientRoutes = listOf(
                "/api/paiements/android-device" to registration,
                "/api/paiements/android-device/sms-consent" to consent,
                "/api/paiements/android-sms" to merchant
            )
            recipientRoutes.forEach { (path, body) ->
                check(path, null, 401, body)
                check(path, "invalid-lab-token", 401, body)
                check(path, token, 403, body)
            }
            check("/api/paiements/android-sms", token, 400, JSONObject(merchant.toString()).put("senderOriginAddress", "Unknown"))
            check("/api/v1/auth/session", token, 200)
            val orderId = fixture.getString("orderId")
            val reference = fixture.getString("reference")
            val repo = NativePatientOrderActionsRepository(auth)
            assertEquals("not_submitted", repo.confirmation(orderId).getString("status"))
            val details = repo.paymentDetails(orderId)
            assertEquals(2500, details.getInt("total"))
            assertEquals("mtn_momo", details.getString("canal"))
            assertEquals("000000", details.getString("merchant_code"))
            assertEquals(details.getString("payment_intent_id"), repo.paymentDetails(orderId).getString("payment_intent_id"))
            val date = java.time.LocalDateTime.now(java.time.ZoneOffset.UTC)
                .format(java.time.format.DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss"))
            val sms = "Votre paiement de 2 500 FCFA à Pharmacie NAXA (237000000000) a été finalisé à $date. Identifiant de transaction financière : $reference"
            repo.sharePayerSms(orderId, "mtn_momo", sms)
            val after = repo.confirmation(orderId)
            // The parser canonicalizes the case; preserve exact punctuation and digits.
            assertEquals(reference.lowercase(java.util.Locale.ROOT), after.getString("transactionReference").lowercase(java.util.Locale.ROOT))
            assertEquals("awaiting_merchant_sms", after.getString("status"))
            check("/api/pay/$orderId", token, 409)
            android.util.Log.i("NaxaBulk02Replay", "POSITIVE_HTTP_PAYER_SMS_PASS")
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

package cm.naxa.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId

/** Real HTTP from an API 35 emulator to a synthetic loopback server.
 * No production/Replay credential, operator call or actual patient data. */
@RunWith(AndroidJUnit4::class)
class NativePatientBulk02TransportTest {
    private val order = "11111111-1111-4111-8111-111111111111"
    private val mission = "22222222-2222-4222-8222-222222222222"
    private val pharmacy = "33333333-3333-4333-8333-333333333333"
    private val product = "44444444-4444-4444-8444-444444444444"
    private val client = "55555555-5555-4555-8555-555555555555"
    private val credit = "66666666-6666-4666-8666-666666666666"
    private fun verifyLab() {
        assertEquals("http://10.0.2.2:8765", BuildConfig.SUPABASE_URL)
        assertEquals(BuildConfig.SUPABASE_URL, BuildConfig.NAXA_BASE_URL)
        assertEquals("bulk02-lab-anon", BuildConfig.SUPABASE_ANON_KEY)
    }
    @Test fun paymentTrackingAndReceipt() = runBlocking {
        verifyLab()
        val repo = NativePatientOrderActionsRepository { "bulk02-lab-token" }
        assertEquals("not_submitted", repo.confirmation(order).getString("status"))
        repo.chooseMode(order, "mtn_marchand")
        val details = repo.paymentDetails(order)
        assertEquals(2500, details.getInt("total"))
        assertEquals("123456", details.getString("merchant_code"))
        repo.declare(order, "mtn_momo", 2500, "LAB-REFERENCE", "", "2026-12-11T05:00:00Z")
        repo.sharePayerSms(order, "mtn_momo", "BULK02 synthetic SMS only")
        val position = repo.tracking(order)!!
        assertEquals(mission, position.getString("mission_id"))
        assertEquals(4.05, position.getJSONArray("events").getJSONObject(0).getDouble("latitude"), 0.00001)
        repo.confirmReceipt(mission, "x".repeat(500))
        Unit
    }
    @Test fun invalidBearerAndFalseMutationRejected() = runBlocking {
        verifyLab()
        val denied = NativePatientOrderActionsRepository { "bulk02-denied-token" }
        try {
            denied.paymentDetails(order)
            fail("Unauthorized request accepted")
        } catch (_: IOException) { }
        val falseMutation = NativePatientOrderActionsRepository { "bulk02-false-token" }
        try {
            falseMutation.confirmReceipt(mission, "")
            fail("False server acknowledgement accepted")
        } catch (_: IOException) { }
        Unit
    }
    @Test fun embeddedMapUrlPrivacyAndBounds() {
        verifyLab()
        val uri = android.net.Uri.parse(NativeDeliveryMapUrl.build(4.05, 9.7))
        assertTrue(NativeDeliveryMapUrl.allowedPage(uri))
        assertEquals("4.050000,9.700000", uri.getQueryParameter("marker"))
        assertFalse(NativeDeliveryMapUrl.allowedPage(android.net.Uri.parse("https://example.invalid/export/embed.html")))
        assertFalse(NativeDeliveryMapUrl.allowedPage(android.net.Uri.parse("http://www.openstreetmap.org/export/embed.html")))
        assertFalse(NativeDeliveryMapUrl.allowedPage(android.net.Uri.parse("https://www.openstreetmap.org/other")))
        assertTrue(runCatching { NativeDeliveryMapUrl.build(Double.NaN, 9.7) }.isFailure)
    }
    @Test fun actualProofBytesAndRecovery() = runBlocking {
        verifyLab()
        val repo = NativePatientCreditRepository { "bulk02-lab-token" }
        val path = repo.newProofPath(client, "application/pdf")
        val bytes = "%PDF-1.7\nBULK02 synthetic file\n%%EOF\n".toByteArray()
        val line = NativeCartLine(product, "Produit fictif", pharmacy, "Pharmacie fictive", 2, 1000L, 1)
        val date = LocalDate.now(ZoneId.of("Africa/Douala")).plusDays(2).toString()
        assertEquals(credit, repo.submit(pharmacy, path, NativeCreditProof("application/pdf", bytes), listOf(line), "237600000001", date))
        assertEquals(credit, repo.recover(pharmacy, path))
        val history = repo.history(client)
        assertEquals(3, history.size)
        assertEquals(credit, history[0].getJSONObject(0).getString("id"))
        Unit
    }
}

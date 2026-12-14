package cm.naxa.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class NativePublicUniversesTest {
    @Test fun publicMarketsExcludePrivateHistoryAndUseCanonicalSlugs() {
        assertEquals(listOf("parapharmacie", "bebe-maman", "examens", "prestations"),
            publicMarketUniverses.map { it.publicUniverseSlug() })
        assertFalse(Market.HISTORY in publicMarketUniverses)
        assertFalse(Market.DUTY in publicMarketUniverses)
    }

    private fun legacy(market: Market) = JSONObject()
        .put("product_id", "f21d9ad2-9c94-48ed-96bf-27cdb7891788")
        .put("partner_id", "d21d9ad2-9c94-48ed-96bf-27cdb7891788")
        .put("universe_slug", market.slug)
        .put("name", "Savon doux")
        .put("category", "Hygiène")
        .put("price_fcfa", 1000)
        .put("available_quantity", 3)

    @Test fun legacyBabyRetainsBothIdentifiersButCannotBeReserved() {
        val input = legacy(Market.BABY).put("pharmacie_id", "a21d9ad2-9c94-48ed-96bf-27cdb7891788")
        val row = legacyPublicCatalog(listOf(input), Market.BABY).single()
        assertTrue(row.optBoolean("native_read_only"))
        assertEquals("pharmacie", row.getString("owner_type"))
        assertEquals(input.getString("pharmacie_id"), row.getString("owner_id"))
        assertEquals(input.getString("partner_id"), row.getString("partner_id"))
        assertFalse(input.has("native_read_only"))
        assertTrue(runCatching { reservationBody(Market.BABY, listOf(row), mapOf(row.itemKey() to 1)) }.isFailure)
    }

    @Test fun legacyCatalogFailsClosedForInvalidOwnerAndRestrictedProduct() {
        assertTrue(legacyPublicCatalog(listOf(legacy(Market.BABY)), Market.BABY).isEmpty())
        assertTrue(legacyPublicCatalog(listOf(legacy(Market.PARA).put("name", "Paracetamol")), Market.PARA).isEmpty())
        val valid = legacyPublicCatalog(listOf(legacy(Market.PARA)), Market.PARA).single()
        assertEquals("parapharmacie", valid.getString("owner_type"))
        assertTrue(valid.optBoolean("native_read_only"))
    }
}

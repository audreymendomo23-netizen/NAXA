package cm.naxa.app
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class CounterStockExpressTest {
    private val id="f21d9ad2-9c94-48ed-96bf-27cdb7891788"
    private fun product(code:String="1234567890123",qty:Int=5)=JSONObject()
        .put("produit_id",id).put("code_barre",code).put("quantite",qty).put("prix",1000)
    @Test fun expressOnlyAcceptsUniqueExactAvailableCode() {
        assertNotNull(expressCandidate(JSONArray().put(product()),"1234567890123"))
        assertNull(expressCandidate(JSONArray(),"1234567890123"))
        assertNull(expressCandidate(JSONArray().put(product()).put(product()),"1234567890123"))
        assertNull(expressCandidate(JSONArray().put(product(qty=0)),"1234567890123"))
        assertNull(expressCandidate(JSONArray().put(product("other")),"1234567890123"))
        assertNull(expressCandidate(JSONArray().put(product().put("prix",-1)),"1234567890123"))
        assertNull(expressCandidate(JSONArray().put(product().put("produit_id","invalid")),"1234567890123"))
    }
    @Test fun quantityAggregatesSeparateLotLinesForRepeatedScans() {
        val rows=JSONArray().put(JSONObject().put("produit_id",id).put("quantite",2))
            .put(JSONObject().put("produit_id",id).put("quantite",1))
            .put(JSONObject().put("produit_id","other").put("quantite",9))
        assertEquals(3,counterProductQuantity(JSONObject().put("vente_lignes",rows),id))
    }
    @Test fun speechSearchUsesEveryTermWithoutInjectingFilterGrammar() {
        assertEquals(listOf("Doliprane","500","mg"),stockSearchTerms("Doliprane 500 mg"))
        val filter=requireNotNull(stockSearchFilter("Doliprane 500 mg"))
        assertTrue(filter.contains("nom.ilike.*Doliprane*"))
        assertTrue(filter.contains("dosage.ilike.*500*"))
        assertEquals(null,stockSearchFilter("(),*%"))
        assertEquals(listOf("abc","def"),stockSearchTerms("abc),(*def"))
    }
    @Test fun fefoExcludesBlockedExpiredEmptyAndUnknownDates() {
        val today=LocalDate.of(2026,12,14)
        val lots=listOf(
            NativeStockLot("expired",4,today.minusDays(1),"A",false),
            NativeStockLot("blocked",4,today,"B",true),
            NativeStockLot("empty",0,today,"C",false),
            NativeStockLot("unknown",3,null,"D",false),
            NativeStockLot("later",8,today.plusDays(8),"E",false),
            NativeStockLot("first",2,today.plusDays(1),"F",false))
        assertEquals("first",priorityStockLot(lots,today)?.number)
        assertEquals(null,priorityStockLot(lots.take(4),today))
    }
}

package cm.naxa.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class NativeParityC2PrecisionTest {
    @Test fun noGpsPreservesCatalogueAndUnknownCoordinatesSortLast() {
        val far = JSONObject().put("name","far").put("latitude",5.0).put("longitude",9.8)
        val near = JSONObject().put("name","near").put("latitude",4.1).put("longitude",9.8)
        val unknown = JSONObject().put("name","unknown")
        val source = listOf(unknown,far,near)
        val origin = NaxaCoordinates(4.0,9.8)
        assertEquals(source,filterNativeExams(source,"","","","distance"))
        assertEquals(listOf(near,far,unknown),filterNativeExams(source,"","","","distance",origin))
        assertNull(examDistanceKm(origin,unknown))
        assertTrue(examDistanceKm(origin,near)!! in 10.0..12.0)
    }

    @Test fun unknownAmbiguousOrDifferentBarcodeNeverResolvesToProduct() {
        val expected = "12345670"
        val id = "00000000-0000-4000-8000-000000000001"
        val row = JSONObject().put("status","matched").put("productId",id)
            .put("name","Boîte de test").put("gtin",expected)
        assertEquals(id,parseExactBox(row,expected).productId)
        assertNull(parseExactBox(row,"12345671").name)
        for (status in listOf("unknown","ambiguous","unavailable")) {
            row.put("status",status)
            val result = parseExactBox(row,expected)
            assertEquals(status,result.status)
            assertNull(result.productId)
            assertNull(result.name)
        }
    }
}

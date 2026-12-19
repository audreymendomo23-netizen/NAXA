package cm.naxa.app

import org.json.JSONObject
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeParityC2Test {
    @Test fun intervalUsesOnlyExplicitInputsAndRejectsDuplicateDailyTimes() {
        assertEquals(listOf("21:30","03:30","09:30"),intervalSchedule("21:30",6,3))
        assertTrue(intervalSchedule("21:30",null,3).isEmpty())
        assertTrue(intervalSchedule("21:30",24,2).isEmpty())
        assertTrue(intervalSchedule("24:30",6,2).isEmpty())
    }

    @Test fun examFiltersComposeAndPacksRemainSeparateFromCategories() {
        val a=JSONObject().put("city","Douala").put("name","Analyse A").put("category","Biologie").put("price_fcfa",3000)
        val b=JSONObject().put("city","Douala").put("name","Analyse B").put("category","Biologie").put("price_fcfa",2000)
        val pack=JSONObject().put("city","Douala").put("name","Analyse C").put("pack",true).put("price_fcfa",1000)
        assertEquals(listOf(b,a),filterNativeExams(listOf(a,b,pack),"analyse","dou","Biologie","price-up"))
        assertEquals(listOf(pack),filterNativeExams(listOf(a,b,pack),"analyse","dou","Packs","relevance"))
    }

    @Test fun allItemsAndRequestedStockAreRequiredEvenIfServerCountsLookComplete() {
        val id="00000000-0000-4000-8000-000000000001"
        val pharmacy="00000000-0000-4000-8000-000000000002"
        val item=JSONObject().put("produit_id",id).put("quantite_demandee",2).put("quantite",1)
        val row=JSONObject().put("pharmacie_id",pharmacy).put("nom","Test").put("total_prix",4000L)
            .put("trouves",1).put("demandes",1).put("items",JSONArray().put(item))
        assertTrue(completeBasketResults(listOf(row),mapOf(id to 2)).isEmpty())
        item.put("quantite",2)
        assertEquals(listOf(pharmacy),completeBasketResults(listOf(row),mapOf(id to 2)).map {it.id})
        assertTrue(completeBasketResults(listOf(row),mapOf(id to 2,pharmacy to 1)).isEmpty())
    }
}

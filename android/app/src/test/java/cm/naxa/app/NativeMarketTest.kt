package cm.naxa.app

import java.time.Instant
import java.util.UUID
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class NativeMarketTest {
    private fun product() = JSONObject().put("owner_type","pharmacie").put("owner_id",UUID.randomUUID().toString())
        .put("product_id",UUID.randomUUID().toString()).put("name","Crème").put("universe_slug","parapharmacie")
        .put("available_quantity",5).put("price_fcfa",2000)
    @Test fun universeBoundaries() {
        val row = product()
        assertTrue(row.eligible(Market.PARA))
        assertFalse(row.eligible(Market.BABY))
        assertFalse(row.put("name","Paracétamol").eligible(Market.PARA))
        assertFalse(row.put("universe_slug","bebe-maman").put("name","Biberons").eligible(Market.BABY))
        assertFalse(product().put("owner_type","client").eligible(Market.PARA))
    }
    @Test fun mixedOwnersAndChangedStockFailClosed() {
        val a = product()
        val b = product()
        val cart = mapOf(a.itemKey() to 3,b.itemKey() to 1)
        assertThrows(IllegalArgumentException::class.java) { reservationBody(Market.PARA,listOf(a,b),cart) }
        for (n in listOf(0,6,11)) assertThrows(IllegalArgumentException::class.java) {
            reservationBody(Market.PARA,listOf(a),mapOf(a.itemKey() to n))
        }
    }
    @Test fun ownerDeterminesContract() {
        val a = product()
        assertTrue(reservationBody(Market.PARA,listOf(a),mapOf(a.itemKey() to 1)).has("p_pharmacie"))
        a.put("owner_type","parapharmacie")
        val body = reservationBody(Market.PARA,listOf(a),mapOf(a.itemKey() to 2))
        assertEquals(a.getString("owner_id"),body.getString("p_partner_id"))
        assertEquals(2,body.getJSONArray("p_items").getJSONObject(0).getInt("quantity"))
        assertFalse(body.has("p_pharmacie"))
    }
    @Test fun cancellationChecksExpiryAndPayment() {
        val now = Instant.parse("2026-12-12T12:00:00Z")
        val r = JSONObject().put("status","confirmed").put("expires_at",now.plusSeconds(1).toString())
            .put("payment_mode","mobile").put("payment_status","awaiting_payment")
        assertTrue(r.canCancelPartner(now))
        assertFalse(r.canCancelPartner(now.plusSeconds(1)))
        assertFalse(r.put("payment_status","confirmed").canCancelPartner(now))
        assertFalse(r.put("payment_mode",JSONObject.NULL).put("status","picked_up").canCancelPartner(now))
    }
    @Test fun schedulingUsesDoualaAndStrictDates() {
        assertEquals(Instant.parse("2026-12-12T12:00:00Z"),appointmentInstant("12/12/2026 13:00"))
        assertNull(appointmentInstant("31/02/2026 13:00"))
    }
    @Test fun financialAndCenterRolesRemainSeparate() {
        assertTrue(Register.FINANCE in additionalRegisters("medical_exams","comptable").values)
        assertFalse(Register.PERIOD in additionalRegisters("medical_exams","comptable").values)
        assertTrue(Register.PERIOD in additionalRegisters("pharmacy","comptable").values)
        assertFalse(Register.FINANCE in additionalRegisters("medical_exams","accueil").values)
        assertFalse(Register.EQUIPMENT in additionalRegisters("medical_exams","responsable_securite").values)
        assertTrue(additionalRegisters("client","directeur").isEmpty())
    }
    @Test fun periodsAndJournalsRejectInvalidDates() {
        assertFalse(validPlanDates("periodes","2026-12-01",""))
        assertFalse(validPlanDates("periodes","2026-12-01","2026-11-30"))
        assertFalse(validPlanDates("journaux","2026-02-29",""))
        assertTrue(validPlanDates("mappings","",""))
        assertTrue(validPlanDates("periodes","2026-01-01","2026-12-31"))
        assertFalse("compta_cloturer_periode" in planOperations)
    }
    @Test fun equipmentAndConversationRightsDiffer() {
        assertTrue("technicien_laboratoire" in equipmentManagers)
        assertFalse("technicien_laboratoire" in examWriters)
        assertTrue("caissier" in examWriters)
        assertFalse("caissier" in equipmentManagers)
    }
    @Test fun paymentRequiresActiveConfirmedReservation() {
        val now = Instant.parse("2026-12-12T12:00:00Z")
        val r = JSONObject().put("total_fcfa",500).put("expires_at",now.plusSeconds(60).toString()).put("payment_status","awaiting_payment")
        for (status in listOf("requested","cancelled","picked_up","expired")) assertFalse(r.put("status",status).partnerPayable(now))
        assertTrue(r.put("status","ready").partnerPayable(now))
        assertFalse(r.partnerPayable(now.plusSeconds(60)))
        assertFalse(r.put("payment_status","confirmed").partnerPayable(now))
    }
    @Test fun partnerIntentChecksAmountCodeChannelAndTime() {
        val now = Instant.parse("2026-12-12T12:00:00Z")
        val r = JSONObject().put("status","active").put("canal","mtn_momo").put("merchant_code","123456")
            .put("total",500).put("ussd","*126*4*123456*500#").put("paymentIntentId",UUID.randomUUID().toString())
            .put("merchant_name","Partenaire").put("expires_at",now.plusSeconds(60).toString())
        assertTrue(r.validIntent("mtn_momo",500,now))
        assertFalse(r.validIntent("mtn_momo",501,now))
        assertFalse(r.validIntent("orange_money",500,now))
        assertFalse(r.validIntent("mtn_momo",500,now.plusSeconds(60)))
        assertFalse(r.put("merchant_code","000000").validIntent("mtn_momo",500,now))
    }
}

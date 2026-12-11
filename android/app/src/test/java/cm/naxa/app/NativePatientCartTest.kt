package cm.naxa.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NativePatientCartTest {
    private val product = "f21d9ad2-9c94-48ed-96bf-27cdb7891788"
    private val first = NativePartnerOffer("60d53618-988c-4db2-bc72-1a76454acb82", "Pharmacie A", 3, 1200)
    private val second = NativePartnerOffer("fc8b893a-40fd-4fd7-bc5a-63ab75364870", "Pharmacie B", 1, null)

    @Test
    fun storesQuantitiesIndependentlyPerPharmacy() {
        val cart = NativeCartState()
        val medicine = medicine()
        assertTrue(cart.add(medicine, first))
        cart.changeQuantity(cart.lines.single(), 3)
        assertTrue(cart.add(medicine, second))
        cart.changeQuantity(cart.lines.last(), 2)
        assertEquals(listOf(3, 1), cart.lines.map { it.quantity })
        assertNull(cart.lines.last().unitPrice)
        cart.remove(cart.lines.first())
        assertEquals(second.pharmacyId, cart.lines.single().pharmacyId)
    }

    @Test
    fun addsOnlyKnownOffersForVerifiedLocalProducts() {
        val cart = NativeCartState()
        assertFalse(cart.add(medicine().copy(localProductId = null), first))
        assertFalse(cart.add(medicine().copy(availability = "non_verifiee"), first))
        assertFalse(cart.add(medicine(), first.copy(maxQuantity = 10)))
        assertTrue(cart.lines.isEmpty())
    }

    @Test
    fun preservesQuantityAndRejectsALowerCeiling() {
        val cart = NativeCartState()
        val medicine = medicine()
        assertTrue(cart.add(medicine, first))
        cart.changeQuantity(cart.lines.single(), 3)
        val lowerOffer = first.copy(maxQuantity = 2)
        assertFalse(cart.add(medicine.copy(partnerOffers = listOf(lowerOffer)), lowerOffer))
        assertEquals(3, cart.lines.single().quantity)
        assertTrue(cart.add(medicine, first))
        assertEquals(3, cart.lines.single().quantity)
    }

    @Test
    fun reusesRequestAndClearsOnlyTheConfirmedPharmacy() {
        val cart = NativeCartState()
        assertTrue(cart.add(medicine(), first))
        assertTrue(cart.add(medicine(), second))
        val draft = requireNotNull(cart.prepareReservation(first.pharmacyId))
        val line = cart.lines.first()
        cart.changeQuantity(line, 3)
        cart.remove(line)
        assertEquals(draft, cart.prepareReservation(first.pharmacyId))
        assertEquals(line, cart.lines.first())
        val reopened = NativeCartState(cart.lines, cart.drafts.values.toList())
        assertEquals(draft, reopened.prepareReservation(first.pharmacyId))
        reopened.finishReservation(draft)
        assertEquals(second.pharmacyId, reopened.lines.single().pharmacyId)
        assertTrue(reopened.drafts.isEmpty())
    }

    @Test
    fun pendingDeliverySurvivesRestorationAndOnlyClearsConfirmedItems() {
        val quote = "9647f063-86a9-43a8-a263-bd05bb36ba33"
        val cart = NativeCartState()
        assertTrue(cart.add(medicine(), first))
        assertTrue(cart.add(medicine(), second))
        assertEquals(first.pharmacyId, cart.prepareDelivery(first.pharmacyId, quote).single().pharmacyId)

        val reopened = NativeCartState(cart.lines, restoredDeliveryDrafts = cart.deliveryDrafts)
        assertEquals(quote, reopened.deliveryDrafts[first.pharmacyId])
        assertNull(reopened.prepareReservation(first.pharmacyId))
        reopened.remove(reopened.lines.first())
        assertEquals(2, reopened.lines.size)
        reopened.finishDelivery(first.pharmacyId, quote, null)
        assertEquals(2, reopened.lines.size)

        assertEquals(1, reopened.prepareDelivery(first.pharmacyId, quote).size)
        reopened.finishDelivery(first.pharmacyId, quote, product)
        assertEquals(second.pharmacyId, reopened.lines.single().pharmacyId)
    }

    private fun medicine() = NativeMedicine(
        id = product, name = "Produit", activeIngredient = null, form = null, definition = null,
        availability = "disponible", partnerPharmacyCount = 2, lowestPartnerPrice = 1200,
        sources = emptyList(), localProductId = product, partnerOffers = listOf(first, second)
    )
}

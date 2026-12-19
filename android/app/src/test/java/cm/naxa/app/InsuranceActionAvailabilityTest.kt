package cm.naxa.app

import org.junit.Assert.*
import org.junit.Test

class InsuranceActionAvailabilityTest {
    private val initial=InsuranceActions("soumis", "snapshot", "conforme", false, 4000, 4000)

    @Test fun customerAgreementAndDocumentsDoNotTakeTheSameDecision() {
        assertTrue(insuranceOptions("pharmacien",initial.copy(snapshot=null)).isEmpty())
        assertEquals(setOf("documents","proposal"),insuranceOptions("pharmacien",initial.copy(documents="a_controler")))
        assertEquals(setOf("documents"),insuranceOptions("caisse",initial.copy(documents="non_conforme")))
        assertEquals(setOf("documents","approve","proposal"),insuranceOptions("pharmacien",initial))
    }

    @Test fun pendingProposalBlocksFinalDecisionUntilClientResponse() {
        assertEquals(setOf("documents","proposal"),insuranceOptions("pharmacien",initial.copy(pending=true)))
        assertEquals(setOf("documents"),insuranceOptions("caisse",initial.copy(pending=true)))
    }

    @Test fun onlyPermittedAccountingRolesCanRecordActualReceiptAndOnlyWithRemainingBalance() {
        val accepted=initial.copy(status="accepte")
        assertEquals(setOf("repayment"),insuranceOptions("comptable",accepted))
        assertEquals(setOf("repayment"),insuranceOptions("promoteur",accepted))
        assertTrue(insuranceOptions("pharmacien",accepted).isEmpty())
        assertTrue(insuranceOptions("comptable",accepted.copy(remaining=0)).isEmpty())
    }

    @Test fun neitherGuestNorClientCanUseProfessionalActions() {
        for (role in listOf("guest","client","admin","gestionnaire_stock")) {
            assertTrue(insuranceOptions(role,initial).isEmpty())
            assertTrue(insuranceOptions(role,initial.copy(status="accepte")).isEmpty())
        }
    }
}

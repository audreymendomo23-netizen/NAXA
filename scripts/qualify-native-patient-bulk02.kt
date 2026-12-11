package cm.naxa.app
import java.time.LocalDate

fun main() {
    var count = 0
    fun verify(name: String, result: Boolean) { check(result) { name }; count++; println("PASS: $name") }
    val p = PatientOrderPolicy
    val c = NativeCreditPolicy
    val approved = "2026-12-11T05:00:00Z"
    verify("eligible after stock approval", p.isPaymentEligible("acceptee", "confirmee", "a_verifier", approved))
    verify("before stock approval", !p.isPaymentEligible("en_attente_pharmacie", "en_attente", "a_verifier", null))
    verify("cancelled order", !p.isPaymentEligible("acceptee", "annulee", "a_verifier", approved))
    verify("already paid", !p.isPaymentEligible("acceptee", "payee", "effectue", approved))
    verify("initial a_verifier with not_submitted", p.canStartPayment(true, "not_submitted"))
    verify("unknown reconciliation", !p.canStartPayment(true, null))
    verify("declared and waiting", !p.canStartPayment(true, "awaiting_merchant_sms"))
    verify("financially matched", !p.canStartPayment(true, "financially_confirmed_waiting_pos"))
    verify("manual review", !p.canStartPayment(true, "manual_review"))
    verify("not eligible despite no declaration", !p.canStartPayment(false, "not_submitted"))
    verify("choose initial mode", p.canChooseMode("acceptee", null))
    verify("do not switch existing mode", !p.canChooseMode("acceptee", "mtn_marchand"))
    verify("no mode change en route", !p.canChooseMode("en_livraison", null))
    verify("receipt when arrived", p.canConfirmReceipt("arrived", null))
    verify("no receipt before arrival", !p.canConfirmReceipt("picked_up", null))
    verify("no duplicate receipt", !p.canConfirmReceipt("arrived", approved))
    verify("valid GPS", p.validPosition(4.05, 9.7))
    verify("reject NaN GPS", !p.validPosition(Double.NaN, 9.7))
    verify("reject out-of-range GPS", !p.validPosition(4.0, 181.0))
    verify("valid MTN instruction", p.validMerchant("mtn_momo", "123456", 4500, 4500, "*126*4*123456*4500#"))
    verify("valid Orange instruction", p.validMerchant("orange_money", "123456", 4500, 4500, "#150*47#"))
    verify("reject different amount", !p.validMerchant("mtn_momo", "123456", 4500, 5000, "*126*4*123456*4500#"))
    verify("reject changed merchant", !p.validMerchant("mtn_momo", "123456", 4500, 4500, "*126*4*654321*4500#"))
    verify("reject malformed code", !p.validMerchant("orange_money", "12345", 4500, 4500, "#150*47#"))
    verify("reject unknown operator", !p.validMerchant("other", "123456", 4500, 4500, "#150*47#"))
    val path = "11111111-1111-4111-8111-111111111111/22222222-2222-4222-8222-222222222222.pdf"
    verify("private scoped proof path", c.validProofPath(path))
    verify("reject path traversal", !c.validProofPath("../$path"))
    verify("reject executable extension", !c.validProofPath(path.replace(".pdf", ".exe")))
    verify("reject unsupported file type", c.extension("text/html") == null)
    verify("valid date", c.futureDate("2026-12-12", LocalDate.of(2026,12,11)))
    verify("reject same-day date", !c.futureDate("2026-12-11", LocalDate.of(2026,12,11)))
    verify("reject invalid date", !c.futureDate("2026-02-30", LocalDate.of(2026,12,11)))
    verify("valid phone", c.validPhone("+237 690000000"))
    verify("reject malformed phone", !c.validPhone("abc"))
    verify("PDF signature", c.validFile("application/pdf", "%PDF-1.7".toByteArray()))
    verify("reject MIME mismatch", !c.validFile("image/jpeg", "%PDF-1.7".toByteArray()))
    verify("reject empty proof", !c.validFile("application/pdf", ByteArray(0)))
    verify("reject oversized proof", !c.validFile("application/pdf", ByteArray(c.MAX_BYTES + 1)))
    println("NAXA_BULK02_POLICY_PASS=$count")
}

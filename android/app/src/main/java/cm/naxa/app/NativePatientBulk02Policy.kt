package cm.naxa.app

import java.time.LocalDate

internal object PatientOrderPolicy {
    fun isPaymentEligible(status: String?, reservationStatus: String, paymentStatus: String, approved: String?): Boolean =
        !approved.isNullOrBlank() && status in setOf("acceptee", "preparation", "livreur_assigne", "en_livraison") &&
            reservationStatus !in setOf("annulee", "expiree", "retiree", "payee") &&
            paymentStatus == "a_verifier"
    fun canStartPayment(eligible: Boolean, reconciliation: String?): Boolean =
        eligible && reconciliation == "not_submitted"
    fun canChooseMode(status: String?, mode: String?): Boolean =
        status in setOf("acceptee", "preparation", "livreur_assigne") &&
            (mode.isNullOrBlank() || mode == "a_convenir")
    fun canConfirmReceipt(status: String?, confirmed: String?): Boolean =
        status == "arrived" && confirmed.isNullOrBlank()
    fun validPosition(lat: Double, lng: Double): Boolean = lat.isFinite() && lng.isFinite() &&
        lat in -90.0..90.0 && lng in -180.0..180.0
    fun validMerchant(channel: String, code: String, amount: Long, expected: Long, ussd: String): Boolean =
        amount > 0 && amount == expected && code.matches(Regex("[0-9]{6}")) &&
            when (channel) {
                "mtn_momo" -> ussd == "*126*4*$code*$amount#"
                "orange_money" -> ussd == "#150*47#"
                else -> false
            }
}

internal object NativeCreditPolicy {
    const val MAX_BYTES = 10 * 1024 * 1024
    fun extension(mime: String?): String? = when (mime) {
        "application/pdf" -> "pdf"
        "image/jpeg" -> "jpg"
        "image/png" -> "png"
        "image/webp" -> "webp"
        else -> null
    }
    fun validProofPath(path: String): Boolean {
        val parts = path.split('/')
        return parts.size == 2 && parts[0].matches(Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")) &&
            parts[1].matches(Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}[.](pdf|jpg|png|webp)"))
    }
    fun futureDate(value: String, today: LocalDate): Boolean =
        runCatching { LocalDate.parse(value).isAfter(today) }.getOrDefault(false)
    fun validPhone(value: String): Boolean = value.trim().matches(Regex("[+0-9][0-9 ()-]{7,23}"))
    fun validFile(mime: String, bytes: ByteArray): Boolean {
        if (bytes.isEmpty() || bytes.size > MAX_BYTES) return false
        fun starts(offset: Int, vararg values: Int): Boolean =
            bytes.size >= offset + values.size && values.indices.all { (bytes[offset + it].toInt() and 255) == values[it] }
        return when (mime) {
            "application/pdf" -> starts(0, 37, 80, 68, 70, 45)
            "image/jpeg" -> starts(0, 255, 216, 255)
            "image/png" -> starts(0, 137, 80, 78, 71, 13, 10, 26, 10)
            "image/webp" -> starts(0, 82, 73, 70, 70) && starts(8, 87, 69, 66, 80)
            else -> false
        }
    }
}

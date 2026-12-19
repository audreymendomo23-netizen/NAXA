package cm.naxa.app

internal sealed interface PatientNotificationTarget {
    data class Order(val id:String):PatientNotificationTarget
    data class PharmacyThread(val id:String):PatientNotificationTarget
    data class Exam(val id:String):PatientNotificationTarget
}

internal fun examNotificationTarget(id:String?):PatientNotificationTarget.Exam? =
    id?.takeIf(::isNaxaUuid)?.let { PatientNotificationTarget.Exam(it) }

internal fun NaxaNotificationItem.patientTarget(user:String):PatientNotificationTarget? {
    if(!isNaxaUuid(user) || userId!=user) return null
    return when(type) {
        "message" -> threadId?.takeIf(::isNaxaUuid)?.let { PatientNotificationTarget.PharmacyThread(it) }
        "delivery_update","delivery_arrived","delivery_issue","reservation_status","reservation_expiry_30m" ->
            reservationId?.takeIf(::isNaxaUuid)?.let { PatientNotificationTarget.Order(it) }
        else -> null
    }
}

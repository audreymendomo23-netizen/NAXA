package cm.naxa.app

import org.json.JSONObject

internal object ExamAgendaTransition {
    fun allowed(previous: String) = when (previous) {
        "booked" -> setOf("confirmed","cancelled")
        "confirmed" -> setOf("completed","cancelled")
        else -> emptySet()
    }
    fun requireRequest(row:JSONObject,center:String,target:String) {
        require(isNaxaUuid(center) && isNaxaUuid(row.getString("id")) &&
            row.getString("center_id") == center && target in allowed(row.getString("status")))
    }
    fun requireResponse(raw:String,target:String) {
        require(target in setOf("confirmed","completed","cancelled") && raw.trim() == JSONObject.quote(target))
    }
}

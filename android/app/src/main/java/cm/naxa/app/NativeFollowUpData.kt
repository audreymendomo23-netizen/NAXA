package cm.naxa.app

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

internal fun JSONObject.followExpired(key: String, now: Instant = Instant.now()) =
    !isNull(key) && !Instant.parse(getString(key)).isAfter(now)

internal fun JSONObject.activeShare(patient: String, professional: String) =
    patient != professional && isNaxaUuid(patient) && isNaxaUuid(professional) &&
        optString("owner_user_id")==patient && optString("recipient_user_id")==professional &&
        opt("active")==true && has("revoked_at") && isNull("revoked_at") &&
        valueOfField("measurement_type").matches(Regex("[a-z0-9_]+"))

internal fun JSONObject.permitsReading(row: JSONObject, alert: Boolean): Boolean {
    if (row.optString("user_id")!=getString("owner_user_id") ||
        row.optString("measurement_type")!=getString("measurement_type")) return false
    if (alert) return opt("allow_alerts")==true
    val measured=Instant.parse(row.getString("measured_at"))
    if (opt("allow_history")==true && measured<=Instant.parse(getString("granted_at"))) return true
    if (opt("allow_realtime")!=true || isNull("realtime_from_at")) return false
    val cutoff=Instant.parse(getString("realtime_from_at"))
    return measured>=cutoff && Instant.parse(row.getString("received_at"))>=cutoff
}

internal data class FollowAccess(val application: JSONObject?, val verified: Boolean)

internal suspend fun NativeOperations.followAccess(): FollowAccess {
    val uid=profile.userId
    require(isNaxaUuid(uid))
    val account=lookup("profiles","id,actif,fonction_interne,pharmacie_id","id" to "eq.$uid").single()
    check(account.opt("actif")==true && account.getString("id")==uid)
    suspend fun flag(name: String): Boolean {
        val body=JSONObject().put("p_user_id",uid).toString().toRequestBody("application/json".toMediaType())
        return execute(Request.Builder().url(BuildConfig.SUPABASE_URL.trimEnd('/')+"/rest/v1/rpc/"+name)
            .post(body)).trim().toBooleanStrict()
    }
    check(flag("suivi_is_enabled_user"))
    val verified=flag("suivi_is_verified_professional")
    val rows=lookup("suivi_professionals",
        "user_id,professional_role,display_name,registration_number,issuing_authority,specialty,credential_storage_path,verification_status,verification_expires_at,verified",
        "user_id" to "eq.$uid")
    require(rows.size<=1 && rows.all { it.getString("user_id")==uid })
    val row=rows.firstOrNull()
    val valid=row!=null && row.opt("verified")==true && row.optString("verification_status")=="verified" &&
        row.has("verification_expires_at") && !row.followExpired("verification_expires_at")
    check(verified==valid)
    if (verified && row?.getString("professional_role")=="pharmacien") {
        val pharmacy=account.getString("pharmacie_id")
        require(isNaxaUuid(pharmacy) && account.getString("fonction_interne")=="pharmacien")
        val linked=lookup("pharmacies","id,actif","id" to "eq.$pharmacy").single()
        check(linked.getString("id")==pharmacy && linked.opt("actif")==true)
    }
    return FollowAccess(row,verified)
}

internal data class FollowPatients(
    val patients: List<String>,
    val shares: List<JSONObject>,
    val state: JSONObject?,
    val clinical: JSONObject?,
    val entries: List<JSONObject>,
    val readings: List<JSONObject>,
    val alerts: List<JSONObject>,
    val devices: List<JSONObject>
)

internal suspend fun NativeOperations.followPatients(patient: String?): FollowPatients {
    val uid=profile.userId
    val shares=lookup("suivi_shares","owner_user_id,recipient_user_id,measurement_type,active,revoked_at,granted_at,allow_history,allow_realtime,allow_alerts,realtime_from_at",
        "recipient_user_id" to "eq.$uid","active" to "eq.true","revoked_at" to "is.null",
        "order" to "granted_at.desc","limit" to "500").filter { it.activeShare(it.optString("owner_user_id"),uid) }
    val states=JSONArray(send("suivi_list_professional_case_states",JSONObject())).marketRecords()
    val ids=(shares.map { it.getString("owner_user_id") }+states.map { it.getString("patient_user_id") })
        .distinct().filter { isNaxaUuid(it) && it!=uid }
    val selected=shares.filter { it.getString("owner_user_id")==patient }
    val state=states.singleOrNull { it.getString("patient_user_id")==patient }
    val status=state?.valueOfField("case_status").orEmpty()
    val clinical=if (patient!=null && patient in ids && state?.opt("clinical_notes_access")==true) {
        val rows=lookup("suivi_patient_cases","id,patient_user_id,professional_user_id,initial_diagnosis,monitoring_reason,status,updated_at",
            "patient_user_id" to "eq.$patient","professional_user_id" to "eq.$uid")
        check(rows.size<=1 && rows.all { it.getString("patient_user_id")==patient &&
            it.getString("professional_user_id")==uid && isNaxaUuid(it.getString("id")) && it.getString("status")==status })
        check(rows.isEmpty()==status.isEmpty())
        rows.firstOrNull()
    } else null
    val entries=if (clinical!=null && status=="active") {
        val caseId=clinical.getString("id")
        lookup("suivi_clinical_entries","case_id,entry_type,content,created_at,professional_user_id,measurement_id",
            "case_id" to "eq.$caseId","order" to "created_at.desc","limit" to "200")
            .filter { it.getString("case_id")==caseId && it.getString("professional_user_id")==uid }
    } else emptyList()
    suspend fun shared(alert: Boolean): List<JSONObject> {
        val types=selected.filter { if (alert) it.opt("allow_alerts")==true else it.opt("allow_history")==true || it.opt("allow_realtime")==true }
            .map { it.getString("measurement_type") }
        if (status!="active" || types.isEmpty()) return emptyList()
        return lookup(if (alert) "suivi_alerts" else "suivi_measurements",
            if (alert) "user_id,measurement_type,observed_value,alert_kind,created_at,read_at"
            else "id,user_id,measurement_type,value_numeric,value_text,unit,measured_at,received_at,source,note",
            "user_id" to "eq.$patient","measurement_type" to "in.("+types.joinToString(",")+")",
            "order" to if (alert) "created_at.desc" else "measured_at.desc","limit" to if (alert) "200" else "2000")
            .filter { row -> selected.any { it.permitsReading(row,alert) } }
    }
    val devices=if (status=="active" && selected.any { it.opt("allow_history")==true || it.opt("allow_realtime")==true })
        lookup("suivi_user_devices","user_id,device_name,device_model,device_brand,connection_state,last_measurement_at,protocol,active",
            "user_id" to "eq.$patient","active" to "eq.true").filter { it.getString("user_id")==patient && it.opt("active")==true }
    else emptyList()
    val readings=shared(false)
    // A timeline copy must not restore access after measurement consent is withdrawn.
    val allowed=readings.map { it.getString("id") }.toSet()
    val history=entries.filter {
        it.getString("entry_type")!="measurement" || it.valueOfField("measurement_id") in allowed
    }
    return FollowPatients(ids,selected,state,clinical,history,readings,shared(true),devices)
}

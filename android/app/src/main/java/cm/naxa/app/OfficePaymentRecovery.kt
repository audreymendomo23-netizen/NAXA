package cm.naxa.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.Instant

/** The intent is a local copy of the server response. It never proves payment. */
internal data class OfficeRecovery(val row: JSONObject, val device: JSONObject, val submitted: Boolean)

internal fun readOfficeRecovery(value: String?, owner: String, now: Instant): OfficeRecovery? {
    if (value.isNullOrBlank()) return null
    val saved=JSONObject(value)
    require(isNaxaUuid(owner) && saved.getString("owner")==owner)
    val row=saved.getJSONObject("intent")
    if (!Instant.parse(row.getString("expires_at")).isAfter(now)) return null
    require(validOfficeIntent(row,row.getString("canal"),now))
    val device=saved.getJSONObject("device")
    require(isNaxaUuid(device.getString("deviceId")) && device.getString("deviceToken").length>=32)
    return OfficeRecovery(row,device,saved.getBoolean("submitted"))
}

internal class OfficeRecoveryStore(private val store: SecureTokenStore, private val owner: String) {
    private val name="office-intent-v1:${BuildConfig.SUPABASE_URL}:$owner"

    suspend fun read() = withContext(Dispatchers.IO) {
        val raw=store.preference(name)
        readOfficeRecovery(raw,owner,Instant.now()).also {
            if (raw!=null && it==null) store.sealPreference(name,"")
        }
    }

    suspend fun save(row:JSONObject, device:JSONObject, submitted:Boolean) = withContext(Dispatchers.IO) {
        val draft=JSONObject().put("owner",owner).put("intent",row).put("device",device)
            .put("submitted",submitted).toString()
        requireNotNull(readOfficeRecovery(draft,owner,Instant.now()))
        store.sealPreference(name,draft)
    }

    suspend fun clear() = withContext(Dispatchers.IO) { store.sealPreference(name,"") }
}

internal fun validOfficePaidAt(paid:Instant?, now:Instant):Boolean =
    paid!=null && !paid.isAfter(now) && !paid.isBefore(now.minusSeconds(86400))

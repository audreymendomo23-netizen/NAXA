package cm.naxa.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class NaxaNotificationItem(
    val id: String,
    val userId: String?,
    val type: String,
    val title: String,
    val body: String,
    val threadId: String?,
    val pharmacyId: String?,
    val reservationId: String?,
    val relatedEntityId: String?,
    val readAt: String?,
    val createdAt: String
)

class NativeNotificationsRepository(private val tokenStore: SecureTokenStore) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun load(): List<NaxaNotificationItem> = withContext(Dispatchers.IO) {
        val token = accessToken()
        val base = supabaseBaseUrl()
        val url = base.toHttpUrl().newBuilder()
            .addPathSegments("rest/v1/notifications")
            .addQueryParameter(
                "select",
                "id,user_id,type,titre,corps,fil_id,pharmacie_id,reservation_id,related_entity_id,lu_le,created_at"
            )
            .addQueryParameter("order", "created_at.desc")
            .addQueryParameter("limit", "50")
            .build()

        val request = Request.Builder()
            .url(url)
            .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .header("Cache-Control", "no-store")
            .get()
            .build()

        http.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException(errorMessage(response.code))
            }
            val rows = try {
                JSONArray(raw)
            } catch (_: Exception) {
                throw IOException("Réponse des notifications NAXA illisible.")
            }
            buildList {
                for (index in 0 until rows.length()) {
                    val row = rows.optJSONObject(index) ?: continue
                    val id = row.optString("id")
                    if (!isNaxaUuid(id)) continue
                    add(
                        NaxaNotificationItem(
                            id = id,
                            userId = row.nullableString("user_id"),
                            type = row.optString("type", "notification"),
                            title = row.optString("titre", "Notification NAXA"),
                            body = row.optString("corps"),
                            threadId = row.nullableString("fil_id"),
                            pharmacyId = row.nullableString("pharmacie_id"),
                            reservationId = row.nullableString("reservation_id"),
                            relatedEntityId = row.nullableString("related_entity_id"),
                            readAt = row.nullableString("lu_le"),
                            createdAt = row.optString("created_at")
                        )
                    )
                }
            }
        }
    }

    suspend fun markRead(notificationId: String): Boolean = withContext(Dispatchers.IO) {
        require(isNaxaUuid(notificationId)) { "Identifiant de notification invalide." }
        val token = accessToken()
        val url = supabaseBaseUrl().toHttpUrl().newBuilder()
            .addPathSegments("rest/v1/rpc/mark_user_notification_read")
            .build()
        val body = JSONObject()
            .put("p_notification_id", notificationId)
            .toString()
            .toRequestBody(JSON_MEDIA_TYPE)
        val request = Request.Builder()
            .url(url)
            .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
            .header("Authorization", "Bearer $token")
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .header("Cache-Control", "no-store")
            .post(body)
            .build()

        http.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException(errorMessage(response.code))
            raw.trim().equals("true", ignoreCase = true)
        }
    }

    private suspend fun serviceRpc(name:String,args:JSONObject=JSONObject()):String=withContext(Dispatchers.IO){
        val request=Request.Builder().url(supabaseBaseUrl().toHttpUrl().newBuilder().addPathSegments("rest/v1/rpc/$name").build())
            .header("apikey",BuildConfig.SUPABASE_ANON_KEY).header("Authorization","Bearer ${accessToken()}")
            .header("Cache-Control","no-store").post(args.toString().toRequestBody(JSON_MEDIA_TYPE)).build()
        http.newCall(request).execute().use { response ->
            if(!response.isSuccessful)throw IOException(errorMessage(response.code))
            response.body?.string().orEmpty()
        }
    }
    suspend fun attendanceState():JSONObject? {
        val raw=serviceRpc("naxa_personal_attendance_state")
        return if(raw.trim()=="null"||raw.isBlank())null else JSONObject(raw)
    }
    suspend fun attendancePause(id:String,resume:Boolean):Boolean {
        require(isNaxaUuid(id))
        return serviceRpc("naxa_personal_attendance_pause",JSONObject().put("p_session",id).put("p_resume",resume)).trim()=="true"
    }
    suspend fun attendanceChange(id:String?) {
        if(id==null)serviceRpc("naxa_personal_attendance_start")
        else { require(isNaxaUuid(id));check(serviceRpc("naxa_personal_attendance_end",JSONObject().put("p_session",id)).trim()=="true") }
    }
    suspend fun acknowledgeServiceReport(id:String):Boolean {
        require(isNaxaUuid(id))
        return serviceRpc("naxa_service_report_ack",JSONObject().put("p_report",id)).trim()=="true"
    }
    suspend fun serviceReport(id:String):JSONObject {
        require(isNaxaUuid(id))
        return JSONObject(serviceRpc("naxa_service_report_read",JSONObject().put("p_report",id)))
    }
    internal class ServiceReportDenied : IOException("Rapport inaccessible.")

    suspend fun serviceAnalysis(id:String):JSONObject=withContext(Dispatchers.IO) {
        require(isNaxaUuid(id))
        val ownerToken=accessToken()
        val request=Request.Builder().url(BuildConfig.NAXA_BASE_URL.trimEnd('/')+"/api/rapports/service/analyse")
            .header("Authorization","Bearer $ownerToken").header("Cache-Control","no-store")
            .post(JSONObject().put("id",id).toString().toRequestBody(JSON_MEDIA_TYPE)).build()
        http.newCall(request).execute().use { response ->
            if(response.code==401 || response.code==403)throw ServiceReportDenied()
            if(!response.isSuccessful)throw IOException("Analyse indisponible.")
            val analysis=JSONObject(response.body?.string().orEmpty())
            if(tokenStore.read()?.first!=ownerToken)throw ServiceReportDenied()
            analysis
        }
    }

    private fun accessToken(): String {
        if (BuildConfig.SUPABASE_ANON_KEY.isBlank()) {
            throw IOException("Configuration Supabase Android indisponible.")
        }
        return tokenStore.read()?.first
            ?: throw IOException("Reconnectez-vous pour consulter les notifications.")
    }

    private fun supabaseBaseUrl(): String {
        val value = BuildConfig.SUPABASE_URL.trimEnd('/')
        if (value.isBlank()) throw IOException("Adresse Supabase Android indisponible.")
        return value
    }

    private fun errorMessage(status: Int): String = when (status) {
        401 -> "Session expirée. Reconnectez-vous."
        403 -> "Accès aux notifications refusé par les règles de sécurité NAXA."
        404 -> "Service des notifications indisponible dans cet environnement."
        else -> "Chargement des notifications impossible (HTTP $status)."
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}

private fun JSONObject.nullableString(key: String): String? =
    if (isNull(key) || !has(key)) null else optString(key).takeIf { it.isNotBlank() && it != "null" }

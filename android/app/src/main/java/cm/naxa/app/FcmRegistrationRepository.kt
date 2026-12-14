package cm.naxa.app

import android.content.Context
import android.app.NotificationManager
import android.util.Base64
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class FcmRegistrationRepository(context: Context, private val tokenStore: SecureTokenStore) {
    private val appContext = context.applicationContext
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    private val prefs = appContext.getSharedPreferences(NaxaFirebaseMessagingService.PREFS, 0)
    private companion object { val lock = Mutex() }
    private fun subject(jwt: String): String? = runCatching {
        JSONObject(String(Base64.decode(jwt.split('.')[1], Base64.URL_SAFE), Charsets.UTF_8))
            .getString("sub").takeIf { it.isNotBlank() }
    }.getOrNull()
    fun owner() = prefs.getString("owner", null)
    fun currentOwner() = tokenStore.read()?.first?.let(::subject)
    fun permitted() = appContext.getSystemService(NotificationManager::class.java).let {
        it.areNotificationsEnabled() && it.getNotificationChannel("naxa_fcm_alerts")?.importance != NotificationManager.IMPORTANCE_NONE
    }
    suspend fun register(fcmToken: String, user: String, explicit: Boolean = false) = lock.withLock {
        withContext(Dispatchers.IO) {
        check(permitted()) { "Autorisez les alertes dans les réglages Android." }
        check(explicit || owner() == user) { "Autorisation requise." }
        val session = tokenStore.read() ?: throw IOException("Connectez-vous avant d'activer les notifications.")
        check(subject(session.first) == user) { "Compte modifié." }
        requireValidToken(fcmToken)
        val previous = prefs.getString(NaxaFirebaseMessagingService.TOKEN_KEY, null)
        send(
            Request.Builder()
                .url(BuildConfig.NAXA_BASE_URL.trimEnd('/') + "/api/notifications/fcm/register")
                .header("Authorization", "Bearer ${session.first}")
                .header("Content-Type", "application/json")
                .post(JSONObject().put("token", fcmToken).toString().toRequestBody(jsonType))
                .build()
        )
        check(currentOwner() == user) { "Session terminée." }
        prefs.edit().putString("owner", user).putString(NaxaFirebaseMessagingService.TOKEN_KEY, fcmToken).apply()
        // Public app updates share existing explicit device notification consent.
        if(com.google.firebase.FirebaseApp.getApps(appContext).isNotEmpty())
            com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic("naxa_android_release_v1")
        if (previous != null && previous != fcmToken) runCatching { unregister(previous) }
        Unit
        }
    }

    suspend fun unregisterCurrentDevice() = lock.withLock { withContext(Dispatchers.IO) {
        prefs.edit().remove("owner").apply()
        if(com.google.firebase.FirebaseApp.getApps(appContext).isNotEmpty())
            com.google.firebase.messaging.FirebaseMessaging.getInstance().unsubscribeFromTopic("naxa_android_release_v1")
        val manager = appContext.getSystemService(NotificationManager::class.java)
        manager.activeNotifications.filter { it.notification.channelId.startsWith("naxa_fcm_") }
            .forEach { manager.cancel(it.tag, it.id) }
        val token = prefs.getString(NaxaFirebaseMessagingService.TOKEN_KEY, null)
        if (!token.isNullOrBlank()) {
            unregister(token)
            prefs.edit().remove(NaxaFirebaseMessagingService.TOKEN_KEY).apply()
        }
    }

    }
    private suspend fun unregister(fcmToken: String) = withContext(Dispatchers.IO) {
        val session = tokenStore.read() ?: return@withContext
        requireValidToken(fcmToken)
        send(
            Request.Builder()
                .url(BuildConfig.NAXA_BASE_URL.trimEnd('/') + "/api/notifications/fcm/register")
                .header("Authorization", "Bearer ${session.first}")
                .header("Content-Type", "application/json")
                .delete(JSONObject().put("token", fcmToken).toString().toRequestBody(jsonType))
                .build()
        )
    }

    private fun send(request: Request) {
        http.newCall(request).execute().use { response ->
            val payload = try {
                JSONObject(response.body?.string().orEmpty())
            } catch (_: Exception) {
                JSONObject()
            }
            if (!response.isSuccessful || payload.opt("ok") != true) {
                val message = payload.optString("error").ifBlank {
                    "Enregistrement des notifications impossible (HTTP ${response.code})."
                }
                throw IOException(message)
            }
        }
    }

    private fun requireValidToken(token: String) {
        require(token.length in 100..4096 && token.matches(Regex("[A-Za-z0-9:_-]+"))) {
            "Jeton de notification Android invalide."
        }
    }
}

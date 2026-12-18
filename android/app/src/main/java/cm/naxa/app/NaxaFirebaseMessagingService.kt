package cm.naxa.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NaxaFirebaseMessagingService : FirebaseMessagingService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        NaxaReleaseConsent.sync(this)
        val repository = FcmRegistrationRepository(this, SecureTokenStore(this))
        val owner = repository.owner() ?: return
        serviceScope.launch {
            try {
                repository.register(token, owner)
            } catch (_: Exception) {
                // Registration is retried after the next successful app sign-in/settings visit.
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        // Public release hints contain no recipient data and never supply an APK URL.
        // Keep the private notification authorization path unchanged.
        if(data["type"]=="android_release"){
            serviceScope.launch {
                try{showReleaseNotice()}catch(_:Exception){ /* startup check remains available */ }
            }
            return
        }
        val repository = FcmRegistrationRepository(this, SecureTokenStore(this))
        if (!acceptPush(repository.owner(), repository.currentOwner(), data["recipient"], repository.permitted())) return
        val title = naxaPushText(data["title"],80,"Notification NAXA")
        val body = naxaPushText(data["body"],180,"Ouvrez NAXA+ pour consulter cette notification.")
        val path = data["url"]?.takeIf { it.startsWith("/") && !it.startsWith("//") && !it.contains("://") } ?: "/notifications"
        val tag = data["tag"]?.take(120) ?: "naxa-fcm"
        val manager = getSystemService(NotificationManager::class.java)
        val channel = pushChannelId(data["category"])
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(
                channel, pushChannelLabel(channel), if (channel == "naxa_fcm_general") NotificationManager.IMPORTANCE_DEFAULT else NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Notifications NAXA par catégorie." })
            if (manager.getNotificationChannel(channel)?.importance == NotificationManager.IMPORTANCE_NONE) return
        }
        val open = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("openPath", path)
        }
        val pending = PendingIntent.getActivity(
            this, tag.hashCode(), open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, channel)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }.setSmallIcon(android.R.drawable.ic_dialog_info)
            .setVisibility(Notification.VISIBILITY_PRIVATE).setContentTitle(title).setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(pending).setAutoCancel(true).build()
        try { manager.notify(tag.hashCode(), notification) } catch (_: SecurityException) { /* revoked while rendering */ }
    }

    private suspend fun showReleaseNotice(){
        val manager=getSystemService(NotificationManager::class.java)
        if(!NaxaReleaseConsent.allowed(this))return
        val release=NaxaAppUpdate.latest(this)?:return
        val channel=NaxaReleaseConsent.CHANNEL
        manager.createNotificationChannel(NotificationChannel(channel,"Mises à jour NAXA+",NotificationManager.IMPORTANCE_DEFAULT))
        if(manager.getNotificationChannel(channel)?.importance==NotificationManager.IMPORTANCE_NONE)return
        NaxaReleaseConsent.publishOnce(this,release.code) {
        val open=Intent(this,MainActivity::class.java).apply{
            flags=Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("openOfficialUpdate",true)
        }
        val pending=PendingIntent.getActivity(this,release.code.hashCode(),open,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val download=Intent(open).putExtra("officialUpdateNonce",NaxaAppUpdate.issueDownloadNonce(this))
        val downloadAction=PendingIntent.getActivity(this,release.code.hashCode() xor 0x4e415841,download,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val summary=release.notes.joinToString("\n"){"• "+it}.take(1500)
        val notification=Notification.Builder(this,channel).setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("NAXA+ "+release.version+" disponible").setContentText(release.notes.first())
            .setStyle(Notification.BigTextStyle().bigText(summary)).setContentIntent(pending)
            .addAction(Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this,android.R.drawable.stat_sys_download),"Télécharger",downloadAction).build())
            .setAutoCancel(true).build()
        manager.notify("naxa-release",release.code.hashCode(),notification)
        }
    }

    companion object {
        const val PREFS = "naxa_firebase"
        const val TOKEN_KEY = "fcm_token"
    }
}

internal fun acceptPush(owner:String?, session:String?, recipient:String?, permitted:Boolean) =
    permitted && !owner.isNullOrBlank() && owner == session && owner == recipient

internal fun pushChannelId(category: String?) = when (category) {
    "call" -> "naxa_fcm_calls"
    "message" -> "naxa_fcm_messages"
    "reminder" -> "naxa_fcm_reminders"
    "delivery" -> "naxa_fcm_delivery"
    "reservation", "billing", "availability", "general" -> "naxa_fcm_general"
    else -> "naxa_fcm_alerts" // compatibility with earlier server versions
}

private fun pushChannelLabel(id: String) = when (id) {
    "naxa_fcm_calls" -> "Appels NAXA"
    "naxa_fcm_messages" -> "Messages NAXA"
    "naxa_fcm_reminders" -> "Rappels NAXA"
    "naxa_fcm_delivery" -> "Livraisons NAXA"
    "naxa_fcm_general" -> "Autres notifications NAXA"
    else -> "Alertes et rappels NAXA"
}


private val naxaInternalPushText = Regex("""\b(?:supabase|firebase|PGRST\d+|RPC|RLS|UUID|JSON|TURN|ICE|SDP|stacktrace)\b|\bHTTP\s*[45][0-9]{2}\b""",RegexOption.IGNORE_CASE)

internal fun naxaPushText(raw:String?,limit:Int,fallback:String):String {
    val message=raw.orEmpty().trim()
    return if(message.isBlank()||naxaInternalPushText.containsMatchIn(message))fallback else message.take(limit)
}

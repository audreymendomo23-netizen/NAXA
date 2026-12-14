package cm.naxa.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging

internal fun releaseNotificationAllowed(consent:Boolean, system:Boolean, channel:Boolean) = consent && system && channel
internal fun isNewReleaseNotice(code:Long,last:Long) = code > 0 && code > last

/** Device-local, public release consent; never contains an account or a medical notification. */
internal object NaxaReleaseConsent {
    const val TOPIC = "naxa_android_release_v1"
    const val CHANNEL = "naxa_android_updates"
    private const val PREFS = "naxa_release_consent"
    private const val ENABLED = "enabled"
    private const val LAST = "last_version"
    private var syncing = false
    private fun prefs(context:Context)=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE)
    fun enabled(context:Context)=prefs(context).getBoolean(ENABLED,false)
    private fun manager(context:Context)=context.getSystemService(NotificationManager::class.java)
    fun allowed(context:Context)=releaseNotificationAllowed(enabled(context),
        manager(context).areNotificationsEnabled(),manager(context).getNotificationChannel(CHANNEL)?.importance!=NotificationManager.IMPORTANCE_NONE)
    @Synchronized fun change(context:Context,value:Boolean):Boolean {
        val app=context.applicationContext
        if(!prefs(app).edit().putBoolean(ENABLED,value).commit())return false
        if(!value)manager(app).activeNotifications.filter{it.tag=="naxa-release"}.forEach{manager(app).cancel(it.tag,it.id)}
        sync(app)
        return true
    }
    @Synchronized fun sync(context:Context) {
        val app=context.applicationContext
        val p=prefs(app)
        // Previous releases explicitly offered alerts AND updates. Preserve only that recorded opt-in.
        if(!p.contains(ENABLED) && app.getSharedPreferences(NaxaFirebaseMessagingService.PREFS,0).getString("owner",null)!=null)
            p.edit().putBoolean(ENABLED,true).commit()
        if(!p.contains(ENABLED)||syncing||FirebaseApp.getApps(app).isEmpty())return
        val desired=enabled(app)
        if(desired) manager(app).createNotificationChannel(NotificationChannel(CHANNEL,"Mises à jour NAXA+",NotificationManager.IMPORTANCE_DEFAULT))
        syncing=true
        try {
            val messaging=FirebaseMessaging.getInstance()
            val task=if(desired)messaging.subscribeToTopic(TOPIC) else messaging.unsubscribeFromTopic(TOPIC)
            task.addOnCompleteListener {
                synchronized(this) {
                    syncing=false
                    // An explicit opt-out immediately blocks local display, even while Firebase is offline.
                    // Reconcile any change made during the asynchronous subscription.
                    if(enabled(app)!=desired)sync(app)
                }
            }
        } catch(_:Exception){syncing=false}
    }
    @Synchronized fun publishOnce(context:Context,code:Long,show:()->Unit) {
        val p=prefs(context)
        if(!allowed(context)||!isNewReleaseNotice(code,p.getLong(LAST,0L)))return
        show()
        p.edit().putLong(LAST,code).commit()
    }
}

@Composable internal fun NativeReleaseSettingsButton() {
    val context=LocalContext.current
    var open by remember{mutableStateOf(false)}
    var active by remember{mutableStateOf(NaxaReleaseConsent.enabled(context))}
    var message by remember{mutableStateOf("")}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
        if(granted){active=NaxaReleaseConsent.change(context,true);message=if(active)"Préférence enregistrée. Synchronisation Firebase automatique." else "Préférence non enregistrée."}
        else message="Autorisation Android refusée."
    }
    TextButton(onClick={active=NaxaReleaseConsent.enabled(context);message="";open=true},modifier=Modifier.fillMaxWidth()){Text("Mises à jour de l’application")}
    if(open)AlertDialog(onDismissRequest={open=false},title={Text("Mises à jour NAXA+")},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Recevez la version et les nouveautés, même sans compte. Les alertes de votre compte restent indépendantes.")
            Row(horizontalArrangement=Arrangement.SpaceBetween,modifier=Modifier.fillMaxWidth()){
                Text("Notifications de version",modifier=Modifier.weight(1f))
                Switch(checked=active,onCheckedChange={checked->
                    if(!checked){if(NaxaReleaseConsent.change(context,false))active=false;else message="Préférence non enregistrée."}
                    else if(FirebaseApp.getApps(context).isEmpty())message="Firebase indisponible dans cette version."
                    else if(Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else {active=NaxaReleaseConsent.change(context,true);message=if(active)"Préférence enregistrée. Synchronisation Firebase automatique." else "Préférence non enregistrée."}
                })
            }
            if(active&&!NaxaReleaseConsent.allowed(context))Text("Vérifiez les autorisations Android.")
            if(message.isNotBlank())Text(message)
            TextButton(onClick={context.startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,context.packageName))}){Text("Réglages Android")}
        }
    },confirmButton={TextButton(onClick={open=false}){Text("Fermer")}})
}

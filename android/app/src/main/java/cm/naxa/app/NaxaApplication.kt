package cm.naxa.app

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

class NaxaApplication : Application() {
    companion object {
        private var application: NaxaApplication? = null

        // A mobile package may receive its public SDK key during final APK signing.
        @JvmStatic fun mobileClientKey(): String = runCatching {
            application?.assets?.open("naxa-public-key.txt")?.bufferedReader()?.use { it.readText().trim() }
                ?.takeIf { it.startsWith("sb_publishable_") }.orEmpty()
        }.getOrDefault("")
    }

    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(base)
        application = this
    }

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.FIREBASE_API_KEY.isBlank() ||
            BuildConfig.FIREBASE_APP_ID.isBlank() ||
            BuildConfig.FIREBASE_PROJECT_ID.isBlank() ||
            BuildConfig.FIREBASE_SENDER_ID.isBlank()
        ) return
        if (FirebaseApp.getApps(this).isNotEmpty()) return
        val options = FirebaseOptions.Builder()
            .setApiKey(BuildConfig.FIREBASE_API_KEY)
            .setApplicationId(BuildConfig.FIREBASE_APP_ID)
            .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
            .setGcmSenderId(BuildConfig.FIREBASE_SENDER_ID)
            .build()
        FirebaseApp.initializeApp(this, options)
    }
}

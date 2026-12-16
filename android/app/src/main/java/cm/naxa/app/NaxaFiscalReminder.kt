package cm.naxa.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.work.*
import java.security.MessageDigest
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

internal object NaxaFiscalReminder {
    fun today():LocalDate=LocalDate.now(ZoneId.of("Africa/Douala"))
    fun band(days:Long):Int?=when {
        days<=0 -> 0
        days<=3 -> 3
        days<=7 -> 7
        days<=15 -> 15
        days<=30 -> 30
        else -> null
    }
    fun key(user:String,role:String,office:String,document:String,version:Int):String {
        val raw=listOf(user,role,office,document,version.toString()).joinToString("|")
        return "fiscal-"+MessageDigest.getInstance("SHA-256").digest(raw.toByteArray()).joinToString(""){"%02x".format(it)}
    }
    private fun prefs(context:Context)=context.getSharedPreferences("naxa_fiscal_dates_v1",Context.MODE_PRIVATE)
    fun read(context:Context,key:String)=prefs(context).getString(key,null)
    @Synchronized fun change(context:Context,key:String,date:String?){
        val jobs=WorkManager.getInstance(context)
        val edit=prefs(context).edit()
        if(date==null){
            edit.remove(key).remove(key+"-last").apply()
            jobs.cancelUniqueWork(key)
            context.getSystemService(NotificationManager::class.java).cancel(key,1)
            return
        }
        require(LocalDate.parse(date).year in 2000..2100)
        if(date!=read(context,key)){
            edit.remove(key+"-last")
            context.getSystemService(NotificationManager::class.java).cancel(key,1)
        }
        edit.putString(key,date).apply()
        val request=PeriodicWorkRequestBuilder<NaxaFiscalReminderWorker>(12,TimeUnit.HOURS)
            .setInputData(workDataOf("key" to key))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        jobs.enqueueUniquePeriodicWork(key,ExistingPeriodicWorkPolicy.UPDATE,request)
    }
    fun pending(context:Context,key:String,days:Long):Boolean{
        val level=band(days)?:return false
        return prefs(context).getInt(key+"-last",31)>level
    }
    @Synchronized fun notifyDue(context:Context,key:String,date:String,days:Long){
        val level=band(days)?:return
        if(date!=read(context,key)||prefs(context).getInt(key+"-last",31)<=level)return
        val manager=context.getSystemService(NotificationManager::class.java)
        val channel="naxa_private_deadlines"
        manager.createNotificationChannel(NotificationChannel(channel,"Échéances administratives",NotificationManager.IMPORTANCE_DEFAULT))
        if(!manager.areNotificationsEnabled()||manager.getNotificationChannel(channel)?.importance==NotificationManager.IMPORTANCE_NONE)return
        val notice=Notification.Builder(context,channel)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("NAXA+ · Rappel privé")
            .setContentText(if(days<=0)"Une échéance est atteinte. Consultez votre dossier." else "Une échéance approche. Consultez votre dossier.")
            .setVisibility(Notification.VISIBILITY_PRIVATE).setOnlyAlertOnce(true).setAutoCancel(true).build()
        manager.notify(key,1,notice)
        prefs(context).edit().putInt(key+"-last",level).apply()
    }
}

class NaxaFiscalReminderWorker(context:Context,params:WorkerParameters):CoroutineWorker(context,params){
    override suspend fun doWork():Result=withContext(Dispatchers.IO){
        try{
            val key=inputData.getString("key")?:return@withContext Result.success()
            val date=NaxaFiscalReminder.read(applicationContext,key)?:return@withContext Result.success()
            val days=ChronoUnit.DAYS.between(NaxaFiscalReminder.today(),LocalDate.parse(date))
            if(!NaxaFiscalReminder.pending(applicationContext,key,days))return@withContext Result.success()
            val auth=AuthRepository(SecureTokenStore(applicationContext))
            val user=auth.restoreSession()?:return@withContext Result.success()
            val office=user.activePharmacyId?:return@withContext Result.success()
            if(!isNaxaUuid(office)||user.effectiveRole !in setOf("comptable","promoteur"))return@withContext Result.success()
            val url=BuildConfig.NAXA_BASE_URL.trimEnd('/').toHttpUrl().newBuilder().addPathSegments("api/v1/fiscal/dossier").addQueryParameter("pharmacy",office).build()
            if(!url.isHttps)return@withContext Result.success()
            val req=Request.Builder().url(url).header("Authorization","Bearer "+auth.currentAccessToken()).header("Cache-Control","no-store").build()
            val http=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).callTimeout(20,TimeUnit.SECONDS).build()
            val allowed=http.newCall(req).execute().use{r->
                if(!r.isSuccessful)return@use false
                val data=JSONObject(requireNotNull(r.body).string())
                data.getString("pharmacy")==office&&data.optBoolean("sourceComplete")&&data.optJSONArray("evidence")?.marketRecords().orEmpty().any{row->
                    !row.isNull("documentId")&&!row.isNull("version")&&
                    NaxaFiscalReminder.key(user.userId,user.effectiveRole,office,row.getString("documentId"),row.getInt("version"))==key
                }
            }
            if(allowed){
                val after=auth.restoreSession()
                if(after?.userId==user.userId&&after?.effectiveRole==user.effectiveRole&&after?.activePharmacyId==office)
                    NaxaFiscalReminder.notifyDue(applicationContext,key,date,days)
            }
            Result.success()
        }catch(e:CancellationException){throw e}catch(_:Exception){if(runAttemptCount<2)Result.retry() else Result.success()}
    }
}

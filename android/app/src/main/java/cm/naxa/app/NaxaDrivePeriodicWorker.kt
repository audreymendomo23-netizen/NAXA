package cm.naxa.app

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.Instant
import java.util.concurrent.TimeUnit

internal fun driveScheduleDays(days:Int):Int { require(days in setOf(1,7,30));return days }
internal object NaxaDriveSchedule {
    private fun key(owner:String)="naxa.drive.schedule."+owner.also{require(isNaxaUuid(it))}
    private fun work(owner:String)="naxa-drive-periodic-"+owner
    internal val transferMutex=Mutex()
    fun config(context:Context,owner:String):JSONObject?=SecureTokenStore(context).preference(key(owner))?.let(::JSONObject)
    fun enabled(context:Context,owner:String)=runCatching{config(context,owner)!=null}.getOrDefault(false)
    fun enable(context:Context,owner:String,account:String,phrase:String,days:Int){
        require(account.matches(Regex("[A-Za-z0-9_-]{1,200}"))&&phrase.length in 12..256)
        driveScheduleDays(days)
        val config=JSONObject().put("owner",owner).put("account",account).put("phrase",phrase)
            .put("days",days).put("generation",java.util.UUID.randomUUID().toString())
        // Existing non-exportable Android Keystore AES-GCM, per-owner AAD. No plaintext preferences.
        NaxaPendingBackupStore(context,owner,"scheduled").clear()
        SecureTokenStore(context).sealPreference(key(owner),config.toString())
        try{
            val request=PeriodicWorkRequestBuilder<NaxaDrivePeriodicWorker>(days.toLong(),TimeUnit.DAYS)
                .setInitialDelay(days.toLong(),TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,30,TimeUnit.SECONDS)
                .setInputData(workDataOf("owner" to owner,"generation" to config.getString("generation"))).build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(work(owner),ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,request)
        }catch(e:Exception){SecureTokenStore(context).removePreference(key(owner));throw e}
    }
    fun disable(context:Context,owner:String){
        SecureTokenStore(context).removePreference(key(owner))
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(work(owner))
    }
    fun status(context:Context,owner:String)=context.getSharedPreferences("naxa_drive_schedule_status",0).getString(owner,"").orEmpty()
    internal fun record(context:Context,owner:String,status:String){
        context.getSharedPreferences("naxa_drive_schedule_status",0).edit().putString(owner,status+" · "+Instant.now()).apply()
    }
}
class NaxaDrivePeriodicWorker(context:Context,params:WorkerParameters):CoroutineWorker(context,params){
    override suspend fun doWork():Result=NaxaDriveSchedule.transferMutex.withLock{
        val owner=inputData.getString("owner")?.takeIf(::isNaxaUuid)?:return@withLock Result.failure()
        val context=applicationContext
        val generation=inputData.getString("generation")?:return@withLock Result.failure()
        fun active():JSONObject?=NaxaDriveSchedule.config(context,owner)?.takeIf{
            it.getString("owner")==owner&&it.getString("generation")==generation
        }
        try{
            val config=active()?:return@withLock Result.success()
            val auth=AuthRepository(SecureTokenStore(context))
            suspend fun profile():NaxaProfile{
                check(!isStopped&&active()!=null)
                val p=requireNotNull(auth.restoreSession())
                require(p.userId==owner&&p.activeWorkspace=="client"&&p.effectiveRole=="client")
                return p
            }
            val p=profile()
            val authorization=Identity.getAuthorizationClient(context)
            val grant=authorization.authorize(AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(naxaBackupDriveScope))).build()).naxaBackupAwait()
            if(grant.hasResolution()){
                NaxaDriveSchedule.record(context,owner,"Google Drive demande une nouvelle autorisation")
                return@withLock Result.success()
            }
            val access=naxaBackupDriveToken(grant)
            val drive=NaxaBackupDriveClient(owner)
            val account=withContext(Dispatchers.IO){drive.account(access)}
            if(account!=config.getString("account")){
                NaxaDriveSchedule.record(context,owner,"Compte Google différent : aucun transfert")
                return@withLock Result.success()
            }
            profile()
            val queue=NaxaPendingBackupStore(context,owner,"scheduled")
            var pending=withContext(Dispatchers.IO){queue.load()}
            if(pending==null){
                val row=NativeOperations(auth,p).ownProfile()
                val archive=withContext(Dispatchers.Default){NaxaPersonalArchive.seal(NaxaPersonalArchive.snapshot(row,owner),config.getString("phrase"))}
                profile()
                pending=withContext(Dispatchers.IO){drive.prepare(access,archive).also{queue.save(it)}}
            }
            profile()
            val entry=requireNotNull(pending)
            withContext(Dispatchers.IO){check(!isStopped&&active()!=null);drive.finish(access,entry);queue.clear()}
            NaxaDriveSchedule.record(context,owner,"Profil personnel sauvegardé et relu")
            Result.success()
        }catch(e:CancellationException){throw e}
        catch(_:NaxaBackupDriveExpired){NaxaDriveSchedule.record(context,owner,"Autorisation Google expirée");Result.success()}
        catch(_:NaxaBackupDriveQuota){NaxaDriveSchedule.record(context,owner,"Quota Drive atteint");Result.success()}
        catch(_:Exception){
            NaxaDriveSchedule.record(context,owner,"Sauvegarde non confirmée")
            if(runAttemptCount<2)Result.retry() else Result.success()
        }
    }
}

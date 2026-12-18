package cm.naxa.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith

/** Explicit synthetic local lifecycle proof. No real OAuth account or network calls. */
@RunWith(AndroidJUnit4::class)
class NaxaDriveLifecycleInstrumentationTest {
    private val owner="f21d9ad2-9c94-48ed-96bf-27cdb7891788"
    private val other="00000000-0000-4000-8000-000000000009"
    private val context get()=InstrumentationRegistry.getInstrumentation().targetContext
    private fun scheduleKey(id:String)="naxa.drive.schedule."+id
    private fun seedSchedule(id:String){
        SecureTokenStore(context).sealPreference(scheduleKey(id),JSONObject().put("owner",id)
            .put("account","synthetic-account").put("generation","fixture").toString())
    }
    @Test fun seedLocalStateForReinstall(){
        val store=SecureTokenStore(context)
        store.clear()
        store.save("fixture-access","fixture-refresh")
        seedSchedule(owner)
        seedSchedule(other)
        val queue=NaxaPendingBackupStore(context,owner)
        queue.clear()
        val archive=NaxaPersonalArchive.seal(NaxaPersonalArchive.snapshot(JSONObject().put("id",owner),owner),"synthetic phrase 123")
        queue.save(NaxaPendingUpload("fixture-account","fixture-folder","fixture-file","NAXA+-fixture.naxabackup",archive))
        check(store.read()==("fixture-access" to "fixture-refresh"))
        check(NaxaDriveSchedule.config(context,owner)!=null&&NaxaDriveSchedule.config(context,other)!=null)
        check(queue.load()!=null&&NaxaPendingBackupStore(context,other).load()==null)
        // Clear local session and verify automatic grants are removed for both owners.
        store.clear()
        check(store.read()==null&&NaxaDriveSchedule.config(context,owner)==null&&NaxaDriveSchedule.config(context,other)==null)
        check(queue.load()!=null) // encrypted manual retry remains owner-scoped
        // Seed again, then leave state in place for the host's actual uninstall.
        store.save("fixture-access","fixture-refresh")
        seedSchedule(owner)
        seedSchedule(other)
        check(store.read()!=null&&NaxaDriveSchedule.config(context,owner)!=null&&queue.load()!=null)
    }
    @Test fun freshInstallDoesNotRecoverLocalSessionOrQueue(){
        val store=SecureTokenStore(context)
        check(store.read()==null)
        check(NaxaDriveSchedule.config(context,owner)==null&&NaxaDriveSchedule.config(context,other)==null)
        check(NaxaPendingBackupStore(context,owner).load()==null)
        check(NaxaPendingBackupStore(context,other).load()==null)
        check(NaxaPendingBackupStore(context,owner,"scheduled").load()==null)
    }
}

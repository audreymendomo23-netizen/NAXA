package cm.naxa.app

import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NativeAlphaNavigationTest {
    // Opt-in for a clean emulator connected only to the reserved .invalid hosts.
    private fun evidence(device:UiDevice, name:String) {
        val mode=InstrumentationRegistry.getArguments().getString("naxaVisualEvidence")
        if(mode!="guest" && mode!="timing") return
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        check(BuildConfig.DEBUG && BuildConfig.NAXA_BASE_URL.trimEnd('/')=="https://naxa.invalid")
        check(ctx.packageName=="cm.naxa.app.alpha4")
        device.waitForIdle()
        check(device.currentPackageName==ctx.packageName) { "Fenêtre extérieure à l’application" }
        if(mode=="timing" && name!="053-guest" && name!="bebe-maman") return
        val dir=java.io.File(ctx.filesDir,if(mode=="timing") "guest-timing" else "guest-review").apply { mkdirs() }
        if(mode=="guest") {
        // Capture the whole device display, including native status and navigation bars.
        val bitmap=checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            java.io.File(dir,"$name.png").outputStream().use {
                check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it))
            }
        } finally { bitmap.recycle() }
        }
        val metrics=device.executeShellCommand("dumpsys gfxinfo "+ctx.packageName)
        java.io.File(dir,"$name.txt").writeText(metrics.lineSequence().filter {
            it.startsWith("Total frames rendered:") || it.startsWith("Janky frames:") ||
                it.contains("percentile:") || it.startsWith("Stats since:")
        }.joinToString("\n"))
    }

    private fun unlock(device:UiDevice){
        device.wakeUp()
        device.executeShellCommand("wm dismiss-keyguard")
        device.waitForIdle()
    }
    // On a production-origin test, the official update dialog can legitimately
    // appear. Dismissing it is a normal user action, not a test bypass.
    private fun dismissUpdateIfPresent(device:UiDevice){
        freshUi {
            if(device.hasObject(By.textContains("Nouvelle version")))
                device.findObject(By.text("Plus tard"))?.click()
        }
    }
    // Compose can replace accessibility nodes between lookup and use.
    // Retry only stale UI handles, never a failed assertion or missing screen.
    private fun <T> freshUi(action: () -> T): T {
        repeat(3) {
            try { return action() } catch (_: StaleObjectException) {
                android.os.SystemClock.sleep(250)
            }
        }
        return action()
    }
    private fun scrollLogin(device:UiDevice,down:Boolean){
        val region=freshUi{device.findObject(By.scrollable(true))?.visibleBounds}
        if(region!=null&&region.height()>device.displayHeight/4){
            val x=region.left+region.width()/4
            val upper=region.top+region.height()/5
            val lower=region.bottom-region.height()/5
            device.swipe(x,if(down)lower else upper,x,if(down)upper else lower,30)
        }else{
            val lower=device.displayHeight*4/5
            val upper=device.displayHeight/3
            device.swipe(device.displayWidth/2,if(down)lower else upper,device.displayWidth/2,if(down)upper else lower,25)
        }
        device.waitForIdle()
    }
    // Reclaim focus once only if the launcher is covering a newly started task.
    // Do not hide app failures, permission prompts or system error dialogs.
    private fun awaitLoginForeground(device:UiDevice) {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val target=By.pkg(context.packageName).depth(0)
        if(device.wait(Until.hasObject(target),5000)) return
        val launcher=device.launcherPackageName ?: return
        if(device.currentPackageName!=launcher) return
        unlock(device)
        context.startActivity(Intent(context,MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
        require(device.wait(Until.hasObject(target),10000)) { "Application hors premier plan après reprise" }
    }
    // Do not tap a moving target during a fling. Only one actual touch is dispatched.
    private fun tapStable(device: UiDevice,label:String) {
        var last:android.graphics.Rect?=null
        var stationarySince=0L
        val deadline=android.os.SystemClock.uptimeMillis()+8000
        while(android.os.SystemClock.uptimeMillis()<deadline) {
            val rect=freshUi {
                device.findObject(By.text(label))?.takeIf { it.isEnabled }?.visibleBounds
            }
            val now=android.os.SystemClock.uptimeMillis()
            if(rect==null || rect.isEmpty || rect!=last) {
                stationarySince=now
                last=rect
            } else if(now-stationarySince>=400) {
                require(rect.centerY() in device.displayHeight/20 until device.displayHeight*19/20)
                check(device.click(rect.centerX(),rect.centerY()))
                return
            }
            android.os.SystemClock.sleep(80)
        }
        throw AssertionError("Cible mouvante ou absente pour $label "+loginState(device))
    }

    private fun loginState(device:UiDevice):String{
        val app=InstrumentationRegistry.getInstrumentation().targetContext.packageName
        return "foreground="+(device.currentPackageName==app)+
            " heading="+device.hasObject(By.text("Me connecter"))+
            " scroll="+device.hasObject(By.scrollable(true))+
            " update="+device.hasObject(By.textContains("Nouvelle version"))
    }
    @Test fun pendingDriveArchiveSurvivesStoreRecreationAndKeepsOwnersIsolated(){
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val owner=java.util.UUID.randomUUID().toString()
        val other=java.util.UUID.randomUUID().toString()
        val manual=NaxaPendingBackupStore(context,owner)
        val scheduled=NaxaPendingBackupStore(context,owner,"scheduled")
        val otherStore=NaxaPendingBackupStore(context,other)
        try{
            // Exercise the actual 10 MiB published-exam ceiling through the durable encrypted queue.
            val archive=run {
                val pdf=ByteArray(NaxaBackupExamFile.MAX){32}
                "%PDF-1.4\n".toByteArray().copyInto(pdf)
                "%%EOF".toByteArray().copyInto(pdf,pdf.size-5)
                val doc=NaxaBackupExamFile.pack(owner,owner,"application/pdf",pdf)
                NaxaPersonalArchive.seal(NaxaPersonalArchive.snapshot(org.json.JSONObject().put("id",owner),owner,examFile=doc),"synthetic phrase 123")
            }
            require(archive.size>15_000_000 && archive.size<=NaxaPersonalArchive.MAX_ENVELOPE_BYTES)
            val upload=NaxaPendingUpload("fixture-account","fixture-folder","fixture-file","NAXA+-fixture.naxabackup",archive)
            manual.save(upload)
            val recovered=requireNotNull(NaxaPendingBackupStore(context,owner).load())
            require(recovered.id==upload.id&&recovered.driveAccount==upload.driveAccount&&recovered.archive.contentEquals(archive))
            require(scheduled.load()==null&&otherStore.load()==null)
            require(runCatching{manual.save(upload)}.isFailure)
            manual.clear()
            require(manual.load()==null)
        }finally{manual.clear();scheduled.clear();otherStore.clear()}
    }
    @Test fun publicReleaseSettingsAccessibleWithoutAccount() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        val device=UiDevice.getInstance(instrumentation)
        unlock(device)
        SecureTokenStore(context).clear()
        ActivityScenario.launch(MainActivity::class.java).use {
            device.wait(Until.hasObject(By.text("Me connecter")),30000)
            dismissUpdateIfPresent(device)
            var control=device.findObject(By.text("Mises à jour de l’application"))
            repeat(5) {
                if(control==null) {
                    device.swipe(device.displayWidth/2,device.displayHeight*4/5,device.displayWidth/2,device.displayHeight/3,25)
                    control=device.wait(Until.findObject(By.text("Mises à jour de l’application")),2000)
                }
            }
            requireNotNull(control) { "Public release preferences inaccessible at login" }.click()
            requireNotNull(device.wait(Until.findObject(By.text("Notifications de version")),10000))
            requireNotNull(device.wait(Until.findObject(By.textContains("même sans compte")),10000))
            requireNotNull(device.wait(Until.findObject(By.text("Fermer")),10000)).click()
        }
    }
    @Test fun accountRecoveryAndGuestSearch() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val device = UiDevice.getInstance(instrumentation)
        unlock(device)
        SecureTokenStore(instrumentation.targetContext).clear()
        instrumentation.targetContext.getSharedPreferences("naxa_age_declaration", 0).edit().clear().commit()
        instrumentation.targetContext.getSharedPreferences("naxa_terms_continuation", 0).edit().clear().commit()
        fun visible(label: String): androidx.test.uiautomator.UiObject2 {
            val target=By.textContains(label)
            // An asynchronous update can cover the screen after the first lookup.
            for(down in listOf(true,false))repeat(7){
                dismissUpdateIfPresent(device)
                device.wait(Until.findObject(target),1200)?.let{return it}
                scrollLogin(device,down)
            }
            dismissUpdateIfPresent(device)
            return device.wait(Until.findObject(target),3000)
                ?:throw AssertionError("Écran attendu introuvable pour $label "+loginState(device))
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            awaitLoginForeground(device)
            val start=android.os.SystemClock.elapsedRealtime()
            var ready=false
            while(!ready&&android.os.SystemClock.elapsedRealtime()-start<45000){
                dismissUpdateIfPresent(device)
                ready=device.wait(Until.hasObject(By.text("Me connecter")),1000)
            }
            require(ready){"Accueil connexion absent avant contrôle des CGU "+loginState(device)}
            evidence(device,"001-login")
            dismissUpdateIfPresent(device)
            val noticeBounds = freshUi { visible("En continuant, j'accepte les").visibleBounds }
            val signInBounds = freshUi { visible("Se connecter").visibleBounds }
            require(noticeBounds.top < signInBounds.top) { "CGU must precede the primary action" }
            require(!device.hasObject(By.textContains("Confirmez votre majorité")))
            val link = device.findObject(By.text("Conditions Générales d'Utilisation"))
            if (link != null) link.click() else {
                val bounds = freshUi { visible("En continuant, j'accepte les").visibleBounds }
                // Link wraps onto the last line on compact screens; try only within the notice.
                device.click(bounds.centerX(), bounds.bottom - 8)
                if (!device.wait(Until.hasObject(By.desc("Fermer les conditions d’utilisation")), 2000))
                    device.click(bounds.left + bounds.width() * 3 / 4, bounds.centerY())
            }
            requireNotNull(device.wait(Until.findObject(By.desc("Fermer les conditions d’utilisation")), 10000))
            visible("1. Acceptation des conditions")
            evidence(device,"169-terms")
            require(!instrumentation.targetContext.getSharedPreferences("naxa_terms_continuation", 0).contains("version"))
            freshUi { requireNotNull(device.wait(Until.findObject(By.desc("Fermer les conditions d’utilisation")), 10000)).click() }
            require(device.wait(Until.gone(By.desc("Fermer les conditions d’utilisation")),10000)) {
                "La feuille des conditions reste ouverte"
            }
            // Wait for the sheet window to close and expose the complete tap target.
            // Only scroll before the tap, never repeat a submitted action.
            fun tapLogin(label:String) {
                device.waitForIdle()
                val rect=freshUi { visible(label).visibleBounds }
                if(rect.bottom>=device.displayHeight*9/10) scrollLogin(device,true)
                if(rect.top<=device.displayHeight/12) scrollLogin(device,false)
                tapStable(device,label)
            }
            tapLogin("Créer mon compte")
            visible("Prénom")
            evidence(device,"002-signup")
            require(!device.hasObject(By.textContains("Nom d’utilisateur"))) { "Client signup must not require an identifier" }
            visible("Retour à la connexion")
            tapStable(device,"Retour à la connexion")
            tapLogin("Mot de passe oublié")
            visible("Adresse e-mail")
            visible("Recevoir mon code")
            evidence(device,"003-recovery")
            visible("Retour à la connexion")
            tapStable(device,"Retour à la connexion")
            tapLogin("Continuer en visiteur")
            visible("Rechercher un médicament")
            evidence(device,"053-guest")
            require(instrumentation.targetContext.getSharedPreferences("naxa_terms_continuation", 0).getString("version", null) == NATIVE_TERMS_VERSION)
        }
    }
    @Test fun guestCanEnterPublicUniversesWithoutAccount() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        unlock(device)
        SecureTokenStore(context).clear()
        check(context.getSharedPreferences("naxa_age_declaration", 0).edit().clear().commit())
        check(context.getSharedPreferences("naxa_terms_continuation", 0).edit().clear().commit())
        ActivityScenario.launch(MainActivity::class.java).use {
            require(device.wait(Until.hasObject(By.text("Me connecter")),30000)) { "Accueil connexion absent" }
            dismissUpdateIfPresent(device)
            fun reach(label: String): androidx.test.uiautomator.UiObject2 {
                for(down in listOf(true,false)) repeat(7) {
                    dismissUpdateIfPresent(device)
                    device.wait(Until.findObject(By.text(label)), 1000)?.let { return it }
                    val lower=device.displayHeight*4/5
                    val upper=device.displayHeight/3
                    device.swipe(device.displayWidth/2,if(down) lower else upper,
                        device.displayWidth/2,if(down) upper else lower,25)
                    device.waitForIdle()
                }
                return requireNotNull(device.wait(Until.findObject(By.text(label)), 8000)) {
                    "Écran attendu introuvable pour $label"
                }
            }
            // A partially exposed button at the bottom of the login form can still
            // match By.text. Settle the scroll and resolve it again before one tap.
            freshUi {
                val label="Continuer en visiteur"
                val guest=reach(label)
                if (guest.visibleBounds.bottom >= device.displayHeight * 9 / 10) {
                    scrollLogin(device,true)
                }
                device.waitForIdle()
                dismissUpdateIfPresent(device)
                val button=reach(label)
                require(button.isEnabled) { "Accès visiteur désactivé" }
            }
            tapStable(device,"Continuer en visiteur")
            val deadline=android.os.SystemClock.elapsedRealtime()+45000
            var home=false
            while(android.os.SystemClock.elapsedRealtime()<deadline && !home){
                dismissUpdateIfPresent(device)
                home=device.wait(Until.hasObject(By.textContains("Rechercher un médicament")),1000)
            }
            require(home) { "Accueil visiteur absent après transition "+loginState(device) }
            require(context.getSharedPreferences("naxa_terms_continuation",0).getString("version",null)==NATIVE_TERMS_VERSION)
            fun openUniverse(label:String){
                freshUi { requireNotNull(device.wait(Until.findObject(By.desc("Ouvrir le menu")),10000)).click() }
                freshUi { reach(label).click() }
            }
            evidence(device,"053-home")
            openUniverse("Parapharmacie")
            // On compact screens the call-to-action can be below the fold.
            // Keep the exact text assertion, including after returning to the drawer.
            reach("Se connecter pour poursuivre")
            evidence(device,"parapharmacie")
            device.pressBack()
            requireNotNull(device.wait(Until.findObject(By.desc("Ouvrir le menu")),15000))
            openUniverse("Bébé & Maman")
            reach("Se connecter pour poursuivre")
            evidence(device,"bebe-maman")
            device.pressBack()
        }
    }
    @Test fun invitationIntentFromCloudflareSurvivesGuestTransition() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        unlock(device)
        SecureTokenStore(context).clear()
        context.getSharedPreferences("naxa_age_declaration", 0).edit().clear().commit()
        org.junit.Assume.assumeTrue("Dedicated Cloudflare origin qualification", BuildConfig.NAXA_BASE_URL == "https://naxa-plus.naxa-home.workers.dev")
        val token = "f21d9ad2-9c94-48ed-96bf-27cdb7891788"
        for (kind in listOf("livreur", "personnel-examen")) {
            val url = Uri.parse(BuildConfig.NAXA_BASE_URL + "/invitation/$kind?token=$token")
            val intent = Intent(Intent.ACTION_VIEW, url).addCategory(Intent.CATEGORY_BROWSABLE)
                .setPackage(context.packageName)
            val resolved = requireNotNull(context.packageManager.resolveActivity(intent, 0))
            require(resolved.activityInfo.name == MainActivity::class.java.name)
            intent.setClassName(context.packageName, resolved.activityInfo.name)
            ActivityScenario.launch<MainActivity>(intent).use {
                // The hosted origin can return a genuine update notice, unlike
                // the local Replay server. EntryScene also has a scrolling hero
                // and form: wait for login, then use normal user scroll actions.
                // Never log or dump the invitation token or UI contents.
                fun loginControl(label: String): androidx.test.uiautomator.UiObject2 {
                    val deadline = android.os.SystemClock.elapsedRealtime() + 30_000
                    while (android.os.SystemClock.elapsedRealtime() < deadline) {
                        dismissUpdateIfPresent(device)
                        device.wait(Until.findObject(By.text(label)), 1_000)?.let { return it }
                        if (device.hasObject(By.text("Me connecter")) ||
                            device.hasObject(By.text("Se connecter")) ||
                            device.hasObject(By.text("Continuer avec Google"))) {
                            scrollLogin(device,true)
                        }
                    }
                    // A compact screen may hide the login title after scrolling.
                    // Use a bounded search in both directions, exactly as in the
                    // successful native account-recovery recipe.
                    for (direction in listOf(true, false)) {
                        repeat(5) {
                            dismissUpdateIfPresent(device)
                            device.wait(Until.findObject(By.text(label)), 1_500)?.let { return it }
                            scrollLogin(device,direction)
                        }
                    }
                    throw AssertionError("Action de connexion introuvable: $label ($kind) "+loginState(device))
                }
                freshUi { loginControl("Continuer en visiteur").click() }
                val notice = "Connectez-vous avec l’adresse destinataire pour ouvrir votre invitation."
                val deadline = android.os.SystemClock.elapsedRealtime() + 20_000
                var noticeVisible = false
                while (!noticeVisible && android.os.SystemClock.elapsedRealtime() < deadline) {
                    dismissUpdateIfPresent(device)
                    noticeVisible = device.wait(Until.hasObject(By.text(notice)), 1_000)
                }
                require(noticeVisible) { "Invitation visiteur non conservée ($kind)" }
                // Check access protection while the invitation notice is active,
                // not merely after leaving the screen.
                require(!device.hasObject(By.textContains("Accepter · Livreur")))
                require(!device.hasObject(By.textContains("Accepter · Personnel")))
                require(!context.getSharedPreferences("naxa_terms_continuation", 0)
                    .getString("version", null).isNullOrBlank()) { "CGU non enregistrées ($kind)" }
                device.pressBack()
                require(!device.hasObject(By.textContains("Accepter · Livreur")))
                require(!device.hasObject(By.textContains("Accepter · Personnel")))
            }
        }
    }
}

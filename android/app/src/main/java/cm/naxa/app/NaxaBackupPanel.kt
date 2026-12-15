package cm.naxa.app

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

internal class NaxaBackupAccountMismatch:IllegalStateException("Compte Google différent")
internal suspend fun verifyNaxaBackupIdentity(expected:String,validateSession:suspend ()->Unit,readAccount:suspend ()->String):String{
    validateSession()
    if(readAccount()!=expected)throw NaxaBackupAccountMismatch()
    validateSession()
    return expected
}

// LOYABLE OwnerBackupPanel pattern, with a separate NAXA profile scope.
// Only the caller's personal profile is currently portable, not the ledger,
// prescriptions, recordings, organizational records or authentication state.
@Composable
internal fun NaxaBackupPanel(ops:NativeOperations,back:()->Unit){
    val client=ops.profile.activeWorkspace=="client"&&ops.profile.effectiveRole=="client"
    val institutionKind=when{
        ops.profile.activeWorkspace=="pharmacy"&&ops.profile.effectiveRole=="promoteur"->"pharmacy"
        ops.profile.activeWorkspace=="partner"&&ops.profile.effectiveRole=="owner"->"partner"
        ops.profile.activeWorkspace=="medical_exams"&&ops.profile.effectiveRole=="directeur"->"medical_exams"
        else->null
    }
    var showInstitution by remember(ops.profile){mutableStateOf(false)}
    suspend fun validateSession(){
        val active=requireNotNull(ops.auth.restoreSession())
        require(active.ageVerified && active.userId==ops.profile.userId && active.activeWorkspace==ops.profile.activeWorkspace &&
            active.effectiveRole==ops.profile.effectiveRole && active.activePharmacyId==ops.profile.activePharmacyId &&
            active.activePartnerId==ops.profile.activePartnerId && active.activePartnerType==ops.profile.activePartnerType && active.activeCenterId==ops.profile.activeCenterId)
    }
    if(showInstitution&&institutionKind!=null){
        NaxaInstitutionBackupScreen(ops,institutionKind){showInstitution=false}
        return
    }
    // Dispose old consent, previews and OAuth state on every workspace/role change.
    key(ops.profile) { NaxaPersonalBackupScreen(ops.profile.userId,back,institution={if(institutionKind!=null)showInstitution=true},institutionAvailable=institutionKind!=null,snapshot={
        validateSession()
        ops.ownProfile().also{validateSession()}
    },addressSnapshot=if(client){{ validateSession();ops.address().also{validateSession()} }}else null,
    addressCurrent=if(client){{ validateSession();ops.backupAddressForRestore().also{validateSession()} }}else null,
    restoreAddress=if(client){{expected,archived->validateSession();ops.restoreBackupAddress(expected,archived)}}else null,
    indexSnapshot=if(client){{medical,financial->validateSession();ops.backupPersonalIndex(medical,financial).also{validateSession()}}}else null,
    receiptSnapshot=if(client){{id->validateSession();ops.backupPaidReceipt(id).also{validateSession()}}}else null,
    prescriptionSnapshot=if(client){{id->validateSession();ops.backupOriginalPrescription(id).also{validateSession()}}}else null,
    examFileSnapshot=if(client){{id->validateSession();ops.backupPublishedExamFile(id).also{validateSession()} }}else null,
    allowSchedule=client,
    restoreNames=if(client){
        {first:String,last:String->validateSession();ops.rename(first,last)}
    }else null) }
}

@Composable
internal fun NaxaPersonalBackupScreen(owner:String,back:()->Unit,snapshot:suspend ()->JSONObject,
    restoreNames:(suspend (String,String)->Unit)?=null,addressSnapshot:(suspend ()->JSONObject)?=null,
    addressCurrent:(suspend ()->JSONObject)?=null,restoreAddress:(suspend (JSONObject,JSONObject)->Unit)?=null,
    indexSnapshot:(suspend (Boolean,Boolean)->JSONObject)?=null,receiptSnapshot:(suspend (String)->JSONObject)?=null,prescriptionSnapshot:(suspend (String)->JSONObject)?=null,examFileSnapshot:(suspend (String)->JSONObject)?=null,allowSchedule:Boolean=false,institution:()->Unit={},institutionAvailable:Boolean=false){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val drive=remember(owner){NaxaBackupDriveClient(owner)}
    val pendingStore=remember(owner){NaxaPendingBackupStore(context,owner)}
    var queuedUpload by remember(owner){mutableStateOf(false)}
    var scheduleOn by remember(owner){mutableStateOf(false)}
    var scheduleDays by remember(owner){mutableIntStateOf(7)}
    var scheduleConsent by remember(owner){mutableStateOf(false)}
    LaunchedEffect(owner){scheduleOn=withContext(Dispatchers.IO){NaxaDriveSchedule.enabled(context,owner)}}
    LaunchedEffect(owner){queuedUpload=withContext(Dispatchers.IO){runCatching{pendingStore.load()!=null}.getOrDefault(true)}}
    val authorization=remember(context){Identity.getAuthorizationClient(context)}
    var token by remember(owner){mutableStateOf<String?>(null)}
    var driveAccount by remember(owner){mutableStateOf<String?>(null)}
    var files by remember(owner){mutableStateOf<List<NaxaBackupDriveFile>>(emptyList())}
    var password by remember(owner){mutableStateOf("")}
    var confirm by remember(owner){mutableStateOf("")}
    var busy by remember(owner){mutableStateOf(false)}
    var pending by remember(owner){mutableStateOf(false)}
    var notice by remember(owner){mutableStateOf("")}
    var preview by remember(owner){mutableStateOf<JSONObject?>(null)}
    var selected by remember(owner){mutableStateOf<String?>(null)}
    var last by remember(owner){mutableStateOf("")}
    var includeAddress by remember(owner,addressSnapshot!=null){mutableStateOf(false)}
    var includeMedicalIndex by remember(owner,indexSnapshot!=null){mutableStateOf(false)}
    var includeFinancialIndex by remember(owner,indexSnapshot!=null){mutableStateOf(false)}
    var addressBefore by remember(owner,selected){mutableStateOf<JSONObject?>(null)}
    var includeReceipt by remember(owner){mutableStateOf(false)}
    var receiptId by remember(owner){mutableStateOf("")}
    var includePrescription by remember(owner){mutableStateOf(false)}
    var prescriptionId by remember(owner){mutableStateOf("")}
    var includeExamFile by remember(owner){mutableStateOf(false)}
    var examFileId by remember(owner){mutableStateOf("")}
    fun run(block:suspend ()->Unit){
        if(busy||pending)return
        busy=true;notice=""
        scope.launch{
            try{block()}
            catch(e:CancellationException){throw e}
            catch(e:NaxaBackupDriveExpired){
                val expired=token
                token=null;driveAccount=null;files=emptyList();preview=null;selected=null;last="";addressBefore=null
                if(expired!=null){
                    try{authorization.clearToken(ClearTokenRequest.builder().setToken(expired).build()).naxaBackupAwait()}
                    catch(cancelled:CancellationException){throw cancelled}
                    catch(_:Exception){/* Local session is already closed; remote/cache failure cannot reopen it. */}
                }
                notice="Reconnectez Google Drive."
            }catch(_:NaxaBackupAccountMismatch){
                token=null;driveAccount=null;files=emptyList();preview=null;selected=null;last="";addressBefore=null
                scheduleConsent=false
                notice="Compte Google différent. Reconnectez le compte autorisé."
            }catch(_:NaxaBackupDriveQuota){notice="Quota Google Drive atteint. Libérez de l’espace ou réessayez plus tard."}
            catch(_:NaxaBackupDriveTemporary){notice="Google Drive temporairement indisponible. Actualisez les archives avant un nouvel envoi."}
            catch(_:Exception){notice="Opération non confirmée. Vérifiez votre connexion, votre phrase secrète ou actualisez l’aperçu."}
            finally{password="";confirm="";busy=false}
        }
    }
    suspend fun live():JSONObject=snapshot().also{require(it.getString("id")==owner)}
    suspend fun connected(value:String){
        live()
        val loaded=withContext(Dispatchers.IO){
            // Validate the stable Drive account ID before exposing an associated session.
            val account=drive.account(value)
            val rows=drive.list(value)
            require(drive.account(value)==account)
            account to rows
        }
        live()
        driveAccount=loaded.first
        files=loaded.second
        token=value;notice="Google Drive connecté."
    }
    val consent=rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()){result->
        pending=false
        if(result.resultCode==Activity.RESULT_OK && result.data!=null)run{
            connected(naxaBackupDriveToken(authorization.getAuthorizationResultFromIntent(requireNotNull(result.data))))
        }else notice="Autorisation annulée."
    }
    suspend fun verifyDriveAccount(access:String):String{
        require(token==access)
        val expected=requireNotNull(driveAccount)
        return verifyNaxaBackupIdentity(expected,{live();Unit},{withContext(Dispatchers.IO){drive.account(access)}})
    }
    val saveReceipt=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->
        pending=false
        if(uri!=null)run{
            val archive=requireNotNull(preview)
            require(receiptSnapshot!=null)
            verifyDriveAccount(requireNotNull(token))
            NaxaPersonalArchive.verifyOwner(archive,owner)
            val bytes=NaxaBackupReceipt.bytes(archive.getJSONObject("personal_receipt"))
            try{
                withContext(Dispatchers.IO){
                    requireNotNull(context.contentResolver.openOutputStream(uri,"wt")).use{it.write(bytes)}
                }
                notice="Copie PDF extraite. Aucune transaction modifiée."
            }finally{bytes.fill(0)}
        }
    }
    val savePrescription=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->
        pending=false
        if(uri!=null)run{
            val archive=requireNotNull(preview);require(prescriptionSnapshot!=null)
            verifyDriveAccount(requireNotNull(token));NaxaPersonalArchive.verifyOwner(archive,owner)
            val bytes=NaxaBackupPrescription.bytes(archive.getJSONObject("personal_prescription"))
            try{withContext(Dispatchers.IO){requireNotNull(context.contentResolver.openOutputStream(uri,"wt")).use{it.write(bytes)}};notice="Original extrait. Aucun dossier médical modifié."}
            finally{bytes.fill(0)}
        }
    }
    val saveExamFile=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->
        pending=false
        if(uri!=null)run{
            val archive=requireNotNull(preview);require(examFileSnapshot!=null)
            verifyDriveAccount(requireNotNull(token))
            NaxaPersonalArchive.verifyOwner(archive,owner)
            val bytes=NaxaBackupExamFile.bytes(archive.getJSONObject("personal_exam_file"))
            try{withContext(Dispatchers.IO){requireNotNull(context.contentResolver.openOutputStream(uri,"wt")).use{it.write(bytes)}};notice="Pièce originale extraite. Aucun résultat serveur modifié."}
            finally{bytes.fill(0)}
        }
    }
    fun leave(){if(!busy&&!pending){token=null;driveAccount=null;password="";confirm="";preview=null;back()}}
    BackHandler { leave() }
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)){
        TextButton(::leave,enabled=!busy&&!pending){Text("Retour")}
        Text("Sauvegarde et synchronisation",style=MaterialTheme.typography.headlineSmall)
        Text("Google Drive · Profil personnel")
        if(institutionAvailable)OutlinedButton(onClick=institution,enabled=!busy&&!pending){Text("Sauvegarde institutionnelle") }
        Text("Les archives sont chiffrées avec votre phrase secrète. Profil personnel et options client sur consentement distinct : adresse, index récent des dossiers et crédits. Une copie de reçu de caisse vérifié peut être incluse séparément. Un original d’ordonnance personnelle peut aussi être inclus sur accord distinct. Aucun dossier tiers, facture fiscale, registre métier, GPS ou accès n’est inclus.")
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(token==null)Button(enabled=!busy&&!pending,onClick={run{
            live()
            val result=authorization.authorize(AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(naxaBackupDriveScope))).build()).naxaBackupAwait()
            if(result.hasResolution()){
                pending=true
                try{consent.launch(IntentSenderRequest.Builder(requireNotNull(result.pendingIntent).intentSender).build())}
                catch(e:Exception){pending=false;throw e}
            }else connected(naxaBackupDriveToken(result))
        }}){Text("Associer mon Google Drive")}
        token?.let{access->
            Text("Google Drive associé pour cette session · compte …"+requireNotNull(driveAccount).takeLast(6))
            TextButton(enabled=!busy,onClick={run{
                // Close the local grant immediately, even if the remote OAuth
                // endpoint is unreachable. Never present remote revocation as confirmed on failure.
                token=null;driveAccount=null;files=emptyList();preview=null;selected=null;last="";addressBefore=null
                scheduleConsent=false
                withContext(Dispatchers.IO){NaxaDriveSchedule.transferMutex.withLock{NaxaDriveSchedule.disable(context,owner)}}
                scheduleOn=false
                val revoked=try{
                    withContext(Dispatchers.IO){drive.revoke(access)}
                    true
                }catch(e:CancellationException){throw e}catch(_:Exception){false}
                val cacheCleared=try{
                    authorization.clearToken(ClearTokenRequest.builder().setToken(access).build()).naxaBackupAwait()
                    true
                }catch(e:CancellationException){throw e}catch(_:Exception){false}
                if(revoked){
                    withContext(Dispatchers.IO){pendingStore.clear();NaxaPendingBackupStore(context,owner,"scheduled").clear()}
                    queuedUpload=false
                }
                notice=when{
                    !revoked->"Session Drive fermée et planification désactivée. Révocation Google non confirmée ; vérifiez vos accès Google. Archive locale chiffrée conservée."
                    !cacheCleared->"Accès Google révoqué ; nettoyage du cache Google non confirmé."
                    else->"Accès Google révoqué."
                }
            }}){Text("Déconnecter et révoquer")}
            TextButton(enabled=!busy,onClick={
                token=null;driveAccount=null;files=emptyList();preview=null;selected=null;password="";confirm="";last="";addressBefore=null
                run{
                    try{
                        authorization.clearToken(ClearTokenRequest.builder().setToken(access).build()).naxaBackupAwait()
                        notice="Session Drive fermée. La planification éventuellement activée reste indépendante."
                    }catch(e:CancellationException){throw e}catch(_:Exception){
                        notice="Session Drive fermée localement ; nettoyage du cache Google non confirmé."
                    }
                }
            }){Text("Fermer la session Drive")}
            TextButton(enabled=!busy,onClick={run{verifyDriveAccount(access);files=withContext(Dispatchers.IO){drive.list(access)}}}){Text("Actualiser les sauvegardes")}
            if(last.isNotBlank())Text("Dernier envoi vérifié : "+last)
            if(queuedUpload){
                Text("Une archive chiffrée attend la confirmation de son transfert. Reconnectez le même compte Google.")
                OutlinedButton(enabled=!busy,onClick={run{
                    verifyDriveAccount(access)
                    last=withContext(Dispatchers.IO){
                        val entry=requireNotNull(pendingStore.load())
                        NaxaDriveSchedule.transferMutex.withLock{drive.finish(access,entry).also{pendingStore.clear()}}
                    }
                    queuedUpload=false
                    files=withContext(Dispatchers.IO){drive.list(access)}
                    notice="Transfert confirmé sans doublon."
                }}){Text("Reprendre l’envoi")}
                var discard by remember(owner){mutableStateOf(false)}
                TextButton(enabled=!busy,onClick={discard=true}){Text("Abandonner l’envoi local")}
                if(discard)AlertDialog(onDismissRequest={discard=false},title={Text("Abandonner cette archive ?")},
                    text={Text("La copie locale sera supprimée. Un fichier déjà reçu par Drive ne sera pas supprimé.")},
                    confirmButton={TextButton(onClick={discard=false;run{withContext(Dispatchers.IO){pendingStore.clear()};queuedUpload=false}}){Text("Abandonner")}},
                    dismissButton={TextButton(onClick={discard=false}){Text("Annuler")}})
            }
            if(addressSnapshot!=null)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                Text("Inclure mon adresse de livraison (facultatif)",Modifier.weight(1f))
                Checkbox(checked=includeAddress,onCheckedChange={includeAddress=it},enabled=!busy)
            }
            if(indexSnapshot!=null){
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    Text("Inclure les références de mes ordonnances et résultats (sensibles)",Modifier.weight(1f))
                    Checkbox(checked=includeMedicalIndex,onCheckedChange={includeMedicalIndex=it},enabled=!busy)
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    Text("Inclure les références de mes demandes de crédit",Modifier.weight(1f))
                    Checkbox(checked=includeFinancialIndex,onCheckedChange={includeFinancialIndex=it},enabled=!busy)
                }
                Text("Index de 30 entrées par rubrique maximum, identifiants et statuts seulement. Consultation, pas restauration de transactions.")
            }
            if(receiptSnapshot!=null){
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    Text("Inclure un reçu de caisse personnel (peut révéler les achats)",Modifier.weight(1f))
                    Checkbox(checked=includeReceipt,onCheckedChange={includeReceipt=it},enabled=!busy&&!includeExamFile)
                }
                if(includeReceipt)OutlinedTextField(receiptId,{receiptId=it.take(36)},Modifier.fillMaxWidth(),
                    enabled=!busy,singleLine=true,label={Text("Identifiant de la réservation (UUID)")})
            }
            if(prescriptionSnapshot!=null){
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    Text("Inclure une ordonnance originale personnelle (donnée médicale sensible)",Modifier.weight(1f))
                    Checkbox(checked=includePrescription,onCheckedChange={includePrescription=it},enabled=!busy&&!includeExamFile)
                }
                if(includePrescription)OutlinedTextField(prescriptionId,{prescriptionId=it.take(36)},Modifier.fillMaxWidth(),
                    enabled=!busy,singleLine=true,label={Text("Identifiant de l’ordonnance (UUID), 3 Mio maximum")})
            }
            if(examFileSnapshot!=null){
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    Text("Inclure une pièce originale de mes résultats publiés (sensible)",Modifier.weight(1f))
                    Checkbox(checked=includeExamFile,onCheckedChange={includeExamFile=it},enabled=!busy&&!includeReceipt&&!includePrescription)
                }
                if(includeExamFile)OutlinedTextField(examFileId,{examFileId=it.take(36)},Modifier.fillMaxWidth(),enabled=!busy,singleLine=true,label={Text("Identifiant de la pièce (UUID), 10 Mio maximum")})
                Text("Les pièces d’examen sont sauvegardées séparément des reçus et ordonnances pour respecter la limite chiffrée.")
            }
            OutlinedTextField(password,{password=it.take(256)},Modifier.fillMaxWidth(),enabled=!busy,label={Text("Phrase secrète de sauvegarde")},visualTransformation=PasswordVisualTransformation())
            OutlinedTextField(confirm,{confirm=it.take(256)},Modifier.fillMaxWidth(),enabled=!busy,label={Text("Confirmer la phrase secrète")},visualTransformation=PasswordVisualTransformation())
            Button(enabled=!busy&&!queuedUpload&&password.length>=12&&password==confirm&&(!includeReceipt||isNaxaUuid(receiptId))&&(!includePrescription||isNaxaUuid(prescriptionId))&&(!includeExamFile||(isNaxaUuid(examFileId)&&!includeReceipt&&!includePrescription)),onClick={
                val p=password
                run{
                    verifyDriveAccount(access)
                    val profile=live()
                    val address=if(includeAddress)requireNotNull(addressSnapshot).invoke() else null
                    val index=if(includeMedicalIndex||includeFinancialIndex)requireNotNull(indexSnapshot).invoke(includeMedicalIndex,includeFinancialIndex) else null
                    val receipt=if(includeReceipt)requireNotNull(receiptSnapshot).invoke(receiptId.trim()) else null
                    val prescription=if(includePrescription)requireNotNull(prescriptionSnapshot).invoke(prescriptionId.trim()) else null
                    val examFile=if(includeExamFile)requireNotNull(examFileSnapshot).invoke(examFileId.trim()) else null
                    val archive=withContext(Dispatchers.IO){NaxaPersonalArchive.seal(NaxaPersonalArchive.snapshot(profile,owner,address,index,receipt,prescription,examFile),p)}
                    val expectedAccount=verifyDriveAccount(access)
                    val prepared=withContext(Dispatchers.IO){NaxaDriveSchedule.transferMutex.withLock{drive.prepare(access,archive).also{
                        if(it.driveAccount!=expectedAccount)throw NaxaBackupAccountMismatch()
                        pendingStore.save(it)
                    }}}
                    queuedUpload=true
                    verifyDriveAccount(access)
                    last=withContext(Dispatchers.IO){NaxaDriveSchedule.transferMutex.withLock{drive.finish(access,prepared).also{pendingStore.clear()}}}
                    queuedUpload=false
                    files=withContext(Dispatchers.IO){drive.list(access)}
                    notice="Archive personnelle chiffrée enregistrée et relue avec succès."
                }
            }){Text("Sauvegarder maintenant")}
            if(allowSchedule){
                HorizontalDivider()
                Text("Sauvegarde automatique du profil",style=MaterialTheme.typography.titleMedium)
                Text("Profil seul, sans adresse, ordonnance, reçu ni données métier. La phrase secrète est protégée par le Keystore de cet appareil. Arrêt sur déconnexion NAXA, révocation ou changement de compte Google.")
                val status=NaxaDriveSchedule.status(context,owner)
                if(status.isNotBlank())Text(status)
                if(scheduleOn)OutlinedButton(enabled=!busy,onClick={run{
                    withContext(Dispatchers.IO){NaxaDriveSchedule.transferMutex.withLock{NaxaDriveSchedule.disable(context,owner);NaxaPendingBackupStore(context,owner,"scheduled").clear()}}
                    scheduleOn=false;scheduleConsent=false;notice="Planification désactivée."
                }}){Text("Désactiver la sauvegarde automatique")}
                else{
                    listOf(1,7,30).forEach{days->Row(Modifier.fillMaxWidth()){
                        RadioButton(selected=scheduleDays==days,onClick={scheduleDays=days},enabled=!busy)
                        Text("Tous les "+days+" jour(s)")
                    }}
                    Row(Modifier.fillMaxWidth()){
                        Checkbox(checked=scheduleConsent,onCheckedChange={scheduleConsent=it},enabled=!busy)
                        Text("J’autorise les sauvegardes automatiques du profil sur ce Google Drive.")
                    }
                    Button(enabled=!busy&&scheduleConsent&&password.length>=12&&password==confirm,onClick={
                        val phrase=password
                        run{
                            val account=verifyDriveAccount(access)
                            withContext(Dispatchers.IO){NaxaDriveSchedule.transferMutex.withLock{NaxaDriveSchedule.enable(context,owner,account,phrase,scheduleDays)}}
                            scheduleOn=true;notice="Planification enregistrée. Le prochain transfert nécessite une session et une autorisation encore valides."
                        }
                    }){Text("Activer la sauvegarde automatique")}
                }
            }
            Text("Historique des sauvegardes",style=MaterialTheme.typography.titleMedium)
            if(files.isEmpty())Text("Aucune archive.")
            files.forEach{file->
                Text(file.name)
                OutlinedButton(enabled=!busy&&password.length>=12,onClick={
                    val p=password
                    run{
                        preview=null;selected=null;verifyDriveAccount(access)
                        val archive=withContext(Dispatchers.IO){NaxaPersonalArchive.verifyOwner(NaxaPersonalArchive.open(drive.get(access,file.id),p),owner)}
                        verifyDriveAccount(access)
                        preview=archive;selected=file.id
                        notice="Archive vérifiée. Aucune donnée modifiée."
                    }
                }){Text("Vérifier cette archive")}
            }
            preview?.let{archive->
                Text("Archive vérifiée · "+archive.getString("created_at"))
                Text("Le compte et le format de l’archive correspondent. Pour préserver les données synchronisées, aucune restauration automatique ne remplace les données serveur.")
                if(archive.has("personal_exam_file")&&examFileSnapshot!=null){
                    val doc=archive.getJSONObject("personal_exam_file")
                    val ext=when(doc.getString("mime")){"application/pdf"->"pdf";"image/jpeg"->"jpg";else->"png"}
                    Text("Résultat d’examen publié · pièce originale chiffrée")
                    Text("L’extraction produit une copie non chiffrée à l’emplacement choisi. Aucun résultat serveur n’est recréé.")
                    OutlinedButton(enabled=!busy&&!pending,onClick={pending=true;try{saveExamFile.launch("NAXA-examen."+ext)}catch(_:Exception){pending=false;notice="Destination indisponible."}}){Text("Extraire ma pièce d’examen")}
                }
                if(archive.has("personal_prescription")&&prescriptionSnapshot!=null){
                    val doc=archive.getJSONObject("personal_prescription")
                    val ext=when(doc.getString("mime")){"application/pdf"->"pdf";"image/jpeg"->"jpg";else->"png"}
                    Text("Ordonnance originale · copie personnelle chiffrée")
                    Text("L’extraction écrit un document médical non chiffré à l’emplacement choisi. Aucune ordonnance serveur n’est recréée.")
                    OutlinedButton(enabled=!busy&&!pending,onClick={
                        pending=true
                        try{savePrescription.launch("NAXA-ordonnance."+ext)}catch(_:Exception){pending=false;notice="Destination indisponible."}
                    }){Text("Extraire mon ordonnance")}
                }
                if(archive.has("personal_receipt")&&receiptSnapshot!=null){
                    Text("Reçu de caisse PDF · copie personnelle chiffrée")
                    Text("L’extraction produit un PDF non chiffré à l’emplacement choisi. Elle ne restaure aucune vente et ne remplace pas le registre NAXA.")
                    OutlinedButton(enabled=!busy&&!pending,onClick={
                        pending=true
                        try{saveReceipt.launch("NAXA-recu.pdf")}catch(_:Exception){pending=false;notice="Destination indisponible."}
                    }){Text("Extraire mon reçu PDF")}
                }
                if(archive.has("personal_index")&&indexSnapshot!=null){
                    val index=archive.getJSONObject("personal_index")
                    val labels=mapOf("prescriptions" to "Ordonnances","exam_results" to "Résultats d’examens","credit_requests" to "Demandes de crédit")
                    labels.forEach{(name,label)->if(index.has(name)){
                        val section=index.getJSONObject(name)
                        Text(label+" : "+section.getJSONArray("rows").length()+" référence(s)"+if(section.getBoolean("more_available"))" (index partiel)" else "")
                    }}
                    Text("Index informatif uniquement. Les documents, factures et transactions ne sont pas restaurés.")
                }
                if(archive.has("delivery_address")&&addressSnapshot!=null){
                    val address=archive.getJSONObject("delivery_address")
                    Text("Adresse de livraison sauvegardée")
                    listOf("adresse_defaut","ville_defaut","quartier","repere_defaut").forEach{field->
                        address.getString(field).takeIf{it.isNotBlank()}?.let{Text(it)}
                    }
                    if(addressCurrent!=null && restoreAddress!=null){
                        OutlinedButton(enabled=!busy,onClick={run{
                            addressBefore=null;verifyDriveAccount(access)
                            backupAddressFields(address)
                            val current=addressCurrent()
                            require(current.isNull("latitude_defaut")&&current.isNull("longitude_defaut"))
                            addressBefore=current
                        }}){Text("Comparer avec mon adresse actuelle")}
                        addressBefore?.let{before->
                            AlertDialog(onDismissRequest={addressBefore=null},title={Text("Confirmer la restauration de l’adresse ?")},
                                text={Column{
                                    Text("Adresse actuelle : "+before.optString("adresse_defaut")+" · "+before.optString("ville_defaut")+" · "+before.optString("quartier")+" · "+before.optString("repere_defaut"))
                                    Text("Adresse sauvegardée : "+address.optString("adresse_defaut")+" · "+address.optString("ville_defaut")+" · "+address.optString("quartier")+" · "+address.optString("repere_defaut"))
                                    Text("Aucune commande passée ni donnée médicale ne sera modifiée. Une adresse géocodée ou modifiée depuis l’aperçu ne peut pas être écrasée.")
                                }},confirmButton={TextButton(onClick={addressBefore=null;run{verifyDriveAccount(access);restoreAddress(before,address);preview=null;selected=null;notice="Adresse restaurée après contrôle de conflit."}}){Text("Confirmer")}},
                                dismissButton={TextButton(onClick={addressBefore=null}){Text("Annuler")}})
                        }
                    }
                }
                if(restoreNames!=null){
                    val records=archive.getJSONObject("records")
                    val first=records.optString("first_name");val lastName=records.optString("last_name")
                    var restore by remember(selected){mutableStateOf(false)}
                    OutlinedButton(enabled=!busy&&first.length in 2..80&&lastName.length in 2..80,onClick={restore=true}){Text("Restaurer mon nom et prénom")}
                    if(restore)AlertDialog(onDismissRequest={restore=false},title={Text("Restaurer le nom et le prénom ?")},
                        text={Text("Prénom : "+first+"\nNom : "+lastName+"\nLes autres données ne seront pas modifiées.")},
                        confirmButton={TextButton({restore=false;run{verifyDriveAccount(access);restoreNames(first,lastName);preview=null;selected=null;notice="Nom et prénom restaurés."}}){Text("Confirmer")}},
                        dismissButton={TextButton({restore=false}){Text("Annuler")}})
                }
            }
        }
        if(notice.isNotBlank())Text(notice)
    }
}

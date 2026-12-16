package cm.naxa.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

internal fun institutionLocalKey(owner:String,kind:String,organization:String):String{
    require(isNaxaUuid(owner)&&isNaxaUuid(organization)&&kind in setOf("pharmacy","partner","medical_exams"))
    return "naxa.institution.$owner.$kind.$organization"
}
@Composable
internal fun NaxaInstitutionBackupScreen(ops:NativeOperations,kind:String,back:()->Unit){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val storage=remember{SecureTokenStore(context)}
    val client=remember{OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false).callTimeout(60,TimeUnit.SECONDS).build()}
    var organizations by remember(kind,ops.profile.userId){mutableStateOf<List<Pair<String,String>>>(emptyList())}
    var selected by remember(kind,ops.profile.userId){mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var ready by remember{mutableStateOf(false)}
    var consent by remember(selected){mutableStateOf(false)}
    var phrase by remember(selected){mutableStateOf("")}
    var confirmPhrase by remember(selected){mutableStateOf("")}
    var notice by remember{mutableStateOf("")}
    var operation by remember(selected){mutableStateOf<JSONObject?>(null)}
    var archived by remember(selected){mutableStateOf<List<JSONObject>>(emptyList())}
    var nextOffset by remember(selected){mutableStateOf<Int?>(null)}
    var chosenArchive by remember(selected){mutableStateOf<JSONObject?>(null)}
    var restorePlan by remember(selected,chosenArchive?.optString("operation"),phrase){mutableStateOf<JSONObject?>(null)}
    var restoreConsent by remember(restorePlan){mutableStateOf(false)}
    suspend fun ensureSession(){
        val p=requireNotNull(ops.auth.restoreSession())
        require(p.userId==ops.profile.userId&&p.activeWorkspace==ops.profile.activeWorkspace&&p.effectiveRole==ops.profile.effectiveRole)
        require(p.activePharmacyId==ops.profile.activePharmacyId&&p.activePartnerId==ops.profile.activePartnerId&&p.activeCenterId==ops.profile.activeCenterId)
    }
    fun run(block:suspend ()->Unit){
        if(busy)return
        busy=true;notice=""
        scope.launch{try{block()}catch(e:CancellationException){throw e}
            catch(_:Exception){notice="Opération non confirmée. Vérifiez l’autorisation institutionnelle ou réessayez."}
            finally{busy=false}}
    }
    suspend fun request(action:String,organization:String,op:String?=null,fileId:String?=null,offset:Int?=null,planHash:String?=null):JSONObject{
        ensureSession()
        val data=JSONObject().put("action",action).put("kind",kind).put("organization",organization)
        if(op!=null)data.put("operation",op)
        if(offset!=null)data.put("offset",offset)
        if(planHash!=null){data.put("planSha256",planHash);data.put("consent",true)}
        data.put("backend","private")
        if(fileId!=null)data.put("fileId",fileId)
        if(action!="prepare"&&action!="list")data.put("phrase",phrase)
        val token=ops.auth.currentAccessToken()
        val response=withContext(Dispatchers.IO){
            val req=Request.Builder().url(BuildConfig.NAXA_BASE_URL.trimEnd('/')+"/api/v1/backup/institutional")
                .header("Authorization","Bearer "+token).header("Cache-Control","no-store")
                .post(data.toString().toRequestBody("application/json".toMediaType())).build()
            client.newCall(req).execute().use{r->
                require(r.isSuccessful)
                JSONObject(requireNotNull(r.body).string())
            }
        }
        ensureSession()
        require(selected==organization)
        return response
    }
    LaunchedEffect(kind,ops.profile.userId){
        run{
            ensureSession()
            organizations=when(kind){
                "pharmacy"->ops.offices().map{it.getString("id") to it.getString("nom")}
                "partner"->listOf(requireNotNull(ops.profile.activePartnerId) to "Mon établissement partenaire")
                "medical_exams"->listOf(requireNotNull(ops.profile.activeCenterId) to "Mon centre d’examens")
                else->emptyList()
            }.filter{isNaxaUuid(it.first)}
            selected=organizations.singleOrNull()?.first.orEmpty()
        }
    }
    LaunchedEffect(selected){
        ready=false
        if(isNaxaUuid(selected)){
            val key=institutionLocalKey(ops.profile.userId,kind,selected)
            operation=withContext(Dispatchers.IO){storage.preference(key)?.let(::JSONObject)?.takeIf{it.optString("backend")=="private"}}
            ready=true
        }
    }
    BackHandler{if(!busy)back()}
    Column(Modifier.fillMaxSize().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)){
        TextButton(onClick=back,enabled=!busy){Text("Retour")}
        Text("Sauvegarde institutionnelle",style=MaterialTheme.typography.headlineSmall)
        Text("Catalogues et stocks autorisés uniquement. Destination privée NAXA de l’établissement. Aucune nouvelle autorisation Google, aucune donnée patient, vente ou facture n’est exportée.")
        Text("Conservez votre phrase de récupération institutionnelle. Elle n’est ni votre mot de passe NAXA, ni conservée par le serveur.")
        organizations.forEach{(id,label)->Row(Modifier.fillMaxWidth()){
            RadioButton(selected=selected==id,onClick={selected=id},enabled=!busy);Text(label)
        }}
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(ready&&isNaxaUuid(selected)){
            val org=selected
            val key=institutionLocalKey(ops.profile.userId,kind,org)
            Row(Modifier.fillMaxWidth()){
                Checkbox(checked=consent,onCheckedChange={consent=it},enabled=!busy)
                Text("Je confirme l’export du catalogue de cet établissement vers sa destination autorisée.")
            }
            OutlinedTextField(phrase,{phrase=it.take(256)},Modifier.fillMaxWidth(),label={Text("Phrase de récupération (16 caractères minimum)")},visualTransformation=PasswordVisualTransformation(),enabled=!busy)
            OutlinedTextField(confirmPhrase,{confirmPhrase=it.take(256)},Modifier.fillMaxWidth(),label={Text("Confirmer la phrase")},visualTransformation=PasswordVisualTransformation(),enabled=!busy)
            Button(enabled=!busy&&consent&&phrase.length>=16&&phrase==confirmPhrase,onClick={run{
                val current=operation?:kotlin.run{
                    val id=UUID.randomUUID().toString()
                    val prepared=request("prepare",org,id)
                    require(prepared.getString("operation")==id)
                    require(prepared.getString("backend")=="private")
                    val value=JSONObject().put("operation",id).put("fileId",prepared.getString("fileId")).put("backend","private")
                    withContext(Dispatchers.IO){storage.sealPreference(key,value.toString())}
                    operation=value;value
                }
                val result=request("backup",org,current.getString("operation"),current.getString("fileId")).getJSONObject("verified")
                require(result.getString("organization")==org&&result.getString("operation")==current.getString("operation"))
                notice="Archive confirmée : "+result.getInt("rows")+" ligne(s). Empreinte "+result.getString("sha256").take(16)+"…"
            }}){Text(if(operation==null)"Sauvegarder le catalogue" else "Confirmer / reprendre la sauvegarde")}
            HorizontalDivider()
            Text("Retrouver les sauvegardes de l’établissement",style=MaterialTheme.typography.titleMedium)
            OutlinedButton(enabled=!busy,onClick={run{
                val result=request("list",org,offset=0)
                require(result.getString("organization")==org)
                archived=result.getJSONArray("archives").marketRecords()
                nextOffset=if(result.isNull("nextOffset"))null else result.getInt("nextOffset")
                chosenArchive=null
                if(archived.isEmpty())notice="Aucune archive trouvée."
            }}){Text("Afficher les archives")}
            archived.forEach{item->Row(Modifier.fillMaxWidth()){
                RadioButton(selected=chosenArchive?.optString("operation")==item.optString("operation"),onClick={chosenArchive=item},enabled=!busy)
                Text("Sauvegarde du "+item.optString("createdAt").take(19).replace('T',' '))
            }}
            nextOffset?.let{offset->TextButton(enabled=!busy,onClick={run{
                val result=request("list",org,offset=offset)
                require(result.getString("organization")==org)
                archived=(archived+result.getJSONArray("archives").marketRecords()).distinctBy{it.optString("operation")}
                nextOffset=if(result.isNull("nextOffset"))null else result.getInt("nextOffset")
            }}){Text("Afficher les suivantes")}}
            chosenArchive?.let{item->OutlinedButton(enabled=!busy&&phrase.length>=16,onClick={run{
                val id=item.getString("operation")
                val result=request("preview",org,id,id).getJSONObject("verified")
                require(result.getString("organization")==org&&result.getString("operation")==id)
                val diff=result.getJSONObject("diff")
                notice="Archive authentifiée : "+result.getInt("rows")+" ligne(s). Identiques : "+diff.getInt("unchanged")+", modifiées : "+diff.getInt("changed")+", absentes : "+diff.getInt("missing")+", nouvelles : "+diff.getInt("added")+". Aucune écriture."
            }}){Text("Vérifier cette ancienne archive")}}
            if(kind=="medical_exams"){
                chosenArchive?.let{item->
                    OutlinedButton(enabled=!busy&&phrase.length>=16,onClick={run{
                        restorePlan=null
                        val id=item.getString("operation")
                        val response=request("restore_plan",org,id,id)
                        require(response.getString("organization")==org&&response.getString("operation")==id)
                        val plan=response.getJSONObject("plan")
                        require(plan.getString("mode")=="existing_exam_metadata_only")
                        require(plan.getString("planSha256").matches(Regex("[a-f0-9]{64}")))
                        restorePlan=plan
                    }}){Text("Préparer la restauration des métadonnées")}
                }
                restorePlan?.let{plan->
                    val changes=plan.getJSONArray("changes").marketRecords()
                    Text("Restauration limitée aux noms et catégories des services existants. Aucun tarif, durée, statut, stock ni transaction modifié.")
                    Text("Services absents non recréés : "+plan.getInt("missing"))
                    changes.forEach{change->
                        val before=change.getJSONObject("expected")
                        val target=change.getJSONObject("target")
                        OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){
                            Text("Actuel : "+before.getString("name")+" · "+before.getString("category"))
                            Text("Restauré : "+target.getString("name")+" · "+target.getString("category"))
                        }}
                    }
                    if(changes.isEmpty())Text("Aucune modification proposée.")
                    else{
                        Row(Modifier.fillMaxWidth()){
                            Checkbox(checked=restoreConsent,onCheckedChange={restoreConsent=it},enabled=!busy)
                            Text("Je confirme exactement les modifications affichées.")
                        }
                        Button(enabled=!busy&&restoreConsent&&chosenArchive!=null,onClick={run{
                            val id=requireNotNull(chosenArchive).getString("operation")
                            val hash=plan.getString("planSha256")
                            restorePlan=null
                            val response=request("restore_apply",org,id,id,planHash=hash)
                            require(response.getString("organization")==org&&response.getString("operation")==id)
                            require(response.getString("mode")=="existing_exam_metadata_only")
                            val updated=response.getInt("updated")
                            require(updated in 0..changes.size)
                            try{
                                val checked=request("restore_plan",org,id,id)
                                require(checked.getString("organization")==org&&checked.getString("operation")==id)
                                val remaining=checked.getJSONObject("plan")
                                require(remaining.getString("archiveSha256")==plan.getString("archiveSha256"))
                                require(remaining.getString("mode")=="existing_exam_metadata_only")
                                val count=remaining.getJSONArray("changes").length()
                                val missing=remaining.getInt("missing")
                                notice=if(count==0&&missing==0)
                                    "Restauration vérifiée par relecture · $updated service(s) modifié(s)."
                                else "Écriture enregistrée · $count différence(s), $missing service(s) absent(s). Relisez le plan avant toute nouvelle opération."
                            }catch(e:CancellationException){throw e}
                            catch(_:Exception){notice="Écriture enregistrée, contrôle final indisponible. Relisez le plan avant de réessayer."}
                        }}){Text("Confirmer la restauration")}
                    }
                    TextButton(enabled=!busy,onClick={restorePlan=null}){Text("Annuler la restauration")}
                }
            }
            operation?.let{current->
                OutlinedButton(enabled=!busy&&phrase.length>=16,onClick={run{
                    val result=request("preview",org,current.getString("operation"),current.getString("fileId")).getJSONObject("verified")
                    require(result.getString("organization")==org)
                    val diff=result.getJSONObject("diff")
                    notice="Archive authentifiée : "+result.getInt("rows")+" ligne(s). Identiques : "+diff.getInt("unchanged")+", modifiées : "+diff.getInt("changed")+", absentes : "+diff.getInt("missing")+", nouvelles : "+diff.getInt("added")+". Aucun écrasement automatique."
                }}){Text("Vérifier l’archive institutionnelle")}
                TextButton(enabled=!busy&&phrase.length>=16,onClick={run{
                    // Verify first: an uncertain upload must not silently become a new operation.
                    request("preview",org,current.getString("operation"),current.getString("fileId"))
                    withContext(Dispatchers.IO){storage.removePreference(key)}
                    operation=null;consent=false;notice="Archive précédente conservée. Nouvelle opération disponible."
                }}){Text("Préparer une nouvelle sauvegarde")}
            }
        }
        if(notice.isNotBlank())Text(notice)
    }
}

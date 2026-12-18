package cm.naxa.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

private const val DSF_XLSX="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
private const val DSF_MAX_XLSX=6*1024*1024
@Composable
internal fun NaxaDsfWorkbookPanel(ops:NativeOperations, canWrite:Boolean, online:Boolean) {
    val pharmacy=ops.profile.activePharmacyId
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var template by remember(pharmacy){mutableStateOf("normal")}
    var year by remember(pharmacy){mutableStateOf(java.util.Calendar.getInstance().get(java.util.Calendar.YEAR).toString())}
    var status by remember(pharmacy,ops.profile.userId,ops.profile.effectiveRole){mutableStateOf<JSONObject?>(null)}
    var busy by remember(pharmacy){mutableStateOf(false)}
    var message by remember(pharmacy){mutableStateOf("")}
    var confirmImport by remember(pharmacy){mutableStateOf(false)}

    var pending by remember(pharmacy){mutableStateOf<Triple<String,String,String>?>(null)}
    val http=remember{OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).callTimeout(90,TimeUnit.SECONDS).build()}
    fun filename(t:String)=if(t=="normal")"DSF_Normal_VEROUILLE-09-03-2021.xlsx" else "DSF_SMT_VEROUILLE-09-03-2021.xlsx"
    suspend fun request(action:String,t:String="",y:String="",id:String="",bytes:ByteArray?=null,post:Boolean=false):ByteArray {
        require(pharmacy!=null&&isNaxaUuid(pharmacy))
        val live=requireNotNull(ops.auth.restoreSession())
        require(live.userId==ops.profile.userId&&live.effectiveRole==ops.profile.effectiveRole&&live.activePharmacyId==pharmacy)
        val token=ops.auth.currentAccessToken()
        val url=BuildConfig.NAXA_BASE_URL.trimEnd('/').toHttpUrl().newBuilder().addPathSegments("api/v1/fiscal/dsf/workbooks").addQueryParameter("pharmacy",pharmacy).addQueryParameter("action",action).apply{
            if(t.isNotBlank())addQueryParameter("template",t)
            if(y.isNotBlank())addQueryParameter("year",y)
            if(id.isNotBlank())addQueryParameter("id",id)
            if(post)addQueryParameter("confirm","true")
        }.build()
        require(url.isHttps)
        val data=withContext(Dispatchers.IO){
            val b=Request.Builder().url(url).header("Authorization","Bearer "+token).header("Cache-Control","no-store")
            if(post)b.post((bytes?:ByteArray(0)).toRequestBody((if(action=="portal_receipt"||action=="save_annexes"||action=="review") "application/json" else DSF_XLSX).toMediaType()))
            http.newCall(b.build()).execute().use{response->
                val body=requireNotNull(response.body)
                if(!response.isSuccessful)throw IllegalStateException(runCatching{JSONObject(body.string()).optString("code")}.getOrDefault("DSF_WORKBOOK_UNAVAILABLE"))
                require(body.contentLength()<=DSF_MAX_XLSX)
                val sink=ByteArrayOutputStream()
                body.byteStream().use{input->val buf=ByteArray(8192);var n=input.read(buf);while(n!=-1){require(sink.size()+n<=DSF_MAX_XLSX);sink.write(buf,0,n);n=input.read(buf)}}
                sink.toByteArray()
            }
        }
        val after=requireNotNull(ops.auth.restoreSession())
        require(after.userId==live.userId&&after.effectiveRole==live.effectiveRole&&after.activePharmacyId==pharmacy)
        return data
    }
    suspend fun original(t:String):ByteArray=withContext(Dispatchers.IO){
        val expected=when(t){
            "normal"->"62ab79a85e4e8fc0681c0be3a3b20dbb31304e8eeb28dd2b6e2eae43a26e220a"
            "smt"->"ae9715e11e629ba3212f3a9215a8875d51d64488f4457bd7e06a44e085ba8204"
            else->error("DSF_TEMPLATE_INVALID")
        }
        val bytes=context.assets.open("dsf/"+filename(t)).use{it.readBytes()}
        val actual=java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}
        require(expected==actual){"DSF_TEMPLATE_HASH_MISMATCH"}
        bytes
    }
    suspend fun install(t:String){
        val result=JSONObject(request("install_template",t,bytes=original(t),post=true).toString(Charsets.UTF_8))
        require(result.getString("pharmacy")==pharmacy&&result.getBoolean("installed")&&result.getString("template")==t)
    }
    suspend fun refresh(){val data=JSONObject(request("list").toString(Charsets.UTF_8));require(data.getString("pharmacy")==pharmacy);status=data}
    fun fail(e:Exception){message=when(e.message){
        "DSF_TEMPLATE_NOT_INSTALLED"->"Modèle non installé. Vérifiez les droits d’écriture et le stockage."
        "DSF_TEMPLATE_HASH_MISMATCH"->"Le fichier ne correspond pas au modèle original contrôlé."
        "DSF_WORKBOOK_UNFILLED"->"Le modèle vierge n’est pas une déclaration remplie."
        "DSF_WORKBOOK_TEMPLATE_MISMATCH"->"Le nombre, l’ordre ou le nom des feuilles ne correspond pas au modèle."
        "DSF_WORKBOOK_REVIEW_REQUIRED"->"Corrigez les erreurs Excel avant la relecture."
        else->"Fichier refusé, service non disponible ou droits insuffisants. Aucune soumission DGI."
    }}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        val selected=pending;pending=null
        if(uri!=null&&selected!=null&&!busy){
            busy=true;scope.launch{try{
                val bytes=withContext(Dispatchers.IO){
                    val sink=ByteArrayOutputStream()
                    requireNotNull(context.contentResolver.openInputStream(uri)).use{input->val buf=ByteArray(8192);var n=input.read(buf);while(n!=-1){require(sink.size()+n<=DSF_MAX_XLSX);sink.write(buf,0,n);n=input.read(buf)}}
                    sink.toByteArray()
                }
                require(selected.first=="upload")
                val response=try{request("upload",selected.second,selected.third,bytes=bytes,post=true)}
                catch(e:IllegalStateException){
                    if(e.message!="DSF_TEMPLATE_NOT_INSTALLED")throw e
                    install(selected.second)
                    request("upload",selected.second,selected.third,bytes=bytes,post=true)
                }
                val result=JSONObject(response.toString(Charsets.UTF_8))
                require(result.getString("pharmacy")==pharmacy)
                message="Fichier conservé. Vérifiez les contrôles et relisez avant transmission."
                refresh()
            }catch(e:CancellationException){throw e}catch(e:Exception){fail(e)}finally{busy=false}}
        }
    }
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(DSF_XLSX)){uri->
        val selected=pending;pending=null
        if(uri!=null&&selected!=null&&!busy){
            busy=true;scope.launch{try{
                val bytes=if(selected.first=="template")original(selected.second) else request(selected.first,selected.second,id=selected.third)
                withContext(Dispatchers.IO){requireNotNull(context.contentResolver.openOutputStream(uri,"wt")).use{it.write(bytes)}}
                message="Fichier Excel enregistré sans modification."
            }catch(e:CancellationException){throw e}catch(e:Exception){fail(e)}finally{busy=false}}
        }
    }
    LaunchedEffect(pharmacy,ops.profile.userId,ops.profile.effectiveRole,online){
        if(!online){status=null;busy=false;return@LaunchedEffect}
        busy=true;try{refresh()}catch(e:CancellationException){throw e}catch(e:Exception){fail(e)}finally{busy=false}}
    OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        if(!online)Text("Les modèles vierges restent disponibles hors connexion. L’import et la relecture nécessitent le serveur.")
        Text("Préparation libre avec Excel",style=MaterialTheme.typography.titleMedium)
        Text("Télécharger le modèle DGI, le remplir hors application, réimporter le fichier et relire. Parcours indépendant du préremplissage comptable.")
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            listOf("normal" to "Normal","smt" to "SMT").forEach{(id,label)->FilterChip(selected=template==id,onClick={template=id},label={Text(label)},enabled=!busy&&pending==null)}
        }
        Text(if(template=="normal")"74 feuilles · modèle du 09/03/2021" else "28 feuilles · modèle du 09/03/2021")
        OutlinedTextField(year,{if(it.length<=4&&it.all(Char::isDigit))year=it},enabled=!busy&&pending==null,label={Text("Exercice fiscal")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),modifier=Modifier.fillMaxWidth())
        OutlinedButton(onClick={pending=Triple("template",template,"");save.launch(filename(template))},enabled=!busy&&pending==null){Text("Enregistrer le modèle Excel intégré")}
        if(canWrite){
            Button(onClick={confirmImport=true},enabled=!busy&&pending==null&&(year.toIntOrNull()?:0) in 2000..2100){Text("Importer ma DSF remplie")}
        }
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(message.isNotBlank())Text(message)
        val imports=if(online)status?.optJSONArray("imports") else null
        if(imports!=null)for(i in 0 until imports.length()){
            val row=imports.optJSONObject(i)?:continue;val id=row.optString("id");val t=row.optString("template_id");val meta=row.optJSONObject("metadata")?:continue
            val review=row.optJSONArray("naxa_dsf_workbook_reviews")?.length()?.let{it>0}?: (row.optJSONObject("naxa_dsf_workbook_reviews")!=null)
            HorizontalDivider()
            Text(row.optString("exercise")+" · "+t.uppercase()+" · "+if(review)"Relu localement" else "À relire")
            Text("Feuilles : "+meta.optInt("sheetCount")+" · erreurs Excel enregistrées : "+meta.optInt("cachedErrors"))
            if(meta.optBoolean("formulaCountDiffers"))Text("Nombre de formules différent du modèle : vérifier manuellement.")
            Text("Comparaison sans recalcul Excel ni certification fiscale.")
            val errors=meta.optJSONArray("errors")
            if(errors!=null&&errors.length()>0){
                Text("Erreurs à vérifier (30 premières au maximum)")
                Text((0 until errors.length()).joinToString(" · "){pos->
                    val err=errors.getJSONObject(pos)
                    err.getString("sheet").trim()+"!"+err.getString("cell")
                })
            }
            TextButton(onClick={pending=Triple("download",t,id);save.launch(filename(t))},enabled=!busy&&pending==null){Text(if(review)"Télécharger le classeur relu" else "Récupérer le fichier importé")}
            if(review)key(id,pharmacy,ops.profile.userId,ops.profile.effectiveRole){
                NaxaDsfPortal(row.getInt("exercise"),t.uppercase(),row.getString("sha256"),canWrite,busy||pending!=null){payload->
                    val data=JSONObject(request("portal_receipt",id=id,bytes=payload?.toString()?.toByteArray(),post=payload!=null).toString(Charsets.UTF_8))
                    require(data.getString("pharmacy")==pharmacy&&data.getString("id")==id)
                    data
                }
            }
            val arithmetic=meta.optJSONObject("arithmetic")
            if(arithmetic==null&&!review){
                Text("Ancien import · réimportez le classeur pour contrôler les calculs avant validation.")
            }else if(arithmetic!=null){
                val calcErrors=arithmetic.getInt("mismatch")
                val missing=arithmetic.getInt("missing")
                val other=arithmetic.getInt("unsupported")
                var details by remember(id){mutableStateOf(false)}
                Card(modifier=Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(
                    containerColor=if(calcErrors>0)MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant)){
                    Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        Text("Calculs du classeur",style=MaterialTheme.typography.titleSmall)
                        Text(arithmetic.getInt("matched").toString()+" calculs vérifiés · $calcErrors écarts bloquants")
                        Text("$missing calculs incomplets · $other autres formules à vérifier dans Excel",style=MaterialTheme.typography.bodySmall)
                        if(calcErrors+missing>0){
                            TextButton(onClick={details=!details}){Text(if(details)"Masquer les cellules" else "Voir les premières cellules")}
                            if(details){
                                listOf("issues" to "Écart","pending" to "À vérifier").forEach{(field,label)->
                                    val cells=arithmetic.optJSONArray(field)
                                    if(cells!=null)for(iCell in 0 until cells.length()){
                                        Text(label+" · "+cells.getString(iCell),style=MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            val statements=meta.optJSONObject("statementChecks")
            statements?.optJSONArray("rows")?.let{checks->
                Text("Cohérence des états",style=MaterialTheme.typography.titleMedium)
                for(pos in 0 until checks.length()){
                    val check=checks.getJSONObject(pos)
                    val title=if(check.getString("kind")=="balance")"Actif / passif" else "Résultat au bilan / compte de résultat"
                    val statusText=when(check.optString("state")){
                        "matched"->"Concordant"
                        "mismatch"->"Écart"
                        else->"À vérifier manuellement"
                    }
                    Text(title+" · "+check.getString("period")+" · "+statusText,
                        color=when(check.optString("state")){
                            "matched"->MaterialTheme.colorScheme.primary
                            "mismatch"->MaterialTheme.colorScheme.error
                            else->MaterialTheme.colorScheme.onSurfaceVariant
                        })
                    if(check.optString("state")!="matched")Text(check.getString("from")+" ↔ "+check.getString("to"),style=MaterialTheme.typography.bodySmall)
                }
            }
            val links=meta.optJSONObject("reconciliation")
            ElevatedCard(modifier=Modifier.fillMaxWidth()){
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    Text("J’IA · Prochaine vérification",style=MaterialTheme.typography.titleSmall)
                    Text(dsfNextReviewStep(review,meta.optInt("formulaDifferences",-1),meta.optInt("cachedErrors",-1),
                        arithmetic?.optInt("mismatch",-1)?:-1,statements?.optInt("mismatch",-1)?:-1,
                        links?.optInt("mismatch",-1)?:-1,arithmetic?.optInt("missing",-1)?:-1,
                        arithmetic?.optInt("unsupported",-1)?:-1))
                    Text("Conseil local fondé sur les contrôles du fichier",style=MaterialTheme.typography.bodySmall)
                }
            }
            if(links!=null){
                val matched=links.optInt("matched")
                val mismatch=links.optInt("mismatch")
                val missing=links.optInt("missing")
                if(matched+mismatch+missing==0)Text("Aucun lien direct reconnu. Rapprochement manuel requis.")
                else{
                    Text("Bilan et résultat · Liens directs aux annexes",style=MaterialTheme.typography.titleSmall)
                    Text("$matched concordants · $mismatch écarts · $missing à contrôler")
                    val issues=links.optJSONArray("issues")
                    if(issues!=null)for(pos in 0 until issues.length()){
                        val issue=issues.getJSONObject(pos)
                        Text(issue.getString("from")+" ↔ "+issue.getString("to")+if(issue.optString("state")=="mismatch")" · écart" else " · à vérifier",
                            color=if(issue.optString("state")=="mismatch") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if(meta.optBoolean("compared")&&links!=null&&statements!=null){
                Text("Écarts de formules : "+meta.optInt("formulaDifferences"))
                key(id,pharmacy,ops.profile.userId,ops.profile.effectiveRole){NaxaAnnexReview(id,meta,canWrite&&!review,busy,
                    { action,payload ->
                        val data=JSONObject(request(action,id=id,bytes=payload?.toString()?.toByteArray(),post=payload!=null).toString(Charsets.UTF_8))
                        require(data.getString("pharmacy")==pharmacy&&data.getString("id")==id)
                        data
                    },{refresh()})}
            }else Text("Réimportez le fichier avec le modèle installé pour comparer les formules.")
        }
        OutlinedButton(onClick={
            runCatching{context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(NAXA_DSF_PORTAL)))}.onFailure{message="Navigateur indisponible. Ouvrez www.impots.cm puis DSF."}
        },enabled=!busy){Text("Ouvrir le portail officiel DGI")}
        Text("Après validation dans NAXA+, téléchargez le classeur relu. Déposez-le avec les pièces requises sur le portail DGI, puis revenez enregistrer la référence de votre accusé. L’ouverture du portail ne vaut pas dépôt.")
    }}
    if(confirmImport)AlertDialog(onDismissRequest={confirmImport=false},title={Text("Importer le fichier rempli ?")},text={Text("Confirmez le régime ${template.uppercase()}, l’exercice $year et l’officine active. Le modèle vierge intégré sera installé sur le serveur si nécessaire. Utilisez un modèle accepté par la DGI, conservez les feuilles et les formules, recalculez dans Excel et enregistrez sous son nom d’origine.")},confirmButton={TextButton(onClick={confirmImport=false;pending=Triple("upload",template,year);picker.launch(arrayOf(DSF_XLSX))}){Text("Choisir le fichier")}},dismissButton={TextButton(onClick={confirmImport=false}){Text("Annuler")}})
}

@Composable
private fun NaxaAnnexReview(
    id:String, meta:JSONObject, writable:Boolean, parentBusy:Boolean,
    call:suspend (String,JSONObject?)->JSONObject, refresh:suspend ()->Unit
){
    val scope=rememberCoroutineScope()
    var names by remember(id){mutableStateOf(emptyList<String>())}
    val decisions=remember(id){mutableStateMapOf<String,String>()}
    val evidence=remember(id){mutableStateMapOf<String,String>()}
    val annex=remember(id){mutableStateMapOf<String,String>()}
    val ledger=remember(id){mutableStateMapOf<String,String>()}
    fun started(name:String)=!annex[name].isNullOrEmpty()||!ledger[name].isNullOrEmpty()
    fun amount(value:String?)=value?.toLongOrNull()?.takeIf{it.toString()==value&&it in -999999999999999L..999999999999999L}
    fun delta(name:String):Long?{
        val a=amount(annex[name])?:return null
        val b=amount(ledger[name])?:return null
        return a-b
    }
    var revision by remember(id){mutableIntStateOf(0)}
    var index by remember(id){mutableIntStateOf(0)}
    var sealedReview by remember(id){mutableStateOf(false)}
    var working by remember(id){mutableStateOf(false)}
    var dirty by remember(id){mutableStateOf(false)}
    var notice by remember(id){mutableStateOf("")}
    var confirm by remember(id){mutableStateOf(false)}
    var discard by remember(id){mutableStateOf(false)}
    val stats=remember(meta){
        val rows=meta.getJSONArray("sheets")
        (0 until rows.length()).map{rows.getJSONObject(it)}.associateBy{it.getString("name")}
    }
    fun valid(name:String)=decisions.containsKey(name)&&evidence[name].orEmpty().trim().length>=3&&(!started(name)||(decisions[name]=="applicable"&&delta(name)!=null))
    fun execute(action:String){
        working=true
        notice=""
        scope.launch{
            try{
                if(action=="annexes"){
                    val data=call(action,null)
                    val items=data.getJSONArray("names")
                    val saved=data.getJSONArray("decisions")
                    val list=(0 until items.length()).map{items.getString(it)}
                    require(list.isNotEmpty()&&list.all{stats.containsKey(it)})
                    decisions.clear()
                    evidence.clear()
                    annex.clear()
                    ledger.clear()
                    for(i in 0 until saved.length()){
                        val row=saved.getJSONObject(i)
                        val key=row.getString("name")
                        decisions[key]=row.getString("decision")
                        evidence[key]=row.getString("evidence")
                        row.optJSONObject("amounts")?.let{pair->
                            annex[key]=pair.getString("annex")
                            ledger[key]=pair.getString("ledger")
                        }
                    }
                    revision=data.getInt("revision")
                    sealedReview=data.getBoolean("sealed")
                    names=list
                    index=list.indexOfFirst{!valid(it)}.coerceAtLeast(0)
                    dirty=false
                }else{
                    val rows=org.json.JSONArray()
                    names.filter{valid(it)}.forEach{
                        val record=JSONObject().put("name",it).put("decision",decisions[it]).put("evidence",evidence[it].orEmpty().trim())
                        if(started(it))record.put("amounts",JSONObject().put("annex",annex[it]).put("ledger",ledger[it]))
                        rows.put(record)
                    }
                    val data=call(action,JSONObject().put("revision",revision).put("decisions",rows))
                    revision=data.getInt("revision")
                    sealedReview=data.getBoolean("locallyReviewed")
                    dirty=false
                    notice=if(sealedReview)"Relecture locale enregistrée." else "Brouillon enregistré."
                    if(sealedReview)try{refresh()}catch(e:CancellationException){throw e}catch(_:Exception){notice+=" Liste à actualiser."}
                }
            }catch(e:CancellationException){throw e}catch(e:Exception){
                notice=if(e.message=="DSF_ANNEX_CONFLICT")"Une autre révision existe. Conservez vos corrections avant de recharger." else if(action=="annexes")"Chargement impossible. Réessayez après reconnexion." else "Enregistrement non confirmé. Réessayez sans modifier les champs pour vérifier la révision."
            }finally{working=false}
        }
    }
    val available=!working&&!parentBusy
    if(names.isEmpty()){
        OutlinedButton(onClick={execute("annexes")},enabled=available){Text("Examiner les annexes")}
    }else{
        val name=names[index]
        val stat=stats.getValue(name)
        val count=names.count{valid(it)}
        val editable=available&&writable&&!sealedReview
        Text("Annexes justifiées : $count / "+names.size+" · Révision "+revision)
        LinearProgressIndicator(progress={count.toFloat()/names.size},modifier=Modifier.fillMaxWidth())
        var findSheet by remember(id){mutableStateOf("")}
        OutlinedTextField(value=findSheet,onValueChange={findSheet=it.take(60)},singleLine=true,
            label={Text("Rechercher une annexe")},modifier=Modifier.fillMaxWidth())
        if(findSheet.isNotBlank()){
            val matches=names.indices.filter{names[it].contains(findSheet.trim(),ignoreCase=true)}
            if(matches.isEmpty())Text("Aucune annexe trouvée")
            if(matches.size>5)Text("Affinez la recherche · "+matches.size+" résultats")
            matches.sortedBy{!names[it].trim().equals(findSheet.trim(),ignoreCase=true)}.take(5).forEach{pos->
                TextButton(onClick={index=pos;findSheet=""},enabled=available){
                    Text(names[pos].trim()+when{
                        started(names[pos])&&delta(names[pos])!=0L->" · Écart à traiter"
                        valid(names[pos])->" · Justifiée"
                        else->" · À compléter"
                    })
                }
            }
        }
        Text((index+1).toString()+" · "+name.trim(),style=MaterialTheme.typography.titleMedium)
        Text("Cellules hors formules modifiées : "+stat.getInt("changes")+" · Écarts de formules : "+stat.getInt("formulaDifferences")+" · Erreurs : "+stat.getInt("errors"))
        Text("Une feuille inchangée ne prouve ni un solde nul ni une dispense.")
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            listOf("applicable" to "Applicable","excluded" to "Non applicable").forEach{(code,title)->
                FilterChip(selected=decisions[name]==code,onClick={decisions[name]=code;dirty=true;notice=""},enabled=editable&&(code!="excluded"||!started(name)),label={Text(title)})
            }
        }
        OutlinedTextField(value=evidence[name].orEmpty(),onValueChange={if(it.length<=300&&it.none{c->c<' '}){evidence[name]=it;dirty=true;notice=""}},
            label={Text(if(decisions[name]=="excluded")"Motif et référence de dispense" else "Référence du justificatif")},
            modifier=Modifier.fillMaxWidth(),readOnly=!editable,singleLine=true)
        if(decisions[name]=="applicable"){
            Text("Contrôle facultatif en FCFA · indiquez les rubriques comparées dans la référence. Le fichier Excel reste inchangé.",style=MaterialTheme.typography.bodySmall)
            listOf("Montant de l’annexe" to annex,"Montant comptable" to ledger).forEach{(label,values)->
                OutlinedTextField(value=values[name].orEmpty(),onValueChange={raw->
                    if(raw.length<=16&&raw.removePrefix("-").all{it in '0'..'9'}){values[name]=raw;dirty=true;notice=""}
                },readOnly=!editable,singleLine=true,label={Text(label)},modifier=Modifier.fillMaxWidth())
            }
            if(started(name)){
                val value=delta(name)
                Text(when(value){null->"Saisir deux entiers de 15 chiffres maximum, ou effacer les deux champs."
                    0L->"Montants concordants"
                    else->"Écart de $value FCFA · à corriger avant validation"},
                    color=if(value==0L)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
            }
        }
        val gap=names.indexOfFirst{started(it)&&delta(it)!=0L}
        if(gap>=0)TextButton(onClick={index=gap},enabled=available){Text("Premier écart à traiter")}
        Row{
            TextButton(onClick={index--},enabled=available&&index>0){Text("Précédente")}
            TextButton(onClick={index++},enabled=available&&index<names.lastIndex){Text("Suivante")}
        }
        val incomplete=names.indexOfFirst{(decisions.containsKey(it)||!evidence[it].isNullOrBlank())&&!valid(it)}.takeIf{it>=0}?:names.indexOfFirst{!valid(it)}
        if(incomplete>=0)TextButton(onClick={index=incomplete},enabled=available){Text("Première annexe à compléter")}
        if(writable&&!sealedReview){
            val partial=names.any{(decisions.containsKey(it)||!evidence[it].isNullOrBlank())&&!valid(it)}
            if(partial)Text("Pour enregistrer, complétez le choix et sa justification (3 caractères minimum) sur chaque feuille commencée.")
            OutlinedButton(onClick={execute("save_annexes")},enabled=editable&&dirty&&!partial){Text("Enregistrer le brouillon")}
            val clean=meta.optJSONObject("arithmetic")?.optInt("mismatch",-1)==0&&meta.optJSONObject("statementChecks")?.optInt("mismatch",-1)==0&&meta.optJSONObject("reconciliation")?.optInt("mismatch",-1)==0&&meta.optInt("cachedErrors",-1)==0&&meta.optInt("formulaDifferences",-1)==0
            if(!clean)Text("Corrigez les erreurs, les écarts de rapprochement ou les formules et importez une nouvelle version.")
            Button(onClick={confirm=true},enabled=editable&&clean&&gap<0&&count==names.size){Text("Valider la relecture locale")}
        }
        TextButton(onClick={if(dirty)discard=true else execute("annexes")},enabled=available){Text("Recharger la dernière révision")}
        if(dirty)Text("Modifications non enregistrées. Sauvegardez avant de quitter.")
    }
    if(working)LinearProgressIndicator(Modifier.fillMaxWidth())
    if(notice.isNotBlank())Text(notice)
    if(discard)AlertDialog(onDismissRequest={discard=false},title={Text("Abandonner les corrections non enregistrées ?")},confirmButton={TextButton(onClick={discard=false;execute("annexes")}){Text("Recharger")}},dismissButton={TextButton(onClick={discard=false}){Text("Annuler")}})
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Figer la relecture locale ?")},
        text={Text("J’ai vérifié l’identité, l’exercice, la version du modèle, le recalcul Excel, les contrôles manuels signalés et le rapprochement des annexes avec les états financiers. Une correction exigera un nouvel import. Aucune transmission à la DGI.")},
        confirmButton={TextButton(onClick={confirm=false;execute("review")}){Text("Confirmer")}},dismissButton={TextButton(onClick={confirm=false}){Text("Annuler")}})
}

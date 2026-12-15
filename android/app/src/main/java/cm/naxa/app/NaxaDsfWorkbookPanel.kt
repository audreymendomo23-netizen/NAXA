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
internal fun NaxaDsfWorkbookPanel(ops:NativeOperations, canWrite:Boolean) {
    val pharmacy=ops.profile.activePharmacyId
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var template by remember(pharmacy){mutableStateOf("normal")}
    var year by remember(pharmacy){mutableStateOf(java.util.Calendar.getInstance().get(java.util.Calendar.YEAR).toString())}
    var status by remember(pharmacy,ops.profile.userId){mutableStateOf<JSONObject?>(null)}
    var busy by remember(pharmacy){mutableStateOf(false)}
    var message by remember(pharmacy){mutableStateOf("")}
    var confirmImport by remember(pharmacy){mutableStateOf(false)}
    var reviewId by remember(pharmacy){mutableStateOf<String?>(null)}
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
            if(post)b.post((bytes?:ByteArray(0)).toRequestBody(DSF_XLSX.toMediaType()))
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
    suspend fun refresh(){val data=JSONObject(request("list").toString(Charsets.UTF_8));require(data.getString("pharmacy")==pharmacy);status=data}
    fun fail(e:Exception){message=when(e.message){
        "DSF_TEMPLATE_NOT_INSTALLED"->"Modèle non installé : utilisez Installer le modèle original avec le fichier DGI exact."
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
                val result=JSONObject(request(selected.first,selected.second,selected.third,bytes=bytes,post=true).toString(Charsets.UTF_8))
                require(result.getString("pharmacy")==pharmacy)
                message=if(selected.first=="install_template")"Modèle original contrôlé et installé." else "Fichier conservé. Vérifiez les contrôles et relisez avant transmission."
                refresh()
            }catch(e:CancellationException){throw e}catch(e:Exception){fail(e)}finally{busy=false}}
        }
    }
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(DSF_XLSX)){uri->
        val selected=pending;pending=null
        if(uri!=null&&selected!=null&&!busy){
            busy=true;scope.launch{try{
                val bytes=request(selected.first,selected.second,id=selected.third)
                withContext(Dispatchers.IO){requireNotNull(context.contentResolver.openOutputStream(uri,"wt")).use{it.write(bytes)}}
                message="Fichier Excel enregistré sans modification."
            }catch(e:CancellationException){throw e}catch(e:Exception){fail(e)}finally{busy=false}}
        }
    }
    LaunchedEffect(pharmacy,ops.profile.userId){busy=true;try{refresh()}catch(e:CancellationException){throw e}catch(e:Exception){fail(e)}finally{busy=false}}
    OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("Préparation libre avec Excel",style=MaterialTheme.typography.titleMedium)
        Text("Télécharger le modèle DGI, le remplir hors application, réimporter le fichier et relire. Parcours indépendant du préremplissage comptable.")
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            listOf("normal" to "Normal","smt" to "SMT").forEach{(id,label)->FilterChip(selected=template==id,onClick={template=id},label={Text(label)},enabled=!busy&&pending==null)}
        }
        Text(if(template=="normal")"74 feuilles · modèle du 09/03/2021" else "28 feuilles · modèle du 09/03/2021")
        OutlinedTextField(year,{if(it.length<=4&&it.all(Char::isDigit))year=it},label={Text("Exercice fiscal")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),modifier=Modifier.fillMaxWidth())
        OutlinedButton(onClick={pending=Triple("template",template,"");save.launch(filename(template))},enabled=!busy&&pending==null){Text("Télécharger le modèle Excel")}
        if(canWrite){
            TextButton(onClick={pending=Triple("install_template",template,"");picker.launch(arrayOf(DSF_XLSX))},enabled=!busy&&pending==null){Text("Installer le modèle original (une seule fois)")}
            Button(onClick={confirmImport=true},enabled=!busy&&pending==null&&(year.toIntOrNull()?:0) in 2000..2100){Text("Importer ma DSF remplie")}
        }
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(message.isNotBlank())Text(message)
        val imports=status?.optJSONArray("imports")
        if(imports!=null)for(i in 0 until imports.length()){
            val row=imports.optJSONObject(i)?:continue;val id=row.optString("id");val t=row.optString("template_id");val meta=row.optJSONObject("metadata")?:continue
            val review=row.optJSONArray("naxa_dsf_workbook_reviews")?.length()?.let{it>0}?: (row.optJSONObject("naxa_dsf_workbook_reviews")!=null)
            HorizontalDivider()
            Text(row.optString("exercise")+" · "+t.uppercase()+" · "+if(review)"Relu localement" else "À relire")
            Text("Feuilles : "+meta.optInt("sheetCount")+" · erreurs Excel enregistrées : "+meta.optInt("cachedErrors"))
            if(meta.optBoolean("formulaCountDiffers"))Text("Nombre de formules différent du modèle : vérifier manuellement.")
            Text("Contrôle de structure seulement, pas de recalcul Excel ni de certification fiscale.")
            TextButton(onClick={pending=Triple("download",t,id);save.launch(filename(t))},enabled=!busy&&pending==null){Text("Récupérer le fichier importé")}
            if(canWrite&&!review)OutlinedButton(onClick={reviewId=id},enabled=!busy&&meta.optInt("cachedErrors")==0){Text("Confirmer la relecture")}
        }
        OutlinedButton(onClick={
            runCatching{context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("https://www.impots.cm/fr/declarations-statistiques-et-fiscalesdsf")))}
        },enabled=!busy){Text("Ouvrir le portail officiel DGI")}
        Text("Le dépôt officiel est réalisé sur le portail tant que le contrat de télétransmission NAXA+ n’est pas qualifié. Aucune soumission automatique.")
    }}
    if(confirmImport)AlertDialog(onDismissRequest={confirmImport=false},title={Text("Importer le fichier rempli ?")},text={Text("Confirmez le régime, l’exercice et l’officine. Utilisez un modèle accepté par la DGI, conservez les feuilles et les formules, recalculez dans Excel et enregistrez sous son nom d’origine.")},confirmButton={TextButton(onClick={confirmImport=false;pending=Triple("upload",template,year);picker.launch(arrayOf(DSF_XLSX))}){Text("Choisir le fichier")}},dismissButton={TextButton(onClick={confirmImport=false}){Text("Annuler")}})
    reviewId?.let{id->AlertDialog(onDismissRequest={reviewId=null},title={Text("Attester la relecture locale ?")},text={Text("Je confirme avoir vérifié l’identité fiscale, l’exercice, les états et annexes, les formules protégées, le recalcul et la version actuellement acceptée par la DGI. Ce contrôle ne soumet pas la déclaration.")},confirmButton={TextButton(onClick={reviewId=null;busy=true;scope.launch{try{val data=JSONObject(request("review",id=id,post=true).toString(Charsets.UTF_8));require(data.getString("pharmacy")==pharmacy&&data.getBoolean("locallyReviewed"));message="Relecture locale enregistrée.";refresh()}catch(e:CancellationException){throw e}catch(e:Exception){fail(e)}finally{busy=false}}}){Text("Confirmer")}},dismissButton={TextButton(onClick={reviewId=null}){Text("Annuler")}})}
}

package cm.naxa.app

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

private val fields=listOf("name" to "Nom / désignation","quantity" to "Quantité","dci" to "DCI","dosage" to "Dosage","form" to "Forme","barcode" to "Code-barres","price" to "Prix de vente","purchaseCost" to "Coût d’achat","batch" to "Lot","expiry" to "Péremption","location" to "Emplacement")
private fun JSONArray.objects()=(0 until length()).mapNotNull{optJSONObject(it)}
private fun JSONObject.stockText(key:String)=if(isNull(key))"" else optString(key,"")
private fun JSONArray.strings()=(0 until length()).map{optString(it)}
private fun JSONObject.stringMap()=keys().asSequence().mapNotNull{k->optString(k).takeIf{it.isNotBlank()&&it!="null"}?.let{k to it}}.toMap()
internal class NativeStockImportRepository(private val auth:AuthRepository){
    private val http=OkHttpClient.Builder().callTimeout(60,TimeUnit.SECONDS).retryOnConnectionFailure(false).build()
    suspend fun post(action:String,payload:JSONObject):JSONObject=withContext(Dispatchers.IO){
        require(action in setOf("preview","mapping","match","apply"))
        val request=Request.Builder().url(BuildConfig.NAXA_BASE_URL.trimEnd('/')+"/api/pharmacie/gestionnaire-stock/import/"+action)
            .header("Authorization","Bearer "+auth.currentAccessToken()).header("Accept","application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        http.newCall(request).execute().use{r->
            val result=runCatching{JSONObject(r.body?.string().orEmpty())}.getOrDefault(JSONObject())
            if(!r.isSuccessful)throw IOException(listOf(result.optString("error","Opération refusée (HTTP "+r.code+")"),result.optJSONArray("details")?.strings()?.joinToString(" · ")).filterNotNull().joinToString(" "))
            result
        }
    }
}
@Composable
internal fun NativeStockImport(auth:AuthRepository,pharmacy:String,onBack:()->Unit,onImported:()->Unit)=key(pharmacy){
    val repo=remember(auth){NativeStockImportRepository(auth)}
    val context=LocalContext.current;val scope=rememberCoroutineScope()
    var sheets by remember{mutableStateOf<List<StockSheet>>(emptyList())};var current by remember{mutableIntStateOf(0)}
    var headers by remember{mutableStateOf<List<String>>(emptyList())}
    var mapping by remember{mutableStateOf<Map<String,String>>(emptyMap())}
    var rows by remember{mutableStateOf<List<JSONObject>>(emptyList())}
    var choices by remember{mutableStateOf<Map<Int,String>>(emptyMap())}
    var suggestions by remember{mutableStateOf<Map<Int,JSONObject>>(emptyMap())}
    var confirmed by remember{mutableStateOf(false)}
    var completed by remember{mutableStateOf(false)}
    var busy by remember{mutableStateOf(false)}
    var notice by remember{mutableStateOf("")}
    var skipped by remember{mutableIntStateOf(0)}
    var rowCount by remember{mutableIntStateOf(0)}
    var provider by remember{mutableStateOf("")}
    androidx.activity.compose.BackHandler { if(!busy)onBack() }
    fun base()=JSONObject().put("pharmacieId",pharmacy)
    fun matrix()=sheets[current].matrix()
    fun invalidate(){rows=emptyList();choices=emptyMap();suggestions=emptyMap();confirmed=false;completed=false;skipped=0}
    fun run(action:suspend ()->Unit){
        if(busy)return
        busy=true;notice=""
        scope.launch{
            try{action()}catch(e:CancellationException){throw e}catch(e:Exception){notice=e.message?:"Opération indisponible."}finally{busy=false}
        }
    }
    suspend fun prepare(){
        invalidate();headers=emptyList();mapping=emptyMap();rowCount=0;provider=""
        val result=repo.post("preview",base().put("mode","headers").put("matrix",matrix()))
        headers=result.getJSONArray("headers").strings();rowCount=result.optInt("rowCount");mapping=result.getJSONObject("mapping").stringMap()
        provider="local"
        try{
            val ai=repo.post("mapping",base().put("headers",JSONArray(headers)).put("samples",result.optJSONArray("samples")?:JSONArray()))
            val combined=(mapping+ai.getJSONObject("mapping").stringMap())
            val seen=mutableSetOf<String>()
            mapping=combined.filter{seen.add(it.value)}
            provider=ai.optString("provider","local")
        }catch(e:CancellationException){throw e}catch(_:Exception){notice="Analyse IA indisponible. Correspondances locales conservées."}
    }
    val launcher=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri:Uri?->
        if(uri!=null)run{
            invalidate();sheets=emptyList();headers=emptyList();mapping=emptyMap();rowCount=0
            sheets=withContext(Dispatchers.IO){context.contentResolver.openInputStream(uri)?.use{NativeStockWorkbook.read(it)}?:throw IOException("Fichier inaccessible.")}
            current=0;prepare()
        }
    }
    val valid=rows.filter{(it.optJSONArray("errors")?.length()?:0)==0&&!choices[it.optInt("sourceRow")].isNullOrBlank()}
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(bottom=24.dp)){
        item{
            TextButton(onBack,enabled=!busy){Text("Retour au stock")}
            Text("Import intelligent",style=MaterialTheme.typography.titleLarge)
            Text("XLSX, CSV ou TSV. Utilisez uniquement un fichier d’inventaire, sans données patient. Le fichier est lu localement ; les correspondances sont vérifiées par NAXA.")
            Button({launcher.launch(arrayOf("*/*"))},enabled=!busy){Text("Choisir un fichier")}
            if(sheets.isNotEmpty())StockImportChoice("Feuille",sheets.map{it.name},sheets[current].name,!busy){name->run{current=sheets.indexOfFirst{it.name==name};prepare()}}
            if(provider.isNotBlank())Text("Correspondances : "+provider)
            if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(notice.isNotBlank())Text(notice,color=MaterialTheme.colorScheme.primary)
        }
        if(headers.isNotEmpty()){
            item{Text("Colonnes · "+rowCount+" lignes",style=MaterialTheme.typography.titleMedium)}
            items(fields){(field,label)->
                StockImportChoice(label,listOf("Non associé")+headers,mapping[field]?:"Non associé",!busy){value->
                    mapping=mapping.filterKeys{it!=field}.filterValues{it!=value}+(if(value=="Non associé")emptyMap() else mapOf(field to value));invalidate()
                }
            }
            item{
                Button({run{
                    val result=repo.post("preview",base().put("mode","preview").put("matrix",matrix()).put("mapping",JSONObject(mapping)))
                    rows=result.getJSONArray("rows").objects();skipped=result.optInt("skipped")
                    choices=rows.mapNotNull{row->row.optString("productId").takeIf{it.isNotBlank()}?.let{row.optInt("sourceRow") to it}}.toMap()
                    suggestions=emptyMap();confirmed=false;completed=false
                }},enabled=!busy&&mapping.containsKey("name")&&mapping.containsKey("quantity")){Text("Prévisualiser le stock")}
            }
        }
        if(rows.isNotEmpty()){
            item{
                Text("Prévisualisation : "+rows.size+" lignes · "+valid.size+" prêtes",style=MaterialTheme.typography.titleMedium)
                if(skipped>0)Text(skipped.toString()+" lignes sans référence exclues.")
                Button({run{
                    val candidates=rows.filter{choices[it.optInt("sourceRow")].isNullOrBlank()}.mapNotNull{row->
                        val ids=row.optJSONArray("candidates")?.objects().orEmpty().filter{it.optDouble("score",0.0)>=0.45}.take(8).map{it.getString("id")}
                        if(ids.isEmpty())null else JSONObject().put("sourceRow",row.optInt("sourceRow")).put("name",row.optString("name")).put("dci",row.stockText("dci")).put("dosage",row.stockText("dosage")).put("form",row.stockText("form")).put("barcode",row.stockText("barcode")).put("candidates",JSONArray(ids))
                    }.take(40)
                    if(candidates.isEmpty()){notice="Aucun rapprochement IA supplémentaire disponible.";return@run}
                    val data=repo.post("match",base().put("rows",JSONArray(candidates)))
                    suggestions=data.optJSONArray("suggestions")?.objects().orEmpty().associateBy{it.optInt("sourceRow")}
                    notice="Rapprochement : "+data.optString("provider","local")+". Validez chaque proposition."
                }},enabled=!busy&&!completed){Text("Rapprocher les références par IA")}
            }
            items(rows,key={it.optInt("sourceRow")}){row->
                val id=row.optInt("sourceRow")
                val candidates=row.optJSONArray("candidates")?.objects().orEmpty()
                val selected=choices[id]
                OutlinedCard(Modifier.fillMaxWidth()){
                    Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        Text("Ligne "+id+" · "+row.optString("name"),style=MaterialTheme.typography.titleMedium)
                        Text("Quantité : "+row.optString("quantity","—")+" · Prix : "+row.optString("price","—"))
                        val errors=row.optJSONArray("errors")?.strings().orEmpty()
                        if(errors.isNotEmpty())Text(errors.joinToString(" · "),color=MaterialTheme.colorScheme.error)
                        if(candidates.isNotEmpty()){
                            val labels=candidates.map{it.optString("name")+" ["+it.optString("id").takeLast(6)+"]"}
                            val index=candidates.indexOfFirst{it.optString("id")==selected}
                            StockImportChoice("Référence catalogue",listOf("Non associé")+labels,if(index>=0)labels[index] else "Non associé",!busy&&!completed){label->
                                choices=choices-id
                                val pos=labels.indexOf(label);if(pos>=0)choices=choices+(id to candidates[pos].getString("id"));confirmed=false
                            }
                            if(row.optBoolean("candidateOverflow"))Text("Autres candidats disponibles sur le Web.")
                            val suggestion=suggestions[id]
                            val suggested=candidates.firstOrNull{it.optString("id")==suggestion?.optString("productId")}
                            if(suggested!=null&&suggested.optDouble("score",0.0)>=0.45&&suggested.optString("id")!=selected){
                                TextButton({choices=choices+(id to suggested.getString("id"));confirmed=false},enabled=!busy&&!completed){Text("Utiliser la proposition : "+suggested.optString("name"))}
                            }
                        }else Text("Aucune référence compatible. Ligne exclue.")
                    }
                }
            }
            item{
                Row(verticalAlignment=Alignment.CenterVertically){
                    Checkbox(confirmed,{confirmed=it},enabled=!busy&&!completed)
                    Text("Je confirme un instantané fiable de stock et les "+valid.size+" lignes sélectionnées.")
                }
                Text((rows.size-valid.size+skipped).toString()+" lignes seront exclues de cet import.")
                Button({run{
                    val lines=valid.map{row->
                        fun value(name:String)=row.opt(name)?.takeUnless{it==JSONObject.NULL}?:JSONObject.NULL
                        fun money(name:String):Any { val v=value(name);return if(v is Number)Math.round(v.toDouble()) else v }
                        JSONObject().put("produit_id",choices[row.optInt("sourceRow")]).put("nom",row.optString("name")).put("dci",value("dci")).put("dosage",value("dosage")).put("form",value("form")).put("barcode",value("barcode")).put("quantite",value("quantity")).put("prix",money("price")).put("cout_achat",money("purchaseCost")).put("lot",value("batch")).put("peremption",value("expiry")).put("emplacement",value("location"))
                    }
                    val response=repo.post("apply",base().put("lignes",JSONArray(lines)))
                    check(response.optBoolean("ok")){"Import non confirmé."}
                    completed=true;confirmed=false;notice="Import enregistré : "+lines.size+" lignes. Revenez au stock pour actualiser."
                    onImported()
                }},enabled=confirmed&&valid.isNotEmpty()&&!busy&&!completed){Text("Confirmer l’import de "+valid.size+" lignes")}
            }
        }
    }
}
@Composable
private fun StockImportChoice(label:String,options:List<String>,selected:String,enabled:Boolean,onSelect:(String)->Unit){
    var open by remember{mutableStateOf(false)}
    Box{
        OutlinedButton({open=true},enabled=enabled,modifier=Modifier.fillMaxWidth()){Text(label+" : "+selected)}
        DropdownMenu(expanded=open,onDismissRequest={open=false}){
            options.forEach{option->DropdownMenuItem(text={Text(option)},onClick={open=false;onSelect(option)})}
        }
    }
}

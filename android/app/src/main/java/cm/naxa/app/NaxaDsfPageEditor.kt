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
import org.json.JSONObject

/** Local published-schema workbench. Not an official declaration or submission. */
@Composable
internal fun NaxaDsfPageEditor(preparationId:String, canEdit:Boolean, accountant:Boolean, call:suspend (JSONObject)->JSONObject, close:()->Unit) {
    val scope=rememberCoroutineScope()
    val context=LocalContext.current
    var catalog by remember(preparationId){mutableStateOf<JSONObject?>(null)}
    var loaded by remember(preparationId){mutableStateOf<JSONObject?>(null)}
    val values=remember(preparationId){mutableStateMapOf<String,String>()}
    var segment by remember(preparationId){mutableIntStateOf(0)}
    var busy by remember(preparationId){mutableStateOf(false)}
    var dirty by remember(preparationId){mutableStateOf(false)}
    var message by remember(preparationId){mutableStateOf("")}
    var confirmation by remember(preparationId){mutableStateOf(false)}
    fun request(action:String)=JSONObject().put("action",action).put("preparationId",preparationId)
    fun setPage(data:JSONObject){
        require(data.getString("preparationId")==preparationId)
        loaded=data;values.clear()
        val saved=data.optJSONObject("values")?:JSONObject()
        saved.keys().forEach{key->values[key]=saved.get(key).toString()}
        dirty=false;segment=0
    }
    fun failure(e:Exception){message=when(e.message){
        "DSF_STALE_REVISION"->"Cette rubrique a changé. Rechargez-la avant de modifier."
        "DSF_REQUIRED_FIELDS_MISSING"->"Des champs documentés sont encore manquants."
        "DSF_NUMBER_INVALID"->"Saisissez un nombre entier exact, sans séparateur."
        else->"Opération indisponible ou refusée. Aucune transmission DGI."
    }}
    fun runAction(action:String,model:JSONObject?=null){
        if(busy)return
        busy=true;message=""
        scope.launch{
            try{
                val req=request(action)
                if(model!=null)req.put("page",model.getString("page")).put("version",model.getInt("version"))
                if(action=="save_page"||action=="review_page"){
                    req.put("revision",requireNotNull(loaded).getInt("revision"))
                    if(action=="save_page")req.put("values",JSONObject().apply{values.forEach{(k,v)->put(k,v)}})
                    else req.put("confirm",true)
                }
                val data=call(req)
                if(action=="models")catalog=data else setPage(data)
                message=when(action){"save_page"->"Brouillon local enregistré.";"review_page"->"Rubrique relue localement. Déclaration non soumise.";else->""}
            }catch(e:CancellationException){throw e}catch(e:Exception){failure(e)}finally{busy=false}
        }
    }
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
        if(uri!=null&&!busy){
            busy=true
            scope.launch{
                try{
                    val data=call(request("export_local"))
                    require(data.getString("preparationId")==preparationId&&!data.getBoolean("official")&&!data.getBoolean("submitted"))
                    withContext(Dispatchers.IO){requireNotNull(context.contentResolver.openOutputStream(uri,"wt")).use{it.write(data.toString(2).toByteArray(Charsets.UTF_8))}}
                    message="Copie locale enregistrée. Ce fichier n’est pas une déclaration officielle."
                }catch(e:CancellationException){throw e}catch(e:Exception){failure(e)}finally{busy=false}
            }
        }
    }
    LaunchedEffect(preparationId){runAction("models")}
    OutlinedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Rubriques DSF locales",style=MaterialTheme.typography.titleMedium)
            if(!canEdit)Text("Lecture seule : droit d’écriture comptable non accordé.")
            Text("Référentiel DGI publié : couverture partielle. Les dates du modèle ne limitent pas l’exercice.")
            if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(message.isNotBlank())Text(message)
            val calendar=catalog?.optJSONObject("exerciseCalendar")
            if(calendar!=null){
                Text("Exercice "+calendar.optInt("year")+" · N−1 : "+calendar.optInt("previousYear")+" · N−2 : "+calendar.optInt("previousPreviousYear"))
                if(calendar.optBoolean("calendarVerified"))Text("Période : "+calendar.optString("openingDate")+" au "+calendar.optString("closingDate")+" · "+calendar.optInt("durationMonths")+" mois")
                else Text("Période comptable non confirmée : dates à vérifier avant relecture.")
            }
            val models=catalog?.optJSONArray("models")
            if(models==null)OutlinedButton(onClick={runAction("models")},enabled=!busy){Text("Charger les rubriques")}
            else if(models.length()==0)Text("Aucun modèle validé dans ce catalogue pour ce type.")
            else for(i in 0 until models.length()){
                val item=models.optJSONObject(i)?:continue
                TextButton(onClick={runAction("load_page",item)},enabled=!busy&&!dirty){Text(item.optString("page")+" · documentation "+item.optInt("version")+" · "+item.optInt("fieldCount")+" champs")}
            }
            val page=loaded
            if(page!=null){
                val model=page.getJSONObject("model")
                val fields=model.getJSONArray("fields")
                Text(model.getString("page")+" · Révision "+page.getInt("revision"),style=MaterialTheme.typography.titleMedium)
                Text(if(page.optBoolean("locallyReviewed")&&!dirty)"Relecture locale enregistrée" else "Brouillon local")
                Text("Champs obligatoires manquants au dernier enregistrement : "+(page.optJSONArray("missing")?.length()?:0))
                val count=(fields.length()+11)/12
                val start=segment*12
                for(i in start until minOf(start+12,fields.length())){
                    val field=fields.getJSONObject(i);val path=field.getString("path")
                    val auto=page.optJSONArray("automaticFields")
                    val locked=(0 until (auto?.length()?:0)).any{auto?.optString(it)==path}
                    val yearLabel=calendar?.let{c->when(path.substringAfterLast('.').lowercase()){
                        "anneen","n"->c.optInt("year").toString()
                        "anneen-1","anneenmin1","nmin1"->c.optInt("previousYear").toString()
                        "nmin2"->c.optInt("previousPreviousYear").toString()
                        else->""
                    }}.orEmpty()
                    OutlinedTextField(value=values[path].orEmpty(),onValueChange={if(canEdit&&!locked&&it.length<=2000){values[path]=it;dirty=true}},label={Text(path+(if(yearLabel.isNotBlank())" · "+yearLabel else "")+(if(field.optBoolean("required"))" *" else "")+(if(locked)" · automatique" else ""))},modifier=Modifier.fillMaxWidth(),enabled=!busy,readOnly=locked||!canEdit,keyboardOptions=KeyboardOptions(keyboardType=if(field.optString("kind")=="number")KeyboardType.Number else KeyboardType.Text))
                }
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    OutlinedButton(onClick={segment--},enabled=segment>0&&!busy){Text("Précédent")}
                    Text((segment+1).toString()+" / "+count)
                    OutlinedButton(onClick={segment++},enabled=segment+1<count&&!busy){Text("Suivant")}
                }
                Button(onClick={runAction("save_page",model)},enabled=canEdit&&!busy&&(dirty||page.getInt("revision")==0)){Text("Enregistrer le brouillon")}
                if(dirty)OutlinedButton(onClick={runAction("load_page",model)},enabled=!busy){Text("Abandonner les modifications")}
                if(accountant)OutlinedButton(onClick={confirmation=true},enabled=!busy&&!dirty&&page.getInt("revision")>0&&(page.optJSONArray("missing")?.length()==0)&&!page.optBoolean("locallyReviewed")){Text("Confirmer la relecture locale")}
            }
            OutlinedButton(onClick={export.launch("NAXA-DSF-preparation-locale.json")},enabled=!busy&&!dirty&&catalog!=null){Text("Exporter une copie locale")}
            TextButton(onClick=close,enabled=!busy&&!dirty){Text("Fermer")}
        }
    }
    if(confirmation)AlertDialog(onDismissRequest={confirmation=false},title={Text("Confirmer la relecture ?")},text={Text("Cette validation porte uniquement sur la rubrique locale. Elle ne soumet aucune déclaration et ne certifie pas sa conformité.")},confirmButton={TextButton(onClick={confirmation=false;loaded?.getJSONObject("model")?.let{runAction("review_page",it)}}){Text("Confirmer")}},dismissButton={TextButton(onClick={confirmation=false}){Text("Annuler")}})
}

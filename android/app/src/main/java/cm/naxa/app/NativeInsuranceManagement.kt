package cm.naxa.app

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

internal suspend fun NativeOperations.insuranceOfficeNames():Map<String,String>{
    require(profile.activeWorkspace=="pharmacy" && profile.effectiveRole=="promoteur")
    check(send("naxa_business_function",JSONObject()).trim().trim('"')=="promoteur")
    val ids=linkedSetOf<String>()
    var offset=0
    do {
        val page=lookup("promoteur_pharmacies","pharmacie_id","promoteur_id" to "eq."+profile.userId,"actif" to "eq.true",
            "order" to "pharmacie_id.asc","limit" to "100","offset" to offset.toString())
        ids.addAll(page.map{it.getString("pharmacie_id")}.onEach{require(isNaxaUuid(it))})
        offset+=page.size
    } while(page.size==100)
    if(ids.isEmpty()) return emptyMap()
    val names=ids.chunked(40).flatMap { chunk ->
        lookup("pharmacies","id,nom","id" to chunk.joinToString(",", "in.(", ")"))
    }.associate{it.getString("id") to it.optString("nom")}
    return ids.associateWith { names[it]?.takeIf { name -> name.isNotBlank() } ?: "Pharmacie du réseau" }
}

@Composable
internal fun InsuranceDirectoryEditor(ops:NativeOperations,busy:Boolean,save:(suspend ()->Unit)->Unit) {
    if(ops.profile.activeWorkspace!="pharmacy" || ops.profile.effectiveRole!="promoteur")return
    var editing by remember(ops){mutableStateOf(false)}
    var name by remember(ops){mutableStateOf("")}
    var code by remember(ops){mutableStateOf("")}
    if(!editing) {OutlinedButton({editing=true},enabled=!busy){Text("Ajouter un assureur")};return}
    AlertDialog(onDismissRequest={editing=false},title={Text("Ajouter un assureur")},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("L’ajout au référentiel ne crée pas de convention.")
            OutlinedTextField(name,{name=it.take(160)},label={Text("Nom de l’assureur")},singleLine=true)
            OutlinedTextField(code,{code=it.take(80)},label={Text("Code facultatif")},singleLine=true)
        }
    },confirmButton={Button(onClick={
        val selected=name.trim()
        val identifier=code.trim()
        editing=false
        save {
            check(ops.send("naxa_business_function",JSONObject()).trim().trim('"')=="promoteur")
            ops.send("assurance_ajouter_assureur",JSONObject().put("p_nom",selected)
                .put("p_code",identifier.takeIf{it.isNotEmpty()}?:JSONObject.NULL))
            name="";code=""
        }
    },enabled=!busy && name.trim().length>=2){Text("Ajouter")}},dismissButton={TextButton({editing=false}){Text("Annuler")}})
}

private fun amount(value:Long)=NumberFormat.getIntegerInstance(Locale.FRANCE).format(value)+" FCFA"

@Composable
internal fun InsuranceHistory(ops:NativeOperations,row:JSONObject,rules:Boolean) {
    var opened by remember(ops,row){mutableStateOf(false)}
    var rows by remember(ops,row){mutableStateOf<List<JSONObject>?>(null)}
    var error by remember(ops,row){mutableStateOf(false)}
    var offset by remember(ops,row){mutableIntStateOf(0)}
    LaunchedEffect(ops,row,opened,offset){
        if(!opened)return@LaunchedEffect
        rows=null;error=false
        try {
            val site=ops.insuranceVerify(if(rules)insuranceSettingsRoles else insuranceReviewRoles+insuranceRepaymentRoles,
                row.optString("pharmacie_id").takeIf{isNaxaUuid(it)})
            val id=row.getString("id")
            require(isNaxaUuid(id))
            val source=if(rules)"assurance_conventions" else "dossiers_assurance"
            check(ops.lookup(source,"id","id" to "eq.$id","pharmacie_id" to "eq.$site").singleOrNull()?.optString("id")==id)
            rows=if(rules) {
                ops.lookup("assurance_regles_convention","portee,categorie,produit_id,taux,plafond_fcfa,franchise_fcfa,exclusions,justificatifs_requis,valide_du,valide_jusquau,version,actif",
                    "convention_id" to "eq.$id","order" to "actif.desc,version.desc,id","limit" to "11","offset" to offset.toString())
            } else {
                ops.lookup("assurance_montant_propositions","version,statut,montant_assureur_fcfa,montant_client_fcfa,motif,proposee_le",
                    "dossier_id" to "eq.$id","pharmacie_id" to "eq.$site","order" to "version.desc","limit" to "11","offset" to offset.toString())
            }
        }catch(e:CancellationException){throw e}catch(_:Exception){error=true}
    }
    TextButton({opened=!opened}) {Text(if(opened)"Masquer l’historique" else if(rules)"Historique des règles" else "Historique des propositions")}
    if(!opened)return
    if(error){Text("Historique indisponible. Fermez puis réessayez.");return}
    val items=rows
    if(items==null){LinearProgressIndicator(Modifier.fillMaxWidth());return}
    if(items.isEmpty()){Text("Aucun élément enregistré.");return}
    items.take(10).forEach { item ->
        HorizontalDivider()
        if(rules){
            val subject=when(item.optString("portee")){"categorie"->"Catégorie : "+item.optString("categorie");"produit"->"Produit du catalogue";else->"Tous les produits"}
            Text(subject+" · "+(if(item.optBoolean("actif"))"Active" else "Historique")+" · Version "+item.optInt("version"))
            val cap=if(item.isNull("plafond_fcfa")) "sans plafond" else amount(item.optLong("plafond_fcfa"))
            Text("Taux "+item.optString("taux")+" % · "+cap+" · Franchise "+amount(item.optLong("franchise_fcfa")))
            Text("Du "+item.optString("valide_du")+" au "+item.optString("valide_jusquau","").takeUnless { it.isBlank() || it=="null" }.orEmpty().ifBlank{"sans fin"})
            for((field,label) in listOf("exclusions" to "Exclusions","justificatifs_requis" to "Justificatifs")){
                item.optJSONArray(field)?.let { values->
                    val content=List(values.length()){values.optString(it)}.map{if(isNaxaUuid(it)) "Produit du catalogue" else it}.joinToString(", ")
                    if(content.isNotBlank()) Text("$label : $content")
                }
            }
        }else {
            val status=when(item.optString("statut")){
                "proposee"->"En attente du client";"acceptee"->"Acceptée";"refusee"->"Refusée";"remplacee"->"Remplacée";else->"Non renseigné"
            }
            Text("Version "+item.optInt("version")+" · "+status)
            Text("Assureur : "+amount(item.optLong("montant_assureur_fcfa"))+" · Client : "+amount(item.optLong("montant_client_fcfa")))
            Text(item.optString("motif"))
        }
    }
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        TextButton({ offset-=10 },enabled=offset>=10){Text("Précédent")}
        TextButton({ offset+=10 },enabled=items.size>10){Text("Suivant")}
    }
}

private const val INSURANCE_BYTES=10*1024*1024
private val importHttp=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
    .retryOnConnectionFailure(false).callTimeout(45,TimeUnit.SECONDS).build()

private suspend fun NativeOperations.previewRoster(file:ByteArray,name:String,provider:String,reference:String,mode:String):JSONObject=withContext(Dispatchers.IO){
    require(file.size in 1..INSURANCE_BYTES && isNaxaUuid(provider) && reference.length in 3..200 && mode in setOf("complet","delta"))
    val site=insuranceVerify(insuranceSettingsRoles)
    val origin=BuildConfig.NAXA_BASE_URL.toHttpUrl()
    require(origin.isHttps || (BuildConfig.DEBUG && origin.host in setOf("127.0.0.1","10.0.2.2")))
    val url=origin.newBuilder().encodedPath("/api/v1/pharmacie/assurance/imports").query(null).addQueryParameter("pharmacie_id",site).build()
    fun encode(value:String)=URLEncoder.encode(value,"UTF-8").replace("+","%20")
    val request=Request.Builder().url(url).header("Authorization","Bearer "+auth.currentAccessToken())
        .header("X-NAXA-Insurer",provider).header("X-NAXA-Source",encode(reference)).header("X-NAXA-Filename",encode(name))
        .header("X-NAXA-Import-Mode",mode).post(file.toRequestBody("application/octet-stream".toMediaType())).build()
    importHttp.newCall(request).execute().use { reply ->
        check(reply.isSuccessful)
        val result=JSONObject(requireNotNull(reply.body).string())
        check(result.optString("mode_import")==mode && result.optString("statut")=="simulee" && isNaxaUuid(result.optString("import_id")))
        result
    }
}

@Composable
internal fun InsuranceRosterImport(ops:NativeOperations) {
    if(ops.profile.activeWorkspace!="pharmacy" || ops.profile.effectiveRole !in insuranceSettingsRoles) return
    val scope=rememberCoroutineScope()
    val resolver=LocalContext.current.contentResolver
    var open by remember(ops){mutableStateOf(false)}
    var wait by remember(ops){mutableStateOf(false)}
    var failure by remember(ops){mutableStateOf("")}
    var notice by remember(ops){mutableStateOf("")}
    var site by remember(ops){mutableStateOf("")}
    var providers by remember(ops){mutableStateOf<List<JSONObject>>(emptyList())}
    var selection by remember(ops){mutableStateOf<JSONObject?>(null)}
    var chooseProvider by remember(ops){mutableStateOf(false)}
    var ref by remember(ops){mutableStateOf("")}
    var mode by remember(ops){mutableStateOf("delta")}
    var preview by remember(ops){mutableStateOf<JSONObject?>(null)}
    var confirm by remember(ops){mutableStateOf(false)}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if(uri!=null && !wait && selection!=null) {
            val provider=requireNotNull(selection).getString("id")
            val reference=ref.trim()
            val selectedMode=mode
            wait=true;failure="";notice="";preview=null
            scope.launch {
                var buffer:ByteArray?=null
                try{
                    val (name,bytes)=withContext(Dispatchers.IO){
                        val display=resolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{
                            if(it.moveToFirst())it.getString(0) else null
                        }?:error("Nom du fichier manquant")
                        require(display.length<=255 && display.substringAfterLast('.').lowercase() in setOf("csv","xls","xlsx"))
                        val out=ByteArrayOutputStream()
                        requireNotNull(resolver.openInputStream(uri)).use{ input->
                            val chunk=ByteArray(8192)
                            while(true){
                                val len=input.read(chunk)
                                if(len<0)break
                                require(out.size()+len<=INSURANCE_BYTES)
                                out.write(chunk,0,len)
                            }
                        }
                        display to out.toByteArray()
                    }
                    buffer=bytes
                    check(ops.insuranceVerify(insuranceSettingsRoles)==site)
                    preview=ops.previewRoster(bytes,name,provider,reference,selectedMode)
                }catch(e:CancellationException){throw e}catch(_:Exception){failure="Simulation indisponible. Vérifiez le fichier, la convention et les colonnes requises."}
                finally{buffer?.fill(0);wait=false}
            }
        }
    }
    LaunchedEffect(ops,open){
        if(open){
            try{
                site=ops.insuranceVerify(insuranceSettingsRoles)
                providers=ops.lookup("assureurs","id,nom","actif" to "eq.true","order" to "nom.asc")
            }catch(e:CancellationException){throw e}catch(_:Exception){failure="Les assureurs de cette pharmacie sont indisponibles."}
        }
    }
    if(!open){OutlinedButton({open=true}){Text("Importer une liste d’adhérents")};return}
    Text("Import d’adhérents · pharmacie active",style=MaterialTheme.typography.titleMedium)
    Box {
        OutlinedButton({chooseProvider=true},enabled=!wait && providers.isNotEmpty()){Text(selection?.optString("nom")?:"Choisir un assureur")}
        DropdownMenu(chooseProvider,{chooseProvider=false}){
            providers.forEach{p->DropdownMenuItem(text={Text(p.optString("nom"))},onClick={selection=p;preview=null;chooseProvider=false})}
        }
    }
    OutlinedTextField(ref,{ref=it.take(200);preview=null},Modifier.fillMaxWidth(),enabled=!wait,label={Text("Référence de transmission")},singleLine=true)
    listOf("delta" to "Mise à jour partielle","complet" to "Liste complète").forEach { (value,label)->
        Row {RadioButton(selected=mode==value,onClick={mode=value;preview=null},enabled=!wait);Text(label,Modifier.padding(top=14.dp))}
    }
    Text(if(mode=="complet")"La liste complète remplace les vérifications précédentes de cette pharmacie pour l’assureur." else "Seuls les adhérents présents dans le fichier sont concernés.")
    Text("CSV, XLS ou XLSX · 10 Mo et 5 000 lignes maximum. Colonnes : numéro adhérent, date de début, statut.")
    Button({picker.launch("*/*")},enabled=!wait && site.isNotBlank() && selection!=null && ref.trim().length>=3){Text("Choisir et simuler le fichier")}
    if(wait) LinearProgressIndicator(Modifier.fillMaxWidth())
    if(failure.isNotEmpty())Text(failure)
    if(notice.isNotEmpty())Text(notice)
    preview?.let{result->
        Text("Simulation uniquement · aucune couverture modifiée")
        for((field,label) in listOf("total_lignes" to "Lignes","correspondances" to "Correspondances uniques",
            "sans_correspondance" to "Sans correspondance","ambiguite" to "Ambiguës","invalides" to "Invalides","doublons" to "Doublons"))
            Text("$label : "+result.optInt(field))
        Button({confirm=true},enabled=!wait && result.optInt("correspondances")>0){Text("Appliquer la simulation")}
        if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text(if(mode=="complet")"Remplacer la liste vérifiée ?" else "Appliquer les correspondances uniques ?")},text={
            Text(if(mode=="complet")"Seule cette pharmacie et cet assureur sont concernés." else "Les autres vérifications restent intactes.")
        },confirmButton={Button({
            confirm=false;wait=true;failure=""
            val importId=result.optString("import_id")
            scope.launch {
                try{
                    require(isNaxaUuid(importId))
                    check(ops.insuranceVerify(insuranceSettingsRoles)==site)
                    val applied=JSONObject(ops.send("assurance_import_appliquer",JSONObject().put("p_import",importId)))
                    check(applied.optString("statut")=="appliquee")
                    preview=null
                    notice=applied.optInt("couvertures_appliquees").toString()+" couverture(s) rapprochée(s)."
                }catch(e:CancellationException){throw e}catch(_:Exception){failure="Application non confirmée. Vérifiez l’état de l’import avant de réessayer."}
                finally{wait=false}
            }
        }){Text("Confirmer")}},dismissButton={TextButton({confirm=false}){Text("Annuler")}})
    }
    TextButton({open=false;preview=null;failure="";notice=""},enabled=!wait){Text("Fermer")}
}

@Composable
internal fun InsuranceTotals(ops:NativeOperations,network:Boolean,refresh:Int) {
    if(ops.profile.activeWorkspace!="pharmacy" ||
        ops.profile.effectiveRole !in insuranceReviewRoles+insuranceRepaymentRoles) return
    var summary by remember(ops,network,refresh){mutableStateOf<List<Pair<String,String>>?>(null)}
    var error by remember(ops,network,refresh){mutableStateOf(false)}
    LaunchedEffect(ops,network,refresh){
        try {
            val raw=ops.send("assurance_resume_dossiers",JSONObject().put("p_network",network)
                .put("p_office",if(network) JSONObject.NULL else ops.scopeId()))
            val result=JSONObject(raw)
            val formatter=NumberFormat.getIntegerInstance(Locale.FRANCE)
            summary=listOf(
                "dossiers" to "Dossiers suivis",
                "a_traiter" to "À traiter",
                "remboursements_fcfa" to "Remboursements encaissés",
                "creances_fcfa" to "Créances assureurs restantes"
            ).map { (key,label) ->
                val value=result.getString(key)
                require(value.matches(Regex("[0-9]+")))
                label to (formatter.format(java.math.BigInteger(value)) + if(key.endsWith("_fcfa")) " FCFA" else "")
            }
        }catch(e:CancellationException){throw e}catch(_:Exception){error=true}
    }
    Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Text(if(network)"Synthèse du réseau" else "Synthèse de la pharmacie",style=MaterialTheme.typography.titleMedium)
        val entries=summary
        if(error) Text("Synthèse Assurance indisponible. Les dossiers restent consultables.")
        else if(entries==null) LinearProgressIndicator(Modifier.fillMaxWidth())
        else entries.forEach { (label,value) ->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Text(label,Modifier.weight(1f))
                Text(value,style=MaterialTheme.typography.titleSmall)
            }
        }
    }
}

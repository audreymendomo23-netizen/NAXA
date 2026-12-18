package cm.naxa.app
import androidx.compose.foundation.layout.*
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject
import java.util.concurrent.TimeUnit

@Composable
internal fun NaxaFiscalDashboard(ops:NativeOperations){
    key(ops.profile.userId,ops.profile.effectiveRole,ops.profile.activePharmacyId){FiscalWorkspace(ops)}
}

@Composable
private fun FiscalWorkspace(ops:NativeOperations){
    val pharmacy=ops.profile.activePharmacyId
    var result by remember(pharmacy){mutableStateOf<JSONObject?>(null)}
    var failed by remember(pharmacy){mutableStateOf(false)}
    var retry by remember(pharmacy){mutableIntStateOf(0)}
    LaunchedEffect(pharmacy,retry){
        result=null;failed=false
        try{
            require(pharmacy!=null&&isNaxaUuid(pharmacy))
            val live=requireNotNull(ops.auth.restoreSession())
            require(live.userId==ops.profile.userId&&live.effectiveRole==ops.profile.effectiveRole&&live.activePharmacyId==pharmacy&&live.effectiveRole in setOf("promoteur","comptable"))
            val token=ops.auth.currentAccessToken()
            val url=BuildConfig.NAXA_BASE_URL.trimEnd('/').toHttpUrl().newBuilder().addPathSegments("api/v1/fiscal/dossier").addQueryParameter("pharmacy",pharmacy).build()
            require(url.isHttps)
            val value=withContext(Dispatchers.IO){
                val http=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).callTimeout(20,TimeUnit.SECONDS).build()
                http.newCall(Request.Builder().url(url).header("Authorization","Bearer "+token).build()).execute().use{r->
                    require(r.isSuccessful);JSONObject(requireNotNull(r.body).string())
                }
            }
            require(value.getString("pharmacy")==pharmacy)
            val after=requireNotNull(ops.auth.restoreSession())
            require(after.userId==live.userId&&after.activePharmacyId==pharmacy&&after.effectiveRole==live.effectiveRole)
            result=value
        }catch(e:CancellationException){throw e}catch(_:Exception){failed=true}
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        Text("Fiscalité & Conformité 360°",style=MaterialTheme.typography.headlineSmall)
        val tabs=listOf("Dossier","Déclaration")
        var tab by remember{mutableIntStateOf(0)}
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            tabs.forEachIndexed{i,title->
                FilterChip(selected=i==tab,onClick={tab=i},label={Text(title)})
            }
        }
        var opened by remember{mutableStateOf(false)}
        LaunchedEffect(tab){if(tab==1)opened=true}
        if(opened)Column(if(tab==1)Modifier.fillMaxWidth() else Modifier.height(0.dp).clipToBounds()){NaxaDsfPanel(ops)}
        if(tab==1)return@Column
        Text("Pièces administratives déjà enregistrées. Leur statut ne constitue pas une homologation fiscale.")
        if(failed){Text("Dossier indisponible ou accès non autorisé.");OutlinedButton(onClick={retry++}){Text("Réessayer")}}
        else if(result==null)LinearProgressIndicator(Modifier.fillMaxWidth())
        else{
            val dossier=requireNotNull(result)
            val evidence=dossier.optJSONArray("evidence")?.marketRecords().orEmpty()
            val reviewed=evidence.count{it.optString("state")=="administrative_validated"}
            Surface(Modifier.fillMaxWidth(), shape=MaterialTheme.shapes.large,
                color=MaterialTheme.colorScheme.primaryContainer) {
                Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Text("$reviewed sur 5 pièces validées administrativement",style=MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                        repeat(5) { index ->
                            Surface(Modifier.weight(1f).height(8.dp),shape=MaterialTheme.shapes.small,
                                color=if(index<reviewed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant) {}
                        }
                    }
                }
            }
            if(!dossier.optBoolean("sourceComplete",false)) Text("Inventaire incomplet : validation fiscale impossible à ce stade.")
            listOf("niu" to "Immatriculation / NIU","registre_commerce" to "RCCM","attestation_non_redevance" to "Attestation fiscale (type à confirmer)","existence_legale" to "Existence légale","plan_localisation" to "Localisation").forEach{(kind,label)->
                val row=evidence.firstOrNull{it.optString("kind")==kind}
                OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){
                    Text(label,style=MaterialTheme.typography.titleMedium)
                    Text(when(row?.optString("state")){"administrative_validated"->"Pièce validée administrativement, authenticité fiscale non vérifiée";"rejected"->"Pièce rejetée";"pending"->"Validation en attente";"missing"->"Aucune pièce enregistrée";"ambiguous"->"Plusieurs pièces contradictoires : vérification nécessaire";"incomplete_source"->"Inventaire incomplet";else->"Vérification nécessaire"})
                    if(row!=null&&pharmacy!=null&&!row.isNull("documentId")&&!row.isNull("version")){
                        val owner=NaxaFiscalReminder.key(ops.profile.userId,ops.profile.effectiveRole,pharmacy,row.getString("documentId"),row.getInt("version"))
                        key(owner){FiscalDeadline(owner)}
                    }
                }}
            }
            Text("Les rappels sont personnels à cet appareil et à cette version de la pièce. Ils nécessitent une connexion et une session autorisée. Vérifiez la date sur l’original.")
            Text("NAXA+ ne délivre pas de facture électronique agréée DGI dans ce périmètre. L’officine utilise le dispositif fiscal applicable à son régime.",style=MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun FiscalDeadline(owner:String){
    val context=LocalContext.current
    var saved by remember(owner){mutableStateOf(NaxaFiscalReminder.read(context,owner))}
    var pending by remember(owner){mutableStateOf<String?>(null)}
    var notice by remember(owner){mutableStateOf("")}
    fun save(value:String){
        NaxaFiscalReminder.change(context,owner,value)
        saved=value
        notice="Rappels locaux à 30, 15, 7 et 3 jours puis à échéance."
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){ok->
        if(ok)pending?.let{save(it)} else notice="Notifications non autorisées. Aucun nouveau rappel."
        pending=null
    }
    saved?.let{value->
        val days=ChronoUnit.DAYS.between(NaxaFiscalReminder.today(),LocalDate.parse(value))
        val label=when{days<0->"Échue";days==0L->"Aujourd’hui";else->"Dans $days j"}
        Text("$value · $label",color=if(days<=3)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
    }
    TextButton(onClick={
        val start=saved?.let{LocalDate.parse(it)}?:NaxaFiscalReminder.today()
        val dialog=android.app.DatePickerDialog(context,{_,year,month,day->
            pending=LocalDate.of(year,month+1,day).toString()
        },start.year,start.monthValue-1,start.dayOfMonth)
        dialog.show()
    }){Text(if(saved==null)"Définir un rappel" else "Modifier la date")}
    if(saved!=null)TextButton(onClick={NaxaFiscalReminder.change(context,owner,null);saved=null;notice=""}){Text("Retirer les rappels")}
    if(notice.isNotEmpty())Text(notice,style=MaterialTheme.typography.bodySmall)
    pending?.let{value->
        AlertDialog(onDismissRequest={pending=null},title={Text("Échéance du $value")},
            text={Text("Vérifiez la date sur la pièce. Activer les rappels personnels sur cet appareil ?")},
            confirmButton={TextButton(enabled=LocalDate.parse(value).year in 2000..2100,onClick={
                if(android.os.Build.VERSION.SDK_INT>=33&&context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
                    permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                else{save(value);pending=null}
            }){Text("Activer")}},
            dismissButton={TextButton(onClick={pending=null}){Text("Annuler")}})
    }
}

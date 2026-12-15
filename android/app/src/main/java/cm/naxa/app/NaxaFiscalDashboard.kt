package cm.naxa.app
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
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
    val pharmacy=ops.profile.activePharmacyId
    var result by remember(pharmacy){mutableStateOf<JSONObject?>(null)}
    var failed by remember(pharmacy){mutableStateOf(false)}
    var retry by remember(pharmacy){mutableIntStateOf(0)}
    LaunchedEffect(pharmacy,retry){
        result=null;failed=false
        try{
            require(pharmacy!=null&&isNaxaUuid(pharmacy))
            val live=requireNotNull(ops.auth.restoreSession())
            require(live.userId==ops.profile.userId&&live.effectiveRole==ops.profile.effectiveRole&&live.effectiveRole in setOf("promoteur","comptable"))
            val token=ops.auth.currentAccessToken()
            val url=BuildConfig.NAXA_BASE_URL.trimEnd('/').toHttpUrl().newBuilder().addPathSegments("api/v1/fiscal/dossier").addQueryParameter("pharmacy",pharmacy).build()
            val value=withContext(Dispatchers.IO){
                val http=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).callTimeout(20,TimeUnit.SECONDS).build()
                http.newCall(Request.Builder().url(url).header("Authorization","Bearer "+token).build()).execute().use{r->
                    require(r.isSuccessful);JSONObject(requireNotNull(r.body).string())
                }
            }
            require(value.getString("pharmacy")==pharmacy)
            result=value
        }catch(e:CancellationException){throw e}catch(_:Exception){failed=true}
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        Text("Fiscalité & Conformité 360°",style=MaterialTheme.typography.headlineSmall)
        key(ops.profile.userId,ops.profile.effectiveRole,ops.profile.activePharmacyId){NaxaDsfPanel(ops)}
        Text("Pièces administratives déjà enregistrées. Leur statut ne constitue pas une homologation fiscale.")
        if(failed){Text("Dossier indisponible ou accès non autorisé.");OutlinedButton(onClick={retry++}){Text("Réessayer")}}
        else if(result==null)LinearProgressIndicator(Modifier.fillMaxWidth())
        else{
            val dossier=requireNotNull(result)
            val evidence=dossier.optJSONArray("evidence")?.marketRecords().orEmpty()
            if(!dossier.optBoolean("sourceComplete",false)) Text("Inventaire incomplet : validation fiscale impossible à ce stade.")
            listOf("niu" to "Immatriculation / NIU","registre_commerce" to "RCCM","attestation_non_redevance" to "Attestation fiscale (type à confirmer)","existence_legale" to "Existence légale","plan_localisation" to "Localisation").forEach{(kind,label)->
                val row=evidence.firstOrNull{it.optString("kind")==kind}
                OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){
                    Text(label,style=MaterialTheme.typography.titleMedium)
                    Text(when(row?.optString("state")){"administrative_validated"->"Pièce validée administrativement, authenticité fiscale non vérifiée";"rejected"->"Pièce rejetée";"pending"->"Validation en attente";"missing"->"Aucune pièce enregistrée";"ambiguous"->"Plusieurs pièces contradictoires : vérification nécessaire";"incomplete_source"->"Inventaire incomplet";else->"Vérification nécessaire"})
                    Text("Validité et authenticité fiscales non attestées",style=MaterialTheme.typography.bodySmall)
                }}
            }
            Text("Régime, centre fiscal, dates de validité et extraction OCR : qualification complémentaire requise.")
            Text("NAXA+ ne délivre pas de facture électronique agréée DGI dans ce périmètre. L’officine utilise le dispositif fiscal applicable à son régime.",style=MaterialTheme.typography.bodySmall)
        }
    }
}

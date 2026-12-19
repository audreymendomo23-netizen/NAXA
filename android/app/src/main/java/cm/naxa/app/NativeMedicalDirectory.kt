package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

internal class NativeMedicalDirectoryRepository(private val auth:AuthRepository) {
    private val http=OkHttpClient.Builder().callTimeout(26,TimeUnit.SECONDS).retryOnConnectionFailure(false).build()
    private suspend fun post(path:String,payload:JSONObject):JSONObject=withContext(Dispatchers.IO) {
        val token=auth.currentAccessToken()
        val request=Request.Builder().url(BuildConfig.NAXA_BASE_URL.trimEnd('/')+path)
            .header("Authorization","Bearer "+token).header("Accept","application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        http.newCall(request).execute().use { response ->
            if(!response.isSuccessful) throw IOException("Recherche indisponible (HTTP "+response.code+").")
            JSONObject(response.body?.string().orEmpty())
        }
    }
    suspend fun directory():List<JSONObject> {
        val rows=post("/api/suivi/professionnels/recherche",JSONObject()).optJSONArray("results")?:JSONArray()
        return (0 until rows.length()).mapNotNull{rows.optJSONObject(it)}
    }
    suspend fun orientation(query:String,consent:Boolean):JSONObject {
        require(query.trim().length in 2..500)
        return post("/api/medical/specialty-intent",JSONObject().put("description",query.trim()).put("allow_external_ai",consent))
    }
}
@Composable
internal fun NativeMedicalDirectory(auth:AuthRepository) {
    val repo=remember(auth){NativeMedicalDirectoryRepository(auth)}
    val scope=rememberCoroutineScope()
    var rows by remember{mutableStateOf<List<JSONObject>>(emptyList())}
    var query by remember{mutableStateOf("")}
    var submitted by remember{mutableStateOf("")}
    var consent by remember{mutableStateOf(false)}
    var specialties by remember{mutableStateOf<List<String>>(emptyList())}
    var source by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var initialLoading by remember{mutableStateOf(true)}
    var submitting by remember{mutableStateOf(false)}
    var notice by remember{mutableStateOf("")}
    var refresh by remember{mutableIntStateOf(0)}
    LaunchedEffect(repo,refresh) {
        busy=true
        try{rows=repo.directory();notice=""}
        catch(e:CancellationException){throw e}
        catch(_:Exception){rows=emptyList();notice="Annuaire indisponible. Vérifiez votre accès au suivi."}
        finally{busy=false;initialLoading=false}
    }
    val directoryAlpha by animateFloatAsState(
        targetValue = if (initialLoading) 0f else 1f,
        animationSpec = tween(180), label = "Apparition de l’annuaire"
    )
    val visible=rows.filter{row->
        val text=listOf("display_name","specialty","professional_role","partner_name","city","neighborhood").joinToString(" "){row.optString(it,"")}
        submitted.isBlank()||text.contains(submitted,true)||specialties.any{value->value.isNotBlank()&&text.contains(value,true)}
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(bottom=24.dp)){
        item{
            Text("Rechercher un professionnel",style=MaterialTheme.typography.titleLarge)
            DirectoryExpandingSearch(query,{query=it.take(500)},enabled=!busy)
            Row(verticalAlignment=Alignment.CenterVertically){
                Checkbox(consent,{consent=it;specialties=emptyList();source=""},enabled=!busy)
                Text("Autoriser l’analyse IA de ma description")
            }
            Text("N’indiquez aucun nom, numéro, adresse, dossier ni résultat médical si vous utilisez l’IA. Sans accord, recherche locale. Ceci n’est pas un diagnostic.",style=MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                DirectoryMorphButton(submitting=submitting, enabled=!busy&&query.trim().length>=2, onClick={
                    val q=query.trim()
                    submitted=q;specialties=emptyList();source="";notice=""
                    if(q.length>=2){
                        busy=true;submitting=true
                        scope.launch{
                            try{
                                val result=repo.orientation(q,consent)
                                val values=result.optJSONArray("specialties")?:JSONArray()
                                specialties=(0 until values.length()).map{values.optString(it)}.filter{it.isNotBlank()}
                                source=if(result.optString("source")=="ai")"Suggestions IA ("+result.optString("provider","fournisseur")+")" else "Suggestions locales"
                            }catch(e:CancellationException){throw e}
                            catch(_:Exception){notice="Analyse indisponible. Recherche par mots-clés conservée."}
                            finally{busy=false;submitting=false}
                        }
                    }
                })
                TextButton({query="";submitted="";specialties=emptyList();source="";refresh++},enabled=!busy){Text("Actualiser")}
            }
            if(busy&&!initialLoading&&!submitting)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(source.isNotBlank())Text(source,style=MaterialTheme.typography.labelMedium)
            if(specialties.isNotEmpty())Text(specialties.joinToString(" · "))
            if(notice.isNotBlank())Text(notice,color=MaterialTheme.colorScheme.error)
            if(!initialLoading&&!busy&&visible.isEmpty())Text("Aucun professionnel correspondant.")
        }
        if(initialLoading) item { DirectoryInitialSkeleton() }
        items(visible){row->
            OutlinedCard(Modifier.fillMaxWidth().alpha(directoryAlpha)){
                Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    Text(row.optString("display_name"),style=MaterialTheme.typography.titleMedium)
                    Text(listOf(row.optString("specialty"),row.optString("partner_name"),row.optString("city")).filter{it.isNotBlank()&&it!="null"}.joinToString(" · "))
                    Text(if(row.optBoolean("available_now"))"Disponible maintenant" else if(row.optBoolean("available_today"))"Disponible aujourd’hui" else "Disponibilité à vérifier",style=MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

internal object AdminUniverseStatusProjection {
    val labels = linkedMapOf(
        "parapharmacie" to "Parapharmacie", "bebe-maman" to "Bébé & Maman",
        "examens" to "Examens médicaux", "suivi" to "Dispositifs médicaux",
        "prestations" to "Prestations à domicile"
    )
    fun decode(raw: String): Map<String, Boolean?> {
        val rows = JSONArray(raw)
        val seen = mutableMapOf<String, Boolean>()
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            val slug = row.getString("slug")
            val enabled = row.opt("enabled")
            require(slug in labels && enabled is Boolean && !seen.containsKey(slug))
            seen[slug] = enabled
        }
        return labels.mapValues { seen[it.key] }
    }
}

private suspend fun NativeOperations.readAdminUniverses(): Map<String,Boolean?> {
    require(NaxaNativeRole.supportsAdminWorkspace(profile.effectiveRole,profile.activeWorkspace))
    return AdminUniverseStatusProjection.decode(send("get_universe_public_status",JSONObject()))
}

internal object AdminUniverseActivation {
    fun verificationFlags(slug:String): List<String> {
        require(slug in AdminUniverseStatusProjection.labels)
        return if (slug=="suivi") listOf("universe.suivi","suivi_connecte") else listOf("universe."+slug)
    }
    fun checkValue(rows:List<JSONObject>,key:String,expected:Boolean) {
        val row=rows.single()
        require(row.opt("enabled") is Boolean && row.getBoolean("enabled")==expected &&
            (row.optString("slug")==key || row.optString("flag_key")==key))
    }
}

private suspend fun NativeOperations.setAdminUniverse(slug:String,enabled:Boolean): Map<String,Boolean?> {
    require(NaxaNativeRole.supportsAdminWorkspace(profile.effectiveRole,profile.activeWorkspace))
    val flags=AdminUniverseActivation.verificationFlags(slug)
    require(send("naxa_business_function",JSONObject()).trim() == JSONObject.quote("admin"))
    send("admin_set_universe_enabled",JSONObject().put("p_slug",slug).put("p_enabled",enabled))
    AdminUniverseActivation.checkValue(lookup("universes","slug,enabled","slug" to "eq."+slug,"limit" to "2"),slug,enabled)
    flags.forEach { flag ->
        AdminUniverseActivation.checkValue(lookup("feature_flags","flag_key,enabled","flag_key" to "eq."+flag,"limit" to "2"),flag,enabled)
    }
    return readAdminUniverses().also { require(it[slug]==enabled) }
}

@Composable
internal fun AdminUniverseStatus(ops: NativeOperations) {
    var states by remember(ops) { mutableStateOf<Map<String,Boolean?>?>(null) }
    var revision by remember(ops) { mutableIntStateOf(0) }
    var loading by remember(ops) { mutableStateOf(true) }
    var pending by remember(ops) { mutableStateOf<Pair<String,Boolean>?>(null) }
    var busy by remember(ops) { mutableStateOf(false) }
    var notice by remember(ops) { mutableStateOf("") }
    val scope=rememberCoroutineScope()
    LaunchedEffect(ops,revision) {
        loading = true
        states = null
        try { states = ops.readAdminUniverses() }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { states = null }
        finally { loading = false }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Univers NAXA",style=MaterialTheme.typography.titleMedium)
            Text("Disponibilité actuelle des espaces dans l’application.",style=MaterialTheme.typography.bodyMedium)
            if(notice.isNotBlank()) Text(notice,Modifier.semantics { liveRegion=LiveRegionMode.Polite })
            if (loading || busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            else {
                val snapshot=states
                Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    if (snapshot == null) Text("État des univers indisponible.")
                    else AdminUniverseStatusProjection.labels.forEach { (slug,label) ->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Text(label,Modifier.weight(1f))
                            Text(when(snapshot[slug]) {
                                true -> "Ouvert"
                                false -> "Fermé"
                                null -> "Indisponible"
                            },style=MaterialTheme.typography.labelLarge)
                        }
                        snapshot[slug]?.let { active ->
                            TextButton(onClick={pending=slug to !active},enabled=!busy) {
                                Text((if(active) "Fermer " else "Ouvrir ")+label)
                            }
                        }
                    }
                }
                TextButton(onClick={notice="";revision++},enabled=!busy) { Text("Actualiser") }
            }
        }
    }
    pending?.let { (slug,target) ->
        val label = AdminUniverseStatusProjection.labels.getValue(slug)
        val action = if(target) "Ouvrir" else "Fermer"
        AlertDialog(onDismissRequest={if(!busy) pending=null},title={Text("$action $label ?")},
            text={Text("Ce changement s’appliquera aux utilisateurs de cet espace.")},
            confirmButton={TextButton(onClick={
                if(!busy) {
                    busy=true; pending=null; states=null; notice=""
                    scope.launch {
                        try {
                            states=ops.setAdminUniverse(slug,target)
                            notice="Le nouvel état est confirmé."
                        } catch(e:CancellationException) { throw e }
                        catch(_:Exception) {
                            notice="Changement non confirmé. L’état actuel va être actualisé."
                            revision++
                        }
                        finally { busy=false }
                    }
                }
            },enabled=!busy) { Text(action) }},
            dismissButton={TextButton(onClick={pending=null},enabled=!busy) { Text("Annuler") }})
    }
}

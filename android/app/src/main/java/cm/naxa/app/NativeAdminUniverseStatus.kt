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

@Composable
internal fun AdminUniverseStatus(ops: NativeOperations) {
    var states by remember(ops) { mutableStateOf<Map<String,Boolean?>?>(null) }
    var revision by remember(ops) { mutableIntStateOf(0) }
    var loading by remember(ops) { mutableStateOf(true) }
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
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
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
                    }
                }
                TextButton(onClick={revision++}) { Text("Actualiser") }
            }
        }
    }
}

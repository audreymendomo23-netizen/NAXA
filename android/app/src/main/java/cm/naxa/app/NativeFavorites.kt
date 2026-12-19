package cm.naxa.app

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.sin

@Composable
internal fun NativeProductFavorite(ops: NativeOperations, product: JSONObject) {
    val id = product.valueOfField("id")
    NativeProductFavoriteControl(
        identity = ops to id,
        readSelected = { ops.favoriteRows(id).isNotEmpty() },
        writeSelected = { if (it) ops.writeFavorite(product) else ops.removeFavorite(id) }
    )
}

@Composable
internal fun NativeProductFavoriteControl(
    identity: Any,
    readSelected: suspend () -> Boolean,
    writeSelected: suspend (Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var reload by remember(identity) { mutableIntStateOf(0) }
    var selected by remember(identity) { mutableStateOf<Boolean?>(null) }
    var pending by remember(identity) { mutableStateOf(false) }
    var notice by remember(identity) { mutableStateOf("") }
    LaunchedEffect(identity,reload) {
        try { selected = readSelected(); notice = "" }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { notice = "Impossible de vérifier le favori." }
    }
    val active = selected == true
    val label = if (active) "Retirer des favoris" else "Ajouter aux favoris"
    val enabled = selected != null && !pending
    fun toggle(): Boolean {
        if (pending || selected == null) return false
        pending = true
        notice = ""
        scope.launch {
            try {
                writeSelected(!active)
                selected = !active
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { notice = "Modification non confirmée. Actualisez puis réessayez." }
            finally { pending = false }
        }
        return true
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            enabled = enabled,
            modifier = Modifier.clearAndSetSemantics {
                role = Role.Button
                contentDescription = label
                stateDescription = when (selected) {
                    null -> "État du favori indisponible"
                    true -> "En favori"
                    false -> "Pas en favori"
                }
                if (enabled) onClick(label = label, action = ::toggle) else disabled()
            },
            onClick = { toggle() }
        ) {
            NativeLiquidHeart(active)
            Spacer(Modifier.width(8.dp))
            Text(label)
        }
        if (notice.isNotEmpty()) TextButton({ reload++ }, enabled = !pending) { Text("Actualiser") }
    }
    if (notice.isNotEmpty()) Text(notice, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.error)
}

internal const val NativeHeartFillMillis = 360
internal const val NativeHeartDrainMillis = 160

/** Relative y of the liquid surface. Zero wave at both stable states. */
internal fun nativeHeartWaveY(fill: Float, x: Float): Float {
    val level = fill.coerceIn(0f, 1f)
    if (level == 0f || level == 1f) return 1f - level
    val damping = sin(PI * level).toFloat()
    val wave = .09f * damping * damping * sin(2 * PI * (x + 0.8 * level)).toFloat()
    return (1f - level + wave).coerceIn(0f, 1f)
}

@Composable
private fun NativeLiquidHeart(active: Boolean) {
    // Compose applies the platform animation-duration scale; zero snaps to the stable frame.
    val fill by animateFloatAsState(
        if (active) 1f else 0f,
        tween(if (active) NativeHeartFillMillis else NativeHeartDrainMillis),
        label = "Remplissage du cœur"
    )
    val tint = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val heart = Path().apply {
            moveTo(w*.5f,h*.24f)
            cubicTo(w*.28f,-h*.02f,w*.02f,h*.13f,w*.06f,h*.39f)
            cubicTo(w*.09f,h*.58f,w*.37f,h*.78f,w*.5f,h*.9f)
            cubicTo(w*.63f,h*.78f,w*.91f,h*.58f,w*.94f,h*.39f)
            cubicTo(w*.98f,h*.13f,w*.72f,-h*.02f,w*.5f,h*.24f)
            close()
        }
        if (fill > 0f) clipPath(heart) {
            val liquid = Path().apply {
                moveTo(0f, h * nativeHeartWaveY(fill, 0f))
                for (step in 1..20) {
                    val x = step / 20f
                    lineTo(x * w, h * nativeHeartWaveY(fill, x))
                }
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(liquid, tint)
        }
        drawPath(heart,tint,style=Stroke(width=1.5.dp.toPx()))
    }
}

@Composable
internal fun NativeFavoriteList(ops: NativeOperations) {
    val scope = rememberCoroutineScope()
    var reload by remember(ops) { mutableIntStateOf(0) }
    var rows by remember(ops) { mutableStateOf<List<JSONObject>?>(null) }
    var pending by remember(ops) { mutableStateOf<String?>(null) }
    var error by remember(ops) { mutableStateOf("") }
    var loading by remember(ops) { mutableStateOf(true) }
    LaunchedEffect(ops,reload) {
        loading = true
        try { rows = ops.favoriteRows(); error = "" }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { error = "Impossible de consulter les favoris." }
        finally { loading = false }
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("Mes favoris",style=MaterialTheme.typography.headlineMedium)
            TextButton({ reload++ }, enabled = !loading && pending == null) { Text("Actualiser") }
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (error.isNotEmpty()) Text(error,Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.error)
            if (!loading && rows?.isEmpty() == true) Text("Votre liste est encore vide.")
        }
        items(rows.orEmpty(), key = { it.valueOfField("produit_ref") }) { row ->
            val ref = row.valueOfField("produit_ref")
            val name = row.valueOfField("nom")
            ListItem(headlineContent = { Text(name) }, supportingContent = { Text(listOf(row.valueOfField("dosage"), row.valueOfField("pharmacie"), row.optLong("prix").takeIf { it > 0 }?.let { "$it FCFA" }.orEmpty(), row.valueOfField("saved_at").take(10)).filter { it.isNotBlank() }.joinToString(" · ")) },
                trailingContent = {
                    TextButton(enabled = !loading && pending == null,
                        modifier = Modifier.semantics { contentDescription = "Retirer $name des favoris" },
                        onClick = {
                            if (pending == null) {
                                pending = ref
                                error = ""
                                scope.launch {
                                    try {
                                        ops.removeFavorite(ref)
                                        rows = rows.orEmpty().filterNot { it.valueOfField("produit_ref") == ref }
                                    } catch (e: CancellationException) { throw e }
                                    catch (_: Exception) { error = "Retrait non confirmé. Actualisez puis réessayez." }
                                    finally { pending = null }
                                }
                            }
                        }) { Text("Retirer") }
                })
        }
    }
}

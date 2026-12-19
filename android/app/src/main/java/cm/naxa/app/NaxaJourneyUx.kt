package cm.naxa.app

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import java.text.Normalizer
import java.util.Locale

private val accents = Regex("\\p{M}+")
private val spaces = Regex("\\s+")
internal fun String.naxaSearchKey(): String =
    Normalizer.normalize(trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(accents, "").replace('’', '\'').replace(spaces, " ")

internal fun String.matchesNaxaQuery(query: String): Boolean {
    val term = query.naxaSearchKey()
    return term.isEmpty() || naxaSearchKey().contains(term)
}

@Composable
internal fun LocalSearch(label: String, value: String, change: (String) -> Unit) {
    val focus = LocalFocusManager.current
    OutlinedTextField(value, change, Modifier.fillMaxWidth(), singleLine=true,
        label={ Text(label) }, shape=MaterialTheme.shapes.large,
        leadingIcon={ Icon(Icons.Rounded.Search,null) },
        trailingIcon={
            if(value.isNotEmpty()) IconButton({change("")}) {
                Icon(Icons.Rounded.Close,"Effacer la recherche")
            }
        },
        keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),
        keyboardActions=KeyboardActions(onSearch={focus.clearFocus()}))
}

@Composable
internal fun ResultCount(shown: Int, total: Int, reset: () -> Unit) {
    val counter=Modifier.semantics { liveRegion=LiveRegionMode.Polite }
    if(LocalDensity.current.fontScale>1.2f) {
        Column(Modifier.fillMaxWidth()) {
            Text("$shown sur $total",counter,style=MaterialTheme.typography.labelLarge,color=NaxaMuted)
            TextButton(reset,Modifier.fillMaxWidth()) { Text("Effacer les filtres") }
        }
    } else Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Text("$shown sur $total",Modifier.weight(1f).then(counter),
            style=MaterialTheme.typography.labelLarge,color=NaxaMuted)
        TextButton(reset) { Text("Effacer les filtres") }
    }
}

// The displayed label may change. The key selected by the user is always returned unchanged.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OptionPicker(options: Map<String,String>, current: String, select: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val haptic=LocalHapticFeedback.current
    fun choose(id:String) {
        if(id !in options) return
        open=false
        if(id!=current) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        select(id)
    }
    Box {
        OutlinedButton({open=true},enabled=options.isNotEmpty(),modifier=Modifier.heightIn(min=48.dp)) {
            Text(options[current] ?: if(options.isEmpty()) "Aucun choix disponible" else "Choisir",Modifier.weight(1f,fill=false))
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Rounded.ExpandMore,null)
        }
        if(options.size<=6) {
            ShortOriginMenu(expanded=open,onDismissRequest={open=false}) {
                options.forEach { (id,label) ->
                    DropdownMenuItem(text={ Text(label) },onClick={ choose(id) },
                        trailingIcon={ if(id==current) Icon(Icons.Rounded.Check,"Sélection actuelle") })
                }
            }
        } else if(open) {
            ModalBottomSheet(onDismissRequest={open=false},sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
                var query by remember { mutableStateOf("") }
                val matches=options.entries.filter { it.value.matchesNaxaQuery(query) }
                Column(Modifier.fillMaxWidth().imePadding().padding(horizontal=20.dp),
                    verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    LocalSearch("Filtrer les choix",query) { query=it }
                    if(matches.isEmpty()) Text("Aucun choix ne correspond.",Modifier.semantics { liveRegion=LiveRegionMode.Polite },color=NaxaMuted)
                    LazyColumn(Modifier.weight(1f,fill=false),contentPadding=PaddingValues(bottom=20.dp)) {
                        items(matches,key={it.key}) { entry ->
                            NavigationDrawerItem(label={Text(entry.value)},selected=entry.key==current,
                                onClick={choose(entry.key)},badge={if(entry.key==current) Icon(Icons.Rounded.Check,null)})
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DetailFields(fields: List<Pair<String,String>>) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if(maxWidth >= 580.dp && LocalDensity.current.fontScale <= 1.3f) 2 else 1
        Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
            fields.chunked(columns).forEach { group ->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                    group.forEach { (name,value) ->
                        val money=value.endsWith(" FCFA")
                        Column(Modifier.weight(1f).semantics(mergeDescendants=true){},
                            verticalArrangement=Arrangement.spacedBy(4.dp)) {
                            Text(name,style=MaterialTheme.typography.labelLarge,color=NaxaMuted)
                            Text(value.ifBlank { "Non renseigné" },style=if(money) MaterialTheme.typography.headlineSmall
                                else MaterialTheme.typography.bodyLarge,color=if(money) NaxaGreen else NaxaInk)
                        }
                    }
                    if(group.size<columns) Spacer(Modifier.weight(1f))
                }
                HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
internal fun TaskFilters(labels: List<String>, selected: String?, choose: (String?) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val counts = labels.groupingBy { it }.eachCount()
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        (listOf<String?>(null)+counts.keys).forEach { key ->
            FilterChip(selected=selected==key, modifier=Modifier.heightIn(min=48.dp),
                onClick={
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    choose(if(key==selected) null else key)
                },
                label={ Text(if(key==null) "Tout · "+labels.size else key+" · "+counts.getValue(key)) })
        }
    }
}

@Composable
internal fun RecoveryNotice(message: String, retry: (() -> Unit)? = null) {
    val colors=MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth().animateContentSize(),color=colors.errorContainer,shape=MaterialTheme.shapes.large) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.ErrorOutline,null)
                Text(message,Modifier.weight(1f).semantics { liveRegion=LiveRegionMode.Polite })
            }
            if(retry!=null) OutlinedButton(onClick=retry,modifier=Modifier.heightIn(min=48.dp)) { Text("Réessayer") }
        }
    }
}

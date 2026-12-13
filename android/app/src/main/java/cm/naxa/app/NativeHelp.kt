package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONArray

@Composable
internal fun NativeHelp(close: () -> Unit) {
    val context = LocalContext.current
    val questions = remember(context) {
        context.resources.openRawResource(R.raw.naxa_faq).bufferedReader().use { JSONArray(it.readText()).marketRecords() }
    }
    var query by rememberSaveable { mutableStateOf("") }
    var topic by rememberSaveable { mutableStateOf("") }
    var expanded by rememberSaveable { mutableStateOf("") }
    val visible = questions.filter {
        (topic.isBlank() || topic == it.getString("topic")) &&
            (it.getString("question")+" "+it.getString("answer")).contains(query.trim(),true)
    }
    androidx.activity.compose.BackHandler(onBack = close)
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = close) { Icon(Icons.AutoMirrored.Rounded.ArrowBack,"Retour") }
            Text("Centre d’aide",style = MaterialTheme.typography.headlineSmall)
        }
        OutlinedTextField(query,{ query = it }, Modifier.fillMaxWidth(),singleLine=true,
            trailingIcon={ if(query.isNotEmpty()) IconButton({query=""}) { Icon(Icons.Rounded.Close,"Effacer") } },
            leadingIcon={ Icon(Icons.Rounded.Search,null) },label={ Text("Rechercher une réponse") })
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("") + questions.map { it.getString("topic") }.distinct()) { category ->
                FilterChip(selected=topic==category,onClick={ topic=category },label={ Text(category.ifBlank { "Tout" }) })
            }
        }
        key(query,topic) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp),contentPadding=PaddingValues(bottom=20.dp)) {
                item { Text("${visible.size} réponse"+if(visible.size>1)"s" else "",style=MaterialTheme.typography.labelLarge,color=NaxaMuted) }
                if (visible.isEmpty()) item {
                    Text("Aucune réponse. Essayez un autre mot.")
                    TextButton({query=""; topic=""; expanded=""}) { Text("Effacer les filtres") }
                }
                items(visible) { entry ->
                    val title = entry.getString("question")
                    val open = expanded == title
                    val rotation by animateFloatAsState(if(open)180f else 0f,label="Réponse")
                    HorizontalDivider()
                    Card(onClick={ expanded = if (open) "" else title },colors=CardDefaults.cardColors(
                        containerColor=if(open)NaxaCard else MaterialTheme.colorScheme.surface)) {
                        Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically) {
                            Text(title,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                            Icon(Icons.Rounded.ExpandMore, if (open) "Réduire" else "Afficher la réponse",Modifier.graphicsLayer { rotationZ=rotation })
                        }
                        androidx.compose.animation.AnimatedVisibility(visible=open) {
                            Text(entry.getString("answer"),Modifier.padding(start=16.dp,end=16.dp,bottom=16.dp))
                        }
                    }
                }
            }
        }
    }
}

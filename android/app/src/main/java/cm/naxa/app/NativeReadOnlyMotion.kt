package cm.naxa.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.*
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp

@Composable
internal fun DirectoryExpandingSearch(value: String, onChange: (String) -> Unit, enabled: Boolean) {
    var open by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    fun collapse() { focusManager.clearFocus(); open = false }
    BackHandler(enabled = open) { collapse() }
    if (!open) {
        OutlinedButton(onClick = { open = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text(value.ifBlank { "Nom, spécialité ou besoin" }, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
    AnimatedVisibility(visible = open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        OutlinedTextField(
            value, onChange, Modifier.fillMaxWidth().focusRequester(focus),
            enabled = enabled && open, label = { Text("Nom, spécialité ou besoin") },
            trailingIcon = {
                TextButton(
                    onClick = { if (value.isNotEmpty()) onChange(""); collapse() },
                    enabled = enabled && open
                ) { Text(if (value.isEmpty()) "Fermer" else "Effacer") }
            }
        )
        LaunchedEffect(open) { if (open) focus.requestFocus() }
    }
}

@Composable
internal fun DirectoryInitialSkeleton() {
    Column(
        Modifier.fillMaxWidth().semantics { stateDescription = "Chargement de l’annuaire" },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        repeat(2) {
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (fraction in listOf(.70f, .46f, .56f)) {
                        Box(Modifier.fillMaxWidth(fraction).height(10.dp)
                            .clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant))
                    }
                }
            }
        }
    }
}

@Composable
internal fun DirectoryMorphButton(submitting: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled && !submitting) {
        AnimatedContent(targetState = submitting, label = "Recherche du professionnel") { pending ->
            if (pending) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                    Text("Recherche…")
                }
            } else Text("Rechercher")
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun DraftCartHoldToConfirm(enabled: Boolean, onConfirmRequest: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val progress by animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = tween(if (pressed && enabled) 500 else 140),
        label = "Appui panier"
    )
    Box(
        Modifier.heightIn(min = 48.dp).clip(CircleShape)
            .combinedClickable(
                interactionSource = interaction, indication = null,
                enabled = enabled, role = Role.Button, onClickLabel = "Ouvrir la confirmation",
                onLongClickLabel = "Ouvrir la confirmation", onClick = onConfirmRequest,
                onLongClick = onConfirmRequest
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        BoxWithConstraints(Modifier.matchParentSize()) {
            Box(Modifier.fillMaxHeight().width(maxWidth * progress)
                .background(MaterialTheme.colorScheme.errorContainer))
        }
        Text("Vider", Modifier.padding(horizontal = 12.dp), color = MaterialTheme.colorScheme.error)
    }
}

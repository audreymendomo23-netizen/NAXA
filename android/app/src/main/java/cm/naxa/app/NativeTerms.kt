package cm.naxa.app

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp

internal const val NATIVE_TERMS_ASSET = "conditions-utilisation.txt"
internal const val NATIVE_TERMS_TITLE = "Conditions Générales d'Utilisations"
internal const val NATIVE_TERMS_NOTICE = "En continuant, j'accepte les "
internal const val NATIVE_TERMS_VERSION = "1.0-android-presentation-20261214"

// Local trace of a voluntary entry action, never an age claim or an authorization.
// Account creation and activation continue to persist their own server consent.
internal fun recordNativeTermsContinuation(context: Context) {
    context.getSharedPreferences("naxa_terms_continuation", Context.MODE_PRIVATE).edit()
        .putString("version", NATIVE_TERMS_VERSION)
        .putLong("continued_at", System.currentTimeMillis()).apply()
}

@Composable
internal fun NativeTermsNotice(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onSurface
    val link = buildAnnotatedString {
        append(NATIVE_TERMS_NOTICE)
        withLink(LinkAnnotation.Clickable("naxa_cgu",
            styles = TextLinkStyles(style = SpanStyle(color = color, textDecoration = TextDecoration.Underline)),
            linkInteractionListener = { onOpen() })) {
            append(NATIVE_TERMS_TITLE)
        }
        append(".")
    }
    Text(link, modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NativeTermsSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val copy = remember(context) {
        runCatching { context.assets.open(NATIVE_TERMS_ASSET).bufferedReader().use { it.readText() } }
            .getOrNull()
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface, dragHandle = null) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.90f)) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(NATIVE_TERMS_TITLE, Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Fermer les conditions d’utilisation") }
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (copy == null) {
                    Text("Document indisponible. Réessayez après avoir rouvert l’application.")
                } else {
                    val paragraphs = copy.trim().split(Regex("\\n\\s*\\n"))
                    paragraphs.drop(1).forEach { paragraph ->
                        val value = paragraph.trim()
                        if (Regex("^\\d+\\.\\s+.+$").matches(value))
                            Text(value, Modifier.semantics { heading() },
                                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        else Text(value, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

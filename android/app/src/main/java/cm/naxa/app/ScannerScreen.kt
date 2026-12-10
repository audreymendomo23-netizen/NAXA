package cm.naxa.app

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File

@Composable
internal fun NativeScannerScreen(onSearchCatalog: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { ScannerRepository() }
    var pendingCameraName by rememberSaveable { mutableStateOf<String?>(null) }
    val cameraFolder = remember(context) { File(context.cacheDir, "scanner") }
    fun pendingPhoto(): File? = pendingCameraName
        ?.takeIf { it.startsWith("naxa-scan-") && it.endsWith(".jpg") && it == File(it).name }
        ?.let { File(cameraFolder, it) }
    fun photoUri(photo: File) = FileProvider.getUriForFile(
        context, context.packageName + ".fileprovider", photo
    )
    fun clearCameraPhoto() {
        pendingPhoto()?.delete()
        pendingCameraName = null
    }
    var scanning by remember { mutableStateOf(false) }
    var extractedText by remember { mutableStateOf("") }
    var medicineQuery by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var pageSummary by remember { mutableStateOf<String?>(null) }

    fun analyze(uri: Uri, knownPdf: Boolean = false) {
        scanning = true
        message = null
        extractedText = ""
        medicineQuery = ""
        pageSummary = null
        scope.launch {
            try {
                val result = repository.scan(context, uri, knownPdf)
                extractedText = result.text
                pageSummary = if (result.pagesProcessed > 1) {
                    "${result.pagesProcessed} pages analysées localement."
                } else {
                    "Document analysé localement."
                }
                if (result.pageLimitReached) {
                    message = "Le PDF contient plus de 10 pages. Seules les 10 premières ont été analysées."
                } else if (result.text.isBlank()) {
                    message = "Aucun texte lisible détecté. Reprenez la photo avec davantage de lumière et une mise au point nette."
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                message = error.message ?: "Lecture impossible. Essayez une image ou un PDF plus net."
            } finally {
                if (uri == pendingPhoto()?.let(::photoUri)) clearCameraPhoto()
                scanning = false
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { saved ->
        val uri = pendingPhoto()?.let(::photoUri)
        if (saved && uri != null) {
            analyze(uri)
        } else {
            clearCameraPhoto()
            message = "La prise de photo a été annulée."
        }
    }

    val documentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) analyze(uri)
    }

    val capture = rememberPrescriptionCapture(onResult = { analyze(it, knownPdf = true) }, onError = { message = it })
    Column(Modifier.fillMaxWidth()) {
        Text("Scanner une ordonnance", style = MaterialTheme.typography.headlineSmall, color = NaxaInk)
        Spacer(Modifier.height(6.dp))
        Text(
            "Photographiez le document ou choisissez une image / un PDF. Le texte est reconnu sur le téléphone.",
            color = NaxaMuted, fontSize = 13.sp
        )
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = capture, enabled = !scanning,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Numériser l’ordonnance") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                enabled = !scanning,
                modifier = Modifier.weight(1f),
                onClick = {
                    try {
                        clearCameraPhoto()
                        if (!cameraFolder.exists() && !cameraFolder.mkdirs()) {
                            throw IllegalStateException("Impossible de préparer la caméra.")
                        }
                        val photo = File.createTempFile("naxa-scan-", ".jpg", cameraFolder)
                        pendingCameraName = photo.name
                        cameraLauncher.launch(photoUri(photo))
                    } catch (error: Exception) {
                        clearCameraPhoto()
                        message = error.message ?: "Impossible d'ouvrir la caméra."
                    }
                }
            ) {
                Text("Prendre une photo")
            }
            Button(
                enabled = !scanning,
                modifier = Modifier.weight(1f),
                onClick = { documentLauncher.launch(arrayOf("image/*", "application/pdf")) }
            ) {
                Text("Galerie / PDF")
            }
        }

        if (scanning) {
            Spacer(Modifier.height(16.dp))
            NaxaLoadingRows(Modifier.fillMaxWidth(), label = "Lecture de l’ordonnance")
        }

        if (message != null) {
            Spacer(Modifier.height(12.dp))
            Text(message!!, color = if (extractedText.isNotBlank()) NaxaOnAmber else MaterialTheme.colorScheme.error, fontSize = 13.sp)
        }

        if (pageSummary != null) {
            Spacer(Modifier.height(10.dp))
            Text(pageSummary!!, color = NaxaGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }

        if (extractedText.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Card(colors = CardDefaults.cardColors(containerColor = NaxaCard)) {
                Column(Modifier.padding(14.dp)) {
                    Text("Texte reconnu — conservé sur le téléphone", fontWeight = FontWeight.Bold, color = NaxaInk)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = extractedText,
                        onValueChange = { extractedText = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 5,
                        maxLines = 10
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Saisissez uniquement le nom du médicament à rechercher. Ne transmettez pas le texte personnel de l'ordonnance.",
                        color = NaxaMuted, fontSize = 11.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = medicineQuery,
                        onValueChange = { medicineQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Nom du médicament ou substance") },
                        singleLine = true
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        enabled = !scanning && medicineQuery.trim().length >= 2,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onSearchCatalog(medicineQuery.trim().take(100)) }
                    ) {
                        Text("Rechercher ce médicament")
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            "Confidentialité : le document original et le texte OCR ne sont pas envoyés automatiquement. Seul le nom que vous saisissez dans le champ de recherche est transmis au catalogue.",
            color = NaxaMuted, fontSize = 11.sp
        )
    }
}

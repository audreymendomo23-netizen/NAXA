package cm.naxa.app

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult

@Composable
internal fun rememberPrescriptionCapture(
    onResult: (Uri) -> Unit,
    onError: (String) -> Unit
): () -> Unit {
    val context = LocalContext.current
    val activity = context.findActivity()
    val currentError by rememberUpdatedState(onError)
    val currentResult by rememberUpdatedState(onResult)
    val haptic = LocalHapticFeedback.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val pdf = GmsDocumentScanningResult.fromActivityResultIntent(result.data)?.pdf
            if (pdf != null) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                currentResult(pdf.uri)
            } else {
                currentError("Aucun document n’a été capturé.")
            }
        }
    }
    val scanner = remember(context) {
        GmsDocumentScanning.getClient(
            GmsDocumentScannerOptions.Builder()
                .setGalleryImportAllowed(true)
                .setPageLimit(10)
                .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
                .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                .build()
        )
    }
    var opening by remember { mutableStateOf(false) }
    return {
        if (!opening) {
            if (activity == null) {
                currentError("Caméra de numérisation indisponible. Choisissez une photo ou un PDF.")
            } else {
                opening = true
                scanner.getStartScanIntent(activity)
                    .addOnSuccessListener(activity) { intent ->
                        opening = false
                        launcher.launch(IntentSenderRequest.Builder(intent).build())
                    }
                    .addOnFailureListener(activity) {
                        opening = false
                        currentError("Numérisation indisponible. Prenez une photo ou choisissez un PDF.")
                    }
            }
        }
    }
}

@Composable
internal fun CounterBarcodeCapture(label: String = "Comptoir Express · Scanner une boîte", onCode: (String) -> Unit = {}) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val haptic = LocalHapticFeedback.current
    var scannedCode by remember { mutableStateOf<String?>(null) }
    var failure by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scanner = remember(context) {
        GmsBarcodeScanning.getClient(
            context,
            GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_DATA_MATRIX, Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8)
                .enableAutoZoom()
                .build()
        )
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            enabled = activity != null && !busy,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary
            ),
            onClick = {
                if (activity != null) {
                    busy = true
                    failure = false
                    scannedCode = null
                    scanner.startScan()
                        .addOnSuccessListener(activity) { barcode ->
                            scannedCode = barcode.rawValue
                            failure = scannedCode.isNullOrBlank()
                            if (!failure) scannedCode?.let(onCode)
                            if (!failure) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            busy = false
                        }
                        .addOnFailureListener(activity) { busy = false; failure = true }
                        .addOnCanceledListener(activity) { busy = false }
                }
            }
        ) {
            Icon(Icons.Rounded.QrCodeScanner, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(label)
        }
        scannedCode?.takeIf { it.isNotBlank() }?.let { code ->
            Surface(color = NaxaCard, shape = MaterialTheme.shapes.medium) {
                Text("Code lu · ${code.replace('\u001D', ' ').take(200)}",
                    modifier = Modifier.fillMaxWidth().padding(14.dp))
            }
        }
        if (failure) Text("Code illisible ou scanner indisponible. Réessayez.", color = MaterialTheme.colorScheme.error)
    }
}

private fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

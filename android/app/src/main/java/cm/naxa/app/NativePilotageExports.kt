package cm.naxa.app

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

internal fun pilotCsv(role: String, period: Int, metrics: List<PilotMetric>): String = buildString {
    append("\uFEFFPoste;Jours;Indicateur;Valeur\r\n")
    metrics.forEach {
        append(role).append(';').append(period).append(';').append(it.title).append(';')
            .append(it.value?.toString()?.replace('.', ',').orEmpty()).append("\r\n")
    }
}

@Composable
internal fun PilotageExports(role: String, period: Int, metrics: List<PilotMetric>) {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    val date = remember { LocalDate.now().toString() }
    Row {
        listOf("csv", "pdf").forEach { format ->
            val launcher = rememberLauncherForActivityResult(CreateDocument(if (format == "csv") "text/csv" else "application/pdf")) { uri ->
                if (uri != null) scope.launch {
                    message = "Enregistrement…"
                    try {
                        withContext(Dispatchers.IO) {
                            requireNotNull(resolver.openOutputStream(uri, "wt")).use { out ->
                                if (format == "csv") out.write(pilotCsv(role, period, metrics).toByteArray())
                                else {
                                    val document = PdfDocument()
                                    try {
                                    val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
                                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 16f }
                                    page.canvas.drawText("NAXA+  ·  $role  ·  $period jours  ·  $date", 32f, 44f, paint)
                                    paint.textSize = 12f
                                    metrics.forEachIndexed { index, metric ->
                                        val y = 86f + 26f * index
                                        paint.textAlign = Paint.Align.LEFT
                                        page.canvas.drawText(metric.title, 32f, y, paint)
                                        paint.textAlign = Paint.Align.RIGHT
                                        page.canvas.drawText(metric.display(), 560f, y, paint)
                                    }
                                    document.finishPage(page)
                                    document.writeTo(out)
                                    } finally { document.close() }
                                }
                            }
                        }
                        message = "Indicateurs enregistrés."
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { message = "Enregistrement impossible." }
                }
            }
            OutlinedButton({ launcher.launch("NAXA-$role-${period}j-$date.$format") }) { Text("Exporter " + format.uppercase()) }
        }
    }
    if (message.isNotEmpty()) Text(message)
}

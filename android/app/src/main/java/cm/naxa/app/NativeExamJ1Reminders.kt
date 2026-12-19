package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun NativeExamJ1Reminders(ops: NativeOperations) {
    val scope=rememberCoroutineScope()
    var audit by remember(ops) { mutableStateOf<String?>(null) }
    var count by remember(ops) { mutableIntStateOf(0) }
    var pending by remember(ops) { mutableStateOf(false) }
    var status by remember(ops) { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("Rappels J‑1",style=MaterialTheme.typography.titleMedium)
        Text("Repère les rendez-vous des prochaines 24 heures. Aucun rappel n’est créé avant confirmation.")
        OutlinedButton(enabled=!pending&&audit==null,onClick={
            if(!pending&&audit==null) {
                pending=true
                status=""
                scope.launch {
                    try {
                        val response=ops.examJ1Reminders()
                        val id=response.getString("audit_id")
                        check(response.getString("status")=="prepared" && isNaxaUuid(id))
                        count=response.getInt("eligible")
                        audit=id
                    } catch(e:CancellationException) { throw e }
                    catch(_:Exception) { status="Préparation indisponible. Vérifiez votre accès au centre." }
                    finally { pending=false }
                }
            }
        }) { Text(if(pending) "Veuillez patienter…" else "Préparer les rappels J‑1") }
        if(status.isNotEmpty()) Text(status,Modifier.semantics { liveRegion=LiveRegionMode.Polite })
    }
    audit?.let { id ->
        AlertDialog(
            onDismissRequest={ if(!pending) audit=null },
            title={ Text("Confirmer la création des rappels") },
            text={ Text("$count rendez-vous repérés. Les rendez-vous et les droits sont revérifiés avant la création des rappels.") },
            dismissButton={ TextButton(enabled=!pending,onClick={ audit=null }) { Text("Annuler") } },
            confirmButton={ Button(enabled=!pending,onClick={
                if(!pending) {
                    pending=true
                    scope.launch {
                        try {
                            val response=ops.examJ1Reminders(id)
                            check(response.getString("status")=="executed")
                            status=response.getInt("created").toString()+" rappel(s) créé(s) dans l’espace Client."
                        } catch(e:CancellationException) { throw e }
                        catch(_:Exception) { status="Confirmation non enregistrée. Vérifiez votre accès au centre." }
                        finally { pending=false; audit=null }
                    }
                }
            }) { Text("Confirmer") } })
    }
}

package cm.naxa.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.InputStream
import java.security.MessageDigest

internal const val NAXA_DSF_PORTAL="https://teledeclaration-dgi.cm/?d=DSF"

internal fun dsfReceiptDigest(input:InputStream):String {
    val digest=MessageDigest.getInstance("SHA-256")
    val chunk=ByteArray(8192)
    val magic="%PDF-".toByteArray(Charsets.US_ASCII)
    var total=0
    while(true){
        val count=input.read(chunk)
        if(count<0)break
        require(count>0 && total+count<=12*1024*1024)
        for(i in 0 until minOf(count,(magic.size-total).coerceAtLeast(0))){
            require(chunk[i]==magic[total+i])
        }
        total+=count
        digest.update(chunk,0,count)
    }
    require(total>magic.size)
    return digest.digest().joinToString(""){"%02x".format(it)}
}

@Composable
internal fun NaxaDsfPortal(
    year:Int, regime:String, workbook:String, writable:Boolean, parentBusy:Boolean,
    fetch:suspend (JSONObject?)->JSONObject
){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var expanded by remember{mutableStateOf(false)}
    var busy by remember{mutableStateOf(false)}
    var evidence by remember{mutableStateOf<JSONObject?>(null)}
    var candidate by remember{mutableStateOf<String?>(null)}
    var notice by remember{mutableStateOf("")}
    val available=!busy&&!parentBusy
    fun sync(payload:JSONObject?){
        busy=true
        notice=""
        scope.launch{
            try{
                val data=fetch(payload)
                require(!data.getBoolean("official")&&!data.getBoolean("submitted"))
                evidence=data
                if(payload!=null)notice="Empreinte enregistrée. Conservez le PDF original."
            }catch(e:CancellationException){throw e}
            catch(_:Exception){evidence=null;notice="Suivi indisponible ou modifié. Actualisez avant de reprendre."}
            finally{busy=false}
        }
    }
    val choose=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null&&available){
            busy=true
            notice=""
            scope.launch{
                try{
                    val hash=withContext(Dispatchers.IO){
                        requireNotNull(context.contentResolver.openInputStream(uri)).use{dsfReceiptDigest(it)}
                    }
                    when{
                        hash==evidence?.optString("receiptSha256")->notice="Ce fichier correspond à l’empreinte enregistrée. Authenticité non vérifiée."
                        writable->candidate=hash
                        else->notice="Le fichier diffère de l’empreinte enregistrée."
                    }
                }catch(e:CancellationException){throw e}
                catch(_:Exception){notice="Sélectionnez un PDF lisible de 12 Mo maximum."}
                finally{busy=false}
            }
        }
    }
    OutlinedButton(enabled=available,onClick={
        expanded=!expanded
        if(expanded)sync(null)
    }){Text(if(expanded)"Fermer le suivi" else "Dépôt sur le portail DGI et suivi")}
    if(expanded){
        OutlinedCard(Modifier.fillMaxWidth()){
            Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("DSF · $regime · $year",style=MaterialTheme.typography.titleMedium)
                Text("Classeur relu · "+workbook.take(16)+"…")
                Text("1. Récupérez le classeur relu. Vérifiez l’officine, l’exercice et le modèle accepté sur le portail.")
                Text("2. Consultez les dépôts existants avant tout envoi. En cas de coupure, vérifiez le statut sur le portail avant de recommencer.")
                Button(enabled=available,onClick={
                    runCatching{context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(NAXA_DSF_PORTAL)))}
                        .onFailure{notice="Navigateur indisponible. Ouvrez www.impots.cm puis DSF."}
                }){Text("Consulter mes déclarations DGI")}
                Text("3. Après le dépôt sur le portail, conservez l’accusé de réception. Seule son empreinte est enregistrée dans NAXA+ après confirmation.")
                if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
                val saved=evidence
                if(saved!=null){
                    if(saved.getInt("revision")>0){
                        Text("Accusé indiqué par un utilisateur · non authentifié",style=MaterialTheme.typography.titleSmall)
                        Text("Révision "+saved.getInt("revision")+" · "+saved.getString("recordedAt").take(10)+" · SHA-256 "+saved.getString("receiptSha256").take(16)+"…")
                    }else Text("Aucun accusé enregistré ici. Le statut DGI reste inconnu.")
                    if(writable||saved.getInt("revision")>0){
                        OutlinedButton(enabled=available,onClick={choose.launch(arrayOf("application/pdf"))}){
                            Text(if(saved.getInt("revision")>0)"Comparer un PDF" else "Choisir l’accusé PDF")
                        }
                    }
                }
                TextButton(enabled=available,onClick={sync(null)}){Text("Actualiser le suivi")}
                if(notice.isNotBlank())Text(notice)
            }
        }
    }
    candidate?.let{hash->
        AlertDialog(onDismissRequest={candidate=null},
            title={Text("Rattacher cette empreinte ?")},
            text={Text((if((evidence?.optInt("revision")?:0)>0)"PDF différent. Une nouvelle révision sera créée. " else "")+
                "Confirmez que cet accusé concerne cette officine et ce classeur $regime, exercice $year. Le PDF reste sur votre appareil. Cette action ne transmet aucune déclaration.")},
            confirmButton={TextButton(enabled=available&&writable&&evidence!=null,onClick={
                val rev=requireNotNull(evidence).getInt("revision")
                candidate=null
                sync(JSONObject().put("revision",rev).put("workbookSha256",workbook).put("receiptSha256",hash).put("confirmed",true))
            }){Text("Enregistrer l’empreinte")}},
            dismissButton={TextButton(onClick={candidate=null}){Text("Annuler")}})
    }
}

/** Deterministic guidance only. No client data is sent to a model. */
internal fun dsfNextReviewStep(
    reviewed:Boolean, formulaChanges:Int, errors:Int, arithmetic:Int, statements:Int, links:Int,
    pending:Int, unsupported:Int
):String=when{
    reviewed->"Consultez les dépôts existants et l’accusé de réception avant toute nouvelle action."
    listOf(formulaChanges,errors,arithmetic,statements,links,pending,unsupported).any{it<0}->
        "Contrôles incomplets. Réimportez le classeur avec le modèle correspondant."
    formulaChanges>0->"Repartez du modèle d’origine. Comparez les $formulaChanges formules modifiées avant de recopier les saisies."
    errors>0->"Corrigez d’abord les $errors erreurs Excel indiquées, recalculez puis réimportez."
    arithmetic>0->"Recalculez le classeur et examinez les $arithmetic résultats incohérents dans le détail des calculs."
    statements>0->"Rapprochez le bilan et le résultat pour chaque exercice signalé."
    links>0->"Vérifiez les deux cellules de chaque lien en écart entre état et annexe."
    pending>0||unsupported>0->"Vérifiez les données manquantes et les formules non contrôlées dans Excel. Une cellule vide ne vaut pas zéro."
    else->"Contrôlez les justificatifs et les montants des annexes avant la relecture locale."
}

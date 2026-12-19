package cm.naxa.app

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

internal object ExamProfessionalActions {
    val roles = linkedMapOf("accueil" to "Accueil","caissier" to "Caissier","comptable" to "Comptable",
        "technicien_laboratoire" to "Technicien de laboratoire","biologiste" to "Biologiste",
        "manipulateur_imagerie" to "Manipulateur d’imagerie","radiologue" to "Radiologue",
        "responsable_qualite" to "Responsable qualité","responsable_securite" to "Responsable sécurité")
    val incidentStates = linkedMapOf("EN_ANALYSE" to "En analyse","CONFINEMENT" to "Confinement",
        "CORRECTION" to "Correction","SURVEILLANCE" to "Surveillance","CLOTURE" to "Clôture")
    val mime = arrayOf("application/pdf","image/jpeg","image/png")
    const val maxBytes = 10*1024*1024
    fun allows(role:String, action:String) = when(action) {
        "assign-staff","revoke-staff" -> role=="directeur"
        "transition-incident" -> role in setOf("directeur","responsable_qualite","responsable_securite")
        "post-accounting" -> role in setOf("directeur","comptable")
        "upload-result-file" -> ExamCenterResultPolicy.canDraft(role)
        else -> false
    }
}

internal suspend fun NativeOperations.examProfessionalAction(
    action:String, fields:Map<String,String>, attachment:Pair<ContentResolver,Uri>?=null
) = withContext(Dispatchers.IO) {
    require(profile.activeWorkspace=="medical_exams" && ExamProfessionalActions.allows(profile.effectiveRole,action))
    val center=scopeId()
    require("center_id" !in fields && "action" !in fields)
    val body=MultipartBody.Builder().setType(MultipartBody.FORM).addFormDataPart("center_id",center).addFormDataPart("action",action)
    fields.forEach { (key,value) -> body.addFormDataPart(key,value) }
    if(attachment!=null) {
        require(action=="upload-result-file")
        val (resolver,uri)=attachment
        val mime=resolver.getType(uri);require(mime!=null && mime in ExamProfessionalActions.mime)
        val bytes=resolver.openInputStream(uri)?.use { input ->
            val result=java.io.ByteArrayOutputStream()
            val buffer=ByteArray(8192)
            while(true){ val n=input.read(buffer);if(n<0)break;require(n<=ExamProfessionalActions.maxBytes-result.size());result.write(buffer,0,n) }
            result.toByteArray()
        } ?: error("Pièce illisible")
        require(bytes.isNotEmpty())
        val name=resolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use {
            if(it.moveToFirst())it.getString(0) else null
        }.orEmpty().take(180).ifBlank{"piece"}
        body.addFormDataPart("file",name,bytes.toRequestBody(mime.toMediaType()))
    }
    val response=JSONObject(execute(Request.Builder().url(BuildConfig.NAXA_BASE_URL.trimEnd('/')+"/api/examens/professional-action").post(body.build())))
    check(response.optBoolean("ok") && response.optString("center_id")==center)
}

@Composable
internal fun ExamStaffAssignmentEditor(ops:NativeOperations,busy:Boolean,save:(suspend ()->Unit)->Unit) {
    if(!ExamProfessionalActions.allows(ops.profile.effectiveRole,"assign-staff"))return
    var identifier by remember(ops){mutableStateOf("")}
    var selected by remember(ops){mutableStateOf("accueil")}
    ExamProfessionalChoice("Poste",ExamProfessionalActions.roles,selected,!busy){selected=it}
    OutlinedTextField(identifier,{identifier=it.take(254)},Modifier.fillMaxWidth(),enabled=!busy,label={Text("Identifiant ou e-mail du compte existant")},singleLine=true)
    Button(onClick={save { ops.examProfessionalAction("assign-staff",mapOf("identifier" to identifier.trim(),"role_key" to selected));identifier="" }},
        enabled=!busy&&identifier.isNotBlank()){Text("Affecter le compte")}
}

@Composable
private fun ExamProfessionalChoice(label:String,entries:Map<String,String>,value:String,enabled:Boolean,change:(String)->Unit) {
    var open by remember{mutableStateOf(false)}
    Box {
        OutlinedButton({open=true},enabled=enabled){Text(label+" : "+entries.getValue(value))}
        DropdownMenu(open,{open=false}){
            entries.forEach { (key,title) -> DropdownMenuItem(text={Text(title)},onClick={open=false;change(key)}) }
        }
    }
}

@Composable
internal fun ExamCenterRecordAction(ops:NativeOperations,source:Register,row:JSONObject,busy:Boolean,save:(suspend ()->Unit)->Unit) {
    val id=row.optString("id");if(!isNaxaUuid(id))return
    val action=when(source){
        Register.INCIDENT -> "transition-incident"
        Register.STAFF -> if(row.optBoolean("is_active"))"revoke-staff" else return
        Register.FINANCE -> if(row.optString("status")=="draft")"post-accounting" else return
        else -> return
    }
    if(!ExamProfessionalActions.allows(ops.profile.effectiveRole,action))return
    var stage by remember(id){mutableStateOf("EN_ANALYSE")}
    var resolution by remember(id){mutableStateOf("")}
    var confirm by remember(id){mutableStateOf(false)}
    val label=when(action){"transition-incident"->"Mettre à jour l’incident";"revoke-staff"->"Retirer l’affectation";else->"Comptabiliser"}
    if(action=="transition-incident") {
        ExamProfessionalChoice("État",ExamProfessionalActions.incidentStates,stage,!busy){stage=it}
        OutlinedTextField(resolution,{resolution=it.take(2000)},Modifier.fillMaxWidth(),enabled=!busy,label={Text("Résolution facultative")})
    }
    OutlinedButton({confirm=true},enabled=!busy){Text(label)}
    if(confirm)AlertDialog(
        onDismissRequest={confirm=false},title={Text(label+" ?")},
        confirmButton={Button({confirm=false;save {
            val args=when(action) {
                "transition-incident" -> mapOf("incident_id" to id,"state" to stage,"resolution_summary" to resolution)
                "revoke-staff" -> mapOf("assignment_id" to id)
                else -> mapOf("entry_id" to id)
            };ops.examProfessionalAction(action,args)
        }},enabled=!busy){Text("Confirmer")}},
        dismissButton={TextButton({confirm=false}){Text("Annuler")}}
    )
}

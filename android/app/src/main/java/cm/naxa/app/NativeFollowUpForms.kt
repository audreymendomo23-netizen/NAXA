package cm.naxa.app
import androidx.compose.ui.unit.dp

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

internal typealias FollowAction = (suspend () -> String) -> Unit

@Composable
internal fun FollowChoice(options: Map<String,String>, selected: String, choose: (String)->Unit) {
    OptionPicker(options,selected,choose)
}

private val professions=mapOf("medecin" to "Médecin","pharmacien" to "Pharmacien","infirmier" to "Infirmier",
    "sage_femme" to "Sage-femme","chirurgien_dentiste" to "Chirurgien-dentiste","kinesitherapeute" to "Kinésithérapeute",
    "technicien_laboratoire" to "Technicien de laboratoire","autre_sante" to "Autre professionnel de santé")

internal fun credentialOwned(uid: String, path: String): Boolean =
    isNaxaUuid(uid) && path.startsWith("$uid/") &&
        path.substringAfter('/').matches(Regex("[a-zA-Z0-9_-][a-zA-Z0-9._-]{1,159}"))

@Composable
internal fun FollowApplication(ops: NativeOperations, existing: JSONObject?, submit: FollowAction) {
    val resolver=LocalContext.current.contentResolver
    val uid=ops.profile.userId
    val types=arrayOf("application/pdf","image/jpeg","image/png")
    val old=existing?.valueOfField("credential_storage_path").orEmpty()
    val expired=existing?.followExpired("verification_expires_at")==true || existing?.optString("verification_status")=="expired"
    var role by remember { mutableStateOf(existing?.optString("professional_role") ?: "medecin") }
    var file by remember { mutableStateOf<Uri?>(null) }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { file=it }
    val fields=remember { mutableStateMapOf<String,String>() }
    fun value(k: String)=fields[k] ?: existing?.valueOfField(k).orEmpty()
    var date by remember { mutableStateOf(value("verification_expires_at").take(10)) }
    Text("Demande d’agrément",style=MaterialTheme.typography.headlineSmall)
    Text("Cet agrément médical ne donne aucun droit de publication indépendante.")
    if (existing!=null) Text(when {
        expired -> "Agrément expiré. Joignez un justificatif renouvelé."
        existing.optString("verification_status")=="rejected" -> "Demande rejetée"
        else -> "En attente de vérification"
    })
    var second by remember { mutableStateOf(false) }
    val expiry=runCatching { LocalDate.parse(date).atTime(23,59,59).atZone(ZoneId.systemDefault()).toInstant() }.getOrNull()
    val valid=date.isEmpty() || expiry?.isAfter(Instant.now())==true
    val ready=role in professions && value("display_name").trim().length>=2 && value("registration_number").trim().length>=3 &&
        value("issuing_authority").trim().length>=2
    Text(if(second) "2 sur 2 · Justificatif" else "1 sur 2 · Identité professionnelle",style=MaterialTheme.typography.titleMedium)
    LinearProgressIndicator(progress={if(second) 1f else .5f},modifier=Modifier.fillMaxWidth())
    if(!second) {
        FollowChoice(professions,role) { role=it }
        mapOf("display_name" to "Nom professionnel","registration_number" to "Numéro d’inscription",
            "issuing_authority" to "Autorité émettrice","specialty" to "Spécialité (facultatif)").forEach { (k,label) ->
            OutlinedTextField(value(k),{ fields[k]=it.take(if(k=="registration_number")120 else 160) },
                Modifier.fillMaxWidth(),label={ Text(label) })
        }
        if(!ready) Text(when {
            role !in professions -> "Choisissez votre profession."
            value("display_name").trim().length<2 -> "Nom professionnel attendu (2 caractères minimum)."
            value("registration_number").trim().length<3 -> "Numéro d’inscription attendu (3 caractères minimum)."
            else -> "Précisez l’autorité émettrice (2 caractères minimum)."
        },style=MaterialTheme.typography.bodySmall,color=NaxaMuted)
        Button({ second=true },enabled=ready,modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)) { Text("Continuer") }
        return
    }
    TextButton({second=false}) { Text("Modifier les informations") }
    Text(value("display_name")+" · "+professions[role].orEmpty(),style=MaterialTheme.typography.titleMedium)
    Text(value("registration_number")+" · "+value("issuing_authority"),color=NaxaMuted)
    OutlinedTextField(date,{date=it.take(10)},Modifier.fillMaxWidth(),label={Text("Expiration éventuelle (AAAA-MM-JJ)")})
    if (!valid) Text("Indiquez une date valide, non échue.")
    OutlinedButton({ picker.launch(types) }) {
        Text(if (file!=null) "Remplacer le document sélectionné" else "Joindre un justificatif privé")
    }
    Text("PDF, JPEG ou PNG • 10 Mo maximum")
    if (!expired && credentialOwned(uid,old) && file==null) Text("Le justificatif précédent sera conservé.")
    Button(enabled=valid && ready && (file!=null || (!expired && credentialOwned(uid,old))), onClick={
        val uri=file
        val args=JSONObject().put("user_id",uid).put("professional_role",role)
            .put("display_name",value("display_name").trim()).put("registration_number",value("registration_number").trim())
            .put("issuing_authority",value("issuing_authority").trim()).put("specialty",value("specialty").trim().ifEmpty { null } ?: JSONObject.NULL)
            .put("verification_expires_at",expiry?.toString() ?: JSONObject.NULL)
            .put("verification_status","pending").put("verified",false).put("verified_at",JSONObject.NULL).put("verified_by",JSONObject.NULL)
        submit {
            val current=ops.followAccess()
            check(!current.verified && current.application?.valueOfField("credential_storage_path").orEmpty()==old)
            val base=BuildConfig.SUPABASE_URL.trimEnd('/')
            val storage="$base/storage/v1/object/suivi-accreditations/"
            val path=if (uri==null) old else withContext(Dispatchers.IO) {
                require(uri.scheme=="content")
                val proof=NativePatientCreditRepository(ops.auth).readProof(resolver,uri)
                require(proof.mime in types)
                val key="$uid/"+UUID.randomUUID()+"."+NativeCreditPolicy.extension(proof.mime)
                ops.execute(Request.Builder().url(storage+key).header("x-upsert","false").post(proof.bytes.toRequestBody(proof.mime.toMediaType())))
                key
            }
            require(credentialOwned(uid,path))
            val request=Request.Builder().url("$base/rest/v1/suivi_professionals?on_conflict=user_id&select=user_id,credential_storage_path,verification_status,verified")
                .header("Prefer","resolution=merge-duplicates,return=representation")
                .post(args.put("credential_storage_path",path).toString().toRequestBody("application/json".toMediaType()))
            val result=try {
                JSONArray(ops.execute(request)).marketRecords().single()
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) {
                // After a lost response, only remove a new upload if the row still points elsewhere.
                val saved=ops.followAccess().application
                if (saved?.valueOfField("credential_storage_path")!=path) {
                    if (path!=old) ops.execute(Request.Builder().url(storage+path).delete())
                    throw e
                }
                requireNotNull(saved)
            }
            check(result.getString("user_id")==uid && result.getString("credential_storage_path")==path &&
                result.getString("verification_status")=="pending" && result.opt("verified")==false)
            if (old!=path && credentialOwned(uid,old)) {
                ops.execute(Request.Builder().url(storage+old).delete())
            }
            "Demande transmise à NAXA pour vérification."
        }
    }) { Text("Soumettre à la vérification") }
}

private data class Agreement(val id: String,val name: String,val status: String,val template: JSONObject?)

private suspend fun NativeOperations.agreements(): List<Agreement> {
    val uid=profile.userId
    val kind="professionnel_domicile"
    val members=lookup("partner_members","user_id,partner_id,member_role,partners!inner(id,name,status,partner_type)",
        "user_id" to "eq.$uid","member_role" to "eq.owner","partners.status" to "eq.active","partners.partner_type" to "eq.$kind")
    if (members.isEmpty()) return emptyList()
    val template=lookup("partner_independent_agreement_templates","id,version,title,body,sha256",
        "partner_type" to "eq.$kind","status" to "eq.published","order" to "published_at.desc","limit" to "1").singleOrNull()
    return members.map {
        val id=it.getString("partner_id")
        val partner=it.getJSONObject("partners")
        check(isNaxaUuid(id) && it.getString("user_id")==uid && it.getString("member_role")=="owner" &&
            partner.getString("id")==id && partner.getString("status")=="active" && partner.getString("partner_type")==kind)
        val statuses=lookup("partner_independent_agreements","partner_id,status,expires_at",
            "professional_user_id" to "eq.$uid","partner_id" to "eq.$id","status" to "in.(active,pending_review)")
            .filter { row -> row.getString("partner_id")==id && (row.getString("status")!="active" || !row.followExpired("expires_at")) }
        require(statuses.size<=1)
        Agreement(id,partner.getString("name"),statuses.firstOrNull()?.getString("status").orEmpty(),template)
    }
}

@Composable
internal fun FollowAgreement(ops: NativeOperations, submit: FollowAction) {
    var rows by remember { mutableStateOf<List<Agreement>?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(ops) {
        try { rows=ops.agreements() }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { failed=true }
    }
    Text("Convention indépendante",style=MaterialTheme.typography.titleLarge)
    Text("Les disponibilités individuelles exigent une convention active, distincte de votre agrément ou contrat de travail.")
    if (failed) Text("Vérification impossible. Actualisez la page.")
    else if (rows==null) NaxaLoadingRows(Modifier.fillMaxWidth(),"Vérification de la convention")
    else if (rows.isNullOrEmpty()) Text("Aucun Partenaire indépendant actif à votre nom. NAXA doit d’abord valider votre dossier personnel.")
    rows?.forEach { row ->
        val template=row.template
        Text(row.name,style=MaterialTheme.typography.titleMedium)
        when {
            row.status=="active" -> CareNotice("Convention active")
            row.status=="pending_review" -> CareNotice("En attente de validation NAXA")
            template==null || template.valueOfField("body").isBlank() -> Text("Aucun texte officiel publié.")
            else -> {
                var checked by remember(row.id,template) { mutableStateOf(false) }
                Text(template.optString("title")+" • Version "+template.optString("version"))
                Text(template.optString("body"))
                Row {
                    Checkbox(checked,{checked=it})
                    Text("Je suis le titulaire et j’accepte personnellement cette convention indépendante avec NAXA.")
                }
                Button(enabled=checked,onClick={ submit {
                    val fresh=ops.agreements().single { it.id==row.id }
                    require(fresh.status.isEmpty() && listOf("id","version","sha256","body").all {
                        template.getString(it)==fresh.template?.getString(it)
                    })
                    check(isNaxaUuid(ops.send("partner_independent_agreement_accept",JSONObject().put("p_partner_id",row.id)).trim('"')))
                    "Convention acceptée. Validation NAXA requise avant activation."
                } }) { Text("Accepter la convention") }
            }
        }
    }
}

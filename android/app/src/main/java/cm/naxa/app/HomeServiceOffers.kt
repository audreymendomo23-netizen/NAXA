package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

internal data class ServiceDraft(
    val name: String, val category: String, val area: String, val price: String, val description: String
) {
    fun valid() = name.trim().length in 2..180 && category.trim().ifBlank { "Autres" }.length in 2..100 &&
        area.trim().length in 2..180 && description.trim().length <= 2000 &&
        (price.isBlank() || price.trim().toIntOrNull()?.let { it in 0..100000000 } == true)

    fun body(partner: String, actor: String): JSONObject {
        require(valid() && isNaxaUuid(partner) && isNaxaUuid(actor))
        return JSONObject().put("partner_id",partner).put("created_by",actor).put("status","draft")
            .put("name",name.trim()).put("category",category.trim().ifBlank { "Autres" })
            .put("service_area_label",area.trim()).put("description",description.trim().takeIf { it.isNotEmpty() } ?: JSONObject.NULL)
            .put("price_fcfa",price.trim().toIntOrNull() ?: JSONObject.NULL)
    }
}

private suspend fun NativeOperations.servicePartner(): String {
    require(profile.activeWorkspace=="partner" && profile.activePartnerType=="professionnel_domicile")
    val partner=scopeId()
    val membership=lookup("partner_members","member_role,partners!inner(status,partner_type)",
        "partner_id" to "eq.$partner","user_id" to "eq."+profile.userId,
        "partners.status" to "eq.active","partners.partner_type" to "eq.professionnel_domicile").single()
    require(membership.getString("member_role") in setOf("owner","manager","operator"))
    return partner
}

private suspend fun NativeOperations.storeOffer(draft: ServiceDraft) {
    val partner=servicePartner()
    require(lookup("partner_universes","enabled","partner_id" to "eq.$partner",
        "universe_slug" to "eq.prestations").single().opt("enabled")==true)
    val payload=draft.body(partner,profile.userId)
    val url=BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder().addPathSegments("rest/v1/home_service_offers")
        .addQueryParameter("select","id,partner_id,created_by,status").build()
    val response=execute(Request.Builder().url(url).header("Prefer","return=representation")
        .post(payload.toString().toRequestBody("application/json".toMediaType())))
    val row=JSONArray(response).marketRecords().single()
    check(isNaxaUuid(row.getString("id")) && row.getString("partner_id")==partner &&
        row.getString("created_by")==profile.userId && row.getString("status")=="draft")
}

internal fun serviceTransitions(admin: Boolean, partner: Boolean, status: String): Map<String,String> {
    if(status !in setOf("draft","active","archived")) return emptyMap()
    val actions=linkedMapOf("active" to "Publier", "draft" to "Remettre en brouillon", "archived" to "Archiver")
    return actions.filterKeys { it!=status && (admin || (partner && it=="archived")) }
}

private suspend fun NativeOperations.transitionOffer(row: JSONObject, next: String) {
    val id=row.getString("id")
    val status=row.getString("status")
    val admin=NaxaNativeRole.supportsAdminWorkspace(profile.effectiveRole,profile.activeWorkspace)
    val partner=if (admin) null else servicePartner()
    require(isNaxaUuid(id) && next in serviceTransitions(admin,partner!=null,status))
    val fresh=lookup("home_service_offers","id,status,partner_id","id" to "eq.$id").single()
    require(fresh.getString("status")==status)
    if(admin) {
        send("admin_set_home_service_offer_status",JSONObject().put("p_offer_id",id).put("p_status",next))
    } else {
        require(partner!=null && fresh.getString("partner_id")==partner && next=="archived")
        val url=BuildConfig.SUPABASE_URL.toHttpUrl().newBuilder().addPathSegments("rest/v1/home_service_offers")
            .addQueryParameter("id","eq.$id").addQueryParameter("partner_id","eq.$partner")
            .addQueryParameter("status","eq.$status").addQueryParameter("select","id").build()
        val patch=JSONObject().put("status",next).put("updated_at",Instant.now().toString())
        val result=execute(Request.Builder().url(url).header("Prefer","return=representation")
            .patch(patch.toString().toRequestBody("application/json".toMediaType())))
        check(JSONArray(result).marketRecords().single().getString("id")==id)
    }
    val changed=lookup("home_service_offers","status,partner_id","id" to "eq.$id").single()
    check(changed.getString("status")==next && changed.getString("partner_id")==fresh.getString("partner_id"))
}

@Composable
internal fun ServiceOfferActions(ops: NativeOperations, row: JSONObject, busy: Boolean, save: (suspend () -> Unit)->Unit) {
    val p=ops.profile
    val actions=serviceTransitions(NaxaNativeRole.supportsAdminWorkspace(p.effectiveRole,p.activeWorkspace),
        p.activeWorkspace=="partner" && p.activePartnerType=="professionnel_domicile",row.valueOfField("status"))
    var pending by remember(row) { mutableStateOf("") }
    actions.forEach { (target,label) ->
        OutlinedButton({pending=target},enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {
            Text(label,color=if(target=="archived") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
        }
    }
    val target=pending
    if(target in actions) AlertDialog(onDismissRequest={pending=""},title={Text(actions.getValue(target)+" cette prestation ?")},
        text={Text(row.valueOfField("name")+" · "+row.valueOfField("service_area_label"))},
        dismissButton={TextButton({pending=""}){Text("Retour")}},
        confirmButton={Button({pending="";save { ops.transitionOffer(row,target) }},enabled=!busy){Text("Confirmer")}})
}

@Composable
internal fun ServiceOfferEditor(ops: NativeOperations, busy: Boolean, save: (suspend () -> Unit)->Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("Autres") }
    var area by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var second by rememberSaveable { mutableStateOf(false) }
    val draft=ServiceDraft(name,category,area,price,description)
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        WorkProgress(if(second) "Tarif et présentation" else "Intervention",if(second)2 else 1,2)
        if(!second) {
            OutlinedTextField(name,{name=it.take(180)},Modifier.fillMaxWidth(),singleLine=true,label={Text("Nom de la prestation")})
            OutlinedTextField(category,{category=it.take(100)},Modifier.fillMaxWidth(),singleLine=true,label={Text("Catégorie")})
            OutlinedTextField(area,{area=it.take(180)},Modifier.fillMaxWidth(),singleLine=true,label={Text("Zone d’intervention")})
            Button({second=true},Modifier.fillMaxWidth(),enabled=draft.copy(price="").valid() && !busy){Text("Continuer")}
        } else {
            Text(name,style=MaterialTheme.typography.titleLarge)
            Text(area,color=NaxaMuted)
            OutlinedTextField(price,{price=it},Modifier.fillMaxWidth(),enabled=!busy,singleLine=true,
                label={Text("Tarif facultatif en FCFA")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),
                isError=!draft.valid(),supportingText={Text(if(!draft.valid()) "Montant entier de 0 à 100 000 000 FCFA" else "Sans tarif fixe, le prix sera à confirmer.")})
            OutlinedTextField(description,{description=it.take(2000)},Modifier.fillMaxWidth(),enabled=!busy,label={Text("Description facultative")})
            TextButton({second=false},enabled=!busy){Text("Modifier l’intervention")}
            Button({save { ops.storeOffer(draft) }},Modifier.fillMaxWidth().heightIn(min=52.dp),enabled=draft.valid() && !busy) {
                Text("Enregistrer en brouillon")
            }
        }
    }
}

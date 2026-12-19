package cm.naxa.app

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import android.provider.OpenableColumns
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

private val partnerUniverses=AdminUniverseStatusProjection.labels+("aide" to "Aide")
private val stockKinds=linkedMapOf("receipt" to "Réception","adjustment" to "Correction","loss" to "Perte",
    "return" to "Retour","transfer_in" to "Transfert entrant","transfer_out" to "Transfert sortant","opening" to "Stock initial")
private val teamFunctions=linkedMapOf("caisse" to "Caisse","gestionnaire_stock" to "Gestion de stock",
    "magasinier" to "Magasin","pharmacien" to "Pharmacien","responsable" to "Responsable","comptable" to "Comptable")

internal fun partnerParapharmacyAllowed(p:NaxaProfile):Boolean =
    NaxaNativeRole.supportsPartnerWorkspace(p.effectiveRole,p.activeWorkspace,p.activePartnerId) &&
        p.activePartnerType=="parapharmacie"

private suspend fun NativeOperations.partnerPrivilege(id:String,code:String):Boolean =
    send("naxa_can_partner",JSONObject().put("p_privilege",code).put("p_partner_id",id)).trim()=="true"

private suspend fun NativeOperations.partnerChecked(code:String):String {
    require(partnerParapharmacyAllowed(profile))
    val id=scopeId()
    check(send("naxa_active_role_partner",JSONObject()).trim().trim('"')==id)
    check(partnerPrivilege(id,code))
    return id
}

private suspend fun NativeOperations.lotPost(path:String,body:JSONObject):JSONObject =
    JSONObject(execute(Request.Builder().url(BuildConfig.NAXA_BASE_URL.trimEnd('/')+path)
        .post(body.toString().toRequestBody("application/json".toMediaType())))).also { check(it.get("ok")==true) }

internal object PartnerOperationsValidation {
    fun delta(raw:String): java.math.BigDecimal? =
        raw.trim().replace(',','.').toBigDecimalOrNull()?.takeIf {
            it.signum()!=0 && it.abs()<=java.math.BigDecimal("1000000") && it.stripTrailingZeros().scale()<=3
        }
    fun allowedAssociation(slug:String,enabled:Boolean):Boolean =
        slug in partnerUniverses && (!enabled || slug !in setOf("suivi","bebe-maman"))
}

internal fun partnerDate(raw:String):String? {
    val format=java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm",java.util.Locale.FRANCE)
        .withResolverStyle(java.time.format.ResolverStyle.STRICT)
    return runCatching { java.time.LocalDateTime.parse(raw.trim(),format).toString() }.getOrNull()
}

private suspend fun prepareCatalogueImage(resolver:android.content.ContentResolver,uri:android.net.Uri):String =
    withContext(Dispatchers.IO) {
        require(uri.scheme=="content")
        val input=requireNotNull(resolver.openInputStream(uri)).use { stream ->
            val out=ByteArrayOutputStream()
            val chunk=ByteArray(8192)
            while(true){
                val n=stream.read(chunk);if(n<0)break
                require(n>0)
                require(out.size()+n<=12*1024*1024)
                out.write(chunk,0,n)
            }
            out.toByteArray().also { require(it.isNotEmpty()) }
        }
        val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true }
        BitmapFactory.decodeByteArray(input,0,input.size,bounds)
        require(bounds.outMimeType in setOf("image/jpeg","image/png","image/webp") &&
            bounds.outWidth in 1..8192 && bounds.outHeight in 1..8192 && bounds.outWidth.toLong()*bounds.outHeight<=24_000_000)
        var sample=1
        while(maxOf(bounds.outWidth,bounds.outHeight)/sample>2800) sample*=2
        val original=requireNotNull(BitmapFactory.decodeByteArray(input,0,input.size,
            BitmapFactory.Options().apply {inSampleSize=sample}))
        val ratio=minOf(1.0,1400.0/maxOf(original.width,original.height))
        val scaled=if(ratio==1.0)original else Bitmap.createScaledBitmap(original,
            (original.width*ratio).toInt().coerceAtLeast(1),(original.height*ratio).toInt().coerceAtLeast(1),true)
        try {
            @Suppress("DEPRECATION")
            val format=if(Build.VERSION.SDK_INT>=30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
            for(quality in listOf(88,78,68,56)) {
                val output=ByteArrayOutputStream()
                if(scaled.compress(format,quality,output) && output.size() in 20..(2*1024*1024))
                    return@withContext Base64.encodeToString(output.toByteArray(),Base64.NO_WRAP)
            }
            error("Image non compatible")
        } finally {
            if(scaled!==original)scaled.recycle()
            original.recycle()
        }
    }

@Composable
internal fun PartnerAdministrationModule(id:String,ops:NativeOperations,back:(()->Unit)? = null) {
    val admin=id=="partner-universes"
    val team=id=="partner-team"
    val title=when { admin -> "Rattachements aux univers"; team -> "Affectations"; else -> "Catalogue et stock" }
    val invitations=if(team) nativeStaffInvitationScope(ops.profile)?.takeIf{it.workspace=="partner"} else null
    var showInvitations by remember(ops,id){mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    var offset by remember(ops,id){mutableIntStateOf(0)}
    var rows by remember(ops,id){mutableStateOf<List<JSONObject>?>(null)}
    var selected by remember(ops,id){mutableStateOf<JSONObject?>(null)}
    var associations by remember(ops,id){mutableStateOf<Map<String, Boolean>?>(null)}
    var maySeeStock by remember(ops,id){mutableStateOf(false)}
    val resolver=LocalContext.current.contentResolver
    var pendingPhoto by remember(ops,id){mutableStateOf<android.net.Uri?>(null)}
    var photoSource by remember(ops,id){mutableStateOf("")}
    var photoLicence by remember(ops,id){mutableStateOf("")}
    var photoRights by remember(ops,id){mutableStateOf(false)}
    var photoAction by remember(ops,id){mutableStateOf<String?>(null)}
    val photoPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri?.scheme=="content") {
            pendingPhoto=uri;photoSource="";photoLicence="";photoRights=false
        }
    }
    var pendingCsv by remember(ops,id){mutableStateOf<android.net.Uri?>(null)}
    var pendingCsvName by remember(ops,id){mutableStateOf("")}
    val csvPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null && uri.scheme=="content") {
            pendingCsv=uri
            pendingCsvName=runCatching {
                resolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use { row ->
                    if(row.moveToFirst()) row.getString(0)?.take(120) else null
                }
            }.getOrNull() ?: "Fichier sélectionné"
        }
    }
    var mayImport by remember(ops,id){mutableStateOf(false)}
    var mayCreate by remember(ops,id){mutableStateOf(false)}
    var mayEdit by remember(ops,id){mutableStateOf(false)}
    var mayArchive by remember(ops,id){mutableStateOf(false)}
    var newProduct by remember(ops,id){mutableStateOf(false)}
    var name by remember(ops,id){mutableStateOf("")}
    var brand by remember(ops,id){mutableStateOf("")}
    var category by remember(ops,id){mutableStateOf("")}
    var description by remember(ops,id){mutableStateOf("")}
    var price by remember(ops,id){mutableStateOf("")}
    var privilegeAction by remember(ops,id){mutableStateOf<Pair<String,Boolean>?>(null)}
    var targetState by remember(ops,id){mutableStateOf<String?>(null)}
    var mayAdjust by remember(ops,id){mutableStateOf(false)}
    var feedback by remember(ops,id){mutableStateOf<String?>(null)}
    var busy by remember(ops,id){mutableStateOf(false)}
    var delta by remember(ops,id){mutableStateOf("")}
    var kind by remember(ops,id){mutableStateOf("")}
    var reason by remember(ops,id){mutableStateOf("")}
    var username by remember(ops,id){mutableStateOf("")}
    var starts by remember(ops,id){mutableStateOf("")}
    var expires by remember(ops,id){mutableStateOf("")}
    var fn by remember(ops,id){mutableStateOf("")}
    var slug by remember(ops,id){mutableStateOf("")}
    var confirmation by remember(ops,id){mutableStateOf<String?>(null)}
    suspend fun refresh(){
        val page=arrayOf("order" to if(team)"accorde_at.desc,id" else "name.asc,id.asc","limit" to "26","offset" to offset.toString())
        rows=when {
            admin -> {
                check(NaxaNativeRole.supportsAdminWorkspace(ops.profile.effectiveRole,ops.profile.activeWorkspace))
                ops.lookup("partners","id,name,status",*page)
            }
            team -> {
                val partner=ops.partnerChecked("VIEW_TEAM")
                val result=JSONObject(ops.execute(Request.Builder().url(BuildConfig.NAXA_BASE_URL.trimEnd('/')+
                    "/api/v1/partenaire/affectations?partner_id="+partner+"&offset="+offset)))
                check(result.get("ok")==true && result.getString("partner_id")==partner)
                val data=result.getJSONArray("rows")
                List(data.length()){data.getJSONObject(it)}
            }
            else -> {
                val partner=ops.partnerChecked("VIEW_PRODUCTS")
                mayImport=ops.partnerPrivilege(partner,"IMPORT_PRODUCTS")
                mayCreate=ops.partnerPrivilege(partner,"CREATE_PRODUCT")
                mayEdit=ops.partnerPrivilege(partner,"EDIT_PRODUCT")
                mayArchive=ops.partnerPrivilege(partner,"ARCHIVE_PRODUCT")
                maySeeStock=ops.partnerPrivilege(partner,"VIEW_STOCK")
                mayAdjust=maySeeStock && ops.partnerPrivilege(partner,"EDIT_STOCK_QUANTITY")
                ops.lookup("partner_products",(if(maySeeStock)"id,name,stock_quantity,status" else "id,name,status")+
                    (if(mayEdit)",photo_path" else ""),"partner_id" to "eq."+partner,
                    "universe_slug" to "eq.parapharmacie",*page)
            }
        }
    }
    suspend fun associationsFor(row:JSONObject) =
        ops.lookup("partner_universes","universe_slug,enabled","partner_id" to "eq."+row.getString("id"))
            .associate { it.getString("universe_slug") to it.getBoolean("enabled") }
    suspend fun safely(block:suspend ()->Unit) {
        if(busy)return
        busy=true
        feedback=null
        try { block() }
        catch(e:CancellationException){throw e}
        catch(_:Exception){feedback="Impossible de vérifier l’opération. Actualisez avant de recommencer."}
        finally {busy=false}
    }
    LaunchedEffect(ops,id,offset) { safely { rows=null; refresh() } }
    val draft=selected
    BackHandler(enabled=(newProduct || draft!=null) && confirmation==null && !busy) {
        selected=null;newProduct=false;targetState=null;privilegeAction=null; pendingPhoto=null;photoAction=null
    }
    val expected=associations?.get(slug)==true
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        item {
            if(back!=null) TextButton(back){Text("Retour")}
            Text(title,style=MaterialTheme.typography.titleLarge)
            feedback?.let{Text(it)}
            if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            else TextButton(onClick={scope.launch{safely{refresh();if(admin && draft!=null) associations=associationsFor(draft)}}}){Text("Actualiser")}
        }
        if(invitations!=null && draft==null) item {
            OutlinedButton(onClick={showInvitations=!showInvitations},enabled=!busy) {
                Text(if(showInvitations)"Masquer les invitations de l’équipe" else "Ouvrir les invitations de l’équipe")
            }
            if(showInvitations) NativeInvitationsPanel(ops,invitations)
        }
        if(!admin && !team && mayCreate && rows!=null && draft==null && !newProduct) item {
            Button(onClick={name="";brand="";category="";description="";price="";newProduct=true},enabled=!busy) {
                Text("Créer un produit")
            }
        }
        if(!admin && !team && mayImport && rows!=null && draft==null && !newProduct) item {
            OutlinedButton(onClick={csvPicker.launch(arrayOf("text/csv","text/comma-separated-values","text/plain","application/vnd.ms-excel"))},enabled=!busy){
                Text("Choisir un catalogue CSV")
            }
            if(pendingCsv!=null) {
                Text(pendingCsvName)
                Text("Vérifiez le fichier avant l’import. Les produits seront ajoutés en brouillon.")
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick={pendingCsv=null;pendingCsvName=""},enabled=!busy){Text("Retirer le fichier")}
                    Button(onClick={confirmation="Importer ce catalogue ?"},enabled=!busy){Text("Vérifier l’import")}
                }
            }
        }
        if(newProduct) item {
            TextButton(onClick={newProduct=false},enabled=!busy){Text("Revenir au catalogue")}
            Text("Nouveau produit de parapharmacie",style=MaterialTheme.typography.titleMedium)
            OutlinedTextField(name,{name=it},enabled=!busy,singleLine=true,label={Text("Nom du produit")})
            OutlinedTextField(brand,{brand=it},enabled=!busy,singleLine=true,label={Text("Marque")})
            OutlinedTextField(category,{category=it},enabled=!busy,singleLine=true,label={Text("Catégorie")})
            OutlinedTextField(description,{description=it},enabled=!busy,label={Text("Description")})
            OutlinedTextField(price,{price=it},enabled=!busy,singleLine=true,label={Text("Prix en FCFA")},
                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
            Text("Le produit reste un brouillon. Le stock est enregistré séparément.")
            Button(onClick={confirmation="Enregistrer ce brouillon ?"},
                enabled=!busy && name.trim().length in 2..180 && (price.trim().toLongOrNull() ?: -1L) in 0L..999999999999L) {
                Text("Vérifier le brouillon")
            }
        }
        if(team && rows!=null && draft==null) item {
            Text("Nouvelle affectation",style=MaterialTheme.typography.titleMedium)
            OutlinedTextField(username,{username=it},enabled=!busy,singleLine=true,label={Text("Identifiant du collaborateur")})
            teamFunctions.filterKeys{ops.profile.effectiveRole!="responsable" || it=="caisse"}.forEach { (key,label) ->
                FilterChip(selected=fn==key,onClick={fn=key},enabled=!busy,label={Text(label)})
            }
            OutlinedTextField(reason,{reason=it},enabled=!busy,label={Text("Motif")})
            OutlinedTextField(starts,{starts=it},enabled=!busy,singleLine=true,
                label={Text("Début (facultatif)")},placeholder={Text("JJ/MM/AAAA HH:mm")})
            OutlinedTextField(expires,{expires=it},enabled=!busy,singleLine=true,
                label={Text("Fin (facultative)")},placeholder={Text("JJ/MM/AAAA HH:mm")})
            Text("Heure de Douala. Sans date de début, l’affectation démarre maintenant.")
            Button(onClick={confirmation="Accorder cette affectation ?"},enabled=!busy && username.isNotBlank() && fn.isNotEmpty() && reason.trim().length>=5 &&
                (starts.isBlank() || partnerDate(starts)!=null) && (expires.isBlank() || partnerDate(expires)!=null)){Text("Vérifier l’affectation")}
        }
        if(draft==null && !newProduct && rows?.isEmpty()==true) item {Text("Aucun élément dans cette liste.")}
        if(draft==null && !newProduct) rows?.take(25)?.forEach { row ->
            item(key=row.getString("id")) {
                val label=row.optString("name")
                val detail=if(team) (teamFunctions[row.optString("role_code")]?:"Collaborateur")+" · "+
                    (if(row.optBoolean("current")) "Active" else "Inactive")
                    else if(admin || !maySeeStock) workLabel(row) else row.optString("stock_quantity")+" en stock"
                OutlinedButton(onClick={ if(!busy) {
                    reason="";slug="";kind="";delta="";selected=row;associations=null;pendingPhoto=null;photoAction=null
                    if(admin) scope.launch{safely{associations=associationsFor(row)}}
                }},enabled=!busy) { Text(label+" · "+detail) }
            }
        }
        if(draft==null && !newProduct) item {
            Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                if(offset>0) TextButton(onClick={offset-=25},enabled=!busy){Text("Page précédente")}
                if(rows.orEmpty().size>25) TextButton(onClick={offset+=25},enabled=!busy){Text("Page suivante")}
            }
        }
        if(draft!=null) item {
            TextButton(onClick={selected=null;reason="";pendingPhoto=null;photoAction=null},enabled=!busy){Text("Revenir à la liste")}
            if(admin) {
                Text(draft.optString("name"),style=MaterialTheme.typography.titleMedium)
                associations?.let { active ->
                    partnerUniverses.forEach { (key,label) ->
                        FilterChip(selected=slug==key,onClick={slug=key},label={Text(label+" · "+if(active[key]==true)"Rattaché" else "Non rattaché")})
                    }
                    Button(onClick={confirmation=if(expected)"Retirer ce rattachement ?" else "Rattacher ce partenaire ?"},
                        enabled=!busy && PartnerOperationsValidation.allowedAssociation(slug,!expected) && (expected || draft.optString("status")=="active")) {
                        Text(if(expected)"Vérifier le retrait" else "Vérifier le rattachement")
                    }
                }
            } else if(team) {
                Text(draft.optString("name"),style=MaterialTheme.typography.titleMedium)
                Text(teamFunctions[draft.optString("role_code")]?:"Collaborateur")
                val permissions=draft.optJSONArray("privileges")
                if(permissions!=null && permissions.length()>0) {
                    Text("Droits délégués",style=MaterialTheme.typography.titleMedium)
                    repeat(permissions.length()) { index ->
                        val entry=permissions.getJSONObject(index)
                        val label=entry.getString("label")
                        val enabled=entry.getBoolean("enabled")
                        OutlinedButton(onClick={
                            privilegeAction=entry.getString("code") to !enabled
                            confirmation=(if(enabled)"Retirer ce droit : " else "Accorder ce droit : ")+label+" ?"
                        },enabled=!busy) { Text((if(enabled)"Retirer : " else "Accorder : ")+label) }
                    }
                }
                // No change without an explicit reason, exact selected assignment and server authorization.
                if(draft.optBoolean("may_revoke")) {
                    OutlinedTextField(reason,{reason=it},enabled=!busy,label={Text("Motif du retrait")})
                    Button(onClick={confirmation="Retirer cette affectation ?"},enabled=!busy && reason.trim().length>=5){Text("Vérifier le retrait")}
                }
            } else {
                Text(draft.optString("name"),style=MaterialTheme.typography.titleMedium)
                Text(workLabel(draft))
                val status=draft.optString("status")
                fun select(next:String,message:String) {targetState=next;confirmation=message}
                if(mayEdit && status!="active") OutlinedButton(onClick={select("active","Publier ce produit ?")},enabled=!busy){Text("Publier")}
                if(mayEdit && status!="draft") OutlinedButton(onClick={select("draft","Remettre ce produit en brouillon ?")},enabled=!busy){Text("Remettre en brouillon")}
                if(mayArchive && status!="archived") OutlinedButton(onClick={select("archived","Archiver ce produit ?")},enabled=!busy){Text("Archiver")}
                if(mayEdit) {
                    Text(if(draft.isNull("photo_path"))"Aucune photo associée" else "Photo associée")
                    if(status!="archived") OutlinedButton(onClick={photoPicker.launch(arrayOf("image/jpeg","image/png","image/webp"))},
                        enabled=!busy){Text("Choisir une photo")}
                    if(!draft.isNull("photo_path")) OutlinedButton(onClick={photoAction="remove";confirmation="Retirer la photo de ce produit ?"},enabled=!busy){Text("Retirer la photo")}
                    if(pendingPhoto!=null) {
                        Text("Photo sélectionnée")
                        OutlinedTextField(photoSource,{photoSource=it},label={Text("Lien HTTPS de la source")},enabled=!busy,singleLine=true)
                        OutlinedTextField(photoLicence,{photoLicence=it},label={Text("Autorisation ou licence")},enabled=!busy)
                        Row {
                            Checkbox(checked=photoRights,onCheckedChange={photoRights=it},enabled=!busy)
                            Text("Je dispose du droit d’utiliser cette photo.")
                        }
                        Button(onClick={photoAction="attach";confirmation="Associer cette photo au produit ?"},
                            enabled=!busy && photoRights && photoLicence.trim().length in 5..500 &&
                                photoSource.trim().startsWith("https://",ignoreCase=true)) {Text("Vérifier la photo")}
                    }
                }
                if(maySeeStock) Text(draft.optString("stock_quantity")+" en stock")
                if(mayAdjust) {
                    stockKinds.forEach { (key,label) ->
                        FilterChip(selected=kind==key,onClick={kind=key},enabled=!busy,label={Text(label)})
                    }
                    OutlinedTextField(delta,{delta=it},enabled=!busy,label={Text("Variation de quantité")},
                        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
                    OutlinedTextField(reason,{reason=it},enabled=!busy,label={Text("Motif")})
                    Button(onClick={confirmation="Confirmer ce mouvement de stock ?"},
                        enabled=!busy && kind.isNotEmpty() && PartnerOperationsValidation.delta(delta)!=null &&
                            reason.trim().length in 1..240){Text("Vérifier le mouvement")}
                }
            }
        }
    }
    confirmation?.let { message ->
        AlertDialog(onDismissRequest={confirmation=null;targetState=null;privilegeAction=null;photoAction=null},title={Text(message)},
            dismissButton={TextButton(onClick={confirmation=null;targetState=null;privilegeAction=null;photoAction=null}){Text("Annuler")}},
            confirmButton={Button(onClick={
                val requestedState=targetState
                val requestedPhoto=photoAction
                photoAction=null
                val requestedPrivilege=privilegeAction
                val importUri=if(message=="Importer ce catalogue ?") pendingCsv else null
                confirmation=null; targetState=null; privilegeAction=null
                scope.launch { safely {
                    when {
                        admin -> {
                            val partner=requireNotNull(draft).getString("id")
                            val target=!expected
                            check(isNaxaUuid(partner) && PartnerOperationsValidation.allowedAssociation(slug,target))
                            val r=ops.lotPost("/api/v1/admin/partner-universe",JSONObject().put("partner_id",partner)
                                .put("universe_slug",slug).put("enabled",target))
                            check(r.getString("partner_id")==partner && r.getString("universe_slug")==slug && r.get("enabled")==target)
                            associations=associationsFor(requireNotNull(draft))
                            check(associations?.get(slug)==target)
                        }
                        team -> {
                            val partner=ops.partnerChecked("VIEW_TEAM")
                            val action=if(requestedPrivilege!=null)"privilege" else if(draft==null)"grant" else "revoke"
                            val payload=JSONObject().put("partner_id",partner).put("action",action)
                            if(requestedPrivilege!=null) payload.put("assignment_id",requireNotNull(draft).getString("id"))
                                .put("privilege_code",requestedPrivilege.first).put("enabled",requestedPrivilege.second)
                            else payload.put("reason",reason.trim())
                            if(action=="grant") payload.put("username",username.trim()).put("function_code",fn)
                                .put("starts_at",partnerDate(starts)?:JSONObject.NULL).put("expires_at",partnerDate(expires)?:JSONObject.NULL)
                            else if(action=="revoke") payload.put("assignment_id",requireNotNull(draft).getString("id"))
                            val r=ops.lotPost("/api/v1/partenaire/affectations",payload)
                            check(r.getString("partner_id")==partner && r.getString("action")==action)
                        }
                        requestedPhoto!=null -> {
                            val partner=ops.partnerChecked("EDIT_PRODUCT")
                            val product=requireNotNull(draft).getString("id")
                            check(isNaxaUuid(product))
                            val url=BuildConfig.NAXA_BASE_URL.trimEnd('/')+"/api/v1/partenaire/catalogue/photo"+
                                "?partner_id="+partner+"&product_id="+product+"&action="+requestedPhoto
                            val body=if(requestedPhoto=="attach") {
                                JSONObject().put("webp",prepareCatalogueImage(resolver,requireNotNull(pendingPhoto)))
                                    .put("source_url",photoSource.trim()).put("licence",photoLicence.trim())
                                    .put("rights_confirmed",photoRights).toString().toRequestBody("application/json".toMediaType())
                            } else "".toRequestBody(null)
                            val result=JSONObject(ops.execute(Request.Builder().url(url).post(body)))
                            check(result.get("ok")==true && result.getString("partner_id")==partner &&
                                result.getString("product_id")==product && result.get("attached")==(requestedPhoto=="attach"))
                            pendingPhoto=null;photoSource="";photoLicence="";photoRights=false
                        }
                        importUri!=null -> {
                            val partner=ops.partnerChecked("IMPORT_PRODUCTS")
                            val bytes=withContext(Dispatchers.IO) {
                                requireNotNull(resolver.openInputStream(importUri)).use { stream ->
                                    val out=ByteArrayOutputStream()
                                    val chunk=ByteArray(8192)
                                    while(true){
                                        val n=stream.read(chunk); if(n<0)break
                                        require(n>0)
                                        require(out.size()+n<=2_000_000)
                                        out.write(chunk,0,n)
                                    }
                                    out.toByteArray().also { require(it.isNotEmpty()) }
                                }
                            }
                            val result=JSONObject(ops.execute(Request.Builder().url(BuildConfig.NAXA_BASE_URL.trimEnd('/')+
                                "/api/v1/partenaire/catalogue/import?partner_id="+partner)
                                .post(bytes.toRequestBody("text/csv; charset=utf-8".toMediaType()))))
                            check(result.get("ok")==true && result.getString("partner_id")==partner && result.getInt("imported") in 1..500)
                            pendingCsv=null;pendingCsvName=""
                        }
                        newProduct || requestedState!=null -> {
                            val next=if(newProduct)"draft" else requireNotNull(requestedState)
                            val privilege=if(newProduct)"CREATE_PRODUCT" else if(next=="archived")"ARCHIVE_PRODUCT" else "EDIT_PRODUCT"
                            val partner=ops.partnerChecked(privilege)
                            val payload=JSONObject().put("partner_id",partner)
                            if(newProduct) {
                                payload.put("action","create").put("name",name.trim()).put("brand",brand.trim())
                                    .put("category",category.trim()).put("description",description.trim())
                                    .put("price_fcfa",price.trim().toLong())
                            } else {
                                payload.put("action","state").put("product_id",requireNotNull(draft).getString("id")).put("status",next)
                            }
                            val result=ops.lotPost("/api/v1/partenaire/catalogue",payload)
                            val product=result.getString("product_id")
                            check(result.getString("partner_id")==partner && result.getString("status")==next && isNaxaUuid(product))
                            if(!newProduct) check(product==requireNotNull(draft).getString("id"))
                        }
                        else -> {
                            val partner=ops.partnerChecked("EDIT_STOCK_QUANTITY")
                            val product=requireNotNull(draft).getString("id")
                            val filters=arrayOf("id" to "eq."+product,"partner_id" to "eq."+partner,"universe_slug" to "eq.parapharmacie")
                            check(isNaxaUuid(product) && ops.lookup("partner_products","id",*filters).single().getString("id")==product)
                            val amount=requireNotNull(PartnerOperationsValidation.delta(delta))
                            check(kind in stockKinds)
                            val actual=ops.send("partner_adjust_universe_stock",JSONObject().put("p_product_id",product)
                                .put("p_quantity_delta",amount.toDouble()).put("p_movement_type",kind).put("p_reason",reason.trim()))
                                .trim().toBigDecimal()
                            val read=ops.lookup("partner_products","id,stock_quantity",*filters).single()
                            check(read.getString("id")==product && actual.compareTo(read.getString("stock_quantity").toBigDecimal())==0)
                        }
                    }
                    refresh()
                    selected=null;newProduct=false;targetState=null; reason=""; username=""; fn=""; delta=""; starts=""; expires=""
                    feedback="Modification confirmée."
                } }
            }){Text("Confirmer")}})
    }
}

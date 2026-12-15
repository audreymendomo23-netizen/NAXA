package cm.naxa.app

// Cryptographic envelope reused from LOYABLE OwnerBackupPanel.kt, 683f928a.
// NAXA-specific allowlist; no credentials, roles, permissions or third-party patient data.
import java.util.Base64
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.crypto.spec.GCMParameterSpec
internal object NaxaPersonalArchive {
 // 10 MiB original -> at most 13.34 MiB base64; 14 MiB plaintext leaves metadata headroom.
 internal const val MAX_PLAINTEXT_BYTES=14*1024*1024
 internal const val MAX_ENVELOPE_BYTES=20_000_000
 internal const val MAX_QUEUE_BASE64_CHARS=((MAX_ENVELOPE_BYTES+2)/3)*4
 internal const val MAX_QUEUE_BYTES=28_000_000
 private const val magic="NAXA-PERSONAL-1"
 private const val iterations=600000
 private fun key(password:String,salt:ByteArray):SecretKeySpec {require(password.length in 12..256);val spec=PBEKeySpec(password.toCharArray(),salt,iterations,256);return try{SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded,"AES")}finally{spec.clearPassword()}}
 private fun b64(x:ByteArray)=Base64.getEncoder().encodeToString(x)
 private fun unb64(x:String)=Base64.getDecoder().decode(x)
 private val allowed=setOf("id","first_name","last_name","phone","created_at")
 private val addressLimits=mapOf("adresse_defaut" to 200,"ville_defaut" to 100,"quartier" to 100,"repere_defaut" to 180)
 private fun safeAddress(source:JSONObject):JSONObject {
   val result=JSONObject()
   addressLimits.forEach{(name,limit)->
       val value=if(source.has(name)&&!source.isNull(name))source.get(name) else ""
       require(value is String && value.length<=limit)
       result.put(name,value)
   }
   return result
 }
 private fun valid(x:JSONObject):JSONObject {
   val format=x.getInt("format")
   val baseKeys=setOf("format","application","coverage","owner","created_at","records")
   require(x.getString("application")=="NAXA+")
   when(format){
       1 -> require(x.keys().asSequence().toSet()==baseKeys && x.getString("coverage")=="personal_profile_only")
       2 -> {
           require(x.keys().asSequence().toSet()==baseKeys+"delivery_address" && x.getString("coverage")=="personal_profile_and_delivery_address")
           val address=x.getJSONObject("delivery_address")
           require(address.keys().asSequence().toSet()==addressLimits.keys)
           addressLimits.forEach{(field,limit)->require(address.get(field) is String && address.getString(field).length<=limit)}
       }
       3,4,5,6 -> {
           val optional=if(x.has("delivery_address"))setOf("delivery_address") else emptySet()
           val indexKeys=if(x.has("personal_index"))setOf("personal_index") else emptySet()
           if(format==3){
               require(indexKeys.isNotEmpty())
               require(x.keys().asSequence().toSet()==baseKeys+optional+indexKeys)
               require(x.getString("coverage")==if(optional.isEmpty())"personal_profile_and_index" else "personal_profile_address_and_index")
           }else if(format==4){
               require(x.keys().asSequence().toSet()==baseKeys+optional+indexKeys+"personal_receipt")
               require(x.getString("coverage")=="personal_profile_and_receipt")
               NaxaBackupReceipt.validate(x.getJSONObject("personal_receipt"))
           }else if(format==5){
               val receiptKeys=if(x.has("personal_receipt"))setOf("personal_receipt") else emptySet()
               require(x.keys().asSequence().toSet()==baseKeys+optional+indexKeys+receiptKeys+"personal_prescription")
               require(x.getString("coverage")=="personal_profile_and_prescription")
               NaxaBackupPrescription.validate(x.getJSONObject("personal_prescription"))
               if(x.has("personal_receipt"))NaxaBackupReceipt.validate(x.getJSONObject("personal_receipt"))
           }else{
               require(x.keys().asSequence().toSet()==baseKeys+optional+indexKeys+"personal_exam_file")
               require(x.getString("coverage")=="personal_profile_and_exam_file")
               NaxaBackupExamFile.bytes(x.getJSONObject("personal_exam_file")).fill(0)
           }
           if(x.has("delivery_address")){
               val address=x.getJSONObject("delivery_address")
               require(address.keys().asSequence().toSet()==addressLimits.keys)
               addressLimits.forEach{(field,limit)->require(address.get(field) is String && address.getString(field).length<=limit)}
           }
           if(x.has("personal_index"))NaxaBackupIndex.validate(x.getJSONObject("personal_index"))
       }
       else -> error("Unsupported archive format")
   }
   val owner=x.getString("owner")
   require(owner.matches(Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")))
   val row=x.getJSONObject("records")
   require(row.keys().asSequence().all{it in allowed} && row.getString("id")==owner)
   row.keys().asSequence().forEach{ k -> require(row.isNull(k) || (row.get(k) is String && row.getString(k).length<=256)) }
   java.time.Instant.parse(x.getString("created_at"))
   return x
 }
 fun snapshot(profile:JSONObject,owner:String,address:JSONObject?=null,index:JSONObject?=null,receipt:JSONObject?=null,prescription:JSONObject?=null,examFile:JSONObject?=null):JSONObject {
   require(examFile==null||(receipt==null&&prescription==null))
   require(profile.getString("id")==owner)
   val records=JSONObject()
   allowed.forEach{field->if(profile.has(field))records.put(field,profile.get(field))}
   val document=JSONObject().put("format",if(address==null)1 else 2).put("application","NAXA+")
       .put("coverage",if(address==null)"personal_profile_only" else "personal_profile_and_delivery_address")
       .put("owner",owner).put("created_at",java.time.Instant.now().toString()).put("records",records)
   if(address!=null)document.put("delivery_address",safeAddress(address))
   if(index!=null){
       document.put("format",3).put("coverage",if(address==null)"personal_profile_and_index" else "personal_profile_address_and_index")
           .put("personal_index",NaxaBackupIndex.validate(index))
   }
   if(receipt!=null)document.put("format",4).put("coverage","personal_profile_and_receipt").put("personal_receipt",NaxaBackupReceipt.validate(receipt))
   if(prescription!=null)document.put("format",5).put("coverage","personal_profile_and_prescription").put("personal_prescription",NaxaBackupPrescription.validate(prescription))
   if(examFile!=null)document.put("format",6).put("coverage","personal_profile_and_exam_file").put("personal_exam_file",examFile)
   return valid(document)
 }
 fun verifyOwner(x:JSONObject,owner:String):JSONObject=valid(x).also{require(it.getString("owner")==owner)}

 fun seal(x:JSONObject,password:String):ByteArray{val raw=valid(x).toString().toByteArray(Charsets.UTF_8);require(raw.size<=MAX_PLAINTEXT_BYTES);val salt=ByteArray(16).also{SecureRandom().nextBytes(it)};val iv=ByteArray(12).also{SecureRandom().nextBytes(it)};val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key(password,salt),GCMParameterSpec(128,iv));cipher.updateAAD(magic.toByteArray());return JSONObject().put("format",magic).put("kdf","PBKDF2-SHA256").put("iterations",iterations).put("salt",b64(salt)).put("iv",b64(iv)).put("ciphertext",b64(cipher.doFinal(raw))).toString().toByteArray(Charsets.UTF_8)}
 fun open(raw:ByteArray,password:String):JSONObject{require(raw.size<=MAX_ENVELOPE_BYTES);val a=JSONObject(raw.toString(Charsets.UTF_8));require(a.getString("format")==magic&&a.getString("kdf")=="PBKDF2-SHA256"&&a.getInt("iterations")==iterations);val salt=unb64(a.getString("salt"));val iv=unb64(a.getString("iv"));val bytes=unb64(a.getString("ciphertext"));require(salt.size==16&&iv.size==12&&bytes.size in 16..(MAX_PLAINTEXT_BYTES+16));val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(password,salt),GCMParameterSpec(128,iv));c.updateAAD(magic.toByteArray());return valid(JSONObject(c.doFinal(bytes).toString(Charsets.UTF_8)))}
}

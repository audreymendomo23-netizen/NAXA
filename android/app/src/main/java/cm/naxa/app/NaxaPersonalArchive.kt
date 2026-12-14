package cm.naxa.app

// Cryptographic envelope reused from LOYABLE OwnerBackupPanel.kt, 683f928a.
// NAXA-specific allowlist; no credentials, roles, permissions or third-party patient data.
import android.util.Base64
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.crypto.spec.GCMParameterSpec
internal object NaxaPersonalArchive {
 private const val magic="NAXA-PERSONAL-1"
 private const val iterations=600000
 private fun key(password:String,salt:ByteArray):SecretKeySpec {require(password.length in 12..256);val spec=PBEKeySpec(password.toCharArray(),salt,iterations,256);return try{SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded,"AES")}finally{spec.clearPassword()}}
 private fun b64(x:ByteArray)=Base64.encodeToString(x,Base64.NO_WRAP)
 private fun unb64(x:String)=Base64.decode(x,Base64.DEFAULT)
 private val allowed=setOf("id","first_name","last_name","phone","created_at")
 private fun valid(x:JSONObject):JSONObject {
   require(x.keys().asSequence().toSet()==setOf("format","application","coverage","owner","created_at","records"))
   require(x.getInt("format")==1 && x.getString("application")=="NAXA+" && x.getString("coverage")=="personal_profile_only")
   val owner=x.getString("owner")
   require(owner.matches(Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")))
   val row=x.getJSONObject("records")
   require(row.keys().asSequence().all{it in allowed} && row.getString("id")==owner)
   row.keys().asSequence().forEach{ k -> require(row.isNull(k) || (row.get(k) is String && row.getString(k).length<=256)) }
   java.time.Instant.parse(x.getString("created_at"))
   return x
 }
 fun snapshot(profile:JSONObject,owner:String):JSONObject {
   require(profile.getString("id")==owner)
   val records=JSONObject()
   allowed.forEach{field->if(profile.has(field))records.put(field,profile.get(field))}
   return valid(JSONObject().put("format",1).put("application","NAXA+").put("coverage","personal_profile_only")
       .put("owner",owner).put("created_at",java.time.Instant.now().toString()).put("records",records))
 }
 fun verifyOwner(x:JSONObject,owner:String):JSONObject=valid(x).also{require(it.getString("owner")==owner)}

 fun seal(x:JSONObject,password:String):ByteArray{val raw=valid(x).toString().toByteArray(Charsets.UTF_8);require(raw.size<=9*1024*1024);val salt=ByteArray(16).also{SecureRandom().nextBytes(it)};val iv=ByteArray(12).also{SecureRandom().nextBytes(it)};val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key(password,salt),GCMParameterSpec(128,iv));cipher.updateAAD(magic.toByteArray());return JSONObject().put("format",magic).put("kdf","PBKDF2-SHA256").put("iterations",iterations).put("salt",b64(salt)).put("iv",b64(iv)).put("ciphertext",b64(cipher.doFinal(raw))).toString().toByteArray(Charsets.UTF_8)}
 fun open(raw:ByteArray,password:String):JSONObject{require(raw.size<=15000000);val a=JSONObject(raw.toString(Charsets.UTF_8));require(a.getString("format")==magic&&a.getString("kdf")=="PBKDF2-SHA256"&&a.getInt("iterations")==iterations);val salt=unb64(a.getString("salt"));val iv=unb64(a.getString("iv"));val bytes=unb64(a.getString("ciphertext"));require(salt.size==16&&iv.size==12&&bytes.size in 16..(9*1024*1024+16));val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(password,salt),GCMParameterSpec(128,iv));c.updateAAD(magic.toByteArray());return valid(JSONObject(c.doFinal(bytes).toString(Charsets.UTF_8)))}
}

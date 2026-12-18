package cm.naxa.app
import org.junit.Test
import org.junit.Assert.*
import org.json.JSONObject
import org.json.JSONArray
import java.io.ByteArrayInputStream

class NaxaUpdateBackupTest {
    private val owner="f21d9ad2-9c94-48ed-96bf-27cdb7891788"
    private fun release()=JSONObject().put("packageName","cm.naxa.app").put("versionCode",8)
        .put("versionName","0.5.1-alpha").put("sizeBytes",1024).put("sha256","a".repeat(64))
        .put("apkPath","/downloads/android/naxa-8.apk").put("notes",JSONArray().put("Nouveauté"))
    @Test fun publicReleaseConsentAndDeduplicationAreIndependent(){
        for(consent in listOf(false,true))for(system in listOf(false,true))for(channel in listOf(false,true))
            assertEquals(consent&&system&&channel,releaseNotificationAllowed(consent,system,channel))
        assertFalse(isNewReleaseNotice(0,0))
        assertFalse(isNewReleaseNotice(8,8))
        assertFalse(isNewReleaseNotice(7,8))
        assertTrue(isNewReleaseNotice(9,8))
    }
    @Test fun versionAndOriginAreStrict(){
        assertNotNull(NaxaAppUpdate.parse(release(),7,"cm.naxa.app"))
        assertNull(NaxaAppUpdate.parse(release(),8,"cm.naxa.app"))
        assertNull(NaxaAppUpdate.parse(release(),7,"cm.naxa.app.alpha4"))
        for(path in listOf("https://example.invalid/x.apk","//example.invalid/x.apk","/downloads/android/../x.apk","/downloads/android/naxa-x.apk?other=1"))
            assertNull(NaxaAppUpdate.parse(release().put("apkPath",path),7,"cm.naxa.app"))
        assertNull(NaxaAppUpdate.parse(release().put("sha256","wrong"),7,"cm.naxa.app"))
        assertNull(NaxaAppUpdate.parse(release().put("sizeBytes",Long.MAX_VALUE),7,"cm.naxa.app"))
    }
    @Test fun reusedArchiveIsScopedEncryptedAndAuthenticated(){
        val input=JSONObject().put("id",owner).put("first_name","Fixture").put("last_name","Test").put("access_token","not portable").put("role","admin")
        val snapshot=NaxaPersonalArchive.snapshot(input,owner)
        assertFalse(snapshot.getJSONObject("records").has("role"))
        assertFalse(snapshot.getJSONObject("records").has("access_token"))
        val phrase="synthetic passphrase 123"
        val raw=NaxaPersonalArchive.seal(snapshot,phrase)
        assertFalse(raw.toString(Charsets.UTF_8).contains("Fixture"))
        val decoded=NaxaPersonalArchive.open(raw,phrase)
        assertEquals("Fixture",NaxaPersonalArchive.verifyOwner(decoded,owner).getJSONObject("records").getString("first_name"))
        assertTrue(runCatching{NaxaPersonalArchive.verifyOwner(decoded,"00000000-0000-4000-8000-000000000009")}.isFailure)
        assertTrue(runCatching{NaxaPersonalArchive.open(raw,"incorrect synthetic phrase")}.isFailure)
        val tampered=JSONObject(raw.toString(Charsets.UTF_8))
        val bytes=java.util.Base64.getDecoder().decode(tampered.getString("ciphertext"))
        bytes[0]=(bytes[0].toInt() xor 1).toByte()
        tampered.put("ciphertext",java.util.Base64.getEncoder().encodeToString(bytes))
        assertTrue(runCatching{NaxaPersonalArchive.open(tampered.toString().toByteArray(),phrase)}.isFailure)
    }
    @Test fun foreignApplicationAndForeignEnvelopeAreRejected(){
        val owner="f21d9ad2-9c94-48ed-96bf-27cdb7891788"
        val phrase="synthetic phrase 123"
        val snapshot=NaxaPersonalArchive.snapshot(JSONObject().put("id",owner),owner)
        val foreign=JSONObject(snapshot.toString()).put("application","LOYABLE")
        assertTrue(runCatching{NaxaPersonalArchive.verifyOwner(foreign,owner)}.isFailure)
        assertTrue(runCatching{NaxaPersonalArchive.seal(foreign,phrase)}.isFailure)
        val archive=JSONObject(NaxaPersonalArchive.seal(snapshot,phrase).toString(Charsets.UTF_8))
        archive.put("format","LOYABLE-PERSONAL-1")
        assertTrue(runCatching{NaxaPersonalArchive.open(archive.toString().toByteArray(),phrase)}.isFailure)
    }
    @Test fun personalAddressIsOptInAndStripsCoordinatesAndThirdPartyFields(){
        val profile=JSONObject().put("id",owner).put("first_name","Fixture")
        val address=JSONObject().put("adresse_defaut","Rue test").put("ville_defaut","Douala")
            .put("latitude_defaut",4.0).put("longitude_defaut",9.0).put("patient_id","third party").put("token","secret")
        val basic=NaxaPersonalArchive.snapshot(profile,owner)
        assertEquals(1,basic.getInt("format"))
        assertFalse(basic.has("delivery_address"))
        val expanded=NaxaPersonalArchive.snapshot(profile,owner,address)
        assertEquals(2,expanded.getInt("format"))
        val fields=expanded.getJSONObject("delivery_address")
        assertEquals(setOf("adresse_defaut","ville_defaut","quartier","repere_defaut"),fields.keys().asSequence().toSet())
        val phrase="synthetic passphrase 123"
        val encrypted=NaxaPersonalArchive.seal(expanded,phrase)
        assertFalse(encrypted.toString(Charsets.UTF_8).contains("Rue test"))
        val reopened=NaxaPersonalArchive.verifyOwner(NaxaPersonalArchive.open(encrypted,phrase),owner)
        assertEquals("Rue test",reopened.getJSONObject("delivery_address").getString("adresse_defaut"))
        fields.put("latitude_defaut",4.0)
        assertTrue(runCatching{NaxaPersonalArchive.seal(expanded,phrase)}.isFailure)
        assertTrue(runCatching{NaxaPersonalArchive.snapshot(profile,owner,JSONObject().put("adresse_defaut","x".repeat(201)))}.isFailure)
    }
    @Test fun scheduleAndInstitutionScopeAreStrict(){
        assertEquals(7,driveScheduleDays(7))
        assertTrue(runCatching{driveScheduleDays(0)}.isFailure)
        assertTrue(runCatching{driveScheduleDays(2)}.isFailure)
        assertTrue(institutionLocalKey(owner,"pharmacy",owner).contains(owner))
        assertTrue(runCatching{institutionLocalKey(owner,"client",owner)}.isFailure)
    }
    @Test fun examTenMiBBoundaryFitsEncryptedEnvelopeAndPrescriptionsStayBounded(){
        assertEquals(10*1024*1024,NaxaBackupExamFile.MAX)
        val pdf=ByteArray(NaxaBackupExamFile.MAX){32}
        "%PDF-1.4\n".toByteArray().copyInto(pdf)
        "%%EOF".toByteArray().copyInto(pdf,pdf.size-5)
        assertTrue(runCatching{NaxaBackupPrescription.pack(owner,"application/pdf",pdf)}.isFailure)
        val doc=NaxaBackupExamFile.pack(owner,owner,"application/pdf",pdf)
        val archive=NaxaPersonalArchive.snapshot(JSONObject().put("id",owner),owner,examFile=doc)
        val phrase="synthetic passphrase 123"
        val sealed=NaxaPersonalArchive.seal(archive,phrase)
        assertTrue(sealed.size>15_000_000)
        assertTrue(sealed.size<=NaxaPersonalArchive.MAX_ENVELOPE_BYTES)
        assertTrue(((sealed.size+2)/3)*4<=NaxaPersonalArchive.MAX_QUEUE_BASE64_CHARS)
        val restored=NaxaPersonalArchive.verifyOwner(NaxaPersonalArchive.open(sealed,phrase),owner)
        assertArrayEquals(pdf,NaxaBackupExamFile.bytes(restored.getJSONObject("personal_exam_file")))
        val tooLarge=pdf.copyOf(pdf.size+1)
        "%%EOF".toByteArray().copyInto(tooLarge,tooLarge.size-5)
        assertTrue(runCatching{NaxaBackupExamFile.pack(owner,owner,"application/pdf",tooLarge)}.isFailure)
    }
    @Test fun publishedExamAttachmentRequiresExactOwnerScopeAndOriginalBytes(){
        val other="00000000-0000-4000-8000-000000000009"
        val pdf="%PDF-1.4\nfixture\n%%EOF".toByteArray()
        val file=JSONObject().put("id",owner).put("result_id",other).put("center_id",owner)
            .put("storage_path","$owner/$other/${owner}_fixture.pdf").put("content_type","application/pdf").put("size_bytes",pdf.size)
        val result=JSONObject().put("id",other).put("center_id",owner).put("client_id",owner).put("status","published")
        assertEquals(3,NaxaBackupExamFile.authorize(file,result,owner,owner).size)
        for(status in listOf("draft","validated","withdrawn"))
            assertTrue(runCatching{NaxaBackupExamFile.authorize(file,JSONObject(result.toString()).put("status",status),owner,owner)}.isFailure)
        assertTrue(runCatching{NaxaBackupExamFile.authorize(file,result,owner,other)}.isFailure)
        assertTrue(runCatching{NaxaBackupExamFile.authorize(JSONObject(file.toString()).put("storage_path","$other/$other/${owner}_fixture.pdf"),result,owner,owner)}.isFailure)
        val doc=NaxaBackupExamFile.pack(owner,other,"application/pdf",pdf)
        val profile=JSONObject().put("id",owner)
        val archive=NaxaPersonalArchive.snapshot(profile,owner,examFile=doc)
        assertEquals(6,archive.getInt("format"))
        val phrase="synthetic passphrase 123"
        val restored=NaxaPersonalArchive.verifyOwner(NaxaPersonalArchive.open(NaxaPersonalArchive.seal(archive,phrase),phrase),owner)
        assertArrayEquals(pdf,NaxaBackupExamFile.bytes(restored.getJSONObject("personal_exam_file")))
        assertTrue(runCatching{NaxaPersonalArchive.verifyOwner(restored,other)}.isFailure)
        assertTrue(runCatching{NaxaPersonalArchive.snapshot(profile,owner,receipt=NaxaBackupReceipt.pack(owner,pdf),examFile=doc)}.isFailure)
        doc.put("sha256","0".repeat(64))
        assertTrue(runCatching{NaxaPersonalArchive.seal(archive,phrase)}.isFailure)
    }
    @Test fun prescriptionV5PreservesOriginalAndRefusesCrossOwnerPath(){
        val pdf="%PDF-1.4\nfixture\n%%EOF".toByteArray()
        val doc=NaxaBackupPrescription.pack(owner,"application/pdf",pdf)
        val archive=NaxaPersonalArchive.snapshot(JSONObject().put("id",owner),owner,prescription=doc)
        assertEquals(5,archive.getInt("format"))
        val phrase="synthetic passphrase 123"
        val decoded=NaxaPersonalArchive.open(NaxaPersonalArchive.seal(archive,phrase),phrase)
        assertArrayEquals(pdf,NaxaBackupPrescription.bytes(decoded.getJSONObject("personal_prescription")))
        assertEquals(3,NaxaBackupPrescription.safePath("$owner/$owner/fixture.pdf",owner,owner).size)
        assertTrue(runCatching{NaxaBackupPrescription.safePath("$owner/$owner/../fixture.pdf",owner,owner)}.isFailure)
        assertTrue(runCatching{NaxaBackupPrescription.safePath("other/$owner/fixture.pdf",owner,owner)}.isFailure)
        doc.put("sha256","0".repeat(64))
        assertTrue(runCatching{NaxaPersonalArchive.seal(archive,phrase)}.isFailure)
    }
    @Test fun receiptArchiveV4PreservesBytesAndRejectsTampering(){
        val pdf="%PDF-1.4\nfixture\n%%EOF".toByteArray()
        val receipt=NaxaBackupReceipt.pack(owner,pdf)
        val archive=NaxaPersonalArchive.snapshot(JSONObject().put("id",owner),owner,receipt=receipt)
        assertEquals(4,archive.getInt("format"))
        val phrase="synthetic passphrase 123"
        val raw=NaxaPersonalArchive.seal(archive,phrase)
        val decoded=NaxaPersonalArchive.verifyOwner(NaxaPersonalArchive.open(raw,phrase),owner)
        assertArrayEquals(pdf,NaxaBackupReceipt.bytes(decoded.getJSONObject("personal_receipt")))
        receipt.put("sha256","0".repeat(64))
        assertTrue(runCatching{NaxaPersonalArchive.seal(archive,phrase)}.isFailure)
        assertTrue(runCatching{NaxaBackupReceipt.pack(owner,"not a PDF".toByteArray())}.isFailure)
    }
    @Test fun indexIsOptInBoundedAndRejectsInjectedContent(){
        val profile=JSONObject().put("id",owner)
        val row=JSONObject().put("id",owner).put("statut","active").put("secret","excluded")
        val index=JSONObject().put("credit_requests",NaxaBackupIndex.section("credit_requests",listOf(row)))
        val archive=NaxaPersonalArchive.snapshot(profile,owner,index=index)
        assertEquals(3,archive.getInt("format"))
        assertFalse(archive.toString().contains("excluded"))
        val phrase="synthetic passphrase 123"
        assertEquals(3,NaxaPersonalArchive.open(NaxaPersonalArchive.seal(archive,phrase),phrase).getInt("format"))
        index.getJSONObject("credit_requests").getJSONArray("rows").getJSONObject(0).put("document","injection")
        assertTrue(runCatching{NaxaPersonalArchive.seal(archive,phrase)}.isFailure)
        val invalid=JSONObject().put("prescriptions",NaxaBackupIndex.section("prescriptions",listOf(row)))
        assertTrue(runCatching{NaxaBackupIndex.validate(invalid)}.isFailure)
    }
    @Test fun restoreAddressRejectsUnexpectedFieldsAndBlankAddresses(){
        val row=JSONObject().put("adresse_defaut"," Rue test ").put("ville_defaut","Douala").put("quartier","").put("repere_defaut","")
        assertEquals("Rue test",backupAddressFields(row).getString("adresse_defaut"))
        assertTrue(runCatching{backupAddressFields(JSONObject(row.toString()).put("latitude_defaut",4))}.isFailure)
        assertTrue(runCatching{backupAddressFields(JSONObject(row.toString()).put("adresse_defaut",""))}.isFailure)
        assertTrue(driveRetryableRead("GET",429))
        assertTrue(driveRetryableRead("GET",503))
        assertFalse(driveRetryableRead("POST",503))
        assertFalse(driveRetryableRead("GET",401))
    }
    @Test fun reusedDriveLimitsAreKept(){
        assertEquals("https://www.googleapis.com/auth/drive.file",naxaBackupDriveScope)
        val drive=NaxaBackupDriveClient(owner)
        assertEquals("aB_12-xy",drive.safeId("aB_12-xy"))
        for(bad in listOf("","../file","a'b","x?alt=media","a/b","a".repeat(201)))
            assertTrue(runCatching{drive.safeId(bad)}.isFailure)
        val data=ByteArray(8193)
        assertArrayEquals(data,drive.bounded(ByteArrayInputStream(data),8193))
        assertTrue(runCatching{drive.bounded(ByteArrayInputStream(data),8192)}.isFailure)
    }
}

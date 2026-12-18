package cm.naxa.app

import org.junit.Assert.*
import org.junit.Test

class NaxaDriveProfileAccessTest {
    private val owner = "f21d9ad2-9c94-48ed-96bf-27cdb7891788"
    private val scope = "0a49ee7d-68e2-47dc-8c95-c1318ca37a04"
    private fun profile(role: String, workspace: String, root: String = "client") =
        NaxaProfile(owner, root, true, role,
            activePharmacyId = if (workspace in setOf("pharmacy","livreur")) scope else null,
            activePartnerId = if (workspace == "partner") scope else null,
            activePartnerType = if (workspace == "partner") "professionnel_domicile" else null,
            activeWorkspace = workspace, activeCenterId = if (workspace == "medical_exams") scope else null)

    @Test fun authenticatedPersonalAccessDoesNotDependOnBusinessRole() {
        val profiles = listOf(profile("client","client"), profile("admin","admin","admin"),
            profile("livreur","livreur"), profile("support_agent","unresolved","support_agent"),
            profile("prestations","unresolved"), profile("future_role","unresolved"),
            profile("active_role_conflict","unresolved"), profile("exam_scope_ambiguous","unresolved"),
            profile("partner_context_unresolved","unresolved"), profile("active_role_unresolved","unresolved")) +
            listOf("promoteur","pharmacie","caisse","responsable","comptable","pharmacien",
                "gestionnaire_stock","magasinier","livreur").map { profile(it,"pharmacy") } +
            listOf("owner","manager","operator").map { profile(it,"partner") } +
            listOf("directeur","personnel_examen").map { profile(it,"medical_exams") }
        for (p in profiles) {
            val access = requireNotNull(naxaDriveProfileAccess(p))
            assertEquals(p.effectiveRole == "client" && p.activeWorkspace == "client", access.clientOptions)
            val expectedInstitution = when {
                p.activeWorkspace == "pharmacy" && p.effectiveRole == "promoteur" -> "pharmacy"
                p.activeWorkspace == "partner" && p.effectiveRole == "owner" -> "partner"
                p.activeWorkspace == "medical_exams" && p.effectiveRole == "directeur" -> "medical_exams"
                else -> null
            }
            assertEquals(expectedInstitution, access.institutionKind)
            requireNaxaDriveProfileSession(p,p.copy())
        }
        assertEquals(24, profiles.size)
        assertNotNull(naxaDriveProfileAccess(profile("owner","partner").copy(activePartnerType="parapharmacie")))
        assertFalse(requireNotNull(naxaDriveProfileAccess(profile("client","client","admin"))).clientOptions)
    }

    @Test fun guestUnverifiedAndMalformedOwnerCannotOpenBackup() {
        val p=profile("client","client")
        assertNull(naxaDriveProfileAccess(null))
        assertNull(naxaDriveProfileAccess(p.copy(ageVerified=false)))
        assertNull(naxaDriveProfileAccess(p.copy(userId="not-an-id")))
    }

    @Test fun anyIdentityOrBusinessContextChangeInvalidatesOpenPanel() {
        val p=profile("owner","partner")
        val changed=listOf(null,p.copy(ageVerified=false),p.copy(userId=scope),p.copy(role="admin"),
            p.copy(activeRole="operator"),p.copy(activeWorkspace="client"),p.copy(activePartnerId=owner),
            p.copy(activePartnerType="parapharmacie"),p.copy(activePharmacyId=scope),
            p.copy(activeCenterId=scope))
        changed.forEach { assertTrue(runCatching { requireNaxaDriveProfileSession(p,it) }.isFailure) }
    }

    @Test fun personalProjectionNeverIncludesRoleOrThirdPartyRecords() {
        val source=org.json.JSONObject().put("id",owner).put("first_name","Test").put("last_name","Profile")
            .put("role","admin").put("access_token","synthetic").put("patients",org.json.JSONArray())
            .put("pharmacy_id",scope).put("username","synthetic")
        val archive=NaxaPersonalArchive.snapshot(source,owner)
        assertEquals("personal_profile_only",archive.getString("coverage"))
        assertEquals(setOf("id","first_name","last_name"),archive.getJSONObject("records").keys().asSequence().toSet())
        assertTrue(runCatching { NaxaPersonalArchive.snapshot(source,scope) }.isFailure)
    }
}

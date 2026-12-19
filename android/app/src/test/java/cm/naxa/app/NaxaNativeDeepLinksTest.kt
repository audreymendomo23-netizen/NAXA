package cm.naxa.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NaxaNativeDeepLinksTest {
    @Test fun accessInvitationUsesOnlyTheExactPathAndToken() {
        val token="4a".repeat(32)
        val path="/invitation/acces?token="+token
        listOf("guest","client","admin","partner","pharmacy","medical_exams").forEach {
            assertEquals(token,(NaxaNativeDeepLinks.resolve(path,it) as NaxaNativeDeepLink.AccessInvitation).token)
        }
        val canonical="/invitation/acces#token="+token
        assertEquals(token,(NaxaNativeDeepLinks.resolve(canonical,"guest") as NaxaNativeDeepLink.AccessInvitation).token)
        listOf(path+"&token="+token,path+"#section",path+"#token="+token,canonical+"&token="+token,
            "/invitation/acces#token=%34"+token.drop(1),"/invitation/%61cces#token="+token,"/invitation/%61cces?token="+token,
            "/invitation/acces?token=short","/invitation/acces?next=https%3A%2F%2Fexample.org").forEach {
            assertTrue(NaxaNativeDeepLinks.resolve(it,"client") is NaxaNativeDeepLink.Unsupported)
        }
        val legacy="12345678-1234-4234-8234-123456789abc"
        listOf("livreur","personnel-examen").forEach {
            assertTrue(NaxaNativeDeepLinks.resolve("/invitation/"+it+"?token="+legacy,"client")
                is NaxaNativeDeepLink.Invitation)
        }
    }
    @Test fun verifiedAppLinkPassesOnlyAnInvitationFragment() {
        val token = "4a".repeat(32)
        val host = "official.example"
        val path = "/invitation/acces"
        fun open(scheme:String="https", authority:String=host, target:String=path, query:String?=null, fragment:String?="token="+token) =
            NativeAccessInvitationPolicy.inboundMarketPath(scheme,authority,host,target,query,fragment)
        assertEquals(path+"#token="+token,open())
        assertEquals(path+"?token="+token,open(query="token="+token,fragment=null))
        assertEquals(null,open(scheme="http"))
        assertEquals(null,open(authority="official.example.evil.invalid"))
        assertEquals(null,open(authority="other@official.example"))
        assertEquals(null,open(target="/notifications"))
        assertEquals(null,open(query="token="+token))
        assertEquals(null,open(fragment="token=%34"+token.drop(1)))
        assertEquals(null,open(fragment="token="+token+"&extra=1"))
    }
    @Test fun whatsAppHandoffNeverMeansSent() {
        val safe="https://wa.me/237612345678?text=Bonjour%20NAXA"
        assertEquals(safe,NativeAccessInvitationPolicy.whatsAppUrl(safe))
        listOf("http://wa.me/237612345678?text=message","https://wa.me.example.org/237612345678?text=message",
            "https://wa.me@evil.example/237612345678?text=message","https://wa.me:443/237612345678?text=message",
            safe+"&next=https://example.com",safe+"#fragment").forEach {
                assertEquals(null,NativeAccessInvitationPolicy.whatsAppUrl(it))
        }
        assertEquals(null,NativeAccessInvitationPolicy.maskedPhone("+237 612 34 56 78"))
        assertEquals("••••5678",NativeAccessInvitationPolicy.maskedPhone("••••5678"))
        assertEquals("En attente",NativeAccessInvitationPolicy.statusLabel("pending"))
        assertEquals("Envoi confirmé",NativeAccessInvitationPolicy.statusLabel("sent"))
        assertEquals("État indisponible",NativeAccessInvitationPolicy.statusLabel("opened"))
    }
    @Test fun staffInvitationScopesUseActiveVerifiedEstablishmentOnly() {
        val id="f21d9ad2-9c94-48ed-96bf-27cdb7891788"
        val pharmacy=NaxaProfile(id,"promoteur",true,activePharmacyId=id)
        val para=pharmacy.copy(activeWorkspace="partner",activePharmacyId=null,activePartnerId=id,activePartnerType="parapharmacie")
        assertEquals(NativeInvitationScope("pharmacy",id,"staff"),nativeStaffInvitationScope(pharmacy))
        assertEquals(NativeInvitationScope("partner",id,"staff",partnerType="parapharmacie"),nativeStaffInvitationScope(para))
        assertEquals("partner",nativeStaffInvitationScope(para.copy(activeRole="responsable"))?.workspace)
        assertEquals(null,nativeStaffInvitationScope(para.copy(activePartnerType="professionnel_domicile")))
        assertEquals(null,nativeStaffInvitationScope(para.copy(activePartnerType="bebe_maman")))
        assertEquals(null,nativeStaffInvitationScope(para.copy(activeRole="gestionnaire_stock")))
        assertEquals(null,nativeStaffInvitationScope(para.copy(activeRole="livreur")))
        assertEquals(null,nativeStaffInvitationScope(para.copy(ageVerified=false)))
        assertEquals(null,nativeStaffInvitationScope(para.copy(activePartnerId=null)))
        assertEquals(null,nativeStaffInvitationScope(pharmacy.copy(activePharmacyId=null)))
        assertTrue(runCatching{NativeInvitationScope("partner",id,"staff",partnerType="professionnel_domicile")}.isFailure)
    }

    @Test fun onlyRolesReturnedByEnabledServerCapabilityCanBeOffered() {
        val requested=listOf("caisse","preparateur","agent_accueil","livreur","inconnu","caisse")
        assertEquals(listOf("caisse","preparateur","agent_accueil"),inviteServerRoles(true,requested))
        assertTrue(inviteServerRoles(false,requested).isEmpty())
        assertTrue(inviteServerRoles("true",requested).isEmpty())
        assertTrue(inviteServerRoles(true,emptyList()).isEmpty())
        assertEquals(listOf("caisse"),inviteServerRoles(true,listOf("caisse")))
    }

    @Test fun sectionRequiresActualRole() {
        val user="f21d9ad2-9c94-48ed-96bf-27cdb7891788"
        val accountant=NaxaProfile(user,"comptable",true,activePharmacyId=user)
        val manager=NaxaProfile(user,"promoteur",true)
        val advisor=NaxaProfile(user,"pharmacien",true,activePharmacyId=user)
        val client=NaxaProfile(user,"client",true)
        assertTrue(canOpenModule(accountant,ModuleRoute("office","REPORTS")))
        assertFalse(canOpenModule(accountant,ModuleRoute("office","RIGHTS")))
        assertFalse(canOpenModule(manager,ModuleRoute("office","REPORTS")))
        assertTrue(canOpenModule(manager,ModuleRoute("office","RIGHTS")))
        assertTrue(canOpenModule(advisor,ModuleRoute("tools","FOLLOW")))
        assertFalse(canOpenModule(advisor,ModuleRoute("tools","SECURITY")))
        assertFalse(canOpenModule(manager,ModuleRoute("reports","TERMS")))
        assertFalse(canOpenModule(client,ModuleRoute("govern","SETTINGS")))
        assertFalse(canOpenModule(accountant.copy(ageVerified=false),ModuleRoute("office","REPORTS")))
    }
    @Test fun exactWorkspaceOnly() {
        assertEquals(32,workspaceLinks.size)
        assertEquals("pharmacy" to "office.RECONCILIATION",workspaceLinks["/pharmacie/comptable/rapprochements"])
        assertEquals("pharmacy" to "office.INSURERS",workspaceLinks["/pharmacie/comptable/creances-bordereaux"])
        workspaceLinks.forEach { (path, pair) ->
            val (space,target) = pair
            assertEquals(NaxaNativeDeepLink.Module(target.substringBefore('.'),target.substringAfter('.', "")),
                NaxaNativeDeepLinks.resolve(path,space))
            listOf("guest","client","admin","medical_exams","pharmacy","partner").filterNot { it == space }.forEach {
                assertTrue(path,NaxaNativeDeepLinks.resolve(path,it) is NaxaNativeDeepLink.Unsupported)
            }
        }
    }
    @Test fun partnerOperationsValidation() {
        assertEquals("2.5",PartnerOperationsValidation.delta("2,5")?.toPlainString())
        assertEquals(null,PartnerOperationsValidation.delta("1.0002"))
        assertEquals(null,PartnerOperationsValidation.delta("NaN"))
        assertEquals(null,PartnerOperationsValidation.delta("1000001"))
        assertFalse(PartnerOperationsValidation.allowedAssociation("bebe-maman",true))
        assertFalse(PartnerOperationsValidation.allowedAssociation("suivi",true))
        assertTrue(PartnerOperationsValidation.allowedAssociation("suivi",false))
        assertTrue(PartnerOperationsValidation.allowedAssociation("parapharmacie",true))
    }
    @Test fun personalLinks() {
        mapOf("/assistance" to SupportRoute,"/achats/credit/suivi" to ClientCreditRoute,
            "/client/profil/apparence" to DisplayRoute,"/faq" to HelpRoute,"/aide" to HelpRoute).forEach { (path,page) ->
            assertEquals(NaxaNativeDeepLink.ClientPage(page),NaxaNativeDeepLinks.resolve(path,"client"))
            assertTrue(NaxaNativeDeepLinks.resolve(path,"admin") is NaxaNativeDeepLink.Unsupported)
        }
    }
    @Test
    fun notificationsAreAvailableFromEveryAuthenticatedWorkspace() {
        listOf("client", "admin", "pharmacy", "medical_exams", "unresolved").forEach { workspace ->
            assertTrue(
                NaxaNativeDeepLinks.resolve("/notifications", workspace) is NaxaNativeDeepLink.Notifications
            )
        }
    }

    @Test
    fun adminRouteRequiresAdminWorkspace() {
        assertTrue(
            NaxaNativeDeepLinks.resolve("/admin", "admin") is NaxaNativeDeepLink.AdminDashboard
        )
        assertTrue(
            NaxaNativeDeepLinks.resolve("/admin", "client") is NaxaNativeDeepLink.Unsupported
        )
        assertTrue(
            NaxaNativeDeepLinks.resolve("/admin/pilotage", "admin") == NaxaNativeDeepLink.Module("reports","")
        )
    }

    @Test
    fun clientRoutesResolveOnlyInClientWorkspace() {
        assertEquals(
            NaxaNativeDeepLink.ClientTab(2),
            NaxaNativeDeepLinks.resolve("/scanner", "client")
        )
        assertEquals(
            NaxaNativeDeepLink.ClientTab(3),
            NaxaNativeDeepLinks.resolve("/achats", "client")
        )
        assertTrue(
            NaxaNativeDeepLinks.resolve("/scanner", "pharmacy") is NaxaNativeDeepLink.Unsupported
        )
        assertTrue(
            NaxaNativeDeepLinks.resolve("/profil", "medical_exams") is NaxaNativeDeepLink.Unsupported
        )
    }

    @Test
    fun searchQueryIsPreservedButBounded() {
        val result = NaxaNativeDeepLinks.resolve("/resultats?q=paracetamol", "client")
        assertEquals(NaxaNativeDeepLink.ClientTab(1, "paracetamol"), result)

        val longQuery = "x".repeat(150)
        val bounded = NaxaNativeDeepLinks.resolve("/recherche?q=$longQuery", "client")
        assertEquals(120, (bounded as NaxaNativeDeepLink.ClientTab).query?.length)
    }

    @Test
    fun externalAndTraversalLinksAreRejected() {
        val rejected = listOf(
            "https://evil.example",
            "//evil.example/path",
            "/%2e%2e/admin",
            "/client/../admin",
            "/admin\\\\settings",
            "/admin%5csettings",
            "javascript:alert(1)"
        )
        rejected.forEach { value ->
            assertTrue(
                "$value must be rejected",
                NaxaNativeDeepLinks.resolve(value, "admin") is NaxaNativeDeepLink.Unsupported
            )
        }
    }

    @Test
    fun professionalPathsDoNotFallThroughToClientNavigation() {
        listOf("/pharmacie/livreur", "/centre-examens/agenda", "/partenaire/examens")
            .forEach { path ->
                val result = NaxaNativeDeepLinks.resolve(path, "client")
                assertFalse(result is NaxaNativeDeepLink.ClientTab)
                assertTrue(result is NaxaNativeDeepLink.Unsupported)
            }
    }
    @Test fun invitationLinksRouteOnlyToTheVerifiedClientWorkspace() {
        val token = "f21d9ad2-9c94-48ed-96bf-27cdb7891788"
        for (kind in listOf("livreur", "personnel-examen")) {
            val path = "/invitation/$kind?token=$token"
            val result = NaxaNativeDeepLinks.resolve(path, "client")
            // Loopback builds must reject HTTP invitations, even on their own origin.
            val origin = BuildConfig.NAXA_BASE_URL.trimEnd('/')
            if (java.net.URI(origin).scheme == "https") {
                assertTrue(result is NaxaNativeDeepLink.Invitation)
                assertEquals(origin + path, (result as NaxaNativeDeepLink.Invitation).raw)
            } else {
                assertTrue(result is NaxaNativeDeepLink.Unsupported)
            }
            val cloudflare = "https://naxa-plus.naxa-home.workers.dev"
            val validated = requireNotNull(invitationLink(cloudflare + path, cloudflare))
            assertEquals(token, validated.token)
            assertEquals(kind == "personnel-examen", validated.center)
            assertEquals(null, invitationLink("http://naxa-plus.naxa-home.workers.dev" + path, cloudflare))
            assertEquals(null, invitationLink("https://other.invalid" + path, cloudflare))
            for (workspace in listOf("guest", "admin", "pharmacy", "medical_exams", "partner")) {
                assertTrue(NaxaNativeDeepLinks.resolve(path, workspace) is NaxaNativeDeepLink.Unsupported)
            }
            assertTrue(NaxaNativeDeepLinks.resolve("/invitation/$kind?token=invalid", "client") is NaxaNativeDeepLink.Unsupported)
        }
    }
}

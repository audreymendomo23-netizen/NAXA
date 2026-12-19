package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal val LocalModules = staticCompositionLocalOf<List<WorkspaceAction>> { emptyList() }

internal fun availableModules(p: NaxaProfile) = buildMap<String, String> {
    if (!p.ageVerified) return@buildMap
    val admin = NaxaNativeRole.supportsAdminWorkspace(p.effectiveRole, p.activeWorkspace)
    if (NaxaNativeRole.supportsClientWorkspace(p.effectiveRole, p.activeWorkspace)) {
        put("payment", "Moyen de paiement")
        put("language", "Langue")
    }
    if (admin) {
        put("partner-universes", "Rattachements aux univers")
        put("staff", "Équipe et messagerie")
        put("settlements", "Règlements promoteurs")
        put("channels", "Comptes de règlement")
    }
    if (partnerMerchantAllowed(p)) put("merchant","Encaissements partenaire")
    if (p.activeWorkspace=="pharmacy" && p.role=="promoteur" && p.effectiveRole=="promoteur")
        put("receipts","Reçus d’abonnement")
    if (pharmacyToolsAllowed(p)) put("tools", "Services de l’officine")
    if (pilotageAllowed(p)) put("reports", "Pilotage et rapports")
    if (p.activeWorkspace == "pharmacy" && p.effectiveRole in setOf("promoteur","responsable","pharmacie","comptable"))
        put("office", "Finances et habilitations")
    if (centerAssistantAllowed(p)) put("assistant", "Assistant du centre")
    if (NaxaNativeRole.supportsPartnerWorkspace(p.effectiveRole,p.activeWorkspace,p.activePartnerId)) {
        if (p.activePartnerType == "professionnel_domicile") put("reminders","Rappels de prestations")
        if (p.effectiveRole in setOf("owner","manager")) put("exams","Centres et rendez-vous")
    }
    if(partnerParapharmacyAllowed(p)) {
        put("partner-catalogue","Catalogue et stock")
        if(p.effectiveRole in setOf("promoteur","responsable")) put("partner-team","Affectations")
    }
    put("follow", "Suivi professionnel")
    put("govern", if (admin) "Administration et alertes" else "Mes cumuls")
}

internal fun canOpenModule(profile:NaxaProfile, route:ModuleRoute):Boolean {
    if (route.id !in availableModules(profile)) return false
    if (route.section.isEmpty()) return true
    return when (route.id) {
        "office" -> OfficeSection.entries.any { it.name == route.section && it.allows(profile) }
        "tools" -> pharmacyTools(profile).any { it.name == route.section }
        "govern" -> NaxaNativeRole.supportsAdminWorkspace(profile.effectiveRole,profile.activeWorkspace) &&
            GovernanceSection.entries.any { it.name == route.section }
        "reports" -> route.section == "REPORT" || (profile.activeWorkspace == "admin" && route.section in setOf("TERMS","ORDERS"))
        else -> false
    }
}

@Composable
internal fun ModulePage(id: String, source: NativeOperations, back: () -> Unit, initial:String = "") {
    val p = source.profile
    if (id !in availableModules(p)) {
        LaunchedEffect(id) { back() }
        return
    }
    var office by remember(source, id) { mutableStateOf<String?>(null) }
    val choose = p.effectiveRole == "promoteur" && p.activeWorkspace == "pharmacy" &&
        id in setOf("tools","office")
    if (choose && office == null) {
        Column(Modifier.fillMaxSize()) {
            TextButton(back) { Text("Retour") }
            PharmacyPicker(source) { office = it.getString("id") }
        }
        return
    }
    val ops = remember(source, office) {
        if (choose) NativeOperations(source.auth, p.copy(activePharmacyId = office)) else source
    }
    Box(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
        when (id) {
            "payment", "language" -> ClientPreferences(p.userId, id, back)
            "settlements","channels" -> SettlementsPage(ops, id=="channels", back)
            "merchant" -> PartnerMerchantPage(ops, back)
            "receipts" -> PromoterReceiptPage(ops, back)
            "partner-universes","partner-catalogue","partner-team" -> PartnerAdministrationModule(id,ops,back)
            "staff" -> StaffSupportPage(ops, back)
            "govern" -> GovernancePage(ops, back, initial)
            "assistant", "exams", "reminders" -> ClinicalOperationsPage(id, ops, back)
            "follow" -> FollowUpPage(ops, back)
            "reports" -> PilotagePage(ops, back, initial)
            "office" -> OfficePage(ops, back, initial)
            "tools" -> PharmacyToolsPage(ops, back, initial)
        }
    }
}

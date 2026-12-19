package cm.naxa.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class NativeAdminSection(
    val title: String,
    val subtitle: String,
    val modules: List<Pair<String, String>>
)

private val nativeAdminSections = listOf(
    NativeAdminSection(
        "Gestion des pharmacies",
        "Dossiers, conformité et état des établissements.",
        listOf(
            "Dossiers pharmacie" to "Consultation des dossiers et de leurs étapes de validation.",
            "Documents et attestations" to "Contrôle des fichiers réellement reçus et des pièces validées.",
            "État des établissements" to "Visibilité, activation, suspension et historique.",
            "Réseau et couverture" to "Répartition géographique et indicateurs réels du réseau."
        )
    ),
    NativeAdminSection(
        "Promoteurs",
        "Gestion des propriétaires et de leur réseau de pharmacies.",
        listOf(
            "Dossiers Promoteur" to "Identité professionnelle et état du dossier.",
            "Abonnements" to "Échéances, montants dus et état de validité.",
            "Preuves de paiement" to "Rapprochement des preuves et revue manuelle.",
            "Affectations" to "Contrôle du réseau et des fonctions déléguées."
        )
    ),
    NativeAdminSection(
        "Partenaires et univers",
        "Structures partenaires, services et règles de publication.",
        listOf(
            "Registre des partenaires" to "Structures, catégories, rattachements et état.",
            "Univers NAXA" to "Pharmacie, dispositifs médicaux, examens et prestations autorisés.",
            "Publications" to "Contrôle des produits, fiches et offres avant diffusion.",
            "Restrictions commerciales" to "Respect des univers suspendus ou sans publicité."
        )
    ),
    NativeAdminSection(
        "Paiements",
        "Contrôle des intentions, preuves et confirmations financières.",
        listOf(
            "Files de rapprochement" to "Preuves débit/crédit à rapprocher par transaction.",
            "Revue manuelle" to "Dossiers ambigus, incomplets ou contradictoires.",
            "Reçus NAXA" to "Reçus durables et statut de confirmation.",
            "Journal financier" to "Historique des décisions et des changements d’état."
        )
    ),
    NativeAdminSection(
        "Marketplace et réservations",
        "Suivi des demandes, réservations et opérations de livraison.",
        listOf(
            "Réservations" to "État des dossiers Marketplace et historique.",
            "Paiements" to "Confirmation financière distincte de l’inscription POS.",
            "Mouvements de stock" to "Contrôle des débits, restitutions et allocations.",
            "Livraisons" to "Missions, statuts et incidents signalés."
        )
    ),
    NativeAdminSection(
        "Rapports et sécurité",
        "Pilotage du réseau, traçabilité et contrôles d’accès.",
        listOf(
            "Indicateurs BI" to "KPI calculés à partir des données réelles, hors démos.",
            "Journal d’audit" to "Actions administratives, acteur, horodatage et cible.",
            "Rapports et exports" to "Fichiers générés selon les droits Admin.",
            "Sécurité et accès" to "État des comptes, habilitations et alertes."
        )
    )
)

@Composable
internal fun NativeAdminWorkspaceScreen(
    repository: AdminDashboardRepository,
    operations: NativeOperations,
    deepLinkNotice: String?,
    onOpenNotifications: () -> Unit,
    onProfile: () -> Unit = {},
    onLogout: () -> Unit
) {
    var selectedSection by rememberSaveable { mutableIntStateOf(0) }
    val destinations = listOf(
        WorkspaceDestination("Vue", Icons.Outlined.Dashboard, Icons.Rounded.Dashboard)
    ) + nativeAdminSections.map {
        workspaceDestination(it.title)
    } + administrationPages.keys.map { workspaceDestination(it) } + workspaceDestination("Abonnements partenaires")
    val sections=androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    NaxaWorkspaceScaffold(
        title = "Administration",
        destinations = destinations,
        selected = selectedSection,
        onSelect = { selectedSection = it },
        menuActions = listOf(
            WorkspaceAction("Mon profil",onProfile),
            WorkspaceAction("Notifications", onOpenNotifications),
            WorkspaceAction("Se déconnecter", onLogout)
        )
    ) { innerPadding ->
        NaxaReadingPane(Modifier.fillMaxSize().padding(innerPadding)) {
            sections.SaveableStateProvider(selectedSection) {
                if (selectedSection == 0) {
                    NativeAdminDashboardScreen(
                        repository = repository,
                        deepLinkNotice = deepLinkNotice,
                        onOpenNotifications = onOpenNotifications,
                        onLogout = onLogout
                    )
                } else if (selectedSection == destinations.lastIndex) {
                    SubscriptionPage(operations)
                } else if (selectedSection > nativeAdminSections.size) {
                    val page = administrationPages.entries.elementAt(selectedSection - nativeAdminSections.size - 1)
                    RegisterPage(operations,page.value,page.key)
                } else {
                    val section = nativeAdminSections[selectedSection - 1]
                    val source = when (selectedSection) {
                        1 -> Register.OFFICE
                        2 -> Register.PROMOTERS
                        3 -> Register.PARTNER
                        4 -> Register.PAYMENTS
                        5 -> Register.ORDERS
                        else -> Register.AUDIT
                    }
                    when (selectedSection) {
                        2 -> PromoterContracts(operations)
                        3 -> RegisterPage(operations, source, section.title) { AdminUniverseStatus(operations) }
                        6 -> RegisterPage(operations, source, "Journal d’audit") { NetworkReport(operations) }
                        else -> RegisterPage(operations, source, section.title)
                    }
                }
            }
        }
    }
}

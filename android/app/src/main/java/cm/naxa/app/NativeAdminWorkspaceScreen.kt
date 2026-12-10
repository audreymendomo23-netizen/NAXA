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
import androidx.compose.material.icons.outlined.ViewModule
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.ViewModule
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
    deepLinkNotice: String?,
    onOpenNotifications: () -> Unit,
    onLogout: () -> Unit
) {
    var selectedSection by rememberSaveable { mutableIntStateOf(0) }
    val destinations = listOf(
        WorkspaceDestination("Vue", Icons.Outlined.Dashboard, Icons.Rounded.Dashboard)
    ) + nativeAdminSections.map {
        WorkspaceDestination(it.title, Icons.Outlined.ViewModule, Icons.Rounded.ViewModule)
    }
    NaxaWorkspaceScaffold(
        title = "Administration",
        destinations = destinations,
        selected = selectedSection,
        onSelect = { selectedSection = it },
        menuActions = listOf(
            WorkspaceAction("Notifications", onOpenNotifications),
            WorkspaceAction("Se déconnecter", onLogout)
        )
    ) { innerPadding ->
        NaxaReadingPane(Modifier.fillMaxSize().padding(innerPadding)) {
            if (selectedSection == 0) {
                NativeAdminDashboardScreen(
                    repository = repository,
                    deepLinkNotice = deepLinkNotice,
                    onOpenNotifications = onOpenNotifications,
                    onLogout = onLogout
                )
            } else {
                val section = nativeAdminSections[selectedSection - 1]
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(section.title, color = NaxaInk, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    Text(section.subtitle, color = NaxaMuted, fontSize = 13.sp)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = NaxaAmber),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            "Les opérations de cette rubrique sont accessibles depuis l’administration Web.",
                            Modifier.padding(14.dp),
                            color = NaxaOnAmber,
                            fontSize = 12.sp
                        )
                    }
                    section.modules.forEach { (title, description) ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = NaxaCard),
                            shape = RoundedCornerShape(15.dp)
                        ) {
                            Column(
                                Modifier.fillMaxWidth().padding(15.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(title, color = NaxaInk, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(description, color = NaxaMuted, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

package cm.naxa.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*

internal fun workspaceDestination(title: String): WorkspaceDestination {
    val icon = when (title) {
        "Vue réseau", "Tableau", "Pilotage", "Synthèse", "Accueil" -> Icons.Rounded.Dashboard
        "Pharmacies", "Gestion des pharmacies", "Catalogue" -> Icons.Rounded.LocalPharmacy
        "Équipe", "Patients", "Promoteurs" -> Icons.Rounded.Groups
        "Abonnement", "Paiements", "Recettes", "Dépenses" -> Icons.Rounded.Payments
        "Historique", "Clôture" -> Icons.Rounded.History
        "Stock", "Inventaire", "Inventaires", "Rangement" -> Icons.Rounded.Inventory2
        "Réception", "Réceptions", "Opérations" -> Icons.Rounded.LocalShipping
        "Rapports", "Rapports et sécurité" -> Icons.Rounded.Insights
        "Comptoir" -> Icons.Rounded.PointOfSale
        "Ordonnances", "Dossier", "Tickets" -> Icons.Rounded.ReceiptLong
        "Péremptions", "Vigilance" -> Icons.Rounded.NotificationImportant
        "Commandes", "Préparation", "Marketplace et réservations" -> Icons.Rounded.ShoppingBag
        "Paramètres", "Gestion" -> Icons.Rounded.Settings
        "Agenda" -> Icons.Rounded.CalendarMonth
        "Dispensation", "Services", "Partenaires et univers" -> Icons.Rounded.MedicalServices
        "Examens" -> Icons.Rounded.Science
        "Résultats", "Rapprochements", "Validations" -> Icons.Rounded.FactCheck
        else -> Icons.Rounded.Inbox
    }
    val shortTitle = when (title) {
        "Gestion des pharmacies" -> "Officines"
        "Partenaires et univers" -> "Partenaires"
        "Marketplace et réservations" -> "Réservations"
        "Rapprochements" -> "Contrôles"
        else -> title
    }
    return WorkspaceDestination(shortTitle, icon)
}

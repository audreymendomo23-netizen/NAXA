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
        "Plan comptable", "Comptabilité du centre", "Clôtures", "Contrôles de clôture" -> Icons.Rounded.AccountBalance
        "Messagerie du centre" -> Icons.Rounded.Forum
        "Équipements", "Maintenance" -> Icons.Rounded.Build
        "Sécurité", "Journal d’audit" -> Icons.Rounded.Security
        "Mon service", "Gardes" -> Icons.Rounded.Schedule
        "Rappels de lots", "Rejets et relances" -> Icons.Rounded.Warning
        "Géolocalisation", "Zones de livraison" -> Icons.Rounded.Place
        "Livraisons", "Commandes fournisseurs" -> Icons.Rounded.LocalShipping
        "Documents", "Créances et bordereaux" -> Icons.Rounded.Description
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

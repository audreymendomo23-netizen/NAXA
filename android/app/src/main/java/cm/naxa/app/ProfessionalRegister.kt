package cm.naxa.app

import cm.naxa.app.Register.*

/** Routes are scoped by workspace first, since center and pharmacy roles overlap. */
internal fun professionalRegister(workspace: String, role: String, title: String): Register? {
    if (workspace == "medical_exams") return when (title) {
        "Tableau", "Patients" -> APPOINTMENTS
        "Agenda" -> SLOTS
        "Examens" -> EXAMS
        "Résultats" -> RESULTS
        "Équipe" -> STAFF
        "Rapports" -> JOURNAL
        else -> null
    }
    if (workspace == "partner") return when (title) {
        "Tableau", "Dossier" -> PARTNER
        "Services" -> SERVICES
        "Demandes" -> PARTNER_PAYMENTS
        "Équipe" -> PARTNER_TEAM
        "Rapports" -> MOVEMENTS
        else -> null
    }
    if (workspace != "pharmacy") return null
    return when (role) {
        "promoteur" -> when (title) {
            "Vue réseau", "Pharmacies" -> OFFICE
            "Équipe" -> TEAM
            "Abonnement" -> PLANS
            "Rapports" -> SALES
            else -> null
        }
        "pharmacie" -> when (title) {
            "Accueil", "Gestion" -> OFFICE
            "Commandes" -> ORDERS
            "Stock" -> LOTS
            "Équipe" -> TEAM
            else -> null
        }
        "responsable" -> when (title) {
            "Pilotage" -> ORDERS
            "Validations" -> CREDIT
            "Équipe" -> TEAM
            "Opérations" -> DELIVERIES
            "Rapports" -> SALES
            else -> null
        }
        "caisse" -> when (title) {
            "Comptoir" -> TILLS
            "Paiements" -> PICKUPS
            "Tickets", "Historique" -> SALES
            "Clôture" -> CASH_LOG
            else -> null
        }
        "comptable" -> when (title) {
            "Synthèse", "Recettes" -> SALES
            "Rapprochements" -> PAYMENTS
            "Dépenses" -> COSTS
            "Rapports" -> CASH_LOG
            else -> null
        }
        "pharmacien" -> when (title) {
            "Accueil" -> CONSULTS
            "Ordonnances" -> SCRIPTS
            "Dispensation" -> PREPARATIONS
            "Catalogue", "Vigilance" -> LOTS
            else -> null
        }
        "gestionnaire_stock", "magasinier" -> when (title) {
            "Accueil" -> PURCHASES
            "Réception", "Réceptions" -> RECEIPTS
            "Rangement", "Péremptions" -> LOTS
            "Inventaire", "Inventaires" -> COUNTS
            "Préparation" -> ORDERS
            else -> null
        }
        else -> null
    }
}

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
        "Demandes" -> PARTNER_ORDERS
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

internal val accountingPages = mapOf(
        "Clôtures" to Register.PERIOD,
        "Contrôles de clôture" to Register.CONTROL,
        "Créances et bordereaux" to Register.CLAIM,
        "Rejets et relances" to Register.REJECT,
        "Documents" to Register.DOC,
        "Journal d’audit" to Register.LEDGER
)

internal val administrationPages = mapOf(
        "Produits" to Register.PRODUCTS,
        "Univers" to Register.UNIVERSES,
        "Gardes" to Register.DUTY,
        "Géolocalisation" to Register.GEO,
        "Professionnels de santé" to Register.PROS,
        "Zones de livraison" to Register.ZONES,
        "Suivi des examens" to Register.TRACK,
        "Configuration des univers" to Register.FLAGS,
        "Offres de soins" to Register.HOME_OFFERS,
        "Interventions" to Register.HOME_REQUESTS,
        "Équipements" to Register.EQUIPMENT,
        "Sécurité" to Register.INCIDENT,
        "Comptabilité du centre" to Register.FINANCE,
        "Livraisons" to DELIVERIES, "Catalogue des partenaires" to SERVICES
)

internal fun additionalRegisters(workspace: String, role: String): Map<String,Register> = buildMap {
    if (workspace == "pharmacy") {
        when (role) {
            "comptable" -> { put("Mon service",ACCOUNT_SHIFT); putAll(accountingPages) }
            "pharmacien" -> put("Mon service",PHARMACIST_SHIFT)
            "gestionnaire_stock","magasinier" -> put("Mon service",STOCK_SHIFT)
        }
        if (role in setOf("pharmacien","comptable","gestionnaire_stock","responsable","promoteur"))
            put("Rappels de lots", RECALL)
        if (role in setOf("promoteur","pharmacien","responsable","caisse","comptable")) {
            put("Dossiers d’assurance",INSURANCE)
            put("Événements d’assurance",COVER_EVENTS)
            put("Conventions",CONVENTIONS)
        }
        if (role == "promoteur") {
            put("Transferts et écarts",MOVEMENTS)
            put("Livraisons",DELIVERIES)
            put("Crédits",CREDIT)
            put("Paiements",PAYMENTS)
            put("Caisses",TILLS)
        }
        if (role == "gestionnaire_stock") {
            put("Commandes fournisseurs", PURCHASES)
            put("Réservations", ORDERS)
            put("Historique des lots", LOTS)
        }
    }
    if (workspace == "medical_exams") {
        if (role in setOf("directeur","caissier","comptable")) put("Comptabilité du centre",FINANCE)
        if (role in setOf("directeur","caissier","technicien_laboratoire","biologiste","manipulateur_imagerie","radiologue","responsable_qualite")) {
            put("Équipements",EQUIPMENT)
            put("Maintenance",MAINTENANCE)
        }
        if (role in setOf("directeur","caissier","comptable","accueil","technicien_laboratoire","biologiste",
                "manipulateur_imagerie","radiologue","responsable_qualite","responsable_securite")) {
            put("Messagerie du centre",THREAD)
            put("Sécurité",INCIDENT)
        }
    }
}

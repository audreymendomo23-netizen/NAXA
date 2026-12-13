package cm.naxa.app

import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale

internal fun pilotageAllowed(profile: NaxaProfile): Boolean = with(profile) {
    NaxaNativeRole.supportsAdminWorkspace(effectiveRole, activeWorkspace) ||
        (activeWorkspace == "pharmacy" && effectiveRole in setOf("promoteur", "responsable", "caisse"))
}

internal fun JSONObject.pilotValue(key: String): String =
    if (isNull(key)) "—" else get(key).toString().ifBlank { "—" }

internal fun JSONObject.validityLabel(): String = when {
    opt("promoteur_actif") != true || optString("statut") in setOf("resilie", "resiliee", "suspendu") -> "Inactif"
    listOf("abonnement_id", "convention_id", "echeance").any { pilotValue(it) == "—" } ||
        optLong("montant_mensuel", 0) <= 0 -> "Non configuré"
    optString("statut") == "impaye" || optInt("jours_restants", 0) < 0 -> "À régulariser"
    optString("statut") == "actif" && optInt("jours_restants", -1) >= 0 -> "Valide"
    else -> "À vérifier"
}

internal fun JSONObject.checkPilotage(profile: NaxaProfile, days: Int) {
    require(pilotageAllowed(profile) && days in listOf(1, 7, 30, 90, 180, 365))
    val role = getString("role")
    require(role == profile.effectiveRole ||
        (role == "pharmacie" && profile.effectiveRole == "responsable" && optString("fonction_interne") == "responsable"))
    require(getInt("jours") == days)
    getLong("ca")
    if (role == "caisse") {
        require(getString("pharmacie_id") == profile.activePharmacyId)
        getLong("paiements")
    } else {
        getJSONObject("entonnoir").getLong("ventes")
        getJSONObject("pharmacies").getLong("actives")
    }
}

internal data class PilotMetric(val title: String, val value: Number?) {
    fun display(): String = value?.let { NumberFormat.getNumberInstance(Locale.FRANCE).format(it) } ?: "—"
}

internal fun JSONObject.pilotMetrics(accounts: JSONObject?): List<PilotMetric> = buildList {
    fun metric(label: String, field: String, source: JSONObject? = this@pilotMetrics) {
        add(PilotMetric(label, source?.pilotValue(field)?.toBigDecimalOrNull()))
    }
    metric("Chiffre d’affaires (FCFA)", "ca")
    if (optString("role") == "caisse") {
        metric("Paiements", "paiements")
        metric("Retraits", "retraits")
        metric("Annulations", "annulations")
        metric("Opérations sur les réservations", "evenements_reservation")
        return@buildList
    }
    val funnel = getJSONObject("entonnoir")
    metric("Ventes", "ventes", funnel)
    metric("Pharmacies actives", "actives", getJSONObject("pharmacies"))
    metric("Pharmacies inactives", "inactives", getJSONObject("pharmacies"))
    metric("Recherches", "total", optJSONObject("recherches"))
    metric("Sans résultat", "sans_resultat", optJSONObject("recherches"))
    metric("Fiches consultées", "fiches_vues", funnel)
    metric("Ajouts au panier", "paniers", funnel)
    metric("Réservations", "reservations", funnel)
    metric("Produits disponibles", "produits_en_stock", optJSONObject("stock"))
    metric("Ruptures", "ruptures", optJSONObject("stock"))
    metric("Alertes non lues", "alertes")
    optJSONObject("performance")?.let {
        metric("Conversion vente (%)", "taux_conversion_vente", it)
        metric("Taux de retrait (%)", "taux_retrait", it)
        metric("Panier moyen (FCFA)", "panier_moyen", it)
        metric("Âge moyen du stock (h)", "stock_age_heures", it)
    }
    accounts?.optJSONObject("totaux")?.let {
        metric("Clients actifs", "clients_actifs", it)
        metric("Clients", "clients_total", it)
        metric("Promoteurs actifs", "promoteurs_actifs", it)
        metric("Promoteurs", "promoteurs_total", it)
        metric("Comptes professionnels", "comptes_professionnels", it)
    }
    accounts?.optJSONObject("partenaires_globaux")?.optJSONObject("totaux")?.let {
        metric("Partenaires actifs", "partenaires_actifs", it)
        metric("Partenaires en attente", "partenaires_en_attente", it)
        metric("Partenaires suspendus", "partenaires_suspendus", it)
    }
}

internal suspend fun NativeOperations.marketplacePilotage(status: String, mode: String): List<JSONObject> {
    require(NaxaNativeRole.supportsAdminWorkspace(profile.effectiveRole, profile.activeWorkspace))
    require(status in pilotStatuses && mode in pilotModes)
    val filters = mutableListOf("order" to "created_at.desc", "limit" to "100")
    if (mode.isNotEmpty()) filters.add("mode" to "eq.$mode")
    if (status.isNotEmpty()) filters.add("statut" to "eq.$status")
    return lookup("reservations",
        "id,statut,total,expires_at,paiement_statut,paiement_mode,created_at,mode,commande_statut," +
            "frais_livraison,stock_decremented,stock_restored,consumed_at,pharmacies(nom)," +
            "reservation_items(quantite,prix_unitaire,produits(nom,dosage,forme))",
        *filters.toTypedArray())
}

internal val pilotStatuses = listOf("", "en_attente", "confirmee", "payee", "retiree", "expiree", "annulee")
internal val pilotModes = listOf("", "reservation", "commande")

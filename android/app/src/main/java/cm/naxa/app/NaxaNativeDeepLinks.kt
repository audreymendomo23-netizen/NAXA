package cm.naxa.app

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

internal sealed interface NaxaNativeDeepLink {
    data class Module(val id:String, val section:String) : NaxaNativeDeepLink
    data object Notifications : NaxaNativeDeepLink
    data object AdminDashboard : NaxaNativeDeepLink
    data class ClientPage(val route: androidx.navigation3.runtime.NavKey) : NaxaNativeDeepLink
    class Invitation(val raw:String) : NaxaNativeDeepLink
    class AccessInvitation(val token:String) : NaxaNativeDeepLink
    data class Product(val id: String, val pharmacy: String?) : NaxaNativeDeepLink
    data class ClientTab(val index: Int, val query: String? = null) : NaxaNativeDeepLink
    data class Unsupported(val reason: String) : NaxaNativeDeepLink
}

internal val workspaceLinks = mapOf(
    "/admin/univers" to ("admin" to "partner-universes"),
    "/partenaire/catalogue" to ("partner" to "partner-catalogue"),
    "/partenaire/affectations" to ("partner" to "partner-team"),
    "/admin/pilotage" to ("admin" to "reports"),
    "/admin/pilotage/rapports" to ("admin" to "reports.REPORT"),
    "/admin/pilotage/reservations" to ("admin" to "reports.ORDERS"),
    "/admin/pilotage/validite" to ("admin" to "reports.TERMS"),
    "/admin/pilotage/reglements/configuration" to ("admin" to "channels"),
    "/admin/pilotage/reglements" to ("admin" to "settlements"),
    "/admin/support-agents" to ("admin" to "staff"),
    "/admin/alertes" to ("admin" to "govern.ALERTS"),
    "/admin/configuration" to ("admin" to "govern.SETTINGS"),
    "/admin/rappels-lots" to ("admin" to "govern.RECALLS"),
    "/admin/prestations/conventions" to ("admin" to "govern.AGREEMENTS"),
    "/pharmacie/pilotage" to ("pharmacy" to "reports"),
    "/pharmacie/pilotage/rapports" to ("pharmacy" to "reports.REPORT"),
    "/pharmacie/comptable/referentiels" to ("pharmacy" to "office.REFERENCES"),
    "/pharmacie/comptable/rapprochements" to ("pharmacy" to "office.RECONCILIATION"),
    "/pharmacie/comptable/creances-bordereaux" to ("pharmacy" to "office.INSURERS"),
    "/pharmacie/comptable/rapports-exports" to ("pharmacy" to "office.REPORTS"),
    "/pharmacie/promoteur/comptabilite/droits" to ("pharmacy" to "office.RIGHTS"),
    "/pharmacie/caisses/privileges" to ("pharmacy" to "office.TILLS"),
    "/pharmacie/promoteur/paiements" to ("pharmacy" to "office.PAYMENT"),
    "/pharmacie/paiements" to ("pharmacy" to "office.MERCHANT"),
    "/pharmacie/messages" to ("pharmacy" to "tools.INBOX"),
    "/pharmacie/pharmacien/suivi-patients" to ("pharmacy" to "tools.FOLLOW"),
    "/pharmacie/promoteur/parametres" to ("pharmacy" to "tools.SETTINGS"),
    "/pharmacie/promoteur/securite" to ("pharmacy" to "tools.SECURITY"),
    "/pharmacie/promoteur/services" to ("pharmacy" to "tools.SERVICES"),
    "/partenaire/paiements" to ("partner" to "merchant"),
    "/partenaire/examens" to ("partner" to "exams"),
    "/centre-examens/ia" to ("medical_exams" to "assistant"),
)

internal object NaxaNativeDeepLinks {
    fun resolve(rawPath: String?, activeWorkspace: String): NaxaNativeDeepLink {
        if (rawPath.isNullOrBlank()) {
            return NaxaNativeDeepLink.Unsupported("Aucune destination n’a été fournie.")
        }
        if (
            rawPath.length > 2048 ||
            !rawPath.startsWith("/") ||
            rawPath.startsWith("//") ||
            rawPath.contains("://") ||
            rawPath.contains('\\') ||
            rawPath.any { it.isISOControl() }
        ) {
            return NaxaNativeDeepLink.Unsupported("Lien NAXA invalide.")
        }

        val uri = try {
            URI(rawPath)
        } catch (_: Exception) {
            return NaxaNativeDeepLink.Unsupported("Lien NAXA invalide.")
        }
        if (uri.scheme != null || uri.rawAuthority != null) {
            return NaxaNativeDeepLink.Unsupported("Les liens externes ne sont pas ouverts dans l’espace natif.")
        }

        val path = uri.path.orEmpty()
        val segments = path.split('/')
        if (
            path.isBlank() ||
            path.contains("//") ||
            path.contains('\\') ||
            segments.any { it == "." || it == ".." } ||
            path.length > 512
        ) {
            return NaxaNativeDeepLink.Unsupported("Chemin NAXA non autorisé.")
        }

        if (path=="/invitation/acces") {
            val token=NativeAccessInvitationPolicy.inbound(uri)
            return if(token!=null) NaxaNativeDeepLink.AccessInvitation(token)
            else NaxaNativeDeepLink.Unsupported("Lien d’invitation invalide.")
        }
        if (path == "/notifications") return NaxaNativeDeepLink.Notifications

        if (uri.rawPath == path) workspaceLinks[path]?.let { (space, target) ->
            if (activeWorkspace != space) return NaxaNativeDeepLink.Unsupported("Changez d’espace pour ouvrir ce lien.")
            return NaxaNativeDeepLink.Module(target.substringBefore('.'),target.substringAfter('.', ""))
        }
        if (path == "/admin") {
            return if (activeWorkspace == "admin") NaxaNativeDeepLink.AdminDashboard
            else NaxaNativeDeepLink.Unsupported("Le poste Admin doit être actif pour ouvrir cette destination.")
        }
        if (path.startsWith("/admin/")) {
            return NaxaNativeDeepLink.Unsupported("Ce module Admin n’est pas encore disponible dans l’application Android.")
        }

        if (activeWorkspace == "client" && uri.rawPath == path) {
            val page = when(path) {
                "/assistance" -> SupportRoute
                "/achats/credit/suivi" -> ClientCreditRoute
                "/client/profil/apparence" -> DisplayRoute
                "/aide", "/faq" -> HelpRoute
                "/panier" -> PatientCartRoute
                "/client/examens" -> PatientFileRoute(PatientSection.RESULTS)
                "/client/ordonnances" -> PatientFileRoute(PatientSection.PRESCRIPTIONS)
                "/client/posologie" -> PatientFileRoute(PatientSection.DOSAGE)
                "/client/profil/adresse" -> PatientFileRoute(PatientSection.ADDRESS)
                "/client/profil/favoris" -> PatientFileRoute(PatientSection.FAVORITES)
                "/client/profil/paiement" -> ModuleRoute("payment")
                "/client/profil/langue" -> ModuleRoute("language")
                "/bebe-maman" -> MarketRoute(Market.BABY)
                "/parapharmacie" -> MarketRoute(Market.PARA)
                "/gardes" -> MarketRoute(Market.DUTY)
                "/examens" -> MarketRoute(Market.EXAMS)
                "/prestations" -> MarketRoute(Market.HOME)
                "/suivi" -> ConnectedHealthRoute
                else -> null
            }
            if(page!=null) return NaxaNativeDeepLink.ClientPage(page)
            if(path.startsWith("/invitation/")) {
                val url=BuildConfig.NAXA_BASE_URL.trimEnd('/')+rawPath
                if(invitationLink(url,BuildConfig.NAXA_BASE_URL)!=null) return NaxaNativeDeepLink.Invitation(url)
            }
            if(segments.size==4 && segments[1]=="prestations" && segments[2]=="demande" && isNaxaUuid(segments[3]))
                return NaxaNativeDeepLink.ClientPage(CareRequestRoute(segments[3]))
            if(segments.size==3 && segments[1]=="univers-reservation" && isNaxaUuid(segments[2]))
                return NaxaNativeDeepLink.ClientPage(MarketRoute(Market.HISTORY,segments[2]))
            if((segments.size==3 || (segments.size==4 && segments[3]=="recu")) &&
                segments[1]=="reservation" && isNaxaUuid(segments[2]))
                return NaxaNativeDeepLink.ClientPage(PatientOrderRoute(segments[2]))
            if (segments.size == 3 && segments[1] == "produit" && isNaxaUuid(segments[2]))
                return NaxaNativeDeepLink.Product(segments[2], null)
            if (segments.size == 4 && segments[1] == "offre" && isNaxaUuid(segments[2]) && isNaxaUuid(segments[3]))
                return NaxaNativeDeepLink.Product(segments[3], segments[2])
        }
        val clientTab = when (path) {
            "/", "/client", "/client/accueil" -> 0
            "/recherche", "/resultats" -> 1
            "/scanner" -> 2
            "/achats", "/client/historique" -> 3
            "/profil", "/client/profil" -> 4
            else -> null
        }
        if (clientTab != null) {
            if (activeWorkspace != "client") {
                return NaxaNativeDeepLink.Unsupported("Cette destination appartient à l’espace Client.")
            }
            val query = if (clientTab == 1) {
                uri.queryParameter("q")
                    ?.filterNot { it.isISOControl() }
                    ?.take(120)
                    ?.takeIf { it.isNotBlank() }
            } else null
            return NaxaNativeDeepLink.ClientTab(clientTab, query)
        }

        return NaxaNativeDeepLink.Unsupported("Cette destination n’est pas encore disponible dans l’application Android.")
    }

    private fun URI.queryParameter(name: String): String? {
        val query = rawQuery ?: return null
        for (part in query.split('&')) {
            val pair = part.split('=', limit = 2)
            val key = decodeQueryComponent(pair[0]) ?: continue
            if (key == name) return decodeQueryComponent(pair.getOrElse(1) { "" })
        }
        return null
    }

    private fun decodeQueryComponent(value: String): String? = try {
        URLDecoder.decode(value, StandardCharsets.UTF_8.name())
    } catch (_: IllegalArgumentException) {
        null
    }
}

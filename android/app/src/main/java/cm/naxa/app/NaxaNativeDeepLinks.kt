package cm.naxa.app

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

internal sealed interface NaxaNativeDeepLink {
    data object Notifications : NaxaNativeDeepLink
    data object AdminDashboard : NaxaNativeDeepLink
    data class ClientPage(val route: androidx.navigation3.runtime.NavKey) : NaxaNativeDeepLink
    class Invitation(val raw:String) : NaxaNativeDeepLink
    data class Product(val id: String, val pharmacy: String?) : NaxaNativeDeepLink
    data class ClientTab(val index: Int, val query: String? = null) : NaxaNativeDeepLink
    data class Unsupported(val reason: String) : NaxaNativeDeepLink
}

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

        if (path == "/notifications") return NaxaNativeDeepLink.Notifications

        if (path == "/admin") {
            return if (activeWorkspace == "admin") NaxaNativeDeepLink.AdminDashboard
            else NaxaNativeDeepLink.Unsupported("Le poste Admin doit être actif pour ouvrir cette destination.")
        }
        if (path.startsWith("/admin/")) {
            return NaxaNativeDeepLink.Unsupported("Ce module Admin n’est pas encore disponible dans l’application Android.")
        }

        if (activeWorkspace == "client" && uri.rawPath == path) {
            val page = when(path) {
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

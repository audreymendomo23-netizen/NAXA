package cm.naxa.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.*

private val pages = mapOf("otp" to "Code à usage unique", "board" to "Aperçu du poste de caisse",
    "dashboard" to "Parcours de caisse")
private val gap = Arrangement.spacedBy(12.dp)

// The entire lab is absent from release. No account, repository or network is used.
@Composable
internal fun AlphaLab(back:()->Unit) {
    var path by rememberSaveable { mutableStateOf("") }
    val route = path.substringAfterLast('/')
    fun pop() {
        if (path.isEmpty()) back() else path = path.substringBeforeLast('/', "")
    }
    fun open(id:String) {
        if (route!=id) path = if (path.isEmpty()) id else path + "/" + id
    }
    BackHandler { pop() }
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().padding(horizontal=16.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            TextButton(::pop) { Text("Retour") }
            Text("NAXA+  ·  Démonstration locale", style=MaterialTheme.typography.labelLarge)
        }
        Text("Données fictives uniquement. Aucune opération réelle.",style=MaterialTheme.typography.bodySmall)
        key(route) {
            when (route) {
                "" -> LazyColumn(verticalArrangement=gap,contentPadding=PaddingValues(vertical=18.dp)) {
                    items(pages.keys.toList()) { id ->
                        Card(onClick={open(id)},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(24.dp)) {
                            Text(pages.getValue(id),Modifier.padding(22.dp),style=MaterialTheme.typography.titleLarge)
                        }
                    }
                }
                "otp" -> OtpLab()
                "board" -> BoardLab()
                else -> CashLab(route,::open)
            }
        }
    }
}

@Composable
private fun Chips(values:List<String>, selected:String, change:(String)->Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        values.forEach { label -> FilterChip(label==selected,{change(label)},{Text(label)}) }
    }
}

internal fun demoDigits(raw:String,count:Int) = raw.filter { it in '0'..'9' }.take(count)

@Composable
private fun OtpLab() {
    var scenario by rememberSaveable { mutableStateOf("Succès") }
    var count by rememberSaveable { mutableIntStateOf(4) }
    var reset by remember { mutableIntStateOf(0) }
    LazyColumn(verticalArrangement=gap,contentPadding=PaddingValues(vertical=16.dp)) {
        item {
            Text("Animation du code OTP",style=MaterialTheme.typography.headlineSmall)
            Chips(listOf("Succès","Échec","Réponse lente"),scenario) { scenario=it; reset++ }
            Chips(listOf("4 chiffres","6 chiffres"),"$count chiffres") { count=it.first().digitToInt(); reset++ }
        }
        item {
            key(scenario,count,reset) {
                var code by remember { mutableStateOf("") }
                var phase by remember { mutableStateOf("") }
                val turn = remember { Animatable(0f) }
                LaunchedEffect(code) {
                    if (code.length==count) {
                        phase="Vérification en cours…"
                        val slow = scenario=="Réponse lente"
                        coroutineScope {
                            launch { turn.animateTo(if (slow) 4f else 1f,tween(if(slow) 2800 else 550,easing=LinearEasing)) }
                            if (slow) delay(2800)
                        }
                        phase=if(scenario=="Échec") "Code refusé" else "Code accepté"
                    }
                }
                Column(verticalArrangement=gap) {
                    OutlinedTextField(code,{ code=demoDigits(it,count) },label={Text("Saisir ou coller $count chiffres")},
                        singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.NumberPassword),
                        enabled=phase.isEmpty(),modifier=Modifier.fillMaxWidth())
                    val tone by animateColorAsState(when(phase) {
                        "Code refusé" -> MaterialTheme.colorScheme.errorContainer
                        "Code accepté" -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    })
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        repeat(count) { i ->
                            Surface(Modifier.weight(1f).height(58.dp).graphicsLayer {
                                translationY=(sin(turn.value*2*PI+i*2*PI/count)*sin(PI*turn.value)*16.dp.toPx()).toFloat()
                            },shape=RoundedCornerShape(16.dp),color=tone) {
                                Box(contentAlignment=Alignment.Center) {
                                    Text(code.getOrNull(i)?.toString()?:"·",style=MaterialTheme.typography.headlineSmall)
                                }
                            }
                        }
                    }
                    Text(phase,Modifier.semantics { liveRegion=LiveRegionMode.Polite })
                    OutlinedButton({reset++}) { Text("Recommencer") }
                }
            }
        }
    }
}

@Composable
private fun ActivityChart() {
    val ink = MaterialTheme.colorScheme.primary
    val values = listOf(.1f,.37f,.3f,.65f,.42f,.72f,.56f,.93f,.58f,.34f)
    Canvas(Modifier.fillMaxWidth().height(110.dp).padding(12.dp).semantics { contentDescription="Activité horaire fictive" }) {
        values.forEachIndexed { i,v ->
            val x=size.width*i/values.lastIndex
            drawLine(ink.copy(alpha=.2f), Offset(x,size.height),Offset(x,size.height*(1-v)),8.dp.toPx(),StrokeCap.Round)
            if(i>0) drawLine(ink,Offset(size.width*(i-1)/values.lastIndex,size.height*(1-values[i-1])),
                Offset(x,size.height*(1-v)),3.dp.toPx(),StrokeCap.Round)
        }
    }
}

@Composable
private fun Indicators() {
    listOf("Ventes du jour","Tickets émis","Panier moyen","Session").chunked(2).forEach { labels ->
        Row(Modifier.fillMaxWidth().padding(vertical=4.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            labels.forEach { label ->
                Surface(Modifier.weight(1f),shape=RoundedCornerShape(16.dp),color=MaterialTheme.colorScheme.primaryContainer) {
                    Column(Modifier.padding(14.dp)) {
                        Text(label,style=MaterialTheme.typography.labelLarge)
                        Text("—",style=MaterialTheme.typography.headlineMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun BoardLab() {
    var section by rememberSaveable { mutableStateOf(board.keys.first()) }
    Chips(board.keys.toList(),section) { section=it }
    key(section) {
        LazyColumn(verticalArrangement=gap,contentPadding=PaddingValues(vertical=16.dp)) {
            item { Text(section,style=MaterialTheme.typography.headlineSmall) }
            if(section==board.keys.first()) item { Indicators() }
            items(board.getValue(section)) { block ->
                Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(24.dp)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=gap) {
                        Text(block.first,style=MaterialTheme.typography.titleMedium)
                        if(block.first in listOf("Activité de la journée","Évolution des ventes")) ActivityChart()
                        block.second.forEach { Text(it) }
                    }
                }
            }
        }
    }
}

private data class Route(
    val id:String, val title:String, val group:String, val panels:List<String>,
    val fields:List<String>, val rows:List<String>, val links:List<String>,val actions:List<String>
)

internal fun demoNoticeIds(role:Int, domain:Int) = (0 until 1000).filter {
    (role==0 || it/100==role-1) && (domain==0 || (it/10)%10==domain-1)
}

@Composable
private fun CashLab(id:String,open:(String)->Unit) {
    val page = directory.first { it.id==id }
    var query by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf("Tous") }
    var role by rememberSaveable { mutableIntStateOf(1) }
    var domain by rememberSaveable { mutableIntStateOf(0) }
    val read = remember { mutableStateListOf<Int>() }
    var dialog by remember { mutableStateOf("") }
    if (dialog.isNotBlank()) AlertDialog(onDismissRequest={dialog=""},title={Text(dialog)},
        text={Text("Simulation locale. Aucune modification du compte, du stock ou des paiements.")},
        confirmButton={ TextButton({dialog=""}) {Text("Fermer")} })
    LazyColumn(contentPadding=PaddingValues(vertical=14.dp),verticalArrangement=gap) {
        item {
            Text(page.title,style=MaterialTheme.typography.headlineSmall)
            if (id!="dashboard") TextButton({open("dashboard")}) {Text("Toutes les rubriques")}
        }
        if(id=="dashboard") {
            item {
                Indicators()
                ActivityChart()
                OutlinedTextField(query,{query=it},label={Text("Rechercher un écran")},singleLine=true,modifier=Modifier.fillMaxWidth())
                Chips(listOf("Tous")+directory.map { it.group }.distinct(),group) { group=it }
            }
            val matches=directory.drop(1).filter { (group=="Tous" || it.group==group) && it.title.contains(query,true) }
            if(matches.isEmpty()) item {Text("Aucun écran trouvé")}
            matches.groupBy { it.group }.forEach { (section,entries) ->
                item {Text(section,style=MaterialTheme.typography.titleMedium)}
                items(entries.chunked(2)) { pair ->
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        pair.forEach { target ->
                            Card(onClick={open(target.id)},modifier=Modifier.weight(1f),shape=RoundedCornerShape(16.dp)) {
                                Text(target.title,Modifier.padding(16.dp))
                            }
                        }
                        if(pair.size==1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        } else if(id=="notifications") {
            val ids=demoNoticeIds(role,domain)
            item {
                Chips(roles,roles[role]) { role=roles.indexOf(it) }
                Chips(domains,domains[domain]) { domain=domains.indexOf(it) }
                Text("${ids.size} notifications · ${ids.count { it !in read }} non lues")
            }
            items(ids,key={it}) { index ->
                Card(onClick={if(index !in read) read.add(index)}, modifier=Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("#${index+1} · "+roles[index/100+1]+" · "+if(index in read) "Lu" else "Non lu")
                        Text(domains[index/10%10+1],style=MaterialTheme.typography.titleMedium)
                        Text(states[index%10])
                        val target=listOf("vente","reservations","clients","service","historique","stock","ordonnances","offline","profil","demandes")[index/10%10]
                        TextButton({open(target)}) { Text("Voir la rubrique") }
                    }
                }
            }
        } else {
            items(page.panels) { Text(it,style=MaterialTheme.typography.titleMedium) }
            if (id=="rapports") item { Indicators(); ActivityChart() }
            items(page.fields) { label ->
                if (Regex("passe|pin|secret|otp",RegexOption.IGNORE_CASE).containsMatchIn(label))
                    Text("$label · ••••")
                else {
                    var text by remember { mutableStateOf("") }
                    OutlinedTextField(text,{text=it.take(120)},label={Text(label)},modifier=Modifier.fillMaxWidth())
                }
            }
            items(page.rows) { text ->
                Card(Modifier.fillMaxWidth()) { Text(text,Modifier.padding(16.dp)) }
            }
            items(page.actions) { label ->
                OutlinedButton({dialog=label},modifier=Modifier.fillMaxWidth()) { Text(label) }
            }
            items(page.links) { target ->
                Button({open(target)},modifier=Modifier.fillMaxWidth()) {Text(directory.first { it.id==target }.title)}
            }
        }
    }
}

private val roles = listOf("Tous les rôles", "Caissier", "Pharmacien", "Assistant pharmacien", "Magasinier", "Gestionnaire de stock", "Responsable", "Promoteur", "Administrateur NAXA", "Comptable", "Client")
private val domains = listOf("Tous les domaines", "Vente et encaissement", "Réservation et retrait", "Client et assurance", "Session et clôture", "Historique et ticket", "Stock et péremption", "Ordonnance et conformité", "Synchronisation hors ligne", "Profil et sécurité", "Demande et validation")
private val states = listOf("Information disponible", "Action attendue", "Confirmation requise", "Échéance proche", "Contrôle nécessaire", "Opération en attente", "Échec à traiter", "Conflit détecté", "Validation reçue", "Suivi recommandé")
private val directory = listOf(
    Route("dashboard", "Tableau de bord", "Navigation principale",
        listOf(), listOf(), listOf(), listOf(), listOf()),
    Route("clients", "Clients et Assurances", "Navigation principale",
        listOf("Répertoire clients", "Crédits clients"), listOf("Nom, téléphone ou référence"), listOf("CL-DÉMO-01 · Client de démonstration · — FCFA · À connecter · Voir fiche", "CL-DÉMO-02 · Client de démonstration · — FCFA · À connecter · Voir fiche", "Client de démonstration · — FCFA · — FCFA · — · Détail"), listOf("assurances"), listOf("Rechercher", "Nouveau client", "Filtres", "Encaisser un crédit", "Voir l’historique des crédits")),
    Route("historique", "Historique des ventes", "Navigation principale",
        listOf("Historique de mes ventes"), listOf("Ticket, date, mode de paiement"), listOf("Tous les statuts", "Brouillon", "Annulée", "NX-DÉMO-01 · — · — · — FCFA · Payée · Détail / duplicata", "NX-DÉMO-02 · — · — · — FCFA · Brouillon · Détail", "NX-DÉMO-03 · — · — · — FCFA · Annulée · Voir motif"), listOf("ticket", "annulation", "rapports"), listOf()),
    Route("service", "Prise / fin de service", "Navigation principale",
        listOf("Prise de service", "Fin de service", "Sessions récentes"), listOf("Fond initial (FCFA)", "Montant compté (FCFA)"), listOf(), listOf("ouverture", "cloture"), listOf("Voir mes sessions")),
    Route("rapports", "Rapports & Performances", "Navigation principale",
        listOf("Ventes par heure", "Répartition des paiements", "Top produits et alertes"), listOf(), listOf("Données non connectées", "Produit démo · — · — FCFA · Prix à renseigner", "Produit démo B · — · — FCFA · Stock"), listOf("commande", "service"), listOf("Exporter PDF", "Exporter Excel")),
    Route("profil", "Profil", "Navigation principale",
        listOf("Carte de profil", "Préférences d’affichage", "Activité récente"), listOf("Nom affiché", "Identifiant", "Téléphone", "Pharmacie"), listOf("Compte caisse de démonstration", "Pharmacie de démonstration", "État fictif", "Ouverture de service · — · Exemple", "Clôture de service · — · Exemple", "Préférence d’affichage · — · Exemple"), listOf("securite"), listOf("Texte normal", "Texte agrandi", "Affichage compact", "Mode léger")),
    Route("deconnexion", "Déconnexion", "Navigation principale",
        listOf("Quitter l’espace caisse", "États de message"), listOf(), listOf("Vous allez quitter votre espace caisse", "En situation réelle, vérifiez la clôture de la caisse et les éléments en attente de synchronisation.", "En ligne — connexion disponible.", "Hors ligne — vérifier la synchronisation avant de quitter.", "Erreur — déconnexion impossible, réessayez."), listOf("dashboard", "connexion"), listOf("Se déconnecter")),
    Route("assurances", "Assurances & tiers payant", "Clients et ventes",
        listOf(), listOf("Assureur / mutuelle", "Matricule adhérent", "Numéro de couverture", "Plafond restant"), listOf("Dossier démo · — FCFA · — FCFA · — FCFA · À connecter"), listOf("clients", "creances"), listOf("Vérifier les droits", "Pièces à fournir")),
    Route("assurance-vente", "Vente assurée", "Clients et ventes",
        listOf(), listOf("Assureur / mutuelle", "Matricule adhérent", "Numéro de couverture", "Plafond restant"), listOf("Dossier démo · — FCFA · — FCFA · — FCFA · À connecter"), listOf("clients", "creances"), listOf("Vérifier les droits", "Pièces à fournir")),
    Route("vente", "Nouvelle vente", "Clients et ventes",
        listOf("Recherche et scan", "Panier"), listOf("Nom, molécule ou code-barres"), listOf("Zone de visée du scanner", "Saisie manuelle ou caméra prévue dans le parcours.", "Panier de démonstration vide", "Produit recherché · Stock · péremption · ordonnance · — FCFA · Aperçu", "Alternative générique · À contrôler · — FCFA · Aperçu"), listOf("catalogue", "favoris", "ordonnances", "ordonnance-offline", "paniers", "remise", "assurance-vente", "paiement"), listOf("▣ Scanner", "Vider le panier")),
    Route("paiement", "Paiement", "Clients et ventes",
        listOf("Encaissement", "Message d’erreur / confirmation"), listOf("Montant remis (FCFA)", "Référence Mobile Money", "Client / bon"), listOf("Total à payer", "— FCFA", "Monnaie à rendre", "Erreur de paiement — exemple", "Le paiement ne peut pas être confirmé dans le prototype.", "Confirmation — exemple", "En situation réelle, un ticket serait présenté après validation du paiement."), listOf("ticket", "vente"), listOf()),
    Route("remise", "Remise et promotions", "Clients et ventes",
        listOf("Remise et promotions"), listOf("Remise en pourcentage", "Ou montant (FCFA)", "Motif obligatoire", "Plafond autorisé (rappel)"), listOf("Une remise supérieure au plafond doit être présentée au promoteur pour décision."), listOf("vente"), listOf("Demander validation promoteur")),
    Route("ticket", "Détail et duplicata du ticket", "Clients et ventes",
        listOf("Aperçu du ticket"), listOf(), listOf("Pharmacie de démonstration", "Ticket : DÉMO-0000", "Date : —", "Produit · quantité · prix unitaire", "Sous-total : — FCFA", "Remise : — FCFA", "Mode : —", "TOTAL : — FCFA", "Merci de votre visite"), listOf("vente"), listOf("Imprimer", "PDF", "WhatsApp")),
    Route("annulation", "Demande d’annulation", "Clients et ventes",
        listOf("Demande d’annulation de vente"), listOf("Numéro de ticket", "Motif obligatoire"), listOf("La vente n’est pas annulée tant que la demande n’a pas été examinée par le rôle habilité."), listOf("demandes", "historique"), listOf("Envoyer la demande (aperçu)")),
    Route("favoris", "Favoris et caisse rapide", "Clients et ventes",
        listOf("Favoris et caisse rapide", "Écran client"), listOf(), listOf("Prix — · stock —", "BIENVENUE À LA PHARMACIE", "TOTAL : — FCFA", "Affichage de démonstration"), listOf(), listOf()),
    Route("paniers", "Paniers en attente", "Clients et ventes",
        listOf("Paniers en attente"), listOf("Rechercher un nom ou une référence"), listOf("Aucun panier en attente"), listOf("vente"), listOf("Filtrer", "Supprimer le panier sélectionné")),
    Route("reservations", "Réservations reçues", "Marketplace et ordonnances",
        listOf("Réservations reçues"), listOf(), listOf("RES-DÉMO-01 · Client de démonstration · — · — · Nouvelle · Voir détail", "RES-DÉMO-02 · Client de démonstration · — · — · Prête · Voir détail"), listOf(), listOf("Marquer prête (aperçu)", "Remise au client", "Annuler (motif)")),
    Route("ordonnances", "Ordonnances", "Marketplace et ordonnances",
        listOf("Ordonnances — file de la caisse", "Détail d’une ordonnance"), listOf(), listOf("Le rôle caisse ne valide pas une ordonnance. L’encaissement d’un produit réglementé reste bloqué jusqu’à la décision du professionnel habilité.", "Pièce jointe de démonstration", "Zoom, statut, vente liée et motif de rejet sont prévus.", "ORD-DÉMO-01 · Vente démo · — · En attente · Voir détail", "ORD-DÉMO-02 · Vente démo · — · Validée · Historique"), listOf("vente"), listOf("＋ Ajouter une ordonnance (photo / import)", "Ouvrir l’aperçu", "Zoom +", "Motif de rejet")),
    Route("coffre", "Coffre des ordonnances", "Marketplace et ordonnances",
        listOf("Coffre des ordonnances"), listOf(), listOf("L’accès aux ordonnances doit être limité aux rôles autorisés et tracé. Aucune pièce médicale réelle n’est affichée.", "— · Vente démo · Professionnel habilité · — · Ouvrir la visionneuse"), listOf("ordonnances"), listOf("Ouvrir la visionneuse", "Journal des consultations")),
    Route("ordonnance-offline", "Ordonnance hors ligne", "Marketplace et ordonnances",
        listOf("Mode dégradé et ordonnance hors ligne"), listOf("Date de l’événement (différé)", "Heure de l’événement", "Référence de vente papier", "Référence de l’ordonnance"), listOf("Ordonnance en attente de transfert — exemple.", "En cas de panne, utiliser le carnet papier de contrôle prévu et faire vérifier les saisies différées par le promoteur."), listOf("offline"), listOf("Préparer la saisie différée", "Aperçu carnet papier")),
    Route("catalogue", "Catalogue par molécule", "Stock et logistique",
        listOf("Catalogue par molécule"), listOf("Molécule / DCI", "Code ATC / code produit"), listOf("Molécule démo · Dosage · forme · Générique · — FCFA · — · À connecter", "Molécule démo · Dosage · forme · Marque · — FCFA · — · À connecter"), listOf("vente", "stock"), listOf()),
    Route("stock", "Mon stock", "Stock et logistique",
        listOf("Mon stock", "Alertes de stock"), listOf("Produit, code-barres, molécule…"), listOf("Produit démo · Dosage / forme · — FCFA · — · Stock bas · Détail", "Produit démo B · Dosage / forme · — FCFA · — · Disponible · Détail", "Produit démo C · Dosage / forme · — FCFA · — · Proche péremption · Détail"), listOf("catalogue", "lots", "import", "reception", "sortie", "registre", "offline", "inventaire-refus", "commande", "demandes"), listOf()),
    Route("lots", "Lots et péremptions", "Stock et logistique",
        listOf("Lots, péremptions et alertes"), listOf(), listOf("Produit démo · LOT-DÉMO · — · — · — · À surveiller", "Produit démo B · LOT-DÉMO · — · — · — · Alerte"), listOf("commande", "sortie", "alertes"), listOf()),
    Route("import", "Import Excel / CSV", "Stock et logistique",
        listOf("Assistant d’import Excel / CSV"), listOf(), listOf("Déposer un fichier ou choisir un fichier", "Zone de dépôt visuelle uniquement", "Nom produit · Produit · Correspondance · À vérifier", "Quantité · Quantité · Entier positif · À vérifier", "Lot / péremption · Traçabilité · Champs requis · À vérifier"), listOf(), listOf("Choisir un fichier", "Télécharger modèle", "Contrôler", "Annuler l’import")),
    Route("reception", "Réception et contrôle", "Stock et logistique",
        listOf("Réception et contrôle"), listOf("Fournisseur", "Numéro du bon de livraison", "Date de réception", "Produit", "Quantité reçue", "Numéro de lot", "Date de péremption"), listOf("Produit démo · — · — · — · À renseigner"), listOf(), listOf("Ajouter une ligne", "Valider la réception (aperçu)")),
    Route("sortie", "Sortie exceptionnelle", "Stock et logistique",
        listOf("Sortie exceptionnelle"), listOf("Produit", "Lot", "Quantité", "Motif", "Note / justification"), listOf("La demande est présentée au promoteur ; aucune quantité de stock ne change dans ce prototype."), listOf("demandes", "pin"), listOf("Envoyer la demande (aperçu)")),
    Route("commande", "Suggestion de réapprovisionnement", "Stock et logistique",
        listOf("Suggestion de réapprovisionnement"), listOf(), listOf("Produit démo · — · — · — · Brouillon", "Produit démo B · — · — · — · À revoir"), listOf("demandes"), listOf("Préparer commande", "Envoyer par WhatsApp")),
    Route("fournisseurs", "Fournisseurs et dettes", "Stock et logistique",
        listOf("Fournisseurs et dettes"), listOf("Fournisseur", "Contact", "Conditions", "Solde dû"), listOf("Commande démo · — · — FCFA · En cours · Voir les pièces"), listOf("commande", "reception"), listOf("Documents liés")),
    Route("inventaire-refus", "Inventaire — accès réservé", "Stock et logistique",
        listOf("Inventaire — accès réservé"), listOf(), listOf("Accès non disponible pour le compte caisse"), listOf("stock"), listOf()),
    Route("ouverture", "Prendre mon service", "Session et sécurité",
        listOf("Prendre mon service"), listOf("Fond initial (FCFA)", "Observation de prise de poste"), listOf("Vérifiez votre identité, votre poste et le fond initial avant de commencer."), listOf("service"), listOf("Confirmer la prise de service")),
    Route("cloture", "Clôture de caisse (Z)", "Session et sécurité",
        listOf("Clôture de caisse (Z)", "Ventes de la journée"), listOf("Montant compté", "Motif de l’écart (si applicable)", "Observation de clôture"), listOf("— FCFA", "Aucune vente réelle chargée"), listOf("service"), listOf("Clôturer (aperçu)", "Aperçu rapport PDF")),
    Route("securite", "Sécurité du compte", "Session et sécurité",
        listOf("Sécurité du compte"), listOf("Mot de passe actuel", "Nouveau mot de passe", "Confirmer le mot de passe", "PIN de caisse"), listOf(), listOf("profil"), listOf("Mettre à jour", "Vérifier le PIN")),
    Route("pin", "Validation PIN et sécurité", "Session et sécurité",
        listOf("PIN de caisse et validation"), listOf("PIN de caisse", "Référence de la demande"), listOf("La décision finale appartient au rôle habilité ; une demande refusée doit afficher son motif."), listOf("demandes"), listOf("Vérifier le PIN (aperçu)")),
    Route("verrouillage", "Poste verrouillé", "Session et sécurité",
        listOf("Poste verrouillé"), listOf("Mot de passe ou PIN de reprise"), listOf("Votre poste est verrouillé", "Le panier en cours est conservé dans la maquette."), listOf("deconnexion", "mot-de-passe-oublie"), listOf("Reprendre le poste")),
    Route("connexion", "Connexion au compte caisse", "Session et sécurité",
        listOf("Connexion au compte caisse"), listOf("Identifiant / e-mail", "Mot de passe"), listOf("Espace caisse pharmacie", "Message d’erreur générique — identifiant ou mot de passe incorrect.", "Urgences : 1510 · 119 · 1511"), listOf("mot-de-passe-oublie"), listOf("Se connecter")),
    Route("premiere-connexion", "Première connexion", "Session et sécurité",
        listOf("Première connexion"), listOf("Mot de passe provisoire", "Nouveau mot de passe", "Confirmer le nouveau mot de passe"), listOf("Votre compte doit choisir un mot de passe personnel avant de continuer."), listOf("connexion"), listOf("Enregistrer le mot de passe")),
    Route("mot-de-passe-oublie", "Mot de passe oublié", "Session et sécurité",
        listOf("Mot de passe oublié"), listOf("Adresse e-mail"), listOf("Saisir l’adresse e-mail du compte.", "Recevoir et saisir le code de vérification.", "Choisir un nouveau mot de passe.", "Le message réel doit rester générique pour ne pas révéler si un compte existe."), listOf("premiere-connexion", "connexion"), listOf("Envoyer le code (aperçu)", "Saisir / vérifier le code")),
    Route("notifications", "Centre de notifications", "Suivi et assistance",
        listOf("Centre de notifications"), listOf(), listOf("Les notifications de démonstration ne sont pas envoyées et ne sont pas enregistrées."), listOf(), listOf()),
    Route("demandes", "Mes demandes de validation", "Suivi et assistance",
        listOf("Mes demandes de validation"), listOf(), listOf("Prix · — · Produit démo · En attente · Promoteur · Détail", "Annulation · — · Ticket démo · À instruire · Rôle habilité · Détail", "Sortie exceptionnelle · — · Lot démo · Refusée · Promoteur · Motif"), listOf("notifications", "annulation", "sortie"), listOf("Toutes", "En attente", "Validées", "Refusées")),
    Route("alertes", "Centre des alertes", "Suivi et assistance",
        listOf("Centre des alertes"), listOf(), listOf("Les seuils sont réglés par le promoteur. Les alertes illustrées ne sont ni émises ni tracées."), listOf("stock","lots","reservations","demandes"), listOf()),
    Route("offline", "Synchronisation et mode hors ligne", "Suivi et assistance",
        listOf("Réseau et synchronisation"), listOf(), listOf("État d’exemple", "Vente différée · — · En attente · Vente démo", "Ordonnance · — · À transférer · Ordonnance démo", "Mise à jour stock · — · Conflit · Produit démo"), listOf("vente"), listOf("Forcer la synchronisation", "Résoudre un conflit (aperçu)")),
    Route("aide", "Aide et assistance", "Suivi et assistance",
        listOf("Aide et assistance", "Répertoire des interfaces du compte caisse"), listOf(), listOf("Guide du poste de caisse", "Ventes, tickets, clôture et sécurité", "Contacter le support", "Décrire le problème rencontré", "Sécurité et confidentialité", "Rappels de protection des données", "État réseau", "Synchronisation et conflits"), listOf("offline"), listOf()),
    Route("garde", "Statut de garde", "Suivi et assistance",
        listOf("Statut « De garde »"), listOf(), listOf("État de démonstration", "Le statut de garde dépend des droits accordés au compte.", "En situation réelle, une confirmation et un horodatage seraient affichés après autorisation."), listOf(), listOf("Basculer le statut (aperçu)", "Confirmer")),
    Route("creances", "Créances et bordereaux", "Suivi et assistance",
        listOf("Créances, bordereaux et rejets"), listOf("Assureur", "Période", "Statut"), listOf("Assureur démo · — · — FCFA · À déposer · —", "Assureur démo · — · — FCFA · Rejeté · Motif à consulter", "Assureur démo · — · — FCFA · Ancien · Relance à examiner"), listOf("assurances"), listOf("Générer bordereau (aperçu)", "Export PDF", "Export Excel", "Relancer (aperçu)")),
    Route("registre", "Registre réglementé", "Suivi et assistance",
        listOf("Registre réglementé"), listOf(), listOf("Produit réglementé : aucune dispensation ne doit contourner la validation requise.", "— · Produit réglementé démo · — · — · — · — · — · —"), listOf(), listOf("Exporter le registre (aperçu)")),
)
private val board = mapOf(
    "Tableau de bord" to listOf(
        "Activité de la journée" to listOf("Ventes par heure", "Aujourd’hui", "08 h", "12 h", "16 h", "20 h", "Courbe horaire illustrative · aucun chiffre réel"),
        "À suivre" to listOf("Compteurs visuels, à alimenter plus tard"),
        "Accès rapides" to listOf("Présentation des actions prévues par le cahier des charges"),
        "Produits en alerte" to listOf("État vide et présentation de ligne", "État vide illustratif"),
    ),
    "Clients et Assurances" to listOf(
        "Répertoire clients" to listOf("Nom, téléphone ou référence…", "Filtres", "＋ Nouveau client", "Référence", "Client", "Crédit", "État", "Nom masqué / exemple", "— FCFA", "À connecter", "Recherche et filtres — maquette"),
        "Assurances & tiers payant" to listOf("Information de maquette", "Aucune vérification externe d’assureur, décision de remboursement ou écriture financière n’est déclenchée.", "Couverture, adhérent, taux et suivi"),
    ),
    "Historique des ventes" to listOf(
        "Journal des tickets" to listOf("Numéro de ticket, date ou mode…", "Tous les statuts ▾", "Réinitialiser", "— / — / —", "Non renseigné", "— FCFA", "Détail", "Duplicata", "Duplicata de ticket", "NAXA · Ticket de caisse", "Produit · quantité · prix unitaire", "Sous-total : — FCFA", "Remise : — FCFA", "Total : — FCFA", "Imprimer le duplicata", "Demande d’annulation", "Motif obligatoire · demande en attente de décision d’un rôle habilité.", "Voir le statut", "Tableau de présentation — aucune vente réelle chargée"),
    ),
    "Prise / fin de service" to listOf(
        "Prendre mon service" to listOf("Session de caisse", "Statut non connecté · affichage d’exemple", "Fond initial (FCFA)", "Montant à saisir — champ visuel", "Prendre mon service", "Bouton illustratif : aucune session n’est ouverte.", "État de session et fond initial"),
        "Fin de service et rapprochement" to listOf("Justification d’écart", "Une justification doit être conservée si un écart est constaté.", "Clôturer ma caisse", "Voir mes sessions", "Récapitulatif visuel"),
        "Mes sessions récentes" to listOf("Historique illustratif"),
    ),
    "Rapports & Performances" to listOf(
        "Évolution des ventes" to listOf("Courbe décorative — valeurs non chargées"),
        "Répartition des paiements" to listOf("Légende de présentation"),
        "Top produits" to listOf("Uniquement les produits vendus par ce compte"),
        "Produits sans prix" to listOf("Demander un prix au promoteur", "État d’alerte et action prévue", "Aucune donnée connectée"),
    ),
    "Profil" to listOf(
        "Carte de profil" to listOf("Mme Ngo", "Caissière", "Statut à connecter", "Avatar et identité à connecter"),
        "Sécurité du compte" to listOf("Nouveau mot de passe", "••••••••••••", "Confirmer le mot de passe", "Mettre à jour le mot de passe", "Exemple de message d’erreur", "La modification n’a pas pu être confirmée. Réessayez plus tard.", "Exemple de confirmation", "Les modifications seront confirmées après connexion au service.", "Champs, messages et commandes visuels"),
        "Préférences d’affichage" to listOf("Texte normal", "Texte agrandi", "Affichage compact", "Mode léger", "Exemples de commandes non actives"),
        "Activité récente" to listOf("Aucun événement réel affiché dans la maquette"),
    ),
    "Déconnexion" to listOf(
        "Quitter le poste" to listOf("Vous allez quitter votre espace caisse", "En situation réelle, vérifiez que la caisse est clôturée et que les données en attente sont synchronisées.", "Se déconnecter", "Annuler", "Carte de déconnexion"),
        "États de message" to listOf("En ligne", "Connexion disponible.", "Hors ligne", "Reconnexion nécessaire avant de terminer la synchronisation.", "Erreur", "Déconnexion impossible. Réessayez après vérification de la connexion.", "Variantes à prévoir dans l’interface"),
    ),
    "Éléments communs et états" to listOf(
        "États" to listOf("Chargement","Aucun résultat","Accès refusé","Hors ligne"),
    ),
)

internal fun labDirectoryLinks() = directory.associate { it.id to it.links }

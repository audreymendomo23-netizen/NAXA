# NAXA+ : dossier de preuves Web ↔ Android
19 décembre 2026, Douala · Candidat consolidé `7ca6ffc360ff4f1d4b32aecea0d55339a006ac7e` · **Audit de bout en bout non exhaustif. Parité globale non validée.**

## Ce que couvre cette passe

J’ai comparé la dernière base consolidée et ses campagnes existantes. Le correctif ordonnance change uniquement l’écran Android de dépôt et son test ; pas de migration, route Web ou transport modifiés. La recette ciblée pointe sur `ac937a66c1bc3ababb5baf21642c62d531bccde7` : les deux arbres Git contiennent exactement les mêmes fichiers hors documentation, test compris. Ce résultat est ciblé, pas une validation de l’envoi sur serveur hébergé.

Inventaire contrôlé dans Git : **170 fichiers page Web, 150 fichiers de routes serveur, 149 fichiers Kotlin de l’application**. Les fichiers ne représentent pas autant de parcours métier ; aucun pourcentage d’exécution n’est déduit de l’inventaire. Les 27 familles ci-dessous structurent l’audit, pas un dénominateur permettant de prétendre avoir couvert chaque action, région, rôle ou variante.

**Critère de clôture d’une ligne :** exécuter Web et Android natif sur le même candidat vérifié, avec identités fictives habilitées et le même environnement isolé ; partir de leur point d’entrée réel ; comparer le résultat durable après fermeture/réouverture, puis vérifier un refus attendu et la reprise lorsque pertinente. Un contrat, une compilation, une recette de transport, une base jetable, un écran isolé ou un test exécuté sur ancienne version conserve sa valeur, sans être assimilé à ce verdict.

## Matrice de preuve et de reste à qualifier

| ID | Parcours | Résultat à prouver | Preuve effectivement disponible | Reste / écart |
|---|---|---|---|---|
| 01 | Visiteur / accès public | Ouvrir depuis un lien, passer de l’accueil à la recherche puis reprendre la destination après connexion. | [Android public historique](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50079022973/job/154394377058) ; contrôle Web local séparé. | Parcours sur les deux clients avec même compte ; reprise d’un lien protégé et perte réseau. |
| 02 | Client / connexion, récupération, séparation des rôles | Obtenir une session puis ouvrir son seul espace habilité ; se déconnecter sans réutilisation de la session. | [Replay Android + API](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50255746694/job/155001737742) et [récupération Android](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50079022973/job/154394376926), versions historiques. | Deux interfaces sur le même candidat, reprise OTP/Google, changement de rôle et session révoquée. |
| 03 | Client / ordonnance | Joindre, sélectionner l’officine, transmettre une fois, rouvrir après redémarrage et vérifier la réception par la bonne officine. | [Transport isolé](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50435979565) ; [correctif UI Android testé](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50452166550) sur code identique au candidat hors documentation. | Lecture officine après envoi Web et Android sur serveur commun ; double clic, coupure, fichier invalide, officine indisponible ou autre officine. |
| 04 | Client / messagerie d’officine | Envoyer, consulter dans l’autre client, répondre et préserver l’ordre et l’identité après recharge. | [Clients de données sur la même fixture](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50436931216/job/155623713254), pas deux interfaces complètes ni RLS hébergée. | Recette à deux utilisateurs et deux interfaces ; refus d’un tiers, reconnexion et envoi sans duplication. |
| 05 | Client / examen et résultats | Réserver, converser avec le centre, recevoir puis ouvrir le résultat et ses pièces. | [PDF/PNG et refus d’un autre patient en émulateur](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50447654231) ; [projection partagée](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50436931216). | Écart du fil lié au ticket et des filtres ; cycle centre→patient avec fichier réellement joint, résultat retiré et accès révoqué. |
| 06 | Client / favoris | Ajouter sur une plateforme, lire/retirer sur l’autre, retrouver le bon état après rechargement et changement de compte. | Contrats Web locaux et [cœur Android en émulateur](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50449363362). [Une tentative croisée](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50436917805) n’est pas verte. | Refaire le cycle croisé sur le candidat exact, même compte et serveur, distinguer échec de recette et défaut produit. |
| 07 | Client / notifications | Ouvrir une notification et arriver au bon objet, puis retrouver l’état lu dans l’autre interface. | Onglets et lecture locale testés ; routage métier dans la boîte Android distinct du push. | Écart réservation, ticket, fil ; contrôler objet supprimé, mauvais rôle, notification reçue en arrière-plan. |
| 08 | Client / médicaments et panier | Rechercher, filtrer, vérifier le stock, composer le panier et changer d’officine sans fausse disponibilité. | Registre de routes et code ; aucun cycle terminal commun retenu. | Écart recherche d’une seule pharmacie pour tout le panier ; quantité modifiée, retrait et retour après indisponibilité. |
| 09 | Client / posologie | Créer une prise, retrouver les données dans l’autre client, modifier puis vérifier rappel et annulation. | Horaires fixes présents côté natif ; pas de preuve commune retenue. | Écart scan du médicament et intervalles ; appareil hors ligne et horaires après reprise. |
| 10 | Caisse / vente Marketplace et crédit | Remettre, encaisser ou finaliser à crédit selon décision du responsable, vérifier reçu et écritures, exactement une fois. | [Preuve du geste natif limitée au retrait](https://github.com/audreymendomo23-netizen/NAXA/blob/7ca6ffc360ff4f1d4b32aecea0d55339a006ac7e/android/app/src/main/java/cm/naxa/app/NativeOperations.kt#L782-L795) ; contrats POS distincts. | Écart confirmé : pas de preuve d’encaissement/finalisation équivalents ni de décision de crédit native ; échec/reprise ne doit pas doubler vente ou stock. |
| 11 | Caisse / décaissement et service | Décaisser sous droit, rapprocher journal et clôture, conserver les soldes exacts. | [Écriture Web identifiable](https://github.com/audreymendomo23-netizen/NAXA/blob/7ca6ffc360ff4f1d4b32aecea0d55339a006ac7e/src/components/pharmacie/CaisseDecaissements.tsx#L24-L47). | Écart décaissement natif ; contrôler montant refusé, mauvais poste et clôture reprise. |
| 12 | Stock / achats et passation | Créer et envoyer une commande fournisseur, réceptionner, vérifier quantités/lots, transférer et compter à la prise de service. | Inventaire natif identifié ; [écritures fournisseur Web](https://github.com/audreymendomo23-netizen/NAXA/blob/7ca6ffc360ff4f1d4b32aecea0d55339a006ac7e/src/app/pharmacie/gestionnaire-stock/fournisseurs-receptions/actions.ts). | Écart fournisseur, transfert et comptage d’ouverture ; réception partielle, relecture du journal et refus autre site. |
| 13 | Pharmacien / suivi clinique | Recevoir une ordonnance, demander un complément, traiter selon habilitation puis vérifier visibilité patient. | Actions partielles identifiées, pas de preuve de bout en bout retenue sur candidat. | Raccorder et prouver la chaîne ordonnance→professionnel→patient ; accès révoqué et pièces privées. |
| 14 | Livreur / commande et versement | Affecter, accepter, retirer, remettre et vérifier statut, reçu et rapprochement sans débit réel. | Parcours natif présent ; preuve de la chaîne complète sur deux interfaces non retrouvée. | Tester Affectation→livreur→Client/Caisse, incident, refus de mauvaise mission, reprise réseau. |
| 15 | Comptable / assurance, exports, rapprochement | Rapprocher un montant et ses pièces, relire les écritures, produire un export autorisé. | [Assurance en PostgreSQL jetable et contrats](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50440705274) ; [exports isolés](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50437881260). | Écart des vues de rapprochement et créances ; recalcul sur dossier partagé, interdit hors périmètre et montants inchangés après export. |
| 16 | Centre d’examens / agenda, résultats, personnel | Ouvrir le créneau, traiter la visite, faire valider par un autre habilité, publier, réconcilier côté patient. | [Agenda](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50439314774) et [cycle de résultats](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50437859507) séparés en émulateur. | Écart dépôt pro de pièce, affectations et opérations complémentaires ; pas de chaîne croisée unique sur les mêmes données. |
| 17 | Partenaire / catalogue, stock, droits | Publier une fiche, actualiser le stock visible, affecter et retirer un rôle, relire depuis chaque poste. | Catalogues et registres présents selon le rôle ; pas de preuve commune retenue pour ces mutations. | Écart de gestion et de droits ; contrôler publication, retrait, refus hors établissement. |
| 18 | Administration / univers et navigation | Changer un rattachement, vérifier l’effet sur le bon univers et le faire cesser côté client. | [Confirmations et refus en émulateur](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50443734202), certains écrans isolés. | Écart d’administration avancée et liens profonds ; tester impacts par univers, rôle actif, erreur et retour à la fiche. |
| 19 | Client Android ↔ agent Web / assistance | Créer ou rejoindre un ticket, échanger, vérifier appel et clôture dans l’autre interface. | [Vrai émulateur Android + Chromium sur Replay](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50255746605/job/155001736393), sur une version antérieure. | Rejouer sur le candidat consolidé ; une preuve historique réussie ne valide pas l’exacte révision. |
| 20 | Promoteur / invitation et changement de poste | Ouvrir le vrai lien, accepter une fois, vérifier le poste ajouté puis revenir au rôle initial. | [Invitations Cloudflare, recette Android historique](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50079022973/job/154394376513) ; [mise en ligne d’un ancien candidat](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50259996408). | Candidat courant + même serveur + lien reçu ; refus du mauvais compte ou d’un lien réutilisé. |
| 21 | Identité / révocation et reprise | Révoquer une session, refuser son prochain accès privé et laisser une autre session valide fonctionner. | [Déconnexion volontaire sur Replay](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50093230216) ; [rejet simulé en laboratoire](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50159687928). | Signal authentique de rejet hébergé et réaction observable dans les deux clients ; ne pas confondre les deux voies. |
| 22 | Drive / sauvegarde et restauration | Créer la sauvegarde fictive, réinstaller, restaurer via le vrai Drive pilote, vérifier données et bon propriétaire. | [Restauration locale isolée](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50079022973/job/154394376846), pas de restauration du vrai compte sur ce candidat. | Essai physique groupé avec le bon APK, pas de compte réel d’officine ni de sauvegarde de production. |
| 23 | Fiscalité / DSF manuelle | Préparer, exporter, ouvrir le portail et relire le classeur ; aucun dépôt réel. | [Recette historique 3/3](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50095484614). | Rejouer sur le candidat exact avec mêmes dossiers Normal/SMT sur les plateformes concernées. |
| 24 | J’IA / dossier et destinataire | Produire un rapport fictif, le présenter au seul destinataire autorisé, contrôler l’échec/repli. | [Gemini réel pour quatre parcours serveur](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50159806894) ; pas de preuve de présentation croisée du candidat. | Même rapport, envoi/lecture et refus de destinataire, données isolées ; pas d’appel payant engagé dans cet audit. |
| 25 | Hors ligne / reprise transversale | Perdre la connexion pendant caisse/stock/envoi, rouvrir et vérifier absence de perte, doublon ou fausse confirmation. | Recettes isolées de transport ou de flux distincts ; pas de preuve caisse/stock complète retenue. | Candidat exact avec données fictives, reprise de l’action et confirmation du seul résultat serveur. |

| 26 | Promoteur / abonnement et paiement | Déclarer un paiement fictif, faire confirmer ou contester, conserver l’échéance et le reçu identiques sur les deux clients. | [Qualification Replay Android historique](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50259673656/job/155014919803) pour enrôlement/consentement et flux de recette ; pas une preuve de vente ni de débit réel. | Rejouer sur le candidat exact, sans argent réel ; vérifier reçu unique, faux doublon, ticket expiré et refus de tiers. |
| 27 | Prestations à domicile / réservation et suivi | Envoyer une demande, montrer son statut exact au demandeur et au professionnel, puis l’annuler ou la terminer selon ses droits. | Les chemins natifs et Web sont identifiés ; pas de preuve d’une même demande traitée dans deux interfaces retenue. | Vérifier transitions autorisées, position si consentie, annulation hors délai et reprise ; ne jamais simuler un événement réel. |

## Identification des campagnes relues

Le SHA du workflow est celui visible dans GitHub Actions. Lorsque le workflow charge un autre SHA produit connu, il est indiqué séparément. Le succès d’un job décrit son propre périmètre, pas le déploiement ou la parité intégrale.

| Campagne | Résultat GitHub | SHA workflow | SHA produit connu distinct |
|---|---|---|---|
| [50436931216](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50436931216) | success | `045c4f0a76a8` | Voir les étapes du job ; ne pas supposer le candidat courant. |
| [50439314774](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50439314774) | success | `27568a9b007f` | 3dac6827 |
| [50437859507](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50437859507) | success | `7137ef0e959f` | d7326b53 |
| [50447654231](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50447654231) | success | `a81ca117739b` | Voir les étapes du job ; ne pas supposer le candidat courant. |
| [50443734202](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50443734202) | success | `0469797a15fb` | 050ac4fc + branche de recette |
| [50440705274](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50440705274) | success | `1118dc5e10b3` | Voir les étapes du job ; ne pas supposer le candidat courant. |
| [50255746605](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50255746605) | success | `9d9f69d9af4c` | Voir les étapes du job ; ne pas supposer le candidat courant. |
| [50255746694](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50255746694) | success | `9d9f69d9af4c` | Voir les étapes du job ; ne pas supposer le candidat courant. |
| [50095484614](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50095484614) | success | `0c9a0f135300` | Voir les étapes du job ; ne pas supposer le candidat courant. |
| [50093230216](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50093230216) | success | `15501d999e4a` | Voir les étapes du job ; ne pas supposer le candidat courant. |
| [50159687928](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50159687928) | success | `825e3b724ef9` | Voir les étapes du job ; ne pas supposer le candidat courant. |
| [50079022973](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50079022973) | success | `109064ac213b` | Voir les étapes du job ; ne pas supposer le candidat courant. |
| [50159806894](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50159806894) | success | `8e0b3c6fa356` | Voir les étapes du job ; ne pas supposer le candidat courant. |
| [50452166550](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50452166550) | success | `ba59b002e45e` | ac937a66 (mêmes fichiers hors docs que le candidat) |
| [50450848486](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50450848486) | success | `9b9b945048a0` | a3ccf835 (candidat précédent) |
| [50259996408](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50259996408) | success | `f16e6fbfebcd` | 6a7c9821 (ancienne release) |
| [50436917805](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50436917805) | failure | `848bc460656f` | Voir les étapes du job ; ne pas supposer le candidat courant. |

## Contrôles de cette passe sur le candidat exact

- Suite Web locale : **848/848 tests réussis** (Node 24.24.0, `npm test`, sans identifiants d’hébergement). Extrait du journal :

```text
✔ l'API et le navigateur restent strictement limités au projet Replay (0.217907ms)
ℹ tests 848
ℹ suites 0
ℹ pass 848
ℹ fail 0
ℹ cancelled 0
ℹ skipped 0
ℹ todo 0
ℹ duration_ms 6599.380017
```

- Serveur Web réel de ce commit en local, avec identité anonyme et réponses d’univers fictives : **9/9 contrôles HTTP**. Les CGU répondent 200 ; le garde d’âge conserve le retour ; six accès directs privés refusent la session anonyme et préservent leur destination ; les examens désactivés renvoient à l’accueil. Ce n’est pas une recette navigateur ni un contrôle de rôles authentifiés. [Résultats HTTP](preuves-parite-20261219/controle-http-web.json) · [Script](preuves-parite-20261219/controle-http-web.cjs).
- Reproduction HTTP : lancer Next dans une copie du candidat avec `NEXT_PUBLIC_SUPABASE_URL=http://127.0.0.1:39191 NEXT_PUBLIC_SUPABASE_ANON_KEY=audit-local-fictif` sur le port local 39190, puis exécuter le script Node. Le script ne parle qu’au serveur local et fournit lui-même les réponses fictives du port 39191. L’oracle initial a été corrigé d’après le titre réel des CGU et le paramètre `retour` ; aucune source produit modifiée.
- Chromium local n’a pas pu démarrer (binaire absent et téléchargement bloqué), et la machine ne disposait ni de SDK/émulateur Android ni d’un téléphone connecté. Aucune nouvelle recette à deux interfaces sur le même environnement Replay n’a été obtenue pendant cette passe. Aucun paiement, envoi externe, migration ou déploiement ; la recette sur téléphone reste distincte.

**Ordre recommandé :** caisse/stock et écritures sans doublon, puis patient/centre et notifications, puis droits et rapprochements. Les parcours bloqués par une action inexistante ne peuvent pas être mis au vert par une relance de test.

## Reprise du 19 décembre : navigateur sur le candidat exact

**10/10 contrôles Chromium mobile, réel navigateur et application Web locale**, sur `7ca6ffc360ff4f1d4b32aecea0d55339a006ac7e`. CGU visibles, déclaration d’âge effectuée par le bouton réel (données fictives), conservation de la destination, six parcours qui refusent l’accès anonyme tout en affichant effectivement le formulaire de connexion, univers Examens désactivé, retour navigateur sans ouverture de l’espace privé. Le passage initial ajoutait seulement un cookie et laissait la déclaration d’âge incomplète pour l’interface ; il a été remplacé par le geste dans l’interface. Aucun code produit modifié. Le navigateur local est fourni par une distribution Chromium compatible Playwright ; toutes ses requêtes non locales ont été bloquées.

[Journal Chromium](preuves-parite-20261219/controle-chromium-web.json). Ce contrôle enrichit l’audit de la partie Web mais **n’est pas un scénario croisé authentifié**. Au périmètre de cet audit, 11 familles (05, 07–12, 15–18) ont un écart confirmé par confrontation du code, et les 16 autres n’ont pas toutes les preuves exigées. Aucun dénominateur de certification n’est déduit du simple inventaire des routes. Les corrections sont traitées dans le [plan des lots](NAXA-PLUS-PLAN-CORRECTIONS-PARITE-20261219.md), séparément des preuves manquantes.

## Annexe : inventaire des 170 entrées Web

Ce répertoire aide à revoir les points d’entrée, y compris les alias, maquettes et segments dynamiques. **Une entrée répertoriée n’est pas un scénario exécuté.** Voir la [correspondance historique Web/Kotlin](../ANDROID_PARITE_20261212.md) pour un repère statique et le [contre-audit des écarts](https://github.com/audreymendomo23-netizen/NAXA/blob/354f48132a80962aaa8f9f2fd68f096e38a8aee9/docs/design/NAXA-PLUS-CONTRE-AUDIT-UI-UX-PARITE-20261219.md) pour les sources par rôle.

- **connexion (1)** : `/connexion`
- **creation-compte (1)** : `/creation-compte`
- **mot-de-passe-oublie (1)** : `/mot-de-passe-oublie`
- **nouveau-mot-de-passe (1)** : `/nouveau-mot-de-passe`
- **achats (2)** : `/achats/credit`, `/achats/credit/suivi`
- **activation-agent (1)** : `/activation-agent`
- **admin (29)** : `/admin/abonnements-partenaires`, `/admin/alertes`, `/admin/configuration`, `/admin/examens`, `/admin/gardes`, `/admin/geolocalisation`, `/admin/journal`, `/admin/livraisons`, `/admin/messagerie`, `/admin`, `/admin/pharmaciens`, `/admin/pharmacies/[id]`, `/admin/pilotage`, `/admin/pilotage/rapports`, `/admin/pilotage/reglements/configuration`, `/admin/pilotage/reglements`, `/admin/pilotage/reservations`, `/admin/pilotage/validite`, `/admin/prestations/conventions`, `/admin/prestations/demandes`, `/admin/prestations`, `/admin/produits`, `/admin/profil`, `/admin/promoteurs`, `/admin/promoteurs/partenaires/[id]`, `/admin/rappels-lots`, `/admin/suivi-professionnels`, `/admin/support-agents`, `/admin/univers`
- **aide (1)** : `/aide`
- **assistance (1)** : `/assistance`
- **bebe-maman (1)** : `/bebe-maman`
- **centre-examens (9)** : `/centre-examens/agenda`, `/centre-examens/comptabilite`, `/centre-examens/equipements`, `/centre-examens/ia`, `/centre-examens/messages`, `/centre-examens`, `/centre-examens/personnel`, `/centre-examens/resultats`, `/centre-examens/securite`
- **client (13)** : `/client/examens`, `/client/historique`, `/client/messages`, `/client/ordonnances`, `/client`, `/client/posologie`, `/client/profil/[section]`, `/client/profil/adresse`, `/client/profil/apparence`, `/client/profil/favoris`, `/client/profil/langue`, `/client/profil`, `/client/profil/paiement`
- **commande (2)** : `/commande/bebe-maman`, `/commande/nouvelle`
- **completer-profil (1)** : `/completer-profil`
- **conditions-utilisation (1)** : `/conditions-utilisation`
- **demo (1)** : `/demo/otp`
- **equipe-support (2)** : `/equipe-support/dossiers/[ticketId]`, `/equipe-support`
- **examens (1)** : `/examens`
- **faq (1)** : `/faq`
- **gardes (1)** : `/gardes`
- **invitation (2)** : `/invitation/livreur`, `/invitation/personnel-examen`
- **naxa (1)** : `/naxa/cumuls`
- **notifications (2)** : `/notifications`, `/notifications/rapport-service/[id]`
- **offre (1)** : `/offre/[pharmacieId]/[produitId]`
- **Racine (1)** : `/`
- **panier (1)** : `/panier`
- **parapharmacie (1)** : `/parapharmacie`
- **partenaire (9)** : `/partenaire/abonnement`, `/partenaire/affectations`, `/partenaire/catalogue`, `/partenaire/examens`, `/partenaire/paiements`, `/partenaire/prestations/convention`, `/partenaire/prestations`, `/partenaire/prestations/parametres`, `/partenaire/reservations`
- **pharmacie (61)** : `/pharmacie/affectations`, `/pharmacie/aide`, `/pharmacie/assistant`, `/pharmacie/assurance`, `/pharmacie/caisse/[section]`, `/pharmacie/caisse/maquette-visuelle`, `/pharmacie/caisse`, `/pharmacie/caisse/parcours-ui`, `/pharmacie/caisses`, `/pharmacie/caisses/privileges`, `/pharmacie/commandes`, `/pharmacie/comptabilite/plan`, `/pharmacie/comptable/clotures`, `/pharmacie/comptable/creances-bordereaux`, `/pharmacie/comptable/documents`, `/pharmacie/comptable/journal-audit`, `/pharmacie/comptable/journal-ventes`, `/pharmacie/comptable`, `/pharmacie/comptable/profil`, `/pharmacie/comptable/rapports-exports`, `/pharmacie/comptable/rapprochements`, `/pharmacie/comptable/referentiels`, `/pharmacie/comptable/rejets-relances`, `/pharmacie/comptable/service`, `/pharmacie/gestionnaire-stock/commandes`, `/pharmacie/gestionnaire-stock/fournisseurs-receptions`, `/pharmacie/gestionnaire-stock/historique-rapports`, `/pharmacie/gestionnaire-stock/inventaires`, `/pharmacie/gestionnaire-stock/lots-peremptions`, `/pharmacie/gestionnaire-stock`, `/pharmacie/gestionnaire-stock/profil`, `/pharmacie/gestionnaire-stock/reservations`, `/pharmacie/gestionnaire-stock/service`, `/pharmacie/gestionnaire-stock/stock-logistique`, `/pharmacie/livreur`, `/pharmacie/livreur/profil`, `/pharmacie/messages`, `/pharmacie`, `/pharmacie/paiements`, `/pharmacie/pharmacien/[section]`, `/pharmacie/pharmacien`, `/pharmacie/pharmacien/service`, `/pharmacie/pharmacien/suivi-patients`, `/pharmacie/pilotage`, `/pharmacie/pilotage/rapports`, `/pharmacie/promoteur/aide`, `/pharmacie/promoteur/comptabilite/droits`, `/pharmacie/promoteur/comptabilite`, `/pharmacie/promoteur/convention`, `/pharmacie/promoteur/credits`, `/pharmacie/promoteur/livraisons`, `/pharmacie/promoteur`, `/pharmacie/promoteur/paiements`, `/pharmacie/promoteur/parametres`, `/pharmacie/promoteur/profil`, `/pharmacie/promoteur/reseau`, `/pharmacie/promoteur/securite`, `/pharmacie/promoteur/services`, `/pharmacie/rappels-lots`, `/pharmacie/responsable/credits`, `/pharmacie/suspendue`
- **pharmacien (1)** : `/pharmacien/validations`
- **politique-confidentialite (1)** : `/politique-confidentialite`
- **politique-securite (1)** : `/politique-securite`
- **prestations (2)** : `/prestations/demande/[id]`, `/prestations`
- **produit (1)** : `/produit/[id]`
- **promoteur (2)** : `/promoteur/paiements/[id]/recu`, `/promoteur/paiements`
- **recherche (1)** : `/recherche`
- **reservation (2)** : `/reservation/[id]`, `/reservation/[id]/recu`
- **resultats (1)** : `/resultats`
- **scanner (1)** : `/scanner`
- **suivi (5)** : `/suivi`, `/suivi/professionnel/demande`, `/suivi/professionnel/disponibilites`, `/suivi/professionnel`, `/suivi/professionnel/patients`
- **univers-reservation (1)** : `/univers-reservation/[id]`
- **verification-age (1)** : `/verification-age`

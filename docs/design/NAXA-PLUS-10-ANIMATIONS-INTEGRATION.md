# NAXA+ · Intégration des dix animations

## 19 décembre 2026 · Qualification du cœur Android

La [recette finale](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50449363362/job/155663726597) passe sur `cd149440`: vague à 800/250 ms (assertions de durée), états accessibles et mouvement réduit sur émulateur ; [vidéos de recette](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50449363362/artifacts/17294480775). La boîte « Pixel Launcher isn't responding » du précédent run était visible sur la vidéo et a été traitée uniquement dans l’émulateur. Le delta cœur et ses tests sont intégrés au candidat. Aucun changement des écrans hors périmètre. [Candidat `a3ccf835`](https://github.com/audreymendomo23-netizen/NAXA/commit/a3ccf835bead9622d886e3fd6b39e2b5663961bf) · [Contrôle Web + Android sur ce SHA](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50450848486) : **2/2 jobs verts** (build et tests Web sur configuration synthétique ; compilation et tests unitaires Android). Les preuves ciblées en émulateur, Chromium et PostgreSQL jetable restent distinctes de la production. Aucune migration hébergée appliquée, aucun déploiement ni essai téléphone.


## 19 décembre 2026 · Audit de clôture (04 h 50, Douala)

**Ouvert.** Le prompt maître et les vidéos restent normatifs, et seul le périmètre de l’action justifie un changement d’interface.

- Web : [Messages / Panier](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50438964394), [Profil](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50439618428) et [Favoris](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50438319485) vérifiés par scénarios Chromium réels sur fixtures isolées. Le profil a passé sans changement produit après attente du chargement de l’identité. Le défaut d’hydratation lié au panier prérempli a été reproduit sur le témoin, non imputable aux changements d’animation sur ces preuves. Les squelettes statiques restent volontaires hors exceptions animées validées ; ne pas extrapoler une couverture dynamique globale.
- Android : [cœur accessible vert](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50439415262/job/155631816320), correctif sémantique uniquement `edd37874`, intégré au candidat `331aff6f`. [Comparatif sous le vrai thème](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50438089107) vert sur composants, captures fixes. [Diagnostic groupé Annuaire/Officine/Panier/Fiche produit](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50439715342) en cours : tests précédents incomplets sur la recherche, l’enregistrement en officine et l’initialisation du panier. Séparer une absence de repère ou de donnée fictive d’un défaut de l’interface.
- Non-régression dynamique à prouver dans les écrans réels : ouverture/fermeture, interruption, mode réduit et continuité, références vidéos à l’appui. Aucun déploiement ni test sur téléphone du propriétaire.


Références : le prompt utilisateur est normatif pour les comportements ; la vidéo « Clic Droit — 10 animations que l’IA ne fait pas », dans le dossier VIDEOS de FAMILLE-NAXA, donne l’illustration. L’audit ne demande pas de remplacer une animation déjà présente. Cette branche ne modifie pas les services, les API métier, les permissions, les migrations ni le déploiement.

| Effet | Première cible Web | Première cible Android / limite |
|---|---|---|
| LiquidHeart | Cartes médicaments et offres, résultats | Aucun contrôle natif d’écriture des favoris confirmé |
| SquashToggle | Configuration de livraison, contrôle local avant le bouton Enregistrer | Switch Material existant laissé intact |
| SegmentedControl | Catégories de l’historique client | FilterChip existant laissé intact dans les écrans audités |
| ExpandingSearchBar | Recherche secondaire, bandeau Client | Recherche native et animations existantes laissées intactes |
| OriginMenu | Changer d’écosystème, bandeau Client | Menus Compose existants laissés intacts |
| SkeletonReveal | Chargement initial de l’historique, auparavant textuel | NaxaLoadingRows existant laissé intact |
| MorphingButton | Rapport à la demande, attente indéterminée | Aucun paiement, accès ni fiscalité animé |
| HoldToConfirmButton | Vider uniquement le panier non envoyé ; alternative accessible | Aucun geste de remise modifié |
| MagneticButton | CTA public vers la connexion, pointeur fin uniquement | Sans objet en tactile |
| VelocityTiltSlider | Réglage du rayon de livraison, bulle seulement | Réglage du rayon de livraison, Slider Material conservé |

C’est une première implantation par effet, pas un déploiement à toutes les cibles auditables. Comparer le rendu au clip et vérifier la qualification Android, le clavier, TalkBack, les interruptions, le mouvement réduit, les thèmes et les petits écrans avant d’élargir. Le paiement, le scanner, les confirmations sensibles et les anciens squelettes ne sont pas modifiés. Aucun pourcentage inventé.

## Passe d’approfondissement Web · 18 décembre

| Effet | Conformité reprise et surface |
|---|---|
| ExpandingSearchBar | En-tête de recherche, notamment `/resultats` : la loupe se déplace et le champ se dévoile sans étirer le texte. Ouverture/fermeture réversibles sans démonter le champ, pas de déplacement de la page, focus restitué avec Échap, raccourci ordinateur, saisie conservée quand on clique ailleurs, champ fermé exclu du clavier, mouvement réduit. Les suggestions et destinations restent les mêmes. |
| MagneticButton | Accueil public : surface et libellé se déplacent séparément, ombre inverse, traitement regroupé par image. Zone cliquable et destination `/connexion` stables. Aucun déplacement d’attraction au clavier, au tactile ou en mouvement réduit. |
| MorphingButton | Rapport à la demande : une seule requête même au double clic, durée indéterminée sans pourcentage, état d’erreur et reprise, « Voir le rapport » seulement après réponse réussie. Actualisation et exports conservés. La période ne change pas pendant la génération ou l’export. |

Contrôles ciblés Chromium : recherche sur la vraie route `/resultats` et CTA sur l’accueil Web exécutés avec et sans mouvement réduit, en local et sans données de production. Le composant Rapport est testé séparément avec réponses simulées (double clic, échec, reprise, résultat, disponibilité de l’export), non avec un rapport d’une pharmacie. Aucun scénario de paiement ou d’émission n’est modifié.

Ce lot ne clôture pas la couverture : il ne réimplante ni les effets déjà animés, ni les contrôles sensibles. Pas de nouvelle modification Android dans cette passe. Restent à qualifier le rendu sur appareil, les effets des autres surfaces éligibles et la comparaison complète au clip. Aucun déploiement.

### Extension des écrans Web concernés

| Route | Intégration | Garde de non-régression |
|---|---|---|
| `/client/messages` | `SegmentedControl` pour Conversations / Archivées ; `SkeletonReveal` en lignes de conversation puis apparition des résultats | Même filtre, même recherche, mêmes liens et actions d’archivage ; pas d’animation de succès sur erreur. |
| `/client/profil/favoris` | `SegmentedControl` pour Tous / Médicaments ; attente en grille `SkeletonReveal` | La grille existante et les interactions de favoris ne sont ni remplacées ni recouvertes d’un second effet. |
| `/pharmacie/pharmacien/service` | Attente des sessions avec `SkeletonReveal` en lignes | Les commandes de prise et de fin de service, leur retour utilisateur et les autorisations restent inchangés. |
| `/pharmacie/pilotage` | Attente du tableau de bord avec `SkeletonReveal` en grille | Aucun changement aux données, aux indicateurs, aux droits ni aux accès. |

Le squelette demeure un indicateur d’attente, pas un état métier. Son annonce est textuelle ; ses formes sont décoratives. Le balayage et l’apparition sont neutralisés avec la préférence de réduction des mouvements. Les composants déjà animés de l’accueil, de la recherche, des adresses et des offres sont laissés tels quels. Cette extension concerne uniquement le Web NAXA+, sans publication en production ni changement du site institutionnel.


### Suite de couverture Web

| Surfaces retenues | Effet et limite |
|---|---|
| `/client` | `SkeletonReveal` pour l’attente de l’espace et le chargement initial du suivi. |
| `/notifications` | Squelette de lignes pour la liste, sans appliquer d’effet aux permissions, aux actions ni aux notifications déjà chargées. |
| `/panier`, `/commande/bebe-maman` | Squelette de lignes pendant l’initialisation du panier. Aucun effet ajouté au paiement, à la validation, au vidage ni aux actions quantité. |
| `/admin/pilotage`, `/admin/pilotage/rapports` | Squelettes des statistiques initiales et de l’historique. Les statistiques déjà présentes restent visibles lors de l’actualisation ; aucun changement à la génération, à l’export ou aux droits. |
| `/client/profil` | `VelocityTiltSlider` pour le zoom de recadrage de la photo. Bornes, pas, clavier, recadrage, sauvegarde et accès caméra inchangés. |

Surfaces contrôlées sans changement : les squelettes des adresses, les indicateurs existants des offres et les animations déjà présentes ne sont pas remplacés ; les écrans serveur sans attente visible (examens client, service stock/comptable) ne reçoivent pas de faux chargement ; les autorisations, reçus, paiements, commandes en cours de validation, actions pharmaceutiques et invitations restent hors périmètre. Les démos ne servent pas de preuve de couverture. Tous les squelettes de ce lot disparaissent sans ajouter de balayage aux vues chargées. Pas de changement Android.

### Extension suivante du Web

- **Configuration administrateur :** `SquashToggle` pour le mode nuit et `SegmentedControl` pour la langue. Les préférences locales, le libellé du document ainsi que les callbacks sont conservés. Les deux contrôles sont désactivés jusqu’à l’initialisation des préférences.
- **Profil administrateur, commandes pharmacie et recherche publique :** `SkeletonReveal` se substitue uniquement au texte d’attente. Sur la recherche, seul le fallback Suspense change : ni les résultats déjà animés ni les filtres n’ont été modifiés. Sur les commandes, aucune action, transition de statut ou permission n’est remplacée.

Les sélecteurs animés de la langue côté client et des heures de prise en posologie restent intacts ; les confirmations médicales et financières, le parcours caisse, les reçus et les invitations ne sont pas concernés. Ne pas geler ni réanimer artificiellement les contenus déjà présents pendant une actualisation.

### Qualification du rendu de la dernière extension

Le mode performance global neutralisait les animations et transitions CSS, y compris le balayage des squelettes et l’interrupteur de Configuration. Les quatre vues seules optent maintenant explicitement pour ces effets, seulement si l’utilisateur n’a pas demandé de réduire les mouvements. Les surfaces s’alignent sur le thème NAXA choisi, sans réactiver les autres effets CSS du site.

Recette Chromium locale à 360 et 1280 px, avec données synthétiques : langue au clavier et mode nuit conservés au rechargement ; attentes Profil et Commandes visibles puis remplacées par leur contenu ; fallback Recherche constaté sur le build ciblé, testé en retardant l’hydratation puis retiré au chargement de l’interface. Le balayage est présent en mode normal et absent en mode réduit. Pas de donnée cliente, de publication ni de modification des règles métier.

## 19 décembre · Qualification cumulative Android

Produit commun `63eb8a24` : les décisions et le détail du second chantier sont consignés dans [la continuité](../CONTINUITE_IA_NAXA.md). La [recette sur la version précédente](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50435422046) reste valide pour ses cinq scénarios. Le [nouveau contrôle correspondant au repli recherche et à la fermeture du menu](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50436905532) remplace le contrôle cassé par le sélecteur de focus réutilisé. L’animation du cœur s’appuie sur l’ajout/retrait natif au compte et la synchronisation Web, et n’est pas confondue avec la [preuve de transport croisé](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50436917805) sur serveur fictif partagé. Verdicts en attente, aucune publication commerciale.

## 19 décembre 2026 · Garde de non-régression UI/UX

Toute intégration ou correction d’animation et de parité est comparée au [prompt maître NAXA+ exact](https://github.com/audreymendomo23-netizen/NAXA/blob/63eb8a24c90a6394ea483b0df7887308838d90ed/docs/design/NAXA-PLUS-PROMPT-MAITRE-UI-UX-ANDROID.md) et aux cinq vidéos de référence du [dépôt FAMILLE-NAXA](https://github.com/audreymendomo23-netizen/FAMILLE-NAXA/tree/2c617565019b9c737be7c36f7d68931b2d3dcb52/VIDEOS). Les extraits ont été ouverts et examinés. Le prompt fait foi sur les comportements ; les vidéos guident la continuité des transitions et des gestes, la hiérarchie et l’immersion. Ils ne se substituent pas à la palette, la typographie et la navigation de NAXA+.

- [Clic Droit — 10 animations](https://github.com/audreymendomo23-netizen/FAMILLE-NAXA/blob/2c617565019b9c737be7c36f7d68931b2d3dcb52/VIDEOS/Clic_Droit___10_animations_que_l%E2%80%99IA_ne_fait_pas__sauf_si_tu_lui_demandes____laquelle_tu_ajoutes_en_premier___%23webdesign_%23animation_%23ui_%23claude_%23sitewe(720p).mp4) · extrait référencé par blob `3a07df43dd82`.
- [DailyFlutterUI — Live Tracking](https://github.com/audreymendomo23-netizen/FAMILLE-NAXA/blob/2c617565019b9c737be7c36f7d68931b2d3dcb52/VIDEOS/DailyFlutterUI___This_Live_Tracking_UI_is_TOO_SMOOTH_%F0%9F%A4%AF_%23flutterdeveloper_%23flutter_%23programming_%23coding___Instagram(720p).mp4) · extrait référencé par blob `be6437b3ef05`.
- [Kree8 Studios — Landing immersive](https://github.com/audreymendomo23-netizen/FAMILLE-NAXA/blob/2c617565019b9c737be7c36f7d68931b2d3dcb52/VIDEOS/Kree8_Studios___%F0%9F%8C%9FDesigning_an_Immersive_Beauty_Cream_Mobile_Landing_Page_%F0%9F%8C%9F__WE_ARE_NOW_AVAILABLE_FOR_WORK__%F0%9F%93%A7_Hit_the_DM_or_mail_us_at_contact%40sprrr(720p).mp4) · extrait référencé par blob `ae0b9384b0c1`.
- [Sabir Developer — Doctor App](https://github.com/audreymendomo23-netizen/FAMILLE-NAXA/blob/2c617565019b9c737be7c36f7d68931b2d3dcb52/VIDEOS/Sabir_Developer___Doctor_App_In_Flutter_%F0%9F%91%A8%E2%80%8D%E2%9A%95%EF%B8%8F___Instagram(720p).mp4) · extrait référencé par blob `451eb0c18c7c`.
- [Zee Palm Labs — Booking](https://github.com/audreymendomo23-netizen/FAMILLE-NAXA/blob/2c617565019b9c737be7c36f7d68931b2d3dcb52/VIDEOS/Zee_Palm_Labs___Comment_%E2%80%9CCODE%E2%80%9D_for_Code_%F0%9F%91%87__This_Booking_App_UI_is_TOO_SMOOTH_%F0%9F%8F%9D%EF%B8%8F%E2%9C%A8__%23flutterdeveloper_%23flutter_%23programming_%23coding___Instagram(720p).mp4) · extrait référencé par blob `b993ad6ca27c`.

**Critères avant de déclarer le rendu validé :** comparer la version avant changement au candidat exact, mêmes rôle, données fictives, taille et scénario. Capturer les écrans réels de l’app et du Web concernés, lisibles à 360 dp/px et sur une largeur adaptée, en clair/sombre ; vérifier palette, lisibilité, typographie, libellés, boutons, retours, navigation, focus et accessibilité. Montrer les gestes et transitions par enregistrement ou images intermédiaires dans les modes normal et réduit. Inspecter attente, vide, erreur, succès, refus et retour ; aucune action métier déclenchée par l’animation, aucun déplacement non choisi.

**Limite de la preuve actuelle :** le [candidat Android exact](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50436905532/job/155623628198) passe 7/7 par mode et son [archive](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50436905532/artifacts/17288812226) contient des captures des composants en clair et sombre. Ce sont des écrans de recette isolés sous un thème Material de test (accent violet), pas des écrans NAXA+ complets, pas une vidéo des transitions ni une comparaison avant/après. Le [build Web exact](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50437521274/job/155625621786) et la [recette croisée messagerie–examens](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50436931216/job/155623713254) passent, sans constituer une preuve visuelle. Nouvelle revue visuelle et qualification du cœur toujours nécessaires.

**Lots professionnels ouverts :** [cycle centre d’examens](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50437859507) et [exports comptables Android](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50437881260), branches séparées, recettes synthétiques. Leurs résultats techniques ne remplacent ni les captures comparatives dans l’interface réelle ni le contrôle des gestes. Aucune publication ni mise en production.


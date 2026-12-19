# NAXA+ · Intégration des dix animations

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

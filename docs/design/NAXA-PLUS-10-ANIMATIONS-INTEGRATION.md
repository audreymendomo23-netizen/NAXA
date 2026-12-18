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

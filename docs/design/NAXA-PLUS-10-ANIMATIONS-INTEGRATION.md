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

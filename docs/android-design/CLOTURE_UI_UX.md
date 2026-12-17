# NAXA+ Android · Règles de clôture du 17 décembre 2026

Le [plan actif](../PLAN_BULKS_NAXA_ANDROID.md) et la [revue des neuf vidéos](REVUE_IMMERSIVE_20261216.md) documentent les prescriptions retrouvées. Le propriétaire a fourni les 22 sections du prompt maître NAXA+ au cours de la reprise du 17 décembre. Ce texte prévaut. Les quatre références principales sont Booking App, Doctor App, Live Tracking et Beauty Cream. Les cinq autres exemples complètent ces références pour la connexion, le code, le panier, le thème et la caisse.

## Décision par écran

Traiter ensemble les 170 routes et 22 sous-vues du registre. Les trois démonstrations debug doivent rester isolées de la distribution. Pour chaque ligne, préciser le rôle, l’état, la taille, le thème, la version, la preuve et les écarts. Les neuf critères suivants conditionnent le vert. Une exception doit être motivée et relue pour l’écran concerné.

1. **Composition** — respecter Manrope, la charte 70/18/7/5 en mode clair, le thème sombre, les zones système et la hiérarchie de l’action principale. Vérifier téléphone compact, grand écran et paysage.
2. **Animation** — rapprocher les gestes des minutages des vidéos pertinentes et vérifier les mouvements réduits.
3. **Photographie** — contrôler le cadrage et la pertinence des images locales. Prévoir une présentation sobre quand aucune photo réelle n’est autorisée.
4. **Transition** — contrôler entrée, retour et annulation du retour prédictif, conservation du contexte et absence de fuite lors d’un changement d’identité.
5. **Accessibilité** — vérifier avec TalkBack l’ordre, les noms, les erreurs et la sélection. Contrôler les cibles tactiles, le clavier, le contraste et le texte agrandi.
6. **États métier** — vérifier chargement, vide, refus, erreur, reprise, succès, donnée nulle et zéro. Ne rejouer aucune transaction à la reprise.
7. **Rendu réel** — joindre captures et enregistrement du parcours sur appareil. Distinguer les composants sur données fictives des dossiers authentifiés.
8. **Performances** — mesurer sur appareil la fluidité des gestes, la réactivité et les blocages. Les images sous horloge de test ne mesurent pas ces durées.
9. **Recette** — vérifier l’action, son résultat réel et le retour pour chaque rôle autorisé. Contrôler aussi le refus, le double appui et la non-régression des fonctions existantes.

La clôture globale requiert une décision documentée pour chaque ligne, les écarts corrigés puis revérifiés et les contrôles CI réussis. Toute preuve manquante maintient le critère ouvert. L’inventaire DEX et la navigation par profil établissent respectivement la présence du code et le fonctionnement des destinations testées.

## Application des sections 1 à 22

- **1 à 4 et 8 à 10** — Pour chaque intention, partir du rôle, de l’information prioritaire et de la décision attendue. Préserver les moteurs et les contrôles. Tracer inventaire, parcours, charte, maquette, contre-audit, validation, implémentation, raccordement, qualification et vérification de non-régression.
- **5 à 7, 11 à 13** — Distinguer les pages immersives, les formulaires à étapes, les outils de caisse, les dossiers et les visualisations. Sur une page immersive, viser 30 à 45 % de photographie, jusqu’à 50 % si utile pour le détail. Conserver les vraies photos, la charte sémantique et les quatre destinations. Vérifier la lisibilité derrière les barres système.
- **14 à 16 et 21** — Comparer la continuité du geste et du retour, y compris son annulation. Durées indicatives en millisecondes, 80–180 pour un geste court, 150–250 pour une sélection, 200–350 pour un composant, 250–450 pour une page et 350–600 pour une immersion complexe. Ne jamais ralentir une opération.
- **17 à 20** — Visualiser uniquement les mesures disponibles avec équivalent textuel. Aucun pourcentage sans référence, aucune position sans GPS et consentement, aucune célébration sur déclaration, retour USSD ou statut inconnu.
- **22 A à E** — Pour chaque intention et état, rattacher l’étude individuelle, la capture Android, la vidéo du geste, les mesures, la comparaison, la recette et le contre-audit indépendant. Les variantes de l’atlas sont des études, les essais des onze profils utilisent des données de test. L’enregistrement de l’émulateur est réservé aux parcours publics et ne doit jamais contenir de données de patients ou de comptes réels.

Le contrôle sur téléphone physique est consigné séparément. À lui seul, son report n’invalide pas les preuves obtenues sur Android. Un parcours sans preuve ou sans contre-audit indépendant demeure ouvert.

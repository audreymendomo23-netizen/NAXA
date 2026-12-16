# NAXA+ Android • atelier de qualification

**Référence en vigueur au 16/12/2026.** Le prompt maître de refonte NAXA+ Android s’applique à tous les bulks, fiscalité comprise. Consulter le [plan et l’index des neuf vidéos de FAMILLE-NAXA](../PLAN_BULKS_NAXA_ANDROID.md) avant la conception et la comparaison des rendus.

À la racine du dépôt, exécuter `python docs/android-design/catalogue.py /tmp/naxa-atlas`. Ouvrir index.html pour parcourir les intentions et leurs variantes. Le CSV distingue les références de parité et les états à qualifier. Les vues d’étude utilisent des compositions partagées. L’absence de données ne doit pas devenir une valeur zéro.

## Reproduire les rendus

Depuis android, avec Gradle 8.11.1 et le SDK du projet, dans un environnement isolé sans identifiants ni configuration de production, exécuter

```sh
gradle -PNAXA_PARALLEL_ALPHA=true -PNAXA_VISUAL_TESTS=true :app:testDebugUnitTest --tests '*RendersTest*'
cd app/build/reports/naxa
ffmpeg -framerate 125/6 -i seq%03d.png -vf 'scale=540:-2,format=yuv420p' -c:v libx264 -crf 16 -movflags +faststart parcours.mp4
```

Pour une exécution hors ligne avec dépendances en cache, ajouter `-PNAXA_ROBOLECTRIC_JARS=/chemin/absolu` vers le répertoire des JAR instrumentés. La suite de rendu reste séparée de la compilation destinée à la diffusion.

Le test monte MainActivity avec Robolectric API 35 et capture decorView. Les images espacées de 48 ms sur l’horloge Compose montrent la connexion, le passage en visiteur, l’ouverture du catalogue et le focus. Les temps de réflexion entre actions sont exclus. Le clavier système et la barre d’état ne sont pas rendus par cette méthode. Elle ne mesure ni FPS, ni latence réelle. Les fenêtres distinctes nécessitent leur propre capture.

Le contrôle « NAXA Android visual review » de la PR interne exécute RendersTest et BusinessRendersTest avec des hôtes réservés en .invalid. Les captures sont conservées cinq jours. Voir la [revue des neuf références](REVUE_IMMERSIVE_20261216.md).

## Critères de revue

- Connexion. Vérifier que la déclaration d’âge séparée reste absente. Conserver la lisibilité sur la limite image / surface et l’accès à toutes les actions en défilement. Tester ultérieurement l’ouverture du clavier et le retour prédictif sur système Android.
- Recherche. Le titre court doit apparaître après la contraction de la photographie. Saisie conservée après Achats. Au retour système depuis Recherche, afficher Accueil. Les requêtes réseau ne sont pas exécutées dans cette suite.
- Visiteur. Achats et Profil présentent l’accès à la connexion sans données personnelles. Vérifier le tiroir, la variante sombre, les formats 320, 412 et 840 dp et le rail.
- Pour chaque profil authentifié, conserver une preuve datée du compte de qualification anonymisé, de l’organisation, du statut serveur, des contrôles d’accès et des transitions. Ne jamais versionner de jeton, de document de santé ou de localisation personnelle.

## Contrôle des 170 correspondances

Après la compilation debug ordinaire, depuis la racine du dépôt, lancer

```sh
python docs/android-design/catalogue.py /tmp/naxa-register --registry-only
python docs/android-design/verify_routes.py /tmp/naxa-routes.csv android/app/build/outputs/apk/debug/app-debug.apk
```

Le script compare les fichiers page.tsx avec les chemins du registre, exclut les doublons, vérifie la variante et lit les index des fichiers sources des classes DEX. Les démonstrations restent dans debug. La présence d’une classe ne donne aucune garantie d’accès à sa fonction, de droit métier ou d’équivalence des résultats.

La suite visuelle inclut BusinessRendersTest. Les images fixture-* représentent exclusivement des composants exécutés avec des données de test en mémoire. Pour le panier, le contrôle porte sur les bornes de quantité, le changement de quantité et l’ouverture unique après un clic. Pour le stock, il vérifie la sélection puis la désélection d’une catégorie. Pour la livraison, il vérifie que l’annulation retire la progression. Pour le paiement, il distingue deux présentations. Il ne valide aucun encaissement et ne contacte aucun opérateur.

Le registre contient 170 routes et 22 sous-vues. La référence historique de vérification d’âge renvoie aux CGU. Le rapport de service s’ouvre depuis une notification. Vérifier que la lecture reste explicite et que la reprise d’une consultation ne rejoue aucune action.

Les tests des composants couvrent aussi les filtres, la recherche sans accents, le passage d’une méthode de préparation fiscale à l’autre, la sélection d’une page après filtrage, la correction du code et le bouton de reprise avec le texte agrandi. Comparer le rapport aux données de test. Le compteur à zéro doit rester visible et le montant absent doit être omis.

## À vérifier en environnement de qualification

| Parcours | Preuve attendue sur les deux plateformes | Refus et reprise |
|---|---|---|
| Produit et offre | Même produit et même officine, téléchargement de la seule photo autorisée, retour à la recherche et relecture du stock | Prix ou quantité modifiés, photo non autorisée, URL invalide, compte non habilité, perte réseau |
| Comptoir | Rapprocher réservation, décision concernant le stock, journal de caisse et reçu | Rôle non autorisé, refus du stock, double appui et reconnexion |
| Paiement | Vérifier accord officine, déclaration, rapprochement marchand puis confirmation serveur | Sortie USSD, contrôle en attente, réponse tardive, changement de canal |
| Livraison | Vérifier consentement, position datée, arrivée, confirmations du client et du livreur | Mission réaffectée, GPS refusé, réception anticipée, perte réseau |
| Isolation | Contrôler la même opération avec chaque poste prévu, puis avec une autre organisation de test | Aucun détail ou action de la session précédente après changement de compte |

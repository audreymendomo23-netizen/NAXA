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

## Revue du candidat [3955bea5](https://github.com/audreymendomo23-netizen/NAXA/commit/3955bea54cefc203938a71e198d26ad095550c8e)

Les [trois contrôles visuels](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49961233861) ont réussi après une relance. Les liens temporaires GitHub Actions ci-dessous sont conservés cinq jours. Le dossier autonome NAXA-Android-Revue-UX-20261217.zip regroupe la comparaison et les preuves de ce passage. Ne pas utiliser la vidéo de l’essai interrompu comme preuve de réussite.

| Éléments | Résultat et portée |
|---|---|
| [Études](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49961233861/artifacts/17074515825) | 192 fichiers par thème, soit 384 rendus distincts. Les variantes sont consultables dans l’atlas. Des compositions partagées subsistent. L’export couvre la vue principale de chaque entrée et ne remplace pas la validation des états. |
| [Compose](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49961233861/artifacts/17074610598) | 33 scénarios exécutés sans exclusion, 160 PNG dont 118 contenus distincts. Les tests de onze profils sur téléphone et tablette montent les destinations du catalogue avec des données isolées. Les validations de la DSF, de la caisse, du suivi et du paiement portent sur les composants testés. |
| Registre | 170 routes dont 167 avec cible principale et 3 de démonstration, 22 sous-vues, 44 fichiers Kotlin retrouvés dans le DEX debug. Les sous-parcours fiscaux et les fenêtres contextuelles ne sont pas tous individualisés par cet inventaire. |
| [Android API 35 avec animations](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49961233861/artifacts/17073079672) | Émulateur 320 × 640, densité 160, compilation debug isolée, huit captures, sept entrées documentées et deux enregistrements WebM. Les parcours filmés utilisent des hôtes réservés .invalid. Aucun compte patient réel. |

### Comparaison et décisions

| Intention | Observation vérifiée | Décision |
|---|---|---|
| Accéder à son compte et lire les conditions | La photo de connexion passe derrière la barre système. Le texte de consentement précède le bouton. La référence 169 correspond à la feuille des conditions. Aucune déclaration d’âge séparée. | La vue compacte défile. Le cadrage de l’entrée privilégie la saisie. Vérifier les indicateurs système sur les autres appareils. |
| Créer ou récupérer un compte | Les maquettes ne réclament plus d’identifiant patient à la création. Le retour du clavier, le passage entre champs et les boutons désactivés sont testés. L’étape d’identité réserve davantage d’espace aux champs et à l’indicateur d’avancement, avec une photo de 20 % dans l’étude. | Le premier essai filmé ne trouvait pas « Prénom » après fermeture des CGU. La même révision a réussi à la relance. La cause de l’intermittence reste à isoler. |
| Accéder aux univers et revenir | Les deux univers publics affichent l’erreur de catalogue, la reprise et l’accès à la connexion. La barre conserve quatre onglets. Sur l’accueil Android la recherche est intégrée à l’image et le tiroir présente les autres destinations. | Les photos et la hiérarchie des actions diffèrent des études. Le catalogue public disponible et le passage à une transaction authentifiée restent à comparer. |
| Rechercher et lire une fiche | La commande se contracte pendant la recherche et refuse le double envoi. Sur tablette le retour ferme la fiche avant de quitter la recherche. | L’essai isolé vérifie le nombre d’appels du bouton. Vérifier encore la fiche avec une offre réelle autorisée et le retour prédictif annulé. |
| Naviguer dans un espace professionnel | La sélection des destinations est testée sur barre et rail. Les états de formulaire sont séparés par rôle, compte et officine. | Les captures de navigation présentent les intitulés des modules. Le détail des opérations habilitées, la restauration des brouillons après arrêt et le changement réel d’officine restent à qualifier. |

### Fluidité et accessibilité

Le premier film dure 29,51 s, démarrage inclus. Dernier relevé avant la fermeture, 53 images en retard sur 201 (26,37 %), durée médiane 26 ms et 90ᵉ percentile 150 ms. Le second dure 19,96 s. Dernier relevé, 49 sur 183 (26,78 %), médiane 30 ms et 90ᵉ percentile 150 ms. Les relevés intermédiaires sont cumulatifs pour chaque séquence. Ils ne doivent pas être additionnés. Le rendu logiciel, la compilation debug et la capture peuvent influencer ces chiffres. L’origine exacte des ralentissements n’est pas établie.

**Décision UI/UX maintenue ouverte.** La relance verte ne clôture pas la stabilité ni la fluidité. Comparer les mêmes gestes sans enregistrement en compilation optimisée. Compléter les captures et vidéos des autres parcours, les tests TalkBack, les états hors ligne et les recettes métier par rôle. Soumettre les comparaisons à un contre-audit visuel indépendant. Les 185 autres entrées du registre n’ont pas de capture rattachée dans cette campagne sur émulateur. Cela ne préjuge pas des autres essais fonctionnels.

## 17–18 décembre 2026 · NAXA+ Android · Reprise de la PR 118

Candidat [a9918ece](https://github.com/audreymendomo23-netizen/NAXA/commit/a9918ece88ecd3a8f55cde7434f24edec96e0bc5). Les résultats du 17 décembre sur 3955bea5 restent historiques. Les changements sont sur la branche de travail. Aucune publication ni modification de production.

- [Qualité](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50174856382) 10/10, [Alpha](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50174856421) 5/5, [Android](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50174856518) 6/6 après perte de l’émulateur et relance du job d’intégration, [Support Replay Android et Chromium](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50174856338) 1/1. Le décompte porte sur les jobs, distinct des tests individuels ignorés.
- [Revue visuelle](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50174856512) · Décodage des photos locales hors fil principal, transformation des six cases du code dans la couche graphique, annonce d’erreur accessible, protection des indicateurs système au défilement et libellé compact sur une ligne. Synchronisation des captures de connexion et d’accueil avec les photos. 34 scénarios, 162 PNG Compose dont 120 empreintes distinctes, 192 études par thème. Sur Android 15, huit captures et deux films publics sur sept entrées (001, 002, 003, 039, 053, 079 et 169). Le rendu Compose de l’inscription standard a précédé la photo, présente sur la capture Android. Les écrans de catalogue montrent le chargement ou l’erreur réseau, sans preuve d’achat.
- [Premier essai de mouvement](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50174856512/job/154732193253) · Films de 22,91 et 16,54 s. Sous enregistrement, 56/277 et 62/257 images en retard. Sans film, première série interrompue sur émulateur hors ligne, seconde série à 37/262 (14,12 %) et 63/225 (28,00 %). Compilation debug avec optimisation ART, émulateur logiciel. Ne pas additionner les relevés cumulatifs ni attribuer une amélioration à un seul correctif.
- [Pilote J’IA](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50174025001/job/154729273757) · Recette PostgreSQL isolée réussie sur 9ccbf535. Le [complément SQL](../../supabase/qualification/naxa_jia_pharmacy_pilot.sql) impose une officine et limite la collecte, les destinataires, la prise en charge et le retour d’analyse. Contrôles négatifs sur activation sans cible, autre officine et réponse tardive. [Migration](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50173604108) et [droits partenaires](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50173604084) verts en laboratoire sur 82c711db. Le complément n’est pas installé en production. Il reste à désigner l’officine, vérifier les destinataires et la réception réelle via Gemini. Conserver les réserves sur le registre des suspensions, les droits Drive des examens et le signal Supabase authentique.

**Verdict · 24 jobs sur 25 réussis. Refonte ouverte.** [Deuxième essai](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50174856512/job/154737127317) avec pertes de l’émulateur et absence de la connexion au premier plan avant les CGU. [Troisième essai](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50174856512/job/154743087554) avec échec de lecture du ZIP du SDK pendant la préparation du film, série 1 sans capture à 83/332 (25 %) et 46/252 (18,25 %), puis appareil hors ligne en série 2. Les trois étapes ont réussi séparément sur la même révision, jamais ensemble. Ne pas déclarer la fluidité validée.

**Point de reprise** · Réutiliser la préparation vérifiée du SDK Alpha pour le mouvement, isoler la perte du premier plan et de l’émulateur avec diagnostics de processus et de mémoire, puis vérifier la répétabilité sur le même APK. Conserver les films et les relevés du dossier NAXA-Android-Revue-a9918ece.zip. Le contrôle indépendant reste à faire, ainsi que les vérifications par rôle et état, TalkBack, hors ligne, parcours J’IA et événements vidéo. La campagne exhaustive des 185 autres entrées se suit séparément. APK signé pour test groupé et restauration Google réelle restent à qualifier.


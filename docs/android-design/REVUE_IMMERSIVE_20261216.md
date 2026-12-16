# NAXA+ Android · Revue immersive du 16 décembre 2026

Le [plan des bulks](../PLAN_BULKS_NAXA_ANDROID.md) consigne les décisions retrouvées. Le texte intégral du prompt maître reste prioritaire. La conformité mot à mot des 22 sections reste à confirmer. Les [neuf vidéos](https://github.com/audreymendomo23-netizen/FAMILLE-NAXA/tree/0f908751c455d26c9a528f79bd0ebcb86e7d0d6b/VIDEOS) ont été examinées par échantillonnage. Les repères en secondes facilitent la comparaison et ne mesurent pas la fluidité de l’application.

| Référence et repères en secondes | Observation | Adaptation Android | À vérifier |
|---|---|---|---|
| Code de vérification · 0,5 / 1,4 / 2,3 / 3,2 / 4,1 / 5,0 | Les cases se regroupent en anneau et effectuent un tour et quart. | AccountUx maintient six cases masquées. La réponse du serveur détermine la suite. | Erreur, renvoi, collage et réponse lente ou immédiate. |
| Connexion animée · 0,4 / 1,3 / 2,2 / 3,0 / 3,9 / 4,8 | Une vague relie les faces du formulaire. | EntryScene sépare la photo et le formulaire par une courbe animée. | Continuité entre création et connexion avec clavier et retour. |
| Suppression · 0,8 / 2,3 / 3,8 / 5,3 / 6,8 / 8,3 | La commande se contracte autour de la corbeille. | CartRemovalButton réagit à la pression et conserve la confirmation. | Fermeture après confirmation, annulation et panier verrouillé. |
| Transition clair/sombre · 1,5 / 4,6 / 7,7 / 10,8 / 13,9 / 17,0 | Le thème change par balayage. | NaxaTheme superpose un voile mobile sans recréer les formulaires. | Contraste pendant le geste, mode système et conservation d’un brouillon. |
| Suivi en direct · 1,7 / 5,1 / 8,5 / 11,9 / 15,3 / 18,7 | La carte domine un panneau de progression. | Carte facultative agrandissable au-dessus des étapes serveur avec heure du dernier signal. | Consentement, erreur réseau, signal périmé, panneau glissant et fin de mission. |
| Ticket Express · 1,6 / 4,8 / 7,9 / 11,1 / 14,3 / 17,5 | La caméra précède les lignes et le total puis le reçu. | Scanner intégré existant et total net séparé du nombre de lignes, sans étape fiscale supplémentaire. | Scans successifs, règlement, QR et impression compatible. |
| Fiche produit immersive · 0,8 / 2,5 / 4,2 / 5,9 / 7,6 / 9,3 | La photo reste centrale pendant le zoom. | ProductPage anime une seule image vérifiée, avec recherche des officines en bas. | Zoom, retour, absence de photo, prix et continuité entre liste et détail. |
| Parcours médical · 6,1 / 18,4 / 30,7 / 43,0 / 55,2 / 67,5 | Des raccourcis médicaux conduisent au rendez-vous. | UniverseBoard adapte les colonnes. Le créneau sélectionné est récapitulé avec le nom de l’examen. | Disponibilité réelle, refus de réservation, profil professionnel et retour après confirmation. |
| Réservation · 1,5 / 4,5 / 7,5 / 10,5 / 13,5 / 16,5 | Photo dominante, détails défilants et action accessible en bas. | CareForm maintient les commandes hors du défilement. Chaque univers public conserve l’accès à la connexion. | Clavier, paysage, lisibilité en grand texte et reprise après erreur. |

## Périmètre de contrôle

Le dossier fiscal distingue cinq pièces administratives. La progression ne vaut ni homologation ni accusé de dépôt. Vérifier les données absentes, les pièces contradictoires, les rappels, les droits et les montants de la DSF dans leur contexte. La télétransmission reste indépendante de cette refonte.

Les 169 routes et les 22 sous-vues historiques constituent l’inventaire initial. Pour chaque rôle, rapprocher la route, l’état réseau, le thème, la largeur, la taille de police, le geste, le résultat constaté et sa preuve anonymisée. Les résultats de compilation ne valident pas les états non observés.

## Reprise de la revue

Le [premier rendu](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49827820429) a produit les vues de connexion, inscription, récupération, accueil visiteur, univers et recherche. Cinq tests sur six ont abouti. Le sixième s’est arrêté à la sélection du champ de recherche. Le catalogue et le tiroir ont chacun une saisie. La nouvelle recette cible le champ du catalogue et capture le bas des univers. Le premier accueil compact laissait apparaître uniquement le bord de la tuile Pharmacie. La hauteur de la photo, les raccourcis et le nombre de colonnes ont été adaptés.

Les registres professionnels montrent l’intitulé du montant. Les vues administratives maintiennent le tiret pour un chiffre indisponible. Un tarif public absent reste à confirmer. Les composants vérifiés avec des données fictives doivent encore être confrontés aux parcours authentifiés.

## Corrections contrôlées sur le candidat db21c0b8

Le [lot de rendu API 35](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49885544107) regroupe 6 scénarios d’accès et 10 scénarios de composants métier. L’archive de 126 PNG a été récupérée et son empreinte SHA-256 vérifiée, `f34892089a8dc06e09e1330554384c0adb63fbd759bdbaf76515c7d622cc2284`. Les PNG incluent plusieurs instants d’une même interaction. Ils ne représentent pas 126 écrans distincts.

| Captures observées | Constat |
|---|---|
| compact-guest, guest, dark-universes | La tuile Pharmacie est lisible sur 320 dp. À 412 dp, les quatre univers sont répartis en deux colonnes. |
| search, query, drawer, profile | Le champ du catalogue est isolé du filtre du tiroir. La photo se compacte à la saisie. Le tiroir conserve un seul Centre d’aide. |
| fixture-code-entry, fixture-code-motion, fixture-code-correction | La contraction conserve les six cases masquées. Après l’erreur simulée, les contours deviennent rouges et la saisie redevient accessible. |
| fixture-register, fixture-admin-alerts, fixture-offer-no-price | Le total net est légendé, le nombre d’échéances inconnu est un tiret et l’absence de tarif est signalée. |

Les émulateurs perdaient la connexion à l’ouverture de plusieurs parcours. La désactivation du moteur Vulkan seule n’a pas suffi. Le dessin de la vague est désormais mis en cache avant animation. Les [cinq contrôles Alpha](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49885544060) sont ensuite passés. Cette chronologie ne prouve pas à elle seule la cause des déconnexions.

Sur le même candidat, la carte en vue normale était réduite à 237 dp sur l’émulateur de 640 dp. Le correctif suivant restaure les 300 dp attendus et conserve la vue agrandie. Le test de navigation attend que le défilement se stabilise avant l’unique appui visiteur. Les assertions sur l’arrivée à l’accueil et la version des conditions acceptée sont conservées.

## Contre-vérification du candidat 19094033

Les [16 tests de rendu](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49887311007) passent sur le correctif de carte. Les 126 PNG de [l’archive de preuve](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49887311007/artifacts/17039314889) sont identiques octet par octet à ceux du lot précédent. L’empreinte de la nouvelle archive est `72e4d89b50f36353c4be0486ab194d5529d36d16ee66a56406b0687dfa09a968`. GitHub conserve ce lot cinq jours. La carte réelle relève de l’instrumentation et ne figure pas dans cette comparaison. Les tests de navigation publique et de carte n’ont plus signalé d’échec lors de l’exécution du [contrôle d’intégration](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49887310915/job/153738652613).

Le [lot Alpha](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49887310742) valide la navigation publique, les invitations Cloudflare, la récupération de compte et l’isolation Drive. Les [contrôles qualité](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49887310727) incluent 837 tests de contrat réussis. Un téléchargement Maven, l’installation de l’image système et un passage de connexion à inscription ont nécessité une nouvelle exécution. Le scénario dédié de récupération a réussi au premier passage Alpha. La stabilité de cette transition reste à surveiller.

## Résultat final des contrôles automatisés

Le [dernier passage de l’intégration API 35](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49887310915/job/153749876878) a abouti après une exécution où l’application avait perdu le premier plan. Le contrôle général exclut deux cas dépendant d’un environnement spécifique. Les invitations sont vérifiées dans la [campagne Alpha](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49887310742) et le support dans la [campagne Android et Chromium](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49887310910). Les [six contrôles Android](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49887310915) ont réussi, y compris Replay authentifié. L’ensemble totalise 23 contrôles verts après relances sur le même code.

Restent à rapprocher les sous-vues des rôles authentifiés, le parcours fiscal complet, les états d’erreur et hors ligne, TalkBack, les grandes polices, le clavier et les transitions prédictives. Pour les animations, confronter les enregistrements en temps réel aux vidéos. Les instantanés sous horloge Compose ne mesurent ni la cadence réelle ni la latence du matériel.

## Parcours revus après le premier passage

| Besoin | Comportement Android |
|---|---|
| Retrouver une commande ou un achat | Recherche locale dans les données chargées, décompte des résultats et remise à zéro des filtres. La recherche ignore la casse et les accents. |
| Choisir un établissement ou une action | Menu court pour un petit nombre de choix et liste consultable par recherche pour les listes longues. La sélection conserve son identifiant métier. |
| Travailler au comptoir ou en déplacement | Filtres de registre et de livraison, détails en une ou deux colonnes selon la largeur et la taille du texte. |
| Suivre le travail de l’équipe | Recherche dans les dossiers, conventions et tickets. Depuis une notification, le rapport distingue une valeur zéro d’un indicateur absent. Un échec de chargement propose une nouvelle lecture sans confirmer le rapport. |
| Corriger une saisie | Aides sur les horaires, le compte payeur, la référence et l’heure de Douala. Une déclaration de paiement ne vaut pas confirmation. |
| Préparer la DSF | Choix entre comptabilité et classeur Excel, recherche des rubriques incomplètes et retour à la page d’origine après filtrage. Les modifications en cours sont protégées lors du changement de vue. Aucun envoi fiscal dans la suite visuelle. |

Le registre inclut désormais le rapport de service déjà accessible dans l’application. La référence historique de majorité renvoie aux conditions générales, sans nouvelle étape de connexion. Les 192 entrées du catalogue comprennent 170 routes et 22 sous-vues.

## Qualification de la passe finale

Les modifications Android de [4471f93f](https://github.com/audreymendomo23-netizen/NAXA/commit/4471f93f074e9ca42d008b1148b4addb0ab1d68a) et [8cce7b02](https://github.com/audreymendomo23-netizen/NAXA/commit/8cce7b027292775c6cf844b9b293ab6e4c4d44e2) sont incluses dans [f09127ea](https://github.com/audreymendomo23-netizen/NAXA/commit/f09127ea04e27de253090b91cb0d60d1f76d5278). Ce dernier changement concerne uniquement l’alimentation des laboratoires PostgreSQL de la CI. Après trois échecs de récupération de PostgreSQL 17, un miroir a fourni l’image identifiée par le même SHA-256 que lors de la campagne 49894017072. Les huit laboratoires ont exécuté leurs contrôles habituels.

| Campagne | Résultat |
|---|---|
| [Qualité](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49897270787) | 10/10, dont 837 tests de contrat réussis |
| [Android](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49897270640) | 6/6, dont compilation, intégration sur émulateur et session patient Replay. Relance de ce dernier contrôle après déconnexion de l’émulateur. |
| [Alpha](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49897270589) | 5/5 après relance de la récupération de compte et de la synthèse. Première tentative interrompue au téléchargement de l’image système Android 15. À la seconde tentative, l’émulateur s’est déconnecté avant le retour du résultat. À la troisième, l’application n’était pas au premier plan après 45 secondes, avant le contrôle des CGU. La stabilité du démarrage sur émulateur reste à surveiller. |
| [Assistance](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49897270654) | 1/1, Android API 35 et agent Chromium sur Replay |
| [Rendus et registre](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49897270961) | 1/1, 6 scénarios d’accès et 19 scénarios métier. 167 références vers les sources principales et 3 vers les démonstrations debug. Les 44 fichiers Kotlin associés sont représentés dans le DEX debug. |

Les [133 PNG de la suite visuelle](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49897270961/artifacts/17045886887) sont conservés cinq jours. Les fichiers ont été comparés octet par octet à ceux de 8cce7b02. Ils sont identiques aux deux passages. Les séquences comportent des images répétées, soit 91 contenus binaires distincts. Ce décompte ne mesure pas la couverture des écrans.

La revue par échantillon a notamment porté sur la connexion, l’inscription, l’accueil compact, les univers sombres, le tiroir, la recherche sur tablette, le rapport de service et le filtre de livraison. Avec les données de test, 42 références comptées et zéro écart sont visibles. Le fond initial absent est omis. Le bouton de reprise reste lisible à 160 % dans le cas testé.

**Limites de la qualification.** Le registre vérifie la présence du code. La comparaison exhaustive de chaque rôle et sous-vue avec le prompt intégral et les neuf vidéos reste ouverte. Les tests de composants sur données simulées ne certifient ni les transactions réelles, ni TalkBack, ni les animations sur appareil physique, clavier et retour prédictif compris. Aucun déploiement commercial, aucune modification de la signature ou de l’envoi DGI.

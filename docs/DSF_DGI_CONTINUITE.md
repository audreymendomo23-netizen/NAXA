# NAXA+ — DSF DGI Cameroun : contrat API et continuité autonome

**16/12/2026 · Suivi du portail.** Le [parcours de dépôt et de comparaison des accusés](runbooks/NAXA_DSF_PORTAIL.md) est intégré au candidat 5dfecff6. Registre de suivi sur Replay, migration 20261216143140. L’enregistrement d’une empreinte signalée par l’utilisateur n’active aucune mutation distante et ne vaut pas preuve de soumission.

**16/12/2026 · Pilotage actif.** Voir le [plan des bulks A à D](PLAN_BULKS_NAXA_ANDROID.md) pour les droits, la reprise, les calculs, les annexes et la relecture Android. Les entrées datées ci-dessous conservent l’historique. DSF-03 reste verrouillé.

## 15/12/2026 — Point d'arrêt de collecte : limite de pièces jointes

Le propriétaire signale avoir atteint sa limite de pièces jointes et indique ne pas pouvoir transmettre de nouveaux fichiers avant 15 h (heure du Cameroun, UTC+1), le 15/12/2026. Il s'agit d'une interruption logistique de la collecte, non d'un échec API, d'une régression ou d'une autorisation d'exécution en arrière-plan. Reprendre uniquement à réception des éléments, sans supposer que le quota sera effectivement rétabli à 15 h.

État figé avant interruption : commit 7e46ee23d340f1dcc396c249acae502795b24c48, branche work/naxa-fiscal-drive-closure-20261215, PR brouillon #118 non fusionnée. 20 fixtures JSON sauvegardées (2 générales + 18 pages), 1072 champs JSON et 1025 chemins obligatoires confirmés ; compte d'exploitation sur captures seules : 40 champs recensés et 38 obligatoires. Cumul : 1112 champs recensés et 1063 obligatoires, 18 formulaires au vert documentaire, 1 partiel. Notes 6, 7, 8 clôturées documentairement ; ne pas les redemander, ni recommencer les formulaires acquis.

### Reprise à réception des pièces

- [ ] Compte d'exploitation : fichier original obnlpdaexploi.json seulement ; code et 38 chemins obligatoires déjà documentés. Comparer les 40 champs recensés aux données originales, corriger le cumul si nécessaire, conserver le fichier et mettre au vert après vérification.
- [ ] Note 9 : JSON original, première capture avec titre/code/méthodes, liste complète Mandatory Fields.
- [ ] Note 10 : mêmes trois éléments.
- [ ] Suite du menu OBNL NORMAL PDA 2025 : inventorier sans supposer le nombre total ; poursuivre en lots. Ne pas demander les captures RESPONSE/ERROR/EXAMPLE si les contrats communs sont inchangés ; relever toute divergence.

Pour chaque fichier : contrôler l'intégralité, comparer avec la liste des champs obligatoires, distinguer types observés et règles inconnues, sauvegarder sans duplication et synchroniser les quatre documents (continuité DSF, continuité générale, fiscalité 360, cahier des charges). Préserver tous les historiques. Pas de nouveaux chiffres sans preuve.

Réserves non levées : DSF-API-07 partielle, DSF-API-08 (soumission) inconnue, modèle commercial applicable aux officines, HTTPS, règles métier et mapping comptable réel à qualifier. Aucune déclaration réelle, appel DGI authentifié, activation de connecteur, modification applicative, fusion ou déploiement autorisé par cette interruption. Ne pas rouvrir caisse/DRIVE. Le vert documentaire ne vaut pas qualification technique.

Date de consolidation : 15 décembre 2026. Dépôt audreymendomo23-netizen/NAXA ; branche work/naxa-fiscal-drive-closure-20261215 ; PR brouillon #118. Point d'entrée obligatoire de reprise du chantier DSF : ce document et les fixtures du dossier dsf-dgi/fixtures suffisent à reprendre les informations collectées, sans conversation antérieure ni accès aux captures originales. Ce document est un registre vivant, pas une preuve de connexion ni de conformité officielle.

## 1. Mandat, périmètre et non-régression

- Un seul connecteur DSF mutualisé dans NAXA+, configurable séparément par chaque officine/contribuable. Android natif uniquement pour l'interface ; appels DGI depuis le backend existant, jamais directement depuis un APK contenant des secrets.
- Promouvoir la réutilisation des modules existants : dossier fiscal, caisse, stock, achats, comptabilité, rapports, documents et sauvegarde institutionnelle. Ne pas reconstruire ces socles ; auditer leurs champs et leur complétude avant toute correspondance.
- DSF = Déclaration statistique et fiscale de l'entreprise par exercice. Ne pas confondre la télédéclaration avec l'émission/certification de chaque facture de vente. La connexion au dispositif de facturation électronique agréée DGI et son homologation restent hors périmètre actuel selon la décision propriétaire du 15/12/2026. Facturation ordinaire, reçus, comptabilité et paramètres fiscaux conservés. Aucun clic fiscal additionnel à la caisse.
- La collecte DSF est documentée ici comme chantier distinct ; aucune activation, migration réelle, homologation, déclaration soumise, écriture DGI ou modification Production n'est autorisée par cette seule collecte. Aucun impact sur les critères DRIVE déjà retenus. Pas de dépendance DSF imposée à l'encaissement, à DRIVE ni à la livraison actuelle de NAXA+.
- Pas d'élargissement à CNPS, autres déclarations, taxation en temps réel ou autres applications de NAXA Family.

## 2. Sources réellement fournies et hiérarchie

A. PDF « Tutoriel de télédéclaration de la DSF (1).pdf », 4 pages, émanant du MINFI/DGI ; exemples 2022 et tableau DSF 2021. P.2 : trois modes (saisie, Excel DGI, API), profil société, pièces ; p.3 : configuration API, huit familles d'opérations, jeton temporaire, avis d'imposition ; p.4 : téléversement Excel, compléments, pièces jointes, accusé de réception et production PDF. Le guide renvoie à www.impots.cm. Il ne donne pas tous les contrats JSON détaillés.
B. Texte Maathis transmis par le propriétaire : guide DGI du 10/09/2019, fiche annoncée mise à jour le 10/09/2026 ; tableau historique DSF 2018. URL fournie : https://app.maathis.com/droit/cameroun/autre/processus-teledeclaration-dsf-ligne-guide-pratique-lattention-contribuables-dgi. Confirme trois modes, huit familles, paramètres et pièces. La date de mise à jour de la fiche ne prouve pas celle des contrats DGI. Liens historiques cités : www.teledeclaration-dgi.cm ; http://www.impots.cm/index.php/fr/actualites/les-nouveaux-formats-de-declaration-de-statistique-fiscal-dsf. Ne pas considérer ces liens historiques comme tests de disponibilité.
C. Captures du portail DGI fournies le 15/12/2026 : 1050322.jpeg (LOGIN), 1050324.jpeg (govin.dgi.cm/help, Configuration API, diagramme), Screenshot_20261215-094351.jpg (ADD DECLARATION), -094409.jpg (DELETE), -094415.jpg (GET ALL), -094420.jpg et -094432.jpg (GET ALL IN PARTICULAR YEAR, doublon documentaire), -094503.jpg (GET PARTICULAR IN PARTICULAR YEAR), -094950.jpg et -094958.jpg (PAGE DE GARDE, OBNL NORMAL PDA 2025, début/fin). Documentation liée depuis https://govin.dgi.cm/help. Les chemins exacts de toutes les pages de documentation ne sont pas entièrement visibles dans la barre d'adresse ; ne pas les inventer.
D. Trois fichiers JSON téléchargés par le propriétaire, ouverts et vérifiés : login.json (2 clés, test/test), deleteDeclaration.json (1 clé id, exemple), etatsFinanciers.json (19 clés, données de démonstration). Copies textuelles dans [fixtures](dsf-dgi/fixtures/). Le dernier est renommé pour éviter toute confusion de régime ; contenu conservé. Aucune donnée réelle, identifiant de contribuable visible dans le bandeau, jeton, mot de passe réel ou capture de session authentifiée n'est commité. Les PDF et captures ne sont pas copiés ici ; leurs éléments techniques utiles sont transcrits ci-dessous.

## 3. Inventaire des opérations (7/8 familles documentées, pas 87,5 % de développement)

Origine affichée dans la documentation : http://tasserver.dgi.cm ; préfixe /api/v1. **HTTP non autorisé pour les identifiants, jetons ou données réelles.** HTTPS et certificat valide, absence de redirection vers HTTP, compatibilité backend Workers : NON VÉRIFIÉS. Aucun appel DGI réel effectué pendant cette collecte. Vérifier en lecture seule sans secrets avant intégration ; ne pas désactiver TLS ni contourner un certificat invalide. Les routes ci-dessous sont des contrats documentés, non des tests d'exécution.

| ID | Méthode | Route relative | Paramètres / corps | État |
|---|---|---|---|---|
| DSF-API-01 | POST | /auth | JSON username, password | Documenté |
| DSF-API-02 | POST | /process/:declaration_year/:declaration_type | Année et type dans URL ; pas de corps documenté | Documenté |
| DSF-API-03 | DELETE | /process | JSON id | Documenté |
| DSF-API-04 | GET | /process | Aucun corps | Documenté |
| DSF-API-05 | GET | /process/:declaration_year | Année | Documenté |
| DSF-API-06 | GET | /process/:declaration_year/:declaration_type | Année et type | Documenté |
| DSF-API-07 | PUT / PATCH / DELETE | /process/:declaration_year/:declaration_type/:declaration_page | Corps propre à la page pour PUT/PATCH ; aucun corps pour DELETE | Documenté pour mode année/type ; mode By Id documenté (voir §3.5) |
| DSF-API-08 | Inconnue | Inconnue | Soumission définitive | À collecter |

### 3.1 Authentification (LOGIN)

Content-Type: application/json. Corps exact de démonstration dans fixtures/login.json :
```json
{"username":"test","password":"test"}
```
Réponse illustrative : {"token":"xxx.yyy.zzz","statusCode":200}. Le jeton JWT est temporaire, durée non précisée ; en-tête Authorization: Bearer <token> à chaque appel ultérieur. Exemple d'erreur : action LOGIN, errorCode 401, message UNAUTHORIZED. Le mot de passe API dédié est différent de celui de connexion au portail, selon govin.dgi.cm/help. Ne jamais enregistrer les identifiants de démonstration comme valeurs par défaut utilisables ni demander un mot de passe fiscal dans une conversation.

### 3.2 Création (ADD DECLARATION)

POST /process/:declaration_year/:declaration_type. Exemple documentaire /process/2019/dsf. Types listés dans la capture : dsf, dsfBanque, dsfAssurance. Cette liste n'établit pas tous les types 2025/2026 ni leur applicabilité à une officine ; le type obnlpda apparaît dans un exemple de page distinct. Réponse : {"id":"<identifiant retourné>","action":"CREATE_DECLARATION","status":"OK"}. Erreurs : 409 RESOURCE_ALREADY_EXISTS_CONFLICT (même type et même année) ; 415 UNSUPPORTED_DECLARATION_TYPE. Ne pas recréer aveuglément après 409 ou résultat réseau ambigu ; consulter puis réconcilier l'existant dans le même compte fiscal, sans écraser.

### 3.3 Suppression (DELETE DECLARATION)

DELETE /process, Authorization Bearer et Content-Type application/json. Corps {"id":"5bf289ac336b3a050810692b"} : identifiant fictif d'exemple fourni (fixture). Réponse {"action":"DELETE_PROCESS","status":"OK"}. Erreur 404 RESOURCE_NOT_FOUND. Limiter à un brouillon appartenant à l'officine, après confirmation explicite et vérification de statut ; jamais une déclaration soumise. Pas d'effacement de l'historique comptable ou de preuve locale.

### 3.4 Consultations (GET ALL, GET ALL IN PARTICULAR YEAR, GET PARTICULAR IN PARTICULAR YEAR)

GET /process ; GET /process/2019 ; GET /process/2019/dsf (exemples de la documentation, pas année codée en dur). Les trois montrent {"total":6,"records":[{},{},{},{},{},{}]}. Les objets records ne sont pas détaillés : ne pas inventer leurs champs d'identifiant, statut, pagination ou année. Authorization Bearer ; Content-Type application/json. Le filtrage de la troisième opération porte sur l'année et le type, pas nécessairement sur un ID unique.

### 3.5 Manipulation des pages (PUT, PATCH, DELETE)

La capture affiche deux onglets By Type/Year et By Id. Les deux modes sont désormais documentés par captures du propriétaire : /process/:declaration_year/:declaration_type/:declaration_page et /process/:declaration_id/:declaration_page. Exemples année/type : /process/2019/obnlpda/etatsFinanciers et /process/2019/obnlpda/fiche-r1. Le mode By Id affiche http://1tasserver.dgi.cm/api/v1/process/:declaration_id/:declaration_page ; les exemples By Id montrent aussi devtest.revenuedev.org:3000. Ces hôtes divergents ne sont pas validés, ne pas les coder en dur ni y transmettre des données. L'identifiant est celui de la déclaration, pas le NIU. PUT remplace toutes les données existantes ; PATCH met à jour/crée les champs indiqués sans effacer les autres ; DELETE efface toutes les données de cette page sans corps. Pour une édition ordinaire, privilégier PATCH après contrôle du statut brouillon et comparaison des données ; PUT/DELETE ne doivent pas être automatisés aveuglément. Headers Authorization: Bearer <token> et Content-Type: application/json.
Réponse PUT/PATCH : action ADD_PAGE_DATA ou UPDATE_PAGE_DATA, status OK ; DELETE : action DELETE_PAGE, status OK.
Erreurs documentées :
- 404 DECLARATION_PAGE_NOT_FOUND : page absente ;
- 404 DECLARATION_NOT_FOUND : déclaration demandée absente ;
- 404 DECLARATION_TYPE_NOT_FOUND : type absent ;
- 415 UNSUPPORTED_FIELDS : field1, field2,... (PUT/PATCH).
Ne pas générer de champs supplémentaires ni utiliser le schéma d'une autre déclaration.

### 3.6 Soumission

Le diagramme du portail montre : début (année/type) -> ébauche (pages modifiables à répétition) -> soumission lorsque tous champs obligatoires renseignés -> soumis (non modifiable, visible dans historique) ; annulation possible au stade brouillon. Endpoint, méthode, corps, réponse et erreurs de la soumission NON FOURNIS. Ne pas les supposer. Ne pas appeler la soumission en production avant autorisation explicite du comptable et validation des prérequis.

## 4. Modèles de pages récupérés : 18 exemples OBNL documentés et 1 contrat sur captures seules, zéro modèle officine validé

La famille DSF-API-07 demeure partielle : les deux modes d'adressage et trois méthodes sont documentés, mais la couverture des pages par modèle et exercice est ouverte. Les 7/8 familles ne sont qu'un inventaire des opérations principales, pas un taux de couverture exhaustive. Collecter les pages successivement, sans sauter les sous-familles. Pour OBNL PDA : page de garde, R1, R2, R3, modèle emplois ressources, exécution budgétaire, réconciliation de trésorerie, bilan et notes 1, 2, 3A, 3B, 4, 4A, 5, 6, 7, 8 acquis ; compte d'exploitation documenté sur captures, JSON original manquant ; notes 9 et 10 visibles et autres pages à collecter. Le dénominateur total n'est pas connu. Prioriser aussi le modèle commercial applicable aux officines avant toute implémentation métier.

Page de garde, DSF OBNL NORMAL – PDA 2025, declaration_page = etatsFinanciers. Exemple de route avec obnlpda. Ce formulaire pour organisme à but non lucratif n'est PAS le modèle commercial pharmacie par défaut. Récupérer DSF NORMAL / SMT selon régime et année applicable, et leurs codes exacts. Les données de l'exemple sont fictives, la date 2018-11-21 ne doit jamais servir de valeur par défaut.

| Champ exact | Type exemple | Source candidate / prudence |
|---|---|---|
| republique | string | Métadonnée officielle du formulaire |
| ministere | string | Métadonnée officielle du formulaire |
| direction | string | Métadonnée officielle du formulaire |
| centreDeDepot | string | Centre fiscal validé de l'officine |
| exerClosLe | string | Date de clôture, format à confirmer |
| denomSoc | string | Raison sociale validée |
| siglUsuel | string | Sigle commercial validé |
| addrComp | string | Adresse validée, sens exact à confirmer |
| numIdentFiscal | string | NIU validé, seul champ explicitement obligatoire dans cet exemple |
| ficDide | boolean | Fiche identification effectivement incluse |
| bilan | boolean | Bilan effectivement inclus |
| comptRes | boolean | Compte de résultat effectivement inclus |
| tabDesFluxTreso | boolean | Flux de trésorerie effectivement inclus |
| notAnnex | boolean | Notes annexes effectivement incluses |
| nombreDePages | string | Décompte réel, format à confirmer |
| nombreDexamplaire | string | Valeur exigée, format à confirmer |
| dateDepot | string | Date réelle, ne pas anticiper une soumission |
| nomDeAgent | string | Agent habilité réel, ne pas inventer |
| signDeLagent | string | Signature authentique selon contrat, ne pas fabriquer |

Les types ci-dessus sont uniquement ceux du JSON d'exemple. Correspondances candidates non implémentées et à valider par formulaire. Les cinq booléens true sont des valeurs de démonstration et non des déclarations de présence des annexes.
Menu OBNL visible : page de garde, fiche R1, fiche R2, fiche R3, modèle emplois ressources, exécution budgétaire, réconciliation de trésorerie, bilan ; cette liste est partielle (menu tronqué). Ne pas confondre avec inventaire des pages de DSF normale.

### 4.1 Fiche R1 — OBNL NORMAL PDA 2025

Source additionnelle propriétaire du 15/12/2026 : Screenshot_20261215-105402.jpg (By Type/Year, début JSON), -105411.jpg (fin JSON et champs obligatoires), -105415.jpg (réponses, erreurs, exemple), -105421.jpg (By Id et début JSON), -105430.jpg (fin JSON et champs obligatoires), -105434.jpg (réponses, erreurs, exemple By Id). Les captures -105255.jpg et -105306.jpg complètent le mode By Id pour etatsFinanciers ; -094950.jpg et -094958.jpg sont les captures de garde déjà inventoriées. URL de documentation visible partiellement govin.dgi.cm/apidoc/obnlpda/fic ; ne pas compléter par supposition.

- Code exact de page : fiche-r1. Même contrat PUT/PATCH/DELETE, mêmes en-têtes et réponses/erreurs que §3.5.
- Fixture [fiche-r1.obnlpda.json](dsf-dgi/fixtures/fiche-r1.obnlpda.json), transcription manuelle de l'exemple visible, 31 clés racine, 49 valeurs terminales dont 31 chemins déclarés obligatoires. Le fichier original fiche-r1.json téléchargé par le propriétaire et transmis ensuite a été ouvert et comparé à la fixture GitHub : contenu JSON identique (clés, valeurs, types et ordre), sans différence. Ce n'est pas un schéma exhaustif de validation côté DGI. Préserver les accents, espaces, casse et orthographe atypique (Siège social, numIdentFisc distinct de numIdentFiscal, numbero, nrepetoire, visaDexept).
- Types observés : numDeTel nombre (1234), non et oui booléens (tous deux true dans l'exemple, ne pas en déduire une règle métier), dates exerClos et dateArreteEffectifComptes chaînes ISO illustratives, autres valeurs terminales chaînes. Les dates et sample_value ne sont pas des valeurs par défaut. Les huit lignes bancaires figurent toutes dans Mandatory Fields ; comportement si moins de huit comptes, champs vides/null et règles de validation inconnus. Ne jamais inventer de compte ni de valeur factice en production.

| Groupe | Chemins obligatoires exacts | Nombre |
|---|---|---:|
| Exercice | exerComptable:du, exerComptable:au | 2 |
| Immatriculation | zd_1:greffe, zd_1:nregistre, zd_1:nrepetoire | 3 |
| Références | ze_1:nCaisseSoc, ze_1:nCodeImport, ze_1:codActivPrincip | 3 |
| Groupe zf | zf_row:zf_1, zf_row:zf_2 | 2 |
| Coordonnées | zg_row:numDeTel, zg_row:email, zg_row:code, zg_row:bp, zg_row:ville | 5 |
| Banque | r1b:banque, r1b:numbero, r2b:banque, r2b:numbero, r3b:banque, r3b:numbero, r4b:banque, r4b:numbero, r5b:banque, r5b:numbero, r6b:banque, r6b:numbero, r7b:banque, r7b:numbero, r8b:banque, r8b:numbero | 16 |
| Total | | 31 |

Mapping candidat non implémenté : identité et adresse depuis dossier fiscal validé ; exercice depuis clôture comptable ; coordonnées depuis fiche établissement ; références d'immatriculation et activité depuis pièces vérifiées ; banques depuis référentiel financier habilité ; zf_row, r2/r3/r4/r5 et autres libellés ambigus à clarifier par formulaire officiel. R1 OBNL n'est pas un contrat DSF commerciale officine.

### 4.2 Fiche R2 — OBNL NORMAL PDA 2025

Sources propriétaire 15/12/2026 : fiche-r2.json téléchargé depuis le portail et inspecté ; Screenshot_20261215-110408.jpg, -110418.jpg, -110427.jpg (mode année/type, corps, obligatoires, réponses et erreurs), -110434.jpg, -110447.jpg, -110451.jpg (mode By Id, mêmes éléments). Fixture [fiche-r2.obnlpda.json](dsf-dgi/fixtures/fiche-r2.obnlpda.json), copie du contenu JSON de démonstration, 22 clés racine, 44 champs terminaux, 43 obligatoires documentés ; seul piece ne figure pas dans la liste Mandatory Fields.

- Code page exact : fiche-r2. Méthodes PUT/PATCH/DELETE. Exemple année/type : /api/v1/process/2019/obnlpda/fiche-r2 ; mode identifiant : /api/v1/process/:declaration_id/fiche-r2. En-têtes Authorization Bearer et Content-Type application/json ; mêmes réponses ADD_PAGE_DATA/UPDATE_PAGE_DATA/DELETE_PAGE, status OK, erreurs 404 DECLARATION_PAGE_NOT_FOUND, DECLARATION_NOT_FOUND, DECLARATION_TYPE_NOT_FOUND et 415 UNSUPPORTED_FIELDS que §3.5. Hôtes HTTP divergents inchangés ; aucun test réseau.
- Champs obligatoires exacts (notation colon du portail) :

| Groupe | Chemins | Nombre |
|---|---|---:|
| Identité/exercice | desigEntite, numerodIdent, exerciceClos, dureeMois | 4 |
| Codes | zk:value, zl:value, zm:value, zn:value, zo:value, zp:value, zq:value, zr:value, zs:value | 9 |
| Activités | val1:desDeActiv, val1:desDeActiv2, val1:chiffreDAffaire, val1:percActiviteDans ; mêmes quatre sous-clés pour val2, val3, val4, val5, val6 | 24 |
| Divers | diverse:desDeActiv2, diverse:chiffreDAffaire, diverse:percActiviteDans | 3 |
| Total | total:desDeActiv, total:chiffreDAffaire, total:percActiviteDans | 3 |
| Total obligatoire | | 43 |
| Hors liste obligatoire | piece | 1 |

Types observés : dureeMois et val1–val6:percActiviteDans nombres (exemple 1234) ; diverse:percActiviteDans et total:percActiviteDans chaînes, ainsi que tous les autres champs terminaux, y compris chiffreDAffaire. Ne pas uniformiser les types sans validation officielle ; ne pas traiter 1234 comme durée/pourcentage réel. Ne pas interpréter piece comme un upload de fichier documenté. Mapping candidat non implémenté : identité depuis dossier fiscal validé, exercice depuis clôture, ventilation des activités et chiffre d'affaires depuis écritures comptables rapprochées ; codes zk à zs, libellés exacts des catégories, règles de calcul et de format, traitement des lignes inutilisées à clarifier. Ne jamais fabriquer ni compléter les données manquantes par zéro. Contrat OBNL, pas modèle commercial officine.

### 4.3 Fiche R3 — OBNL NORMAL PDA 2025

Sources propriétaire 15/12/2026 : fichier original fiche-r3.json ouvert et lu, dix captures Screenshot_20261215-110716.jpg, -110734.jpg, -110746.jpg, -110754.jpg, -110758.jpg, -110808.jpg, -110828.jpg, -110839.jpg, -110847.jpg et -110851.jpg. [Fixture R3](dsf-dgi/fixtures/fiche-r3.obnlpda.json), contenu d'exemple sauvegardé sans modification de clés, types ou valeurs (formatage JSON éventuellement différent). 30 clés racine, 115 champs terminaux, 113 chemins obligatoires documentés.

- Code exact : fiche-r3 ; modes /api/v1/process/:declaration_year/:declaration_type/fiche-r3 (dérivé du contrat commun et du code de page) et /api/v1/process/:declaration_id/fiche-r3 (documenté By Id). PUT remplace, PATCH conserve les champs non transmis, DELETE efface la page sans corps. Authorization Bearer et Content-Type application/json. Réponses ADD_PAGE_DATA/UPDATE_PAGE_DATA/DELETE_PAGE, status OK ; erreurs 404 DECLARATION_PAGE_NOT_FOUND, DECLARATION_NOT_FOUND, DECLARATION_TYPE_NOT_FOUND et 415 UNSUPPORTED_FIELDS. Hôtes HTTP divergents, HTTPS non qualifié. Les deux séries de captures montrent By Id ; le contrat année/type est repris du mécanisme commun, pas d'exemple R3 année/type directement visible.
- Chemins obligatoires : desigEntite, numerodIdent, exerciceClos, dureeMois (4) ; pour chaque fiche_r1 à fiche_r13 inclus, suffixes :nom, :prenoms, :qualite, :ndIdent, :address (13 × 5 = 65) ; pour chaque r1 à r11 inclus, suffixes :nomMembr, :prenomsMembr, :qualiteMembr, :adresseMembr (11 × 4 = 44). Total 113. Hors liste obligatoire : piece et att_2. Ne pas confondre fiche_r1 (objet interne) et fiche-r1 (code d'une autre page).
- Types observés : dureeMois nombre (1234, démonstration), tous les 114 autres champs terminaux chaînes. Aucun sens métier confirmé pour att_2 ni contrat de téléversement pour piece. La présence de 13 et 11 lignes dans Mandatory Fields ne prouve pas qu'il faille inventer des membres si l'entité en possède moins ; règles sur lignes vides/null, rôles exacts et identifiants à clarifier. Mapping candidat : dossier fiscal validé pour identité/exercice, documents et référentiel des personnes habilitées pour les deux groupes après qualification métier ; ne pas assimiler automatiquement à des salariés ou à des comptes applicatifs. Données nominatives, identifiants et adresses à protéger par droits, minimisation, stockage privé, aucun log brut. Aucun appel DGI, aucune déclaration réelle ni développement de connecteur. Modèle OBNL distinct du modèle commercial officine.

### 4.4 Modèle emplois ressources — OBNL NORMAL PDA 2025

Sources propriétaire 15/12/2026 : 1050368.jpeg (titre, code de page, méthode et mode By Id), Screenshot_20261215-111446.jpg (liste Mandatory Fields entière), -111453.jpg (fin de liste, réponses et erreurs), et fichier téléchargé modbilan.json lu dans le runtime. [Fixture modbilan](dsf-dgi/fixtures/modbilan.obnlpda.json), commit cfa8d62d : contenu JSON de démonstration conservé, formatage éventuellement différent. 38 clés racine, 106 champs terminaux, 102 chemins obligatoires distincts. Les quatre champs d'identité/exercice ne figurent pas dans Mandatory Fields de cette page.

- Code exact de page : modbilan (ne pas confondre avec le formulaire Bilan du menu). PUT/PATCH/DELETE, Authorization Bearer et Content-Type application/json. By Id : /api/v1/process/:declaration_id/modbilan ; année/type dérivé du mécanisme commun : /api/v1/process/:declaration_year/:declaration_type/modbilan. Les réponses ADD_PAGE_DATA/UPDATE_PAGE_DATA/DELETE_PAGE status OK et les quatre erreurs 404/415 sont confirmées par les captures. HTTPS et hôtes non qualifiés.
- Clés racine hors liste obligatoire : desigEntite, numerodIdent, exerciceClos (chaînes), dureeMois (nombre de démonstration 1234).
- Liste des 34 objets de lignes dans l'ordre exact : r10, r11, r11a, r11b, r12, r13, r14, r15, r16, r17, r18a, r18b, r18c, r19, r20, r21, r22, r23, r24, r25, r25a, r25b, r25c, r25d, r25e, r25f, r25g, r25h, r25i, r25j, r25k, r25l, r25m, r25n. Chaque objet a les trois sous-clés c11, c12, c13 (chaînes sample_value). Les 102 combinaisons ligne:sous-clé sont obligatoires dans la liste documentaire. La capture répète r25e:c11, r25e:c12, r25e:c13 : 105 occurrences apparentes, 102 chemins distincts ; le JSON ne contient qu'un objet r25e. Ne pas créer de doublon ni modifier le contrat. Absence de r18 non suffixé dans le JSON et la liste.
- Correspondance comptable candidate uniquement : ventilation emplois/ressources à partir des journaux et balances rapprochés. Les libellés de lignes, sens des colonnes, formats monétaires, exercices, signes, totaux et règles pour valeurs vides ne sont pas définis par cet exemple ; récupérer le formulaire métier avant tout calcul. Pas de montant inventé, ni de modèle OBNL imposé aux officines commerciales.

### 4.5 Exécution budgétaire — OBNL NORMAL PDA 2025

Sources propriétaire 15/12/2026 : Screenshot_20261215-111556.jpg (titre, code de page, mode By Id et méthodes), -111615.jpg (liste obligatoire entière et réponses), -111619.jpg (réponses et erreurs), fichier original budgetaire.json lu dans le runtime. [Fixture budgetaire](dsf-dgi/fixtures/budgetaire.obnlpda.json), commit dfc8e5f7. 11 clés racine, 73 champs terminaux, 71 chemins obligatoires distincts. Toutes les valeurs terminales de l'exemple sont des chaînes sample_value.

- Code exact : budgetaire. By Id observé : /api/v1/process/:declaration_id/budgetaire ; année/type dérivé du mécanisme commun : /api/v1/process/:declaration_year/:declaration_type/budgetaire. PUT/PATCH/DELETE, Authorization Bearer, Content-Type application/json, réponses ADD_PAGE_DATA/UPDATE_PAGE_DATA/DELETE_PAGE avec status OK, erreurs 404 DECLARATION_PAGE_NOT_FOUND, DECLARATION_NOT_FOUND, DECLARATION_TYPE_NOT_FOUND et 415 UNSUPPORTED_FIELDS. HTTPS et hôtes non qualifiés.
- Clés hors liste obligatoire : desigEntite et numerodIdent. Ne pas ajouter exerciceClos ou dureeMois, absents de cet exemple.
- Chemins obligatoires : pour chacun des huit objets r10, r11, r11a, r11b, r12, r13, r14, r15, les huit sous-clés c10, c11, c12, c13, c14, c15, c16, c17 (64 chemins). Pour r16, seulement c11, c12, c13, c14, c15, c16, c17 (7 chemins). Total 71. r16:c10 est absent du JSON et de la liste obligatoire ; ne pas l'inventer.
- Mapping candidat non implémenté : rapprochement des budgets approuvés et écritures d'exécution, avec contrôle des écarts et traçabilité par exercice. Les libellés des lignes/colonnes, formats, règles de calcul et de signe et traitement des cellules vides restent à établir depuis le formulaire métier ; ne pas assimiler les chaînes d'exemple à des montants validés. Contrat OBNL, pas modèle commercial officine. Aucun appel DGI réel.

### 4.6 Réconciliation de trésorerie — OBNL NORMAL PDA 2025

Sources propriétaire 15/12/2026 : Screenshot_20261215-111805.jpg (titre, code page, By Id et méthodes), -111827.jpg (liste obligatoire entière et réponses), -111832.jpg (fin de liste, réponses et erreurs), fichier original reconcitresor.json lu directement dans le runtime. [Fixture reconcitresor](dsf-dgi/fixtures/reconcitresor.obnlpda.json), commit 42d1543a. 29 clés racine, 67 champs terminaux, 65 chemins obligatoires distincts. Toutes les valeurs terminales de l'exemple sont des chaînes sample_value.

- Code exact : reconcitresor. By Id observé : /api/v1/process/:declaration_id/reconcitresor ; année/type dérivé du mécanisme commun : /api/v1/process/:declaration_year/:declaration_type/reconcitresor. PUT/PATCH/DELETE, Authorization Bearer, Content-Type application/json, réponses ADD_PAGE_DATA/UPDATE_PAGE_DATA/DELETE_PAGE avec status OK, erreurs 404 DECLARATION_PAGE_NOT_FOUND, DECLARATION_NOT_FOUND, DECLARATION_TYPE_NOT_FOUND et 415 UNSUPPORTED_FIELDS. HTTPS et hôtes non qualifiés.
- Clés racine hors liste obligatoire : desigEntite, numerodIdent. ExerciceClos et dureeMois ne figurent pas dans ce JSON ; ne pas les ajouter.
- Liste exacte des 27 objets : r10, r11, r11a, r11b, r12, r13, r14, r15, r16, r17, r18a, r18b, r18c, r19, r20, r21, r22, r23, r24, r25, r25a, r25b, r25c, r25d, r25e, r25f, r25g.
- Chemins obligatoires : r10, r11b, r14, r17, r18b, r21, r25c, r25g ont seulement c12 (8 chemins). Les 19 autres objets ont c10, c11, c12 (57 chemins). Total 65 distincts, 66 occurrences documentaires car r25e:c12 est répété. L'objet r25e du JSON original présente l'ordre c12, c10, c11, conservé dans la fixture, sans duplication. Aucun r18 non suffixé, ni ligne après r25g dans cet exemple.
- Mapping candidat non implémenté : réconciliation des soldes de trésorerie via journaux caisse/banque et écritures comptables rapprochées. Les libellés de lignes et colonnes, périodes, formats, signes, totaux et traitement des cellules vides restent à qualifier à partir du formulaire métier. Ne pas déduire de valeur monétaire ni de règle de calcul de sample_value. Contrat OBNL, pas modèle commercial officine. Aucun appel DGI réel.

### 4.7 Bilan — OBNL NORMAL PDA 2025

Sources propriétaire 15/12/2026 : Screenshot_20261215-112014.jpg (titre, code, By Id et méthodes), -112022.jpg (liste obligatoire entière et réponses), -112026.jpg (erreurs), fichier original bilanobnl.json lu directement dans /mnt/data. [Fixture bilanobnl](dsf-dgi/fixtures/bilanobnl.obnlpda.json), commit 77b2d282. 23 clés racine, 80 champs terminaux, 80 chemins obligatoires distincts. dureeMois est un nombre d'exemple 1234, toutes les autres valeurs terminales sont des chaînes sample_value.

- Code exact bilanobnl, distinct de modbilan. By Id observé : /api/v1/process/:declaration_id/bilanobnl ; année/type dérivé du mécanisme commun : /api/v1/process/:declaration_year/:declaration_type/bilanobnl. PUT/PATCH/DELETE, Authorization Bearer et Content-Type application/json ; réponses ADD_PAGE_DATA/UPDATE_PAGE_DATA/DELETE_PAGE status OK, quatre erreurs 404/415 communes confirmées par capture. HTTPS non qualifié.
- Les quatre clés desigEntite, numerodIdent, exerciceClos, dureeMois sont obligatoires. Les 19 objets r1 à r15, r17 à r20 ont chacun exer1, exer2, exer3, exer4 (76 chemins obligatoires). r16 est absent du JSON et de la liste obligatoire : ne pas le créer. Total 80/80.
- Correspondance comptable candidate : balance de clôture et états financiers réconciliés. Sens des quatre colonnes, libellés des lignes, formats, signes, règles de calcul et traitement des cellules vides restent à qualifier par le formulaire métier. Ne pas inventer de montants ni utiliser ce modèle OBNL comme modèle commercial officine.
- Suite du menu désormais visible : Compte d'exploitation, Note 1, Note 2, Note 3A, Note 3B ; autres pages à inventorier. Pour accélérer la collecte, conserver JSON original + première capture (titre/code/méthodes) + liste Mandatory Fields entière. Captures RESPONSE/ERROR/EXAMPLE communes non nécessaires si inchangées ; recueillir toute différence. Aucun appel DGI réel.

### 4.8 Notes 1, 2, 3A et 3B — collecte JSON initiale (historique, complété au §4.9)

Sources propriétaire 15/12/2026 : quatre fichiers téléchargés et effectivement lus depuis /mnt/data, sans captures associées. Rattachement à OBNL NORMAL PDA 2025 selon la séquence de collecte et le menu visible dans la capture bilan. Les noms de fichiers suggèrent les codes de page, mais aucun code exact, endpoint propre à ces notes, ni liste Mandatory Fields n'est confirmé par ces seuls JSON. Ne pas considérer tous les champs présents comme obligatoires. Contrat commun §3.5 à rapprocher dès réception des captures ; ne pas inventer de route.

| Fichier conservé | Clés racine | Champs terminaux | Structure exacte |
|---|---:|---:|---|
| [note1](dsf-dgi/fixtures/note1.obnlpda.json) | 4 | 4 | r1–r4, chacun libelle (chaîne) |
| [note2](dsf-dgi/fixtures/note2.obnlpda.json) | 3 | 3 | r1–r3, chacun libelle (chaîne) |
| [note3a](dsf-dgi/fixtures/note3a.obnlpda.json) | 16 | 112 | r1–r16, chacun brut1, aug1, aug2, aug3, dim1, dim2, brut (nombres) |
| [note3b](dsf-dgi/fixtures/note3b.obnlpda.json) | 5 | 40 | r1–r5, chacun nat (chaîne), brut1, aug1, aug2, aug3, dim1, dim2, brut (nombres) |
| Total | 28 | 159 | 12 chaînes, 147 nombres |

Empreintes SHA-256 des fichiers locaux originaux :
- note1.json : 367f16841bb9a98ba35a04991f6ef7af1e0a5343d761f5da260b11a69d7bb954 (166 octets ; commit d7dbbe86).
- note2.json : a98e28b81e9d88c9084163d0028980b487aca898edec7270dedd4ae31d184ccb (125 octets ; commit fb872035).
- note3a.json : 1b64fc10ab9ed1ad1c7bcfde4dce39ac77569aa71dfd24433632eaae8284c40f (2009 octets ; commit 83f5bc90).
- note3b.json : ff23e9a02af89611b7ed8b5a5ff9334dbe1f4affe94058959e77fae9dd10eb7e (752 octets ; commit 0e4f4027).

Les valeurs sample_value et 1234 sont des exemples uniquement. Aucun champ identité/exercice dans ces quatre JSON : ne pas l'ajouter. Les libellés métiers des lignes et les règles de calcul des montants ne sont pas établis ; les notes 3A/3B suggèrent des mouvements de valeurs brutes, mais aucun mapping comptable définitif n'est validé. Aucune mutation DGI ni activation applicative. Pour clôturer la collecte de chaque note : première capture du formulaire (code de page/méthodes) et liste obligatoire complète, ou preuve explicite d'absence de champs obligatoires.

### 4.9 Confirmation des notes 1, 2, 3A, 3B et compte d'exploitation — 15/12/2026

Les réserves documentaires du §4.8 sont levées pour les quatre notes grâce aux captures supplémentaires. Sources : Screenshot_20261215-112256.jpg (note1, code et liste), -112304.jpg (note2, code et liste), -112316.jpg (note3a, code), -112331.jpg et -112337.jpg (note3a, liste complète par recouvrement), -112349.jpg (note3b, code), -112359.jpg (note3b, liste). Les quatre JSON originaux relus localement ont les structures et empreintes consignées au §4.8.

| Page exacte | Chemins obligatoires confirmés | Nombre |
|---|---|---:|
| note1 | r1 à r4 : libelle | 4 |
| note2 | r1 à r3 : libelle | 3 |
| note3a | r1 à r16 : brut1, aug1, aug2, aug3, dim1, dim2, brut | 112 |
| note3b | r1 à r5 : nat, brut1, aug1, aug2, aug3, dim1, dim2, brut | 40 |

Toutes les valeurs terminales de ces quatre JSON figurent dans les listes obligatoires (159/159). Mode année/type observé pour chacune, route commune /api/v1/process/:declaration_year/:declaration_type/:declaration_page ; By Id dérivé du contrat commun, non testé. PUT/PATCH/DELETE, Bearer et application/json ; réponses ADD_PAGE_DATA/UPDATE_PAGE_DATA/DELETE_PAGE, status OK. Les règles de calcul et de validation en service restent inconnues ; ne pas déduire de règle métier des exemples.

#### Compte d'exploitation — obnlpdaexploi (capture seule)

Sources : Screenshot_20261215-112218.jpg (titre, code exact obnlpdaexploi, mode année/type, début du corps) ; -112229.jpg (fin du corps, liste obligatoire complète, réponses). La capture -112014.jpg répète le bilan déjà acquis, sans nouveau comptage. Le JSON original obnlpdaexploi n'a pas été transmis dans ce lot et n'est pas disponible parmi les fichiers montés examinés. Aucun exemple complet inventé ni ajouté aux fixtures.

- Code exact : obnlpdaexploi. Route année/type : /api/v1/process/:declaration_year/:declaration_type/obnlpdaexploi ; mode By Id dérivé du contrat commun. PUT/PATCH/DELETE, Authorization Bearer, Content-Type application/json. Réponses communes confirmées et début des erreurs 404 visible ; ne pas prétendre avoir revérifié les erreurs non visibles.
- Liste Mandatory Fields : pour chacun des 19 objets lgn_1 à lgn_19, col_13 et col_14 (38 chemins distincts, tous explicitement listés).
- Fin du corps visible : com1 et com2, chaînes sample_value, absents de la liste obligatoire. Les 40 champs terminaux et 21 clés racine sont ainsi recensés à partir de la liste et des extraits, mais l'exhaustivité du corps et les types des lignes intermédiaires non visibles restent à confirmer par le fichier original. Les lignes visibles utilisent des chaînes. Aucun sens métier des colonnes ni des commentaires n'est imposé.
- Statut JAUNE : JSON original requis pour contrôle complet. Les 38 obligations sont confirmées indépendamment du JSON. Cumul distinct : 712 champs terminaux dans les 12 JSON de pages acquis ; 40 champs supplémentaires recensés sur captures (752 au total recensés). Obligatoires : 665 sur les 12 JSON documentés + 38 du compte d'exploitation = 703. 14 fixtures restent conservées (2 générales et 12 pages).
- Suite du menu nouvellement visible sur -112349.jpg : Note 4, Note 4A, Note 5, Note 6, Note 7, Note 8 ; autres pages à inventorier sans présumer leur nombre. Priorité : JSON obnlpdaexploi puis notes 4 et suivantes (JSON + code + liste Mandatory Fields). Aucun appel réel DGI ni changement de périmètre.

### 4.10 Notes 4, 4A et 5 — contrats documentés (15/12/2026)

Sources : fichiers originaux note4.json, note4a.json, note5.json lus localement ; captures Screenshot_20261215-113039.jpg (note4, code et début liste), -113057.jpg (note4, corps et liste entière), -113107.jpg (note4a, code, corps et liste), -113118.jpg (note5, code), -113129.jpg (note5, liste entière). Mode année/type observé, PUT/PATCH/DELETE, Authorization Bearer, Content-Type application/json ; mode By Id dérivé du contrat commun §3.5. Codes exacts note4, note4a, note5. Routes relatives /api/v1/process/:declaration_year/:declaration_type/:declaration_page. Réponses communes observées pour note4 et note5 ; non revérifiées en entier pour note4a. Aucun test réseau.

| Fixture | Objets exacts | Champs terminaux | Obligatoires |
|---|---|---:|---:|
| [note4](dsf-dgi/fixtures/note4.obnlpda.json) | r1, r2, r3, r4, r5 | 20 | 20 |
| [note4a](dsf-dgi/fixtures/note4a.obnlpda.json) | r1, r2, r5 | 12 | 12 |
| [note5](dsf-dgi/fixtures/note5.obnlpda.json) | r1 à r12 | 48 | 48 |
| Total | 20 objets | 80 | 80 |

Chaque objet comprend exactement annee, annee1 (chaînes sample_value), valeur, pourcentage (nombres 1234). Chaque combinaison objet:sous-clé figure dans la liste obligatoire (80/80). Note4a : r3 et r4 sont absents du JSON et des obligatoires, ne pas les créer. Aucun champ identité/exercice à ajouter. Les valeurs de démonstration ne déterminent ni unité, ni formule, ni exercice, ni règle d'arrondi ; libellés et mapping métier à confirmer.

Empreintes SHA-256 des originaux lus :
- note4.json : ee12b18688233f03139cc3af3f9bff9a52e53e1ba30c1de0abd2af304f74684c (542 octets ; commit be8226a2).
- note4a.json : 346021f5f0ad099cc72ae9a0020427674e78d6716dcc6057c84517caa7613a9e (326 octets ; commit 54279de0).
- note5.json : 9cc5bc58d7c756bd3b18b6613396a039f38ce1849e89e8424f9eb9ab79aafe60 (1301 octets ; commit c455c618).

Cumul : 17 fixtures (2 générales, 15 pages), 792 champs JSON dont 745 obligatoires, plus 40 champs recensés et 38 obligatoires du compte d'exploitation sur captures seules. Total recensé 832 champs, 783 obligatoires. Prochaine collecte : JSON obnlpdaexploi manquant ; notes 6, 7, 8 et suite du menu. Aucune modification applicative ni déclaration réelle.

### 4.11 Notes 6, 7 et 8 — collecte JSON initiale (historique, complété au §4.12)

Sources : fichiers note6.json, note7.json, note8.json lus directement depuis /mnt/data. Le nouveau note5.json est identique octet pour octet à la fixture existante (blob 0ea233fb6f5b35269f8caa41b9fc7c05a0ae598d) ; aucun doublon ni nouveau comptage. Les notes 6–8 sont visibles dans le menu OBNL NORMAL PDA 2025 précédemment transmis. Codes exacts de page, méthodes propres et listes Mandatory Fields restent à confirmer par captures. Ne pas déduire le caractère obligatoire du JSON seul.

| Fixture | Objets | Champs terminaux | Structure |
|---|---:|---:|---|
| [note6](dsf-dgi/fixtures/note6.obnlpda.json) | 9 | 63 | r1–r9 : annee, annee1, valeur, pourcentage, creance1, creance2, creance3 |
| [note7](dsf-dgi/fixtures/note7.obnlpda.json) | 18 | 72 | r1–r18 : annee, annee1, valeur, pourcentage |
| [note8](dsf-dgi/fixtures/note8.obnlpda.json) | 21 | 145 | r1–r21 : devise, montant, uml, uml1, valeur, pourcentage ; libelle pour toutes les lignes sauf r1 et r11 |
| Total | 48 | 280 |  |

Types observés : valeur, pourcentage, montant numériques (1234) ; autres champs chaînes (sample_value). Note8 : libelle absent de r1 et r11, ne pas ajouter. Aucune clé identité/exercice à la racine de ces exemples. Le sens de uml/uml1, les unités, devises, règles de calcul et libellés métiers ne sont pas établis. Aucun montant de démonstration ne doit être utilisé comme valeur réelle.

Empreintes SHA-256 des originaux :
- note6.json : 7889ee4dda9a6b7ee8324696011e3dd959f68f0473109cc818ddb5852ae31013 (1784 octets ; commit a95ca714).
- note7.json : cad1225eb208954b4a6d0ee8e02886ff526a3a7543665bdb545337f8eeb77862 (1955 octets ; commit f3d3ee12).
- note8.json : 0b743d00a963605652cf7d2dcb64211205609f37bd1432874b39d852d013856f (3736 octets ; commit f366f665).
- note5.json renvoyé : 9cc5bc58d7c756bd3b18b6613396a039f38ce1849e89e8424f9eb9ab79aafe60 (1301 octets, déjà conservé).

Cumul : 20 fixtures (2 générales + 18 pages), 299 clés racine, 1072 champs JSON, dont 745 obligatoires confirmés sur 15 pages ; 280 nouveaux champs de notes à qualifier. Avec le compte d'exploitation sur captures seules (21 clés, 40 champs recensés dont 38 obligatoires), total recensé 320 clés, 1112 champs, 783 obligatoires confirmés. 15 formulaires au vert documentaire, 4 partiels (compte d'exploitation et notes 6–8). Prochains apports : JSON original obnlpdaexploi, captures des codes et des listes obligatoires complètes des notes 6–8, suite du menu. Aucune mutation réelle DGI ni modification applicative.

### 4.12 Notes 6, 7 et 8 — confirmation documentaire (15/12/2026)

Sources propriétaire : Screenshot_20261215-113756.jpg et -113806.jpg (note5 déjà acquise, code et 48 obligatoires reconfirmés, aucun recomptage), -113815.jpg et -113820.jpg (note6, code et liste complète), -113827.jpg et -113834.jpg (note7, code et liste complète), -113842.jpg, -113848.jpg et -113854.jpg (note8, code et liste complète par recouvrement). Les fixtures du §4.11 ont été relues sur GitHub, structures et nombres de feuilles vérifiés ; aucun changement des JSON.

| Code exact | Chemins obligatoires (notation objet:champ) | Nombre |
|---|---|---:|
| note6 | r1 à r9 : annee, annee1, valeur, pourcentage, creance1, creance2, creance3 | 63 |
| note7 | r1 à r18 : annee, annee1, valeur, pourcentage | 72 |
| note8 | r1 à r21 : devise, montant, uml, uml1, valeur, pourcentage ; libelle pour r2 à r10 et r12 à r21 seulement | 145 |
| Total | 280 chemins distincts | 280 |

Les 280 chemins documentés correspondent aux champs des trois fixtures. Note8 : libelle absent de r1 et r11 dans le JSON et la liste ; ne pas l'ajouter. Types de démonstration conservés, aucune règle de calcul ou validation réelle déduite. Les trois notes passent au vert documentaire. Mode année/type observé pour chacune ; route relative /api/v1/process/:declaration_year/:declaration_type/:declaration_page ; mode By Id dérivé du contrat commun §3.5, non testé. PUT/PATCH/DELETE, Bearer, application/json, réponses ADD_PAGE_DATA/UPDATE_PAGE_DATA/DELETE_PAGE et status OK visibles ; erreurs complètes non retransmises, contrat commun conservé sans prétendre les avoir revérifiées. HTTPS et modèle commercial officine non qualifiés.

Cumul actualisé : 20 fixtures (2 opérations générales + 18 pages), 299 clés racine, 1072 champs JSON et 1025 obligatoires sur 18 pages documentées. Compte d'exploitation obnlpdaexploi reste jaune : 40 champs recensés sur captures dont 38 obligatoires, JSON original manquant. Cumul recensé : 320 clés, 1112 champs, 1063 obligatoires ; 18 pages au vert documentaire et 1 partielle. Notes 9 et 10 nouvellement visibles au menu, à collecter (JSON + code + liste obligatoire), puis inventorier la suite. Aucun appel réel DGI, changement applicatif ni déploiement.

## 5. Ressources comptables, pièces et alternatives

Le guide 2019 et le tutoriel 2022 citent saisie directe, téléversement Excel au format DGI et API. Conserver l'alternative Excel si l'API est indisponible : obtenir le modèle officiel en vigueur ; ne pas fabriquer un modèle présumé accepté. Préparer les pages depuis les données sources, compléter les champs obligatoires, vérifier et faire approuver avant soumission. Le guide mentionne attestation de visa, balances auxiliaires clients/fournisseurs, dépenses fiscales, prix de transfert, dématérialisation des titres, amortissements ; le tableau 2021 contient aussi des pièces propres à certains types (stocks, créances/dettes, journaux, etc.). Ne pas imposer toutes les annexes à toutes les officines sans vérifier formulaire, régime, exercice et règles actuelles. Les guides décrivent récupération de l'accusé de réception, export PDF (tutoriel) ou Excel (guide 2019), solde DSF et avis d'imposition depuis le portail. Aucun endpoint API de pièces jointes, PDF, accusé, solde ou paiement n'a été fourni ; ne pas les présumer. Archivage institutionnel des originaux effectivement obtenus, avec accès contrôlé et empreinte ; pas de Drive individuel salarié. Un accusé de réception DSF ne certifie pas les factures unitaires.

## 6. Architecture de reprise et contrôles à appliquer (proposition, non implémentée)

- Accès : promoteur paramètre et autorise l'officine ; comptable habilité prépare et valide ; soumission explicite par acteur autorisé, à confirmer selon délégation. Caisse/stock/support sans accès aux secrets ou action fiscale. Vérifier au serveur JWT NAXA+, rôle, établissement et portée à chaque opération ; refuser changement de compte, accès inter-officine et token d'une autre officine.
- Identité API par contribuable, association NIU / officine validée (attention multisite et même contribuable, ne pas supposer un NIU distinct par site). Secrets chiffrés au repos côté serveur, clé hors base, jamais en logs, GitHub, APK ou notifications. JWT DGI à durée courte côté serveur, pas partagé entre locataires ; expiration et révocation gérées. Configuration désactivée par défaut. HTTPS strict, origine DGI fixe après vérification ; aucune URL arbitraire fournie par utilisateur.
- Préparation de la DSF séparée de la vente : rapprochement comptable, sources versionnées, données inconnues signalées, aucune invention de NIU, taux, signature, chiffre d'affaires ou valeur fiscale ; ne pas convertir des inconnues en zéros. Respect des modèles par type/année. Prévisualisation, validation humaine et gel d'une version avant envoi ; si état réseau ambigu, réconciliation via GET avant nouvelle mutation.
- Journal d'audit local sans données sensibles (acteur, officine, type/année, action, référence, statut et empreinte) ; état brouillon/soumis distinct de toute certification. Après soumission confirmée, lecture seule. Récupération de documents uniquement par mécanismes documentés et autorisés.
- Test d'abord sur fixtures synthétiques et transport simulé, jamais avec les déclarations réelles du propriétaire. Vérifier 200/401/404/409/415, expiration, TLS, confusion de type/année, droits et isolation multi-officines, PATCH conservateur, PUT/DELETE bloqués hors brouillon, double clic/timeout et relecture, champs manquants, soumission verrouillée. Pas de test réel d'écriture ou de soumission sans mandat spécifique.

## 7. Cartographie NAXA+ connue et points à auditer avant développement

Ces chemins existent sur la branche actuelle, mais aucun n'est encore un connecteur DSF :
- android/app/src/main/java/cm/naxa/app/NaxaFiscalDashboard.kt : tableau fiscal administratif promoteur/comptable, pas émission DGI.
- src/app/api/v1/fiscal/dossier/route.ts : métadonnées administratives en lecture seule ; rôle promoteur/comptable et portée établissement contrôlés ; ne fournit pas la valeur NIU ni l'original à ce stade.
- src/lib/fiscal/engine.ts : calcul de brouillons, règles validées, OCR candidats, résumé des preuves ; numberAssigned=false, dgiCertified=false.
- supabase/qualification/naxa_fiscal_draft_registry.sql : laboratoire registre brouillons, refuse invoiceNumber/dgiAcknowledgement ; ne pas modifier pour simuler une DSF officielle.
- docs/FISCALITE_CONFORMITE_360.md, docs/CAHIER_DES_CHARGES_COMPTE_COMPTABLE.md, docs/CAHIER_DES_CHARGES_CAISSE_CAISSIERE.md : reprendre exigences et inventaire réel des journaux, balance, bilan, résultats, stocks, fournisseurs, clients, immobilisations et trésorerie.
- docs/runbooks/NAXA_DRIVE_SCOPE_AND_RESTORE.md : séparation sauvegarde personnelle/institutionnelle ; conserver les restrictions actuelles et la décision de retrait des factures agréées indisponibles.
- docs/CONTINUITE_IA_NAXA.md : état CI/PR et décisions générales ; ne pas relancer les travaux verts. Candidat précédent de DRIVE-05 ef86fb3e2840cb17afd805150962215e426fdc5e, qualification distincte du présent document.

## 8. Checkpoint de reprise à l'aveugle

### Inventaire cumulatif vérifié au 15/12/2026 — OBNL NORMAL PDA 2025

| Page | Clés racine | Champs terminaux | Chemins obligatoires | État documentaire |
|---|---:|---:|---:|---|
| etatsFinanciers | 19 | 19 | 1 | Acquis |
| fiche-r1 | 31 | 49 | 31 | Acquis |
| fiche-r2 | 22 | 44 | 43 | Acquis |
| fiche-r3 | 30 | 115 | 113 | Acquis |
| modbilan | 38 | 106 | 102 | Acquis |
| budgetaire | 11 | 73 | 71 | Acquis |
| reconcitresor | 29 | 67 | 65 | Acquis |
| bilanobnl | 23 | 80 | 80 | Acquis |
| note1 | 4 | 4 | 4 | Acquis |
| note2 | 3 | 3 | 3 | Acquis |
| note3a | 16 | 112 | 112 | Acquis |
| note3b | 5 | 40 | 40 | Acquis |
| note4 | 5 | 20 | 20 | Acquis |
| note4a | 3 | 12 | 12 | Acquis |
| note5 | 12 | 48 | 48 | Acquis |
| note6 | 9 | 63 | 63 | Acquis |
| note7 | 18 | 72 | 72 | Acquis |
| note8 | 21 | 145 | 145 | Acquis |
| Sous-total JSON acquis | 299 | 1072 | 1025 | 18 documentés |
| obnlpdaexploi (captures) | 21 recensées | 40 recensés | 38 | JSON original manquant |
| Total recensé | 320 | 1112 | 1063 | 18 acquis + 1 partiel |

Les fichiers originaux R1 et R2 ont été relus le 15/12/2026 : contenu JSON conforme aux fixtures GitHub (clés, valeurs, types et ordre ; le formatage peut différer). R2 : commits 2f66f987 et 89ecbe0a. R3 : original lu, fixture commit 8051b002. Modbilan : original lu, fixture cfa8d62d. Budgetaire : original lu, fixture dfc8e5f7. Reconcitresor : original lu, fixture 42d1543a. Bilanobnl : original lu, fixture 77b2d282. Les 20 fixtures comprennent 2 exemples d'opérations générales et 18 exemples de pages documentées. Le compte d'exploitation est documenté par captures seulement, hors fixtures. 7 familles principales identifiées sur 8 ; DSF-API-07 reste partielle, dénominateur des pages inconnu ; DSF-API-08 non documentée. Prochain apport : JSON original obnlpdaexploi, notes 9 et 10 (JSON + code + Mandatory Fields), puis suite du menu. Aucun test DGI réel ni changement du périmètre de production. Les contrats commerciaux officine et HTTPS restent à vérifier.


| Point | État documentaire / technique |
|---|---|
| Faisabilité conceptuelle par contribuable | Documentée |
| 7 familles d'appels sur 8 | Routes/méthodes récupérées, pas testées |
| 20 fixtures JSON | Conservées ; 18 pages documentées, compte d'exploitation sur captures sans JSON |
| Mode By Id de manipulation de page | Contrat relatif documenté ; hôte HTTPS non vérifié |
| DSF normale/SMT officine, modèles JSON, champs obligatoires, types annuels | Manquants |
| Soumission définitive | Documentation manquante |
| Schéma réel des records GET, token TTL | Non précisés |
| HTTPS/TLS et fonctionnement actuel de l'API | Non vérifiés |
| Accusé, PDF, pièces, solde via API | Non documentés |
| Mapping comptable exact et droits/validation | À auditer |
| Connecteur DSF dans NAXA+ | Non implémenté / non activé |

Ordre de reprise : (1) poursuivre la collecte page par page dans la famille manipulation, à partir du JSON du compte d'exploitation, puis notes 9 et 10 et suite du menu ; relever toutes les sous-familles, sans présumer leur nombre, (2) récupérer les modèles JSON du type commercial applicable et le contrat « Soumettre une déclaration », (3) vérifier HTTPS sans secret et contrat actuel, (4) auditer le mapping réel comptable et établir une matrice exhaustive champ/source/règle, (5) implémenter le connecteur désactivé par défaut puis qualifier en laboratoire après validation du périmètre de développement, (6) recette réelle contrôlée uniquement avec autorisation et données appropriées. Ne pas recommencer la collecte des six opérations déjà documentées. À chaque apport, ajouter provenance, code exact de page/type, champs, types, obligatoire, exemples, erreurs, tests et inconnues ; préserver les versions antérieures. Aucune déclaration réelle soumise à ce jour dans ce chantier.


## 9. Audit de réutilisation comptable — 15/12/2026

Voir [AUDIT_SOURCES_COMPTABLES.md](dsf-dgi/AUDIT_SOURCES_COMPTABLES.md). Sources de code réellement relues au SHA e40394f8 : période, paramètres, plan, écritures, lignes, balance, ventes, dépenses, trésorerie, clôture et RBAC. Limite 5000 et refus explicite d'export officiel bilan/résultat/TVA/paie (409) : ne pas contourner ni présenter une DSF comme complète. Aucun mapping OBNL vers une officine imposé. Tentative de lecture publique du portail et de l'API sans secrets non concluante, contrat HTTPS et soumission toujours non vérifiés. Inventaire des fixtures et prochaine collecte inchangés. Documentation uniquement.


## 10. Lot Dsf.zip — réception du 15/12/2026 à 16:35

Archive ouverte : 115 fichiers, 34 JSON, 76 JPG, 5 PDF. 33 codes JSON distincts ; cf1 (1).json identique à cf1.json, etatsFinanciers (1), note7 (1) et note8 (1) sémantiquement identiques aux fixtures préexistantes. 30 nouveaux modèles normalisés enregistrés, 614 clés racine, 2678 champs terminaux. Chaque nouveau blob comparé au SHA-1 Git calculé indépendamment sur le JSON source normalisé (indentation 2, LF), sans modifier les clés, valeurs ou types. Les pages distinctes note14/note20a, note16/note18, note7/note21 restent distinctes malgré leurs exemples identiques. Inventaire machine et référence des captures-titres : [lot-20261215-1635.json](dsf-dgi/lot-20261215-1635.json).

Les 32 captures-titres relues confirment les codes de page et le formulaire DSF OBNL NORMAL PDA 2025 (notes 7–24 avec 20a/20b, note36, C1/C2/C3 note18, CF1/CF1bis/CF1ter/CF1Quater, CF2/CF2bis/CF2ter, déclaration de solde et nouveau modèle). Méthodes communes PUT/PATCH/DELETE, mode année/type. Préserver la casse exacte cf1Quater et cf2Ter, noms cf2bis_bis, avis_imposition_new. Les fichiers avis_imposition sont des corps de déclaration de solde, non des avis officiels émis ni des reçus. Les listes Mandatory Fields des nouvelles pages ne sont pas encore transcrites exhaustivement ; ne pas déduire les obligations de la présence des champs dans les exemples. Les 76 captures ont été inventoriées, planches d'ensemble examinées et titres relus ; 1 capture (161831) montre les notifications du téléphone, non pertinente. Ne pas recopier les captures de session ni données personnelles dans GitHub.

**Cumul : 50 fixtures (2 opérations générales et 48 pages OBNL). 3750 champs terminaux JSON de pages**, hors 40 champs de obnlpdaexploi sur captures ; 3790 champs recensés au total. Nombre de champs obligatoires des nouvelles pages en attente. Le JSON obnlpdaexploi n'est toujours pas dans ce lot. 7/8 familles principales ; aucune capture de spécification de soumission identifiée. Pas de contrat commercial normal/SMT confirmé ni test HTTPS.

Le guide utilisateur DSF (25 p.) montre sélection année 2026, annuelle et choix des types selon régime (p.8–11), paramètres (p.12–13), téléversement Excel, vérification pages et annexes (p.14–18), solde et confirmation de soumission par interface (p.19–21), modes de paiement (p.24). Le guide mentionne notamment revue fiscale et attestation commissaire aux comptes (p.18), applicabilité à vérifier. Pas de nouveau contrat API de soumission prouvé par le guide. Les guides ATOM immatriculation/déclaration/paiement FR (33 p.) et EN (31 p.), mars 2026, et guide annuel particuliers (13 p., version 20/08/2024) sont des sources distinctes, non cartographiées ici ; guide STR anglais (25 p.) également inventorié. PDF et images bruts non commitées. Le contenu technique détaillé des listes obligatoires et des guides non étudiés reste à transcrire. Aucune modification du code ni de la production.


## 11. Extraction Android V2 — 15/12/2026

[Contrôle détaillé](dsf-dgi/EXTRACTION_20261215_V2.md) : 630/631 liens récupérés, 624 pages formulaire dont 59 corps JSON + Mandatory Fields valides (code correspondant), 565 gabarits génériques incomplets. 68 liens dsf/2020, 24 dsfstp/2022 dont 10 contrats spécifiques complets. V3 ciblé et syntaxe vérifiée, exécution portail non confirmée. La source brute et les 59 modèles dérivés restent hors GitHub à cette passe ; le rapport conserve inventaire et provenance. Aucun contrat de soumission identifié. Ne pas compter les gabarits comme contrats ni mélanger années/types. Aucune modification applicative.


## 15/12/2026 — DSF : construction initiale bout en bout (mandat propriétaire)

- Candidats dfedd105 et 219d2f92 : src/lib/dsf/transport.ts (HTTPS fixe, JWT éphémère, GET global/année/type, création/PATCH/suppression en laboratoire, délai et plafond réponse, refus redirection, erreurs 401/404/409/415). Aucun endpoint de soumission inventé. Mutations DGI interdites côté route tant que statut/identité brouillon, schémas et HTTPS ne sont pas qualifiés.
- Coffre AES-256-GCM par officine, AAD établissement, aucun secret ou JWT DGI retourné ; clé serveur dédiée NAXA_DSF_VAULT_KEY (64 hex aléatoires, non configurée), NAXA_DSF_HTTPS_VERIFIED désactivé par défaut. Promoteur configure/retire ; comptable habilité et promoteur scoped préparent, consultation réelle seulement après qualification HTTPS. Réutilisation Bearer, my_pharmacies, compta_scope_autorise, MANAGE_ACCOUNTING. Schéma candidat supabase/qualification/naxa_dsf_registry.sql, RLS et grants service_role seulement ; aucune migration appliquée. Config et préparations persistantes après qualification du schéma.
- Préparation depuis écritures/lignes/plan, périodes et événements existants sous JWT/RLS, count exact, refus troncature ; calculerBalance réutilisé, entiers FCFA, clôture et file en attente. Résumé local immuable, jamais état officiel ni remplissage arbitraire. Mapping des rubriques commerciales, soldes d'ouverture, annexes et extraction cohérente annuelle à terminer ; aucun rapprochement externe attesté.
- Android NaxaDsfPanel intégré à NaxaFiscalDashboard : configuration mot de passe dédié masqué (HTTPS NAXA requis), choix exercice/code, préparation, historique local et compteur DGI si activé, verrou explicite mutations et soumission. Pas de PWA, aucun changement caisse/DRIVE/IAM.
- Sept tests scripts/test-dsf-connector.cjs ajoutés : transport simulé, erreurs, chiffrement/isolation, garde comptable et droits statiques. Qualification terminale CI à constater, SQL laboratoire et parcours Android authentifié à ajouter. Aucun déploiement, secret créé, appel DGI réel ou déclaration fiscale. Les guides et fixtures déjà acquis restent inchangés. Ne pas confondre construction initiale et connecteur complet homologué.



## 15/12/2026 — DSF : parcours local préparation → édition → relecture → export

- Mandat : boucler le parcours sans nouvelle collecte manuelle ni refonte hors périmètre. Contrats commerciaux effectivement récupérés dans DSF_DGI_modeles_extraits.json : dsf/2020 (note2, note3F, note82, note17, c1note25, note34, note16BBis, note22) ; dsfstp/2022 (note3, t9). Catalogue applicatif src/lib/dsf/models.ts, 10 modèles historiques, 820 chemins terminaux, 773 obligatoires, types d'exemple conservés, séparateur Mandatory Fields ":" normalisé en "." ; comptes vérifiés lors de l'expansion du catalogue. Pas de correspondance entre année de documentation et exercice fiscal supposée. Les 48 fixtures OBNL restent distinctes ; aucun exemple fiscal injecté comme donnée réelle. Contrat complet de DSF commerciale courante non acquis.
- Chaîne locale ajoutée : préparation depuis balance existante, sélection d'une préparation, choix de rubrique documentée, saisie/édition paginée Android native (NaxaDsfPageEditor), validation de type et champs obligatoires, sauvegarde append-only, relecture explicite par le comptable habilité (nouvelle révision), invalidation de la relecture à chaque nouvelle édition, export JSON via sélecteur de document Android et revalidation de session. Export LOCAL_PREPARATION_ONLY, official=false, submitted=false, complete=false. Il n'est ni importable ni transmissible automatiquement à la DGI sans qualification des modèles. Aucun calcul de rubrique inventé. Le dossier local partiel n'est pas une DSF complète. Les champs numériques sont limités aux entiers sûrs jusqu'à qualification des précisions officielles.
- Backend : scope par pharmacie revalidé, requête bornée en octets, révisions concurrentes refusées par clé unique + contrôle version, FK composite anti-mélange, champs inconnus rejetés, aucun zéro implicite, revue impossible si obligatoire manquant, code type strict, export sans jeton ni coffre. Schéma SQL candidat uniquement, RLS activée et accès direct anon/authenticated interdit. Aucune migration appliquée. Secret serveur NAXA_DSF_VAULT_KEY non créé ; DGI en lecture uniquement après qualification HTTPS, aucune mutation exposée. Relecture des 630 URL de DSF_DGI_documentation.json : six liens _ops_, aucun lien de soumission identifié ; accès public HTTPS sans identifiant toujours non concluant. Aucun endpoint inventé.
- Première CI 71bbe84e : tests unitaires sans échec, TypeScript échec sur incompatibilité Buffer/ArrayBufferView (job 152736154362 ; Support 152736153815 bloqué par même erreur). Correctif Web Crypto AES-GCM compatible Workers 233cbc57 : fichier vault.ts hash Git 7d946632c7d173b028fe6fbb190c39e7162592f5 identique à la copie locale testée, tsc strict réussi sur coffre + dépendance validateCredentials reproduite, 5/5 contrôles locaux (aller-retour, aléa, cloisonnement, altération, clé manquante). Ce n'est pas le typecheck intégral.
- Nouvelle recette PostgreSQL 17 isolée scripts/e2e/dsf-local-registry-lab.sql et job Quality. CI 233cbc57 : syntaxe workflow en échec SC2034 et SQL lab en échec sur apostrophe manquante dans regex page_code (jobs 152740779690 et 152740780188). Correctifs ciblés 0f5f6bb1 (regex et journal d'attente), sans changement de sécurité ni réduction d'assertions. Dix tests DSF unitaires dans scripts/test-dsf-connector.cjs. CI finale à relire, pas de vert anticipé.
- Candidats : eecb3cfb catalogue et registre ; 46a248f1 API locale ; 4b2bea6e éditeur Android ; 233cbc57 coffre et lab ; 0f5f6bb1 correctifs de qualification. Prochaine passe : constater les campagnes du dernier SHA applicatif, corriger uniquement les échecs prouvés, qualifier le parcours Android authentifié et le stockage sur environnement Replay avant toute migration. Restent mapping annuel officiel, cohérence des sources/à-nouveaux et annexes, activation HTTPS, contrat de soumission, preuve DGI réelle et archivage DRIVE institutionnel. Ne pas solliciter de nouveau scraping comme préalable à la qualification locale. Aucun déploiement, fusion PR #118, déclaration réelle, secret ou modification de production.



## 15/12/2026 — DSF : référentiel publié et exercices dynamiques, audit de bouclage

- Décision propriétaire : considérer la dernière documentation DGI publiée et transmise comme référence de construction ; l'ancienneté des versions 2020/2022 n'est plus une réserve en soi. Conserver la provenance et les clés exactes des modèles ; ne pas modifier les URL source ni confondre exercice fiscal et version de documentation. Couverture actuelle : 10 contrats commerciaux, 820 champs, 773 obligatoires ; couverture exhaustive et mapping fiscal distincts de la question de date.
- Candidat applicatif [5d9ef997](https://github.com/audreymendomo23-netizen/NAXA/commit/5d9ef9977e7ade4e69d91ad5b6e49764cbfa7f3e). Nouveau src/lib/dsf/exercise.ts : exercice 2000–2100, N/N−1/N−2 dérivés, calendrier civil réconcilié avec compta_periodes, détection de trous, chevauchements, dates invalides, année bissextile, clôtures partielles. Préparation conserve un snapshot exerciseCalendar. Date ouverture/clôture et durée renseignées automatiquement seulement si couverture comptable continue 01/01–31/12 ; exercice court ou non civil non déduit d'un registre incomplet, à qualifier explicitement. Anciennes préparations sans preuve ne sont pas réécrites. La période ouverte et la clôture effective restent distinctes.
- Modèles/API/Android : préremplissage et verrouillage serveur de exerciceClos et dureeMois sur les 10 contrats qui contiennent ces champs, affichage des années des colonnes N/N−1/N−2 sans changer les clés ni les valeurs financières, révalidation à la sauvegarde, calendrier exporté. Les exemples du fichier DSF_DGI_modeles_extraits.json ont été relus : exerciceClos = sample_value (string), dureeMois = 1234 (number) ; format de date réseau non précisé. ISO civil YYYY-MM-DD choisi pour la représentation locale, aucune mutation DGI activée. Aucune donnée fiscale de montant automatiquement inventée. L'export reste local et incomplet.
- Audit du candidat précédent 0f5f6bb1 : Android PR 49600435620 SUCCESS, Alpha 49600435674 SUCCESS, Quality 49600435622 9/10 jobs SUCCESS dont TypeScript/lint ; unique échec SQL 152742158651, causé par duplication de fin de fichier via remplacement de chaîne. Correction reconstruite sans substitution spéciale ; relecture GitHub confirme une seule transaction et un registre unique (blob daf0a691888395e8acc9366727d8c7b8f7f9e21b). Support 49600435684 pending au relevé. Aucun affaiblissement de RLS ni des tests.
- Preuve locale : src/lib/dsf/exercise.ts compilé sous tsc --strict ; blob c71bcd3db4c22eb2b3ddfa24963916e3764ad0ef identique à GitHub. Harnais avec validAccountingDate et DsfError repris : 111/111 scénarios réussis (101 exercices, 1 calendrier bissextile segmenté ouvert, 6 cas d'incomplétude/invalidité, 3 cas de restauration de snapshot). Deux tests ajoutés à scripts/test-dsf-connector.cjs (50 couples modèle/exercice et garde de calendrier). Ce contrôle local ciblé ne vaut pas exécution du test intégral, ni recette Android authentifiée.
- Campagnes candidat : Quality 49602492040, Android PR 49602492112, Alpha 49602491956, Support 49602491978. Relevé Quality : Tests, TypeScript et lint=in_progress; Android release ledger — disposable PostgreSQL 17=success; GitHub Actions syntax and expression checks=success; IAM activation store — disposable PostgreSQL 17=success; Fiscal registry — disposable PostgreSQL 17=success; Google profile completion — disposable PostgreSQL 17=success; DSF local revision registry — disposable PostgreSQL 17=success; B2 inventory cost — disposable PostgreSQL 17=success; IAM Support adapter — disposable PostgreSQL 17=success; DRIVE exam metadata restoration — disposable PostgreSQL 17=success. Pas de vert anticipé. Réserve de date documentaire levée pour construction ; calendrier dynamique qualifié localement ; qualification CI, format réseau, couverture fiscale exhaustive, stockage Replay, mapping, HTTPS et soumission officielle restent distincts. Aucun déploiement, migration production, secret ou appel DGI. PR #118 brouillon. Ne pas relancer les campagnes vertes précédentes ni redemander de collecte documentaire à cause des années source.



## 15/12/2026 — DSF : raccordement comptable comparatif et droits d’écriture

- Relevé GitHub du candidat dates 5d9ef997 : Quality 49602492040 SUCCESS 10/10, Android PR 49602492112 SUCCESS ; Alpha 49602491956 IN_PROGRESS, Support 49602491978 PENDING au relevé. Registre SQL qualifié en laboratoire ; preuve NAXA_DSF_LOCAL_REGISTRY_LAB_PASS. Dates dynamiques conservées.
- Audit de la source : migration 20261101090000 indique que naxa_can(MANAGE_ACCOUNTING, pharmacie, null) n'est pas le bon contrôle ; migration 20261112162608 distingue compta_scope_autorise (lecture comptable affecté) et compta_ecriture_autorisee (délégation d'écriture). Les RLS de lecture des écritures ne donnent pas automatiquement accès au Promoteur. L'ancienne route pouvait interpréter une lecture filtrée en balance vide ou refuser un comptable habilité. Correction 21727346 / a5c2a13b : contrôle de rôle actif et pharmacie, lecture existante, écriture via RPC métier. Préparation depuis le journal réservée au comptable affecté ayant reçu la délégation ; Promoteur conserve configuration API et accès aux préparations de son officine. Relecture locale comptable, aucune élévation RLS. Historique distant conserve la garde d'écriture comptable et HTTPS.
- Nouveau candidat SQL supabase/qualification/naxa_dsf_accounting_snapshot.sql : fonction STABLE SECURITY INVOKER, droits d'exécution authenticated seulement, contrôles de périmètre actif et délégation, agrégations par compte et exercice N/N-1/N-2 à partir des écritures existantes, une requête cohérente, montants exacts en chaînes décimales, horodatage des événements Africa/Douala, contrôles des écritures invalides et comptes non validés. Aucun plafonnement silencieux à 5000 lignes ; rejet explicite si résultat dépasse 2 Mio. Aucune nouvelle règle fiscale. Schéma candidat non appliqué. Ancienne fonction de calcul local préservée ; validation du snapshot réutilise montantFcfa, vérifie exactitude des totaux, identité et année, comptes dupliqués, soldes de mouvement (pas des soldes d'ouverture) et calendriers. Résumé comparatif + instantané append-only en préparation ; export local avec snapshot, aucune valeur de champ DSF déduite sans mapping officiel. Les périodes avant 2000 sont contexte comparatif uniquement.
- Android : affichage des mouvements comparatifs et statut des périodes ; action préparer désactivée sans droit, éditeur lecture seule lorsque non habilité. Aucune modification de flux caisse/DRIVE/IAM.
- Tests ajoutés dans la recette PostgreSQL 17 jetable et scripts/test-dsf-connector.cjs : exactitude au-delà de 2^53, trois exercices, frontière horaire Douala, délégation révoquée, accès inter-officines, contrôle promoteur, anomalies de source. Ce sont des tests ajoutés, pas encore des résultats terminaux. Candidat a5c2a13b et suivant à qualifier ; ne pas compter les résultats du SHA dates comme preuve du nouveau SQL ou de l'UI. Pas de migration appliquée, aucune donnée réelle, pas d'appel DGI, aucun secret, pas de fusion ni publication. Prochaine action : CI du candidat final puis recette authentifiée avec schéma Replay qualifié ; couverture et mapping des rubriques, à-nouveaux/annexes, archivage institutionnel et soumission/HTTPS restent distincts. Pas de collecte supplémentaire demandée à ce stade.


## 15/12/2026 — DSF : préremplissage par défaut, modifications libres et validation humaine

- Décision propriétaire : le préremplissage est le parcours nominal, pas une option à déclencher. L'utilisateur habilité peut modifier toutes les données proposées, y compris les dates et la durée avant la relecture. Aucun envoi automatique, aucune modification du grand livre à partir d'une correction DSF. La période sélectionnée et le périmètre restent des invariants ; changement d'année = nouvelle préparation.
- Candidat 6e9b15c6 (socle 90f89594, API 32b95de9, éditeur ed3c0479). Moteur src/lib/dsf/prefill.ts : propositions automatiques issues du calendrier réconcilié, des règles d'identité validées (desigEntite/numerodIdent, communes aux rubriques de même type/version), et des mouvements exacts N/N−1/N−2 associés par le comptable à un champ numérique. Règle explicite par officine/type/version/page/champ : comptes exacts, décalage d'exercice, sens débit/crédit/net, référence justificative ; écriture réservée au comptable affecté délégué. Les données provisoires sont distinguées si période ouverte ou événements en attente. Absence de compte, calendrier incomplet, dépassement de l'entier sûr ou règle non vérifiée = aucune proposition ; pas de zéro implicite ni mapping fiscal inventé. Les règles sont réutilisées dans les prochaines préparations ; seules les correspondances réellement validées peuvent alimenter les champs financiers. Les montants du snapshot sont des mouvements, pas des soldes d'ouverture ou des calculs d'annexes.
- Première ouverture d'une rubrique : propositions chargées sans action de l'utilisateur. Les révisions déjà enregistrées restent strictement prioritaires, y compris valeurs effacées ; les nouvelles propositions ne remplacent jamais silencieusement une correction. Android : origine visible, valeur initiale affichée en cas d'écart, restauration explicite champ par champ, configuration de la source avec justification. Un motif de correction est demandé si une proposition est modifiée/effacée. Date de clôture ISO dans l'exercice sélectionné et durée 1–12 mois, modifiables ; une incohérence avec la proposition est tracée, pas homologuée. Préparation, comptabilité et saisie restent séparées.
- API : empreinte SHA-256 des propositions, refus d'enregistrer avec une base devenue obsolète, contrôle de révision, gardes de droits existantes ; historique append-only de chaque page avec valeur effectivement retenue, proposition et référence, provenance automatique/manuelle, motif. Relecture comptable conserve les valeurs et la provenance de la révision enregistrée ; nouvelle édition invalide la relecture. Export local comprend provenance, non soumis, non officiel, incomplet. Pas de modification de l'API DGI ni de ses clés JSON.
- Schéma candidat supabase/qualification/naxa_dsf_prefill.sql à appliquer après les deux candidats du registre/snapshot, uniquement après qualification : règles RLS, ACL service_role, aucune exposition directe authentifiée, colonnes prefill_trace/override_reason du registre append-only. Les définitions courantes de règle sont modifiables par le comptable autorisé ; les références et propositions réellement utilisées restent dans chaque révision. Aucune migration appliquée.
- Tests ajoutés : préremplissage calendrier/identité/mouvements, partage de l'identité entre rubriques, corrections et effacements persistants, date et durée contrôlées, motif obligatoire, empreinte modifiée, compte absent, règle invalide, autre officine, calendrier incomplet/provisoire, ACL et persistance SQL. Recettes scripts/test-dsf-connector.cjs et scripts/e2e/dsf-local-registry-lab.sql ; résultats à constater sur le candidat. Le candidat comparatif bc241e53 a Quality 49603948641 SUCCESS, Android PR 49603948615 SUCCESS, Support 49603948647 SUCCESS. Alpha 49603948789 FAILURE : job 152754882928, assertion invitationIntentFromCloudflareSurvivesGuestTransition « Action de connexion introuvable: Continuer en visiteur (livreur) » ; les trois autres jobs de périmètre Alpha réussis. Pas de correction hors périmètre DSF sans isolation de cette cause. Candidat préremplissage : Quality 49608356135, Android PR 49608356469, Alpha 49608355995, Support 49608356074, non terminaux au relevé.
- Réserves : qualification du candidat, recette authentifiée avec schémas Replay, correspondances comptables réelles par rubrique (pas de règles fiscales déduites des seuls noms de champs), couverture exhaustive des modèles, annexes et soldes d'ouverture, DRIVE institutionnel, HTTPS/contrat de soumission. Validation humaine locale construite ; transmission officielle reste verrouillée. Aucun secret ajouté, migration appliquée, donnée réelle modifiée, appel DGI ou publication. PR #118 brouillon.


### Relevé CI et correctif ciblé du préremplissage
- 6e9b15c6 : campagne Quality 49608356135, job 152770487775, 809 tests réussis, zéro échec ; les nouveaux tests préremplissage, corrections, sources inconnues et révision sont verts. Laboratoire PostgreSQL DSF 152770487650 SUCCESS ; neuf jobs Quality sur dix réussis. TypeScript échoue uniquement route.ts ligne 74 TS2345 (string | null dans la fermeture proposalsForPage). Correctif : UUID demandé validé puis affecté à une constante string explicite avant toute fermeture ; aucun assouplissement des gardes. Dialog Android de correspondance rendu scrollable et accès nullable de provenance explicite. Nouvelle CI à constater. La preuve unitaire/SQL concerne le SHA précédent, le correctif ne change pas le calcul. Pas de vert intégral anticipé ni de migration.

## 15/12/2026 — DSF : couverture exhaustive du catalogue connu et correspondances comparatives

- Reprise confirmée sur 7d4b29ac : Quality 49608759226 SUCCESS ; Android 49608759298, Alpha 49608759274, Support 49608759291 en cours au relevé. PR #118 brouillon. La correction TypeScript précédente est qualifiée Quality.
- Candidat de cette passe : inventaire dynamique champ par champ des dix modèles commerciaux connus (820 champs, 773 obligatoires), état automatique/provisoire/source indisponible/mapping à valider/saisie manuelle, valeurs réellement retenues ou proposées sur première ouverture, champs obligatoires manquants et relecture par page. Android présente le suivi des rubriques. Catalogue connu relu ne signifie jamais DSF officielle complète.
- Extension explicite d'une règle validée aux colonnes annuelles de la même ligne, avec correspondances N/N-1/N-2 reconnues sans extrapoler les variations ou ratios. Une seule écriture de lot ; confirmation du comptable, mêmes gardes et comptes, mêmes valeurs enregistrées préservées. Le choix est explicite et peut remplacer les règles comparatives ; aucun mapping comptable réel inventé. Les champs numériques sans définition métier demeurent candidats, pas nécessairement des montants.
- Recettes ajoutées : couverture 820/773, partition des états, correction manuelle conservée, non-certification d'une page incomplète, comparatifs de la même ligne et refus variation/décalage incohérent. Résultats CI du nouveau SHA à constater, pas de vert anticipé.
- Réserves : correspondances effectives du plan comptable par officine et sens des rubriques, couverture officielle au-delà des dix contrats, annexes/à-nouveaux, qualification Android et Replay authentifiée, HTTPS et soumission DGI. Aucune migration, aucun appel DGI, aucune fusion ou publication. Ne pas rouvrir DRIVE/caisse dans ce lot.

## 15/12/2026 — DSF : clôture contradictoire des trois blocs résiduels

- Candidat 68ca0be7 : les dix jobs Quality 49609917503 ont terminé SUCCESS, dont Tests/TypeScript/lint 152776073936 et registre DSF PostgreSQL 17 152776074070. Ne pas confondre avec la qualification du nouveau candidat.
- Sources complémentaires DGI consultées : https://www.impots.cm/fr/declarations-statistiques-et-fiscalesdsf ; annexes système normal (72 pages) https://www.impots.cm/sites/default/files/uploads/annexe_dsf_revise_syscohada_systeme_normal.pdf et SMT (25 pages) https://www.impots.cm/sites/default/files/uploads/annexe_dsf_revise_syscohada_systeme_minimal_de_tresorerie.pdf. Couvertures contrôlées visuellement, page de garde et R1 normal contrôlées : états financiers, identification, calendrier, pièces. Ne pas prétendre avoir lu toutes les pages ou déduit le mapping exact. Fichier Excel normal et /help et HTTPS /api/v1/process non accessibles via la consultation effectuée ; pas de preuve TLS ni contrat de soumission. Le portail confirme l'existence des deux régimes et des annexes ; pas d'association implicite d'un régime à une officine.
- DSF-01 : traitement des montants non déductibles du journal (à-nouveaux, annexes, valeurs manuelles et provisoires) par référence documentaire propre à la valeur et à la révision, conservée dans prefill_trace, sans nouvelle table ni écriture du grand livre. Le comptable saisit la référence, pas un faux justificatif ni une règle réutilisable. L'exhaustivité des sources réelles et du catalogue officiel reste non acquise.
- DSF-02 : contrôle des références des valeurs numériques, identité et date manuelles/provisoires avant relecture ; les brouillons restent enregistrables. Manifeste de clôture locale par modèle et révision, avec champs obligatoires et preuves manquantes, calculé depuis les valeurs sauvegardées et non les propositions actuelles ; ajouté au tableau Android et à l'export local. L'export calcule le manifeste sur les mêmes révisions que les pages exportées, sans attester une transaction de validation globale. Une relecture ancienne sans preuve suffisante n'est pas comptée dans le manifeste ; réenregistrer puis relire. Tests contradictoires ajoutés ; CI et Replay authentifié du nouveau SHA à constater.
- DSF-03 : soumission toujours désactivée, aucun endpoint inventé, aucun secret ni appel authentifié. Les blocages officiels sont rendus explicites dans le manifeste. Aucune migration, aucune activation, aucune fusion, aucune publication ni modification d'une donnée réelle. Exclusivement NAXA+, branche PR #118.

## 15/12/2026 — DSF : raccordement des contrôles comptables et recette HTTP locale

- 555713e8 : Quality 49610939753 SUCCESS (10/10 ; 813/813 tests, zéro échec) ; Android natif 49610940364 SUCCESS (6/6) ; Alpha 49610939664 SUCCESS (5/5, invitation livreur comprise) ; Support Replay 49610939545 FAILURE (0/1). Support : BUILD SUCCESSFUL, APK installés, agent prêt, aucun appel créé (SUPPORT_DIAG_NO_CALL), instrumentation non attestée. Code 137 après arrêt de l'agent par le script ; ne pas attribuer ce code à une panne Chromium/OOM. Ajout d'un diagnostic borné sans arguments ou jetons, sans modifier les critères de succès.
- Réutilisation du registre existant compta_controles_cloture (migrations 20261025/20261026) dans le snapshot DSF candidat : sept contrôles de la période de fin d'année clôturée, avec identifiants, statut, preuve/motif, auteur et date ; lecture sous RLS, périmètre officine et période ; aucune écriture comptable. Les attestations ne fournissent pas par elles-mêmes les montants d'ouverture ni les annexes. Le tableau Android indique les contrôles manquants ; les anciens snapshots sans preuve restent non attestés.
- Correction du statut de relecture affiché pour une ancienne révision sans justificatifs. Affichage de la référence à compléter même si une nouvelle proposition est disponible ; action d'édition soumise au droit d'écriture.
- Recette HTTP du vrai handler avec adaptateurs d'authentification et persistance simulés : accès anonyme, inter-officines, délégation refusée/révoquée, préparation, préremplissage, refus de relecture sans preuve, concurrence/révision obsolète, relecture, export non officiel, réédition et refus de soumission. Tests SQL de lecture des contrôles et d'isolation ajoutés au laboratoire jetable. Il s'agit de tests locaux/CI, pas d'une recette Supabase Replay avec identité réelle ; attendre le résultat du nouveau SHA.
- Mandat propriétaire : traiter DSF-01/02 avant contrat DGI. Le contrat DGI et HTTPS restent volontairement non modifiés. Mapping officiel exhaustif et montants annexes/à-nouveaux non déductibles sans preuves métier ; ne pas substituer une attestation à un montant. Aucun déploiement, migration réelle, secret ou transmission. PR #118 brouillon.

## 15/12/2026 — DSF mapping fiscal : inventaire, suggestions SYSCOHADA et verrou de preuve

- Relevé du candidat 7e539f88 : Quality 49644500152 SUCCESS, 815/815 ; PostgreSQL DSF 152900085388 SUCCESS ; Android Alpha 49644500285 SUCCESS ; Support Replay 49644500168 SUCCESS. Android natif 49644500193 : 5/6, échec guestCanEnterPublicUniversesWithoutAccount « Accueil visiteur absent après transition » (hors DSF). Pas de correction de navigation dans ce lot.
- Reconciliation de l'inventaire connu : 92 URL commerciales identifiées (68 normal, 24 dsfstp), 10 contrats exploitables, 82 contrats manquants, 820 champs documentés. Inventaire exact par type affiché Android et exporté avec liste des pages non documentées. Ces URL ne constituent pas une preuve d'exhaustivité officielle.
- 14 lignes d'achats note22, soit 28 colonnes N/N−1, ont une suggestion de codes SYSCOHADA (6011–6014, 6041–6044, 6051–6057 selon la ligne). Source : structure et fonctionnement du compte 60, p.439–441 https://www.msg-innov.online/gallery/ACTE%20UNIFORME%20SYSCOHADA%20REVISE.pdf ; DGI https://www.impots.cm/fr/document/annexe-dsf-revise-syscohada-systeme-normal. Les noms explicites des champs JSON sont rapprochés des codes, mais la page note22 n'a pas été confirmée visuellement dans le PDF consulté : suggestions non certifiées, ni application automatique. Codes exacts seulement, aucun préfixe inféré, préselection si tous disponibles, confirmation et référence du comptable obligatoires. Pas de suggestion pour ratios, totaux, lignes anonymes, achats ambigus ou balances/annexes.
- Correctif de fond : les comptes nominaux peuvent être soldés par écritures de clôture (compte 60, p.440–441). Le snapshot annuel brut ne permet pas de garantir un flux fiscal net ni un solde. Les propositions de mouvements restent provisoires même si l'exercice est fermé, et les anciennes traces automatiques comptables exigent désormais une preuve propre à la valeur avant relecture. Aucun zéro généré à partir d'un compte absent ; un zéro calculé sur des mouvements exige preuve. Les saisies déjà sauvegardées sont conservées.
- Tests : inventaire 92/10/820/82, 28 suggestions exactes, codes absents, exclusions et zéro après clôture ; mise à jour des attentes de statut provisoire. Nouveau candidat à qualifier. Les 820 champs ont un parcours/source de préparation, mais aucun classement générique ne remplace le mapping fiscal effectif. L'absence des 82 contrats, des soldes et annexes attestés, et de recette DSF réelle reste une réserve. Pas de migration, fusion, commercialisation, transmission DGI ni modification de données réelles. Ne pas annoncer une DSF exhaustive ou certifiée.

## DSF — rapprochement visuel du référentiel DGI et contrôle des sources

- Candidat 83d4cf93 : Quality 49651695596 SUCCESS ; autres campagnes non terminales au relevé. 
- Annexe officielle DGI https://www.impots.cm/sites/default/files/uploads/annexe_dsf_revise_syscohada_systeme_normal.pdf vérifiée par captures des pages imprimées 21 (note 8), 31 (note 17), 32 (balance fournisseurs et compte 60), 49 (note 34), 51 (note 16B bis), 59 (note 22). Note 22 : premier sous-total achats marchandises et trois composantes confirmés visuellement. Autres parties incohérentes entre imprimé et contrat JSON (bloc ventes/matières premières, ligne fourniture d’entretien) : ne pas fabriquer une formule ni ajouter un champ API.
- Les 28 suggestions existantes restent candidates. Le moteur limite désormais les nouvelles règles de mouvements aux 28 champs achats explicites ; anciennes règles de mouvements hors périmètre sont ignorées en proposition, sans effacer les valeurs déjà enregistrées. Notes 8/17 : source balance de clôture et échéancier, pas mouvements bruts ; note 34 : milliers de francs ou ratio selon ligne ; note 16B bis : données actuarielles ; aucune association r1/r2 inventée. Guide de source/unité/référence exporté et affiché.
- Contrôle exact du sous-total achats de marchandises pour N et N−1, à partir des trois montants saisis. Calcul BigInt, aucun zéro pour donnée absente, pas d'arrondi implicite. Android propose de reprendre explicitement le total calculé après enregistrement ; relecture et manifeste bloqués si incohérence. Les brouillons et corrections restent libres, preuves requises. Pas de formule pour les autres sous-totaux ni pourcentages tant que divergences et précision ne sont pas résolues.
- Tests ajoutés sur refus des sources de mouvements non adaptées, unités, sous-totaux, absence de valeur et dépassement. Nouveau SHA à qualifier. 82 contrats non disponibles, correspondance des lignes opaques, unités de transport et annexes réelles restent non qualifiées. Pas d'appel DGI, migration, fusion ou déploiement commercial.

## DSF — rapprochement opérationnel des balances auxiliaires et des échéances

- Candidat b418b386 : Quality 49653070908 SUCCESS, Android natif 49653070783 SUCCESS, Support Replay 49653070860 SUCCESS. Alpha 49653070773 FAILURE : account-recovery 152930880539 puis agrégateur 152936332829 ; hors DSF, cause précise à auditer séparément.
- Sources vérifiées : annexe système normal DGI (PDF pages 26, 36, 37 et 53), guide DGI de transmission du 04/03/2026 (PDF page 12). Note 17 : cinq catégories de dettes fournisseurs détaillées ; note 8 : huit catégories distinctes d'autres créances retenues. Les deux premières lignes personnel/organismes sociaux ont des cellules imprimées fusionnées, ne pas déduire r13 ou la séquence. Les totaux, fournisseurs débiteurs, dépréciations et variations sont exclus du nouvel import. Les codes JSON anonymes doivent être associés explicitement par le comptable au libellé imprimé, preuve de lecture du portail. Aucun numéro de ligne déduit de l'ordre.
- Nouveau moteur et action import_balance : réutilise le snapshot comptable scoped existant, exige exercice couvert et clôturé, aucun événement en attente, codes de compte présents ; importe soldes d'ouverture et de clôture débit/crédit attestés et échéancier auxiliaire ; vérifie ouverture nette + mouvements réels = clôture nette compte par compte, agrège le côté débiteur ou créditeur documenté sans compenser les soldes bruts ; rapproche N-1 avec l'ouverture ou motif de réconciliation ; exige les trois échéances qui totalisent la clôture. Remplit cinq colonnes par ligne (N, N-1, trois échéances), sans produire le pourcentage. Refus des valeurs différentes déjà sauvegardées, des doublons de catégorie/compte dans la page, de l'inter-officine et des révisions périmées. Preuves et données de rapprochement dans la trace immuable ; conservation si valeur et référence inchangées. Aucun journal ni solde réel modifié.
- Android : dialogue natif de rapprochement avec sélection explicite de la ligne et de la rubrique, comptes/solde, preuve, échéances et confirmation. Le serveur accepte jusqu'à 13 lignes en lot (selon options admissibles), l'interface traite une ligne par opération. Les sources auxiliaires documentées doivent être fournies par le comptable ; pas de preuve de registre auxiliaire exhaustif ni de correspondance officielle préconfigurée. Le rapprochement arithmétique du net ne prouve pas en soi les soldes bruts déclarés.
- Liens DGI Excel 2021 Normal et SMT retrouvés, consultation web et téléchargement local impossibles (DNS container). Documentation API note82/2020 inaccessible publiquement. Guide DGI 2026 confirme le téléchargement du modèle Excel depuis le portail authentifié, non récupéré. Aucun nouveau contrat sur les 82 manquants. Recettes synthétiques ajoutées ; résultat nouveau candidat à constater. Aucun contrat DGI activé, aucune migration/déclaration réelle ni déploiement.

### Consolidation du même lot
- Six champs candidats supplémentaires note 22 (N/N−1) : emballages 608 ; frais sur achats 6015/6045/6085 ; remises/rabais/ristournes 6019/6029/6049/6059/6089. Codes présents dans le tableau imprimé C1/NOTE 17, détail compte 60 (PDF DGI p.37 / imprimée 32), libellés présents note 22 (PDF p.64 / imprimée 59). Total 34 candidats sur 17 lignes, pas 34 mappings officiels. Mesure net crédit proposée pour les RRR, unité/signe fiscal à confirmer par le comptable ; aucune application automatique. 
- Import balance : confirmation supplémentaire indispensable de non-inclusion des à-nouveaux dans les mouvements annuels ; si déjà inclus ou indéterminés, rapprochement refusé, conserver parcours documentaire. Préservation de la preuve structurée par groupe complet de cinq valeurs seulement : toute modification d'une valeur ou de sa référence retire l'attestation de rapprochement structurée du groupe dans la nouvelle révision (historique inchangé). Tests contradictoires correspondants.
- Commit intermédiaire 478ce3df créé sur la PR #118, puis ce lot de consolidation. Campagnes du dernier SHA à constater. Aucune certification d'exhaustivité ni migration/production.

## 15/12/2026 — Parcours complémentaire DSF Excel hors application

Décision propriétaire : conserver le préremplissage comptable et ajouter le téléchargement du modèle DGI, saisie Excel externe, réimportation, relecture et transmission. Deux fichiers reçus, contrôlés en lecture seule, sans modification : Normal 09/03/2021 (2 464 348 octets, 74 feuilles toutes protégées, 1 448 cellules formule XML, 20 erreurs #DIV/0! mises en cache à l'état vierge) ; SMT (160 960 octets, 28 feuilles toutes protégées, 272 cellules formule, aucune erreur mise en cache). Aucun VBA, lien externe de package ou objet embarqué détecté dans les originaux. SHA-256 et noms exacts des feuilles inscrits dans src/lib/dsf/workbook.ts. Les fichiers binaires ne sont pas transportables via le connecteur texte actuel : installation unique depuis Android par sélection de l'original reçu, vérification SHA-256 et taille côté serveur, stockage privé, puis téléchargement sans réécriture. Ne pas annoncer les modèles déjà installés. Version 2021 à rapprocher du modèle actuellement accepté par la DGI pour l'exercice ; SMT n'est pas assimilé silencieusement à dsfstp.

Nouveau panneau Compose, API dédiée /api/v1/fiscal/dsf/workbooks et SQL de qualification isolé (bucket privé, interdiction directe restrictive anon/authenticated, métadonnées et relecture append-only, identité/officine/permissions recontrôlées, chemins imposés et fichiers immuables, contrôle SHA au téléchargement). Import limité 6 MiB, contrôle borné du répertoire ZIP avant SheetJS existant, refus archives chiffrées, liens externes de package, macros et objets embarqués, structure exacte des feuilles, refus modèle vierge identique, nombre de formules et erreurs mises en cache signalés. Pas de recalcul, vérification de chaque formule protégée ni preuve d'absence de contenu malveillant ; relecture humaine explicite de l'identité, de l'exercice, des annexes et de la version fiscale. Pas de mapping Excel/JSON automatique. Une nouvelle correction est un nouvel import, sans écrasement de l'historique. Tests synthétiques ajoutés, qualification hébergée du nouveau SHA à constater ; SQL non appliqué. Le bouton ouvre le site DGI officiel pour dépôt manuel. Le contrat technique de soumission automatisée est toujours verrouillé, aucune déclaration réelle ni acquittement ni commercialisation. Source procédure DGI : https://impots.cm/sites/default/files/documents/GUIDE%20UTILISATEUR%20DSF%202025%20DU%2003-03-2025.pdf (guide 2025, dépôt Excel prévu). 

### Consolidation sécurité Excel
- Ajout d'une décompression préalable bornée par taille déclarée de chaque entrée avant analyse SheetJS, contrôle de taille réelle, refus DTD/entités XML et relations externes. Renforcement des contraintes SQL (preuve de structure, états non officiels obligatoires, chemin lié à officine/ID/type), stockage immuable ; une insertion incertaine peut laisser un objet privé orphelin à rapprocher, jamais supprimé automatiquement si le commit est ambigu. Ajout d'une recette PostgreSQL jetable avec politique Storage permissive simulée puis restriction, refus inter-officine et contrôle immutabilité. Tests non encore exécutés sur le dernier SHA. Pas de certification de sécurité exhaustive ni de migration réelle.

## Bulk DSF Excel et Annexes 360 — reprise
Quality 49658147139 et Support 49658147084 échouent sur le même test 310 : la trace courante conservait une preuve structurée périmée malgré le contrôle du groupe. Correction : retirer toutes les preuves héritées avant de réattester uniquement les cinq valeurs et références inchangées. Nouvelle qualification requise.
Périmètre propriétaire : gestionnaire commun des annexes Normal/SMT, automatique par défaut via sources qualifiées, saisie interne et import externe, justificatifs, applicabilité documentée, rapprochement bilan/résultat, révision et relecture, déclaration des soldes et soumission. Aucun zéro implicite, aucun écrasement des corrections. Installation des binaires, migration, acceptation DGI de la version, intégrité exhaustive des formules et contrat de transmission restent à qualifier. Ce cadrage ne constitue pas une implémentation des annexes.

## 16/12/2026 — NAXA+ Android · DSF Excel et relecture des annexes

PR #118, code dbfc6c6b puis 0dbaa45ac110ed688d94f7f9edd43c0ee70caa5c. Sur abf05fb6 le test 310 passait déjà. TS2339 sur la confirmation du courriel bloquait trois campagnes. La route classeurs capture maintenant la confirmation après authentification et recontrôle les droits de l’officine. La première recette SQL a détecté un délimiteur de fonction invalide, corrigé dans 0dbaa45a.

- Après installation de l’original vérifié, comparaison automatique à l’import par feuille et adresse (formules SheetJS f/F, changements hors formules, erreurs mises en cache). Android indique les 30 premières erreurs. Le compte de cellules modifiées inclut les suppressions et changements de libellés et ne mesure pas le remplissage fiscal.
- Relecture locale du classeur importé. Inventaire technique de 61 feuilles Normal et 17 SMT, hors séparateurs, sans présumer leur obligation fiscale. Choix manuel applicable ou non applicable avec référence ou motif. Brouillon explicite par import, révisions immuables, refus des conflits, dernière révision consultable, contrôle du fichier et des décisions avant verrouillage. Après verrouillage une correction passe par un nouvel import. Aucun montant ni justificatif binaire ajouté au classeur.
- Contrôle local des deux originaux du 09/03/2021. Empreintes, archives, noms et ordre conformes. Normal 74 feuilles, 1 448 formules XML, 20 divisions par zéro en cache (NOTE 12 et C1-NOTE 17). SMT 28 feuilles, 272 formules XML et aucune erreur en cache. Vérification des refus de doublon, omission et référence vide sur les 78 feuilles.
- GitHub Actions sur 0dbaa45a : Quality 49722559534, 10 jobs réussis dont PostgreSQL 17 isolé 153169489399 et 827 tests réussis, zéro échec (315 et 316 pour les annexes et formules). Android 49722559530, six jobs réussis dont Compose et APK debug 153169494556. Alpha 49722559605 réussie. Ces contrôles ne sont pas un scénario bout en bout de la DSF sur appareil.
- Reste DSF : qualification hébergée et migration du registre, installation des originaux, validation de la version pour l’exercice, saisie interne complète et préremplissage des montants par sources qualifiées, rapprochement automatisé bilan/résultat et soldes, justification documentaire complète, recalcul et intégrité des formules au-delà de la représentation SheetJS. Contrat DGI et transmission verrouillés. Aucun déploiement, aucune écriture fiscale réelle.
- Support Replay 49722559532 sur 0dbaa45a réussi, job 153172242717. Appel natif, partage, arrêt explicite et raccrochage attestés. Le scénario sur dbfc6c6b avait échoué avant appel, cause non isolée. Aucun assouplissement du test.


## 16 décembre 2026 · Exécution des quatre bulks sur NAXA+ Android

**Mandat.** Le propriétaire autorise expressément le déverrouillage de la télétransmission DSF au moment opportun. Pas de nouvelle demande d’autorisation pour le déverrouillage technique après qualification. Ce mandat ne soumet aucune déclaration. Préserver la validation explicite du comptable habilité pour chaque dossier et chaque exercice. Ne pas confondre ce dépôt DSF avec l’émission de factures agréées.

**Code et environnements.** PR #118, commits `c34c1fd2` puis `5ae0d4d484876cf9b12dc8fd553a655eae309c39`. La production demeure inchangée.

- **A · Droits et stockage.** Installation additive sur naxa-ci-replay-2 uniquement, migration `20261216053819`, à partir des quatre scripts DSF de supabase/qualification (registry, accounting_snapshot, prefill, workbooks). Contrôle sur serveur des sept tables en RLS, aucune permission CRUD directe aux rôles anon et authenticated, cinq tables historiques sans mise à jour ni suppression par service_role, déclencheur des annexes actif, bucket privé avec politique restrictive. Lecture comptable sans officine refusée. La migration Replay est déjà appliquée, ne pas rejouer les créations. Sauvegarde Drive interprofils, autorisation Google et restauration institutionnelle de bout en bout restent à qualifier.
- **B · Rappels.** Dates saisies localement par version de pièce, officine, compte et rôle, avec confirmation et retrait. WorkManager, contrôle toutes les 12 heures sous connexion, vérification de la session et du document avant notification générique. Fuseau Africa/Douala, seuils 30, 15, 7, 3 jours et échéance, rattrapage au seuil courant. Pas de garantie à heure fixe, pas de validation d’authenticité ni de preuve de réception réelle. Le parcours ne remplace pas Firebase.
- **C · États financiers et annexes.** Deux modèles du 09/03/2021 intégrés à l’APK, vérification SHA-256 côté Android et serveur. Enregistrement local des vierges sans disponibilité de l’API DSF, installation du vierge côté serveur au premier import autorisé si nécessaire. Le coffre Replay était vide au contrôle initial. Pour Normal, 95 références directes identifiées, dont 47 au bilan, 47 au résultat et une en CF1. Aucun lien de ce type pour SMT. Sur les deux modèles, comparaison actif/passif et résultat du bilan/compte de résultat pour N et N−1. Montants entiers mis en cache uniquement. Valeurs manquantes à vérifier manuellement, aucune assimilation à zéro. Paire facultative de montants annexe et comptabilité en FCFA par feuille, écart recalculé côté serveur. Un écart chiffré empêche la validation, le brouillon demeure modifiable. Le fichier Excel original reste intact. La comparaison ne recalcule pas les formules et ne certifie pas la véracité des montants. Restent le préremplissage métier exhaustif, les soldes documentés, les autres rapprochements, J’IA multi-profils et la qualification métier réelle.
- **D · Parcours.** Séparation dossier et déclaration, indicateur des pièces administrativement validées, échéances, prérequis de transmission, écarts et adresses des cellules. Le prompt maître et les neuf vidéos restent les références en vigueur. La parité visuelle intégrale et la recette de bout en bout sur un dossier synthétique restent ouvertes. Sur c34c1fd2, Alpha 49728559818 a échoué sur l’accès visiteur et le texte CGU. Défilement ciblé et attente du formulaire sur 5ae0d4d4, sans supprimer d’assertion. La cause du premier échec n’est pas établie.

### Contrôles externes et limites

- [IAM 49403733985](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49403733985), nouvelle exécution 153189048578 du scénario isolé. Rejeu refusé mais session descendante encore acceptée avant nettoyage. Déconnexion globale et nettoyage du compte synthétique réussis. Accès administrateur Replay requis pour vérifier la configuration. Aucun paramètre de sécurité modifié.
- [Signature et FCM 49405912316](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49405912316), contrôles indépendants relancés sans diffusion. Laboratoire synthétique vert. 153189051930 signale quatre variables de version et certificat et quatre paramètres privés de signature indisponibles. 153189052378 signale la liaison du compte de service Firebase manquante dans ce workflow. Voir [la procédure de distribution](runbooks/NAXA_ANDROID_DIRECT_RELEASE.md). La fonction de déduplication téléphonique existe sur Replay et manque en production.
- [Guide DGI 2025](https://impots.cm/sites/default/files/documents/GUIDE%20UTILISATEUR%20DSF%202025%20DU%2003-03-2025.pdf) et export documentaire fourni réexaminés. Le guide distingue huit opérations. L’export de 630 pages ne fournit pas le contrat de la soumission définitive. La racine HTTPS de l’API a répondu 401 sans jeton lors de la lecture publique, ce qui ne prouve ni la compatibilité Workers, ni le dépôt authentifié. Exiger méthode, URL, corps, statuts, accusé et réconciliation après réponse incertaine. Confirmer les modèles acceptés pour l’exercice et les règles d’accès, puis qualifier sans dépôt réel avant activation. Aucun identifiant DGI transmis, aucune déclaration créée, modifiée ou soumise à la DGI.

### Qualification du commit 5ae0d4d4

| Campagne | Résultat et preuves |
|---|---|
| [Qualité 49729539005](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49729539005) | 10/10. Registre Excel SQL isolé confirmé au job 153192096381. |
| [Android 49729538921](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49729538921) | 6/6 après reprises ciblées. 831 tests de contrats, vérification des deux binaires, cas montant vide, zéro, formule modifiée, totaux et écarts manuels. Compilation et tests de l’application principale réussis. Le module compagnon avait échoué au téléchargement Maven et le scénario visiteur après transition. Les deux ont réussi à la relance sans changement des assertions, dont 13 tests terminés sur émulateur Android 15 au job 153195666631. Surveiller la stabilité de la transition. |
| [Alpha 49729539111](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49729539111) | 5/5. Marqueurs de réussite explicites des invitations (153192096346) et de la récupération de compte (153192096787). |
| [Support Replay 49729538976](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49729538976) | 1/1. Job 153203579774 réussi. |

**Bilan des suites courantes 22/22. Clôture globale encore refusée.** Les résultats CI ne prouvent pas un dépôt DGI, l’installation de modèles sur le serveur, une restauration Google complète, une notification effectivement reçue ni l’aptitude à la distribution commerciale.

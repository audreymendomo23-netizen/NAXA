# DSF — contrôle de l'extraction automatisée V2 (15/12/2026)
Source : DSF_DGI_documentation.json, 1 504 372 octets, SHA-256 9e9fcdd4c10c8ae11de67dec9bdaaedc78f1f257524885df24964552593048c8. Date export : 2026-12-15T16:51:57.067Z. Lecture et analyse locale du fichier réellement reçu. Source brute non copiée dans GitHub lors de cette passe ; récupérer depuis le fichier transmis si nécessaire. Pack local dérivé DSF_DGI_modeles_extraits.json (59 corps et listes obligatoires, 361 673 octets) généré, non versé au dépôt. Aucun identifiant réel à stocker, aucun appel à l'API fiscale.

## Résultats contrôlés

631 liens traités, 630 URL distinctes récupérées, 1 échec (https://govin.dgi.cm/apidoc/dsfPetrolier/avis_imposition/2023), 0 en attente. Les six opérations générales confirment les routes déjà conservées. Sur 624 pages de formulaire, 565 contiennent le même gabarit de 1794 caractères avec current stage is _decl_, exemple /process/2019/_decl_/_page_, sans corps ni Mandatory Fields. Ce sont des chargements incomplets, pas 565 contrats valides. Les 59 autres contiennent un corps JSON et une liste Mandatory Fields analysables, avec code de page correspondant à l'URL (59/59). 5327 chemins obligatoires dans ces listes (somme par page, sans prétendre qu'ils sont tous propres à une officine). Les années des URL de documentation ne sont pas automatiquement les exercices supportés par le serveur. Aucun contrat de soumission détecté.

| Famille / année URL | Pages | Corps + Mandatory Fields |
|---|---:|---:|
| dsf / 2020 | 68 | 8 |
| dsfstp / 2022 | 24 | 2 |
| obnlpda / 2025 | 49 | 2 |
| dsfobnlaop / 2025 | 64 | 3 |
| dsfBanque / 2020 | 52 | 5 |
| dsfBanque / 2022 | 52 | 5 |
| dsfBanque / 2023 | 52 | 6 |
| dsfAssurance / 2020 | 58 | 10 |
| dsfAssurance / 2022 | 58 | 5 |
| dsfPetrolier / 2022 | 74 | 6 |
| dsfPetrolier / 2023 | 73 | 7 |
| _ops_ | 6 | sans objet |
| Total | 630 | 59 |

## Priorité officine : 92 liens identifiés, 10 contrats réellement complets
Codes exacts (ne pas normaliser la casse), nombre de chemins obligatoires :
- dsf/2020 : note2 (1), note3F (72), note82 (79), note17 (62), c1note25 (176), note34 (147), note16BBis (22), note22 (70).
- dsfstp/2022 : note3 (66), t9 (78). Le libellé/régime exact de dsfstp reste à vérifier dans le menu.

Inventaire des 68 codes d'URL dsf/2020 : etatsFinanciers, fiche-r1, fiche-r2, fiche-r3, grilledanalyse, section2modelbilanpasage, section2modelresultat, section2modeltresori, note1, note2, note3a, note3b, note3c, col1note3c2, note3d2, note3e2, note3F, note42, note52, note62, note72, note82, note92, note10, note11, note12, note13, note14, note15a, note15b, note16a, note17, c1note17, note19, note20, note23, note24, note25, c1note25, c2note25, Note26, note28, c1Note28, c2note28, note29Charges, note30, note31, note32, note33, note34, note16B, note16BBis, note16C, note18, note27A, c1Note27A, note27B, note35, note21, note22, cf1, cf1bis, cf1ter, cf1Quater, cf2, cf2bis_bis, cf2Ter, avis_imposition.

Inventaire des 24 codes dsfstp/2022 : etatsFinanciers, fiche-r1, fiche-r2, ficher3, grilledanalyse, modbilan, note1, note2, note3, note4, note5, note6, t1immobilisation, t1bisamortissement, t1ter, t2immobilisations, T3immobilisation, t4extrait, t5, t6, t7, t8, t9, avis_imposition.

## Correction de la collecte
Cause probable : V2 acceptait le gabarit avant le chargement asynchrone du corps spécifique. V3 préparé en bookmarklet Android, syntaxe vérifiée avec node --check, non testé sur le portail. Restriction aux URL documentaires même origine /apidoc/_ops_/ et /apidoc/dsf/ ou /apidoc/dsfstp/. Pour chaque formulaire, attendre le code de page exact, BODY (PUT, PATCH), MANDATORY FIELDS et JSON valides ; après délai de 30 s, enregistrer échec plutôt qu'un gabarit ; pause après 3 échecs consécutifs, export partiel. Ne pas appeler tasserver ni collecter les données du compte. Priorité aux 92 liens officine et opérations générales, pas aux 538 autres pages. Le menu de soumission peut n'avoir aucun href exploitable ; si absent du résultat, capture manuelle du menu. HTTPS API toujours non vérifié. Intégration en laboratoire non bloquée ; aucun déploiement ni déclaration réelle.

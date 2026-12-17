# NAXA+ Android · Plan de clôture A à D

Décision du 16 décembre 2026. Les quatre bulks avancent en parallèle. La fiscalité fait partie de chacun. My NAXA reste reporté. Le périmètre de développement est limité à NAXA+ Android et aux services nécessaires à ses parcours.

[Continuité générale](CONTINUITE_IA_NAXA.md) · [Dossier DSF](DSF_DGI_CONTINUITE.md) · [Qualification visuelle](android-design/README.md)

## Répartition des responsabilités

| Bulk | Chantier existant | Travaux fiscaux intégrés | Preuve de clôture attendue |
|---|---|---|---|
| **A · Accès et sauvegardes** | IAM, activation professionnelle, sauvegarde et restauration Drive | FISCAL-01, 05 et 10. Identité de l’officine, NIU, pièces justificatives, droits du promoteur et du comptable, versions des brouillons, archives privées des classeurs et annexes. | Vérifier les droits à chaque opération. Refuser l’accès entre officines, rejouer les conflits de versions et restaurer une copie contrôlée avec vérification des empreintes et de l’historique. |
| **B · Notifications et distribution** | Firebase FCM, tâches Cloudflare, signature et mise à jour directe de l’APK | FISCAL-12 et alertes de FISCAL-01. Rappels à J−30, J−15, J−7, J−3 et à expiration, suivi des traitements, reprise des brouillons après coupure. | Tester les destinataires autorisés, l’absence de données sensibles dans les notifications, les relances sans doublon et la reprise après interruption ou mise à jour signée. |
| **C · Comptabilité et J’IA** | Pointage, rapports, copilotes métier, prévisions et alertes | FISCAL-02, 03, 07, 08, 09, 11 et 15. Classification datée, TVA et exonérations, avoirs préparatoires, achats, SYSCOHADA, rapports et noyau réutilisable dans NAXA+. OCR des pièces, DSF-01/02, soldes, rapprochements et calcul des annexes Normal et SMT. | Vérifier les sources, les règles, les arrondis et les totaux sur dossiers de référence. Présenter les écarts bilan/résultat et les soldes non justifiés au comptable. Préserver les corrections manuelles et laisser les valeurs inconnues vides. |
| **D · Expérience Android et production** | Refonte intégrale, parité des parcours, rapprochement Replay/Production | FISCAL-06 pour les aperçus, FISCAL-14 pour la qualification interne. Dossier fiscal, saisie guidée des montants, import/export Excel, affichage des écarts, relecture et validation locale. Qualification des modèles, du stockage privé et des migrations avant mise en production. | Prouver le parcours de bout en bout sur Android pour chaque régime et chaque rôle habilité. Comparer les rendus et mouvements au prompt maître. Vérifier l’absence de clic fiscal supplémentaire dans Ticket Express en situation normale. |

## Parcours commun à valider

1. **A** détermine l’officine active et les droits. **C** propose par défaut les données comptables justifiées pour l’exercice choisi.
2. **D** propose une saisie interne modifiable ou un import Excel indépendant. Le comptable peut corriger les propositions, documenter les dispenses et rattacher les justificatifs. **A** conserve les révisions.
3. **C** rapproche les annexes, soldes, bilan et résultat. **D** indique les cellules et les écarts à examiner. **B** assure la reprise et les rappels autorisés.
4. La validation humaine fige la relecture locale. **A** permet de restaurer le dossier. Vérifier le résultat après restauration et après changement de compte.

Au 16 décembre, le contrôle des classeurs et la relecture de 61 feuilles Normal et 17 SMT sont construits sur la branche de qualification. Les 78 feuilles ne sont pas toutes présumées obligatoires. La relecture ne démontre ni la saisie complète des montants, ni le rapprochement automatique, ni le recalcul Excel. Les preuves initiales figurent dans la continuité au commit `0dbaa45a`.

### Limites conservées

La préparation de la DSF reste distincte de l’émission de factures agréées. FISCAL-04, l’émission officielle liée à FISCAL-05/06/07, l’archivage des originaux fiscaux non produits, FISCAL-13 et l’homologation de FISCAL-14 restent hors du périmètre de livraison convenu le 15 décembre. Le 16 décembre, le propriétaire a autorisé le déverrouillage technique de DSF-03 dès qualification du contrat, des droits, des modèles et de la gestion des accusés. Cette autorisation ne dispense pas le comptable habilité de valider explicitement chaque déclaration. Aucun numéro officiel ou accusé DGI ne peut être simulé. L’acceptation des modèles de 2021 pour l’exercice choisi reste à confirmer. La qualification sur Replay inclut la migration additive DSF du 16 décembre. Aucun déploiement ni aucune migration de production dans cette passe.

## Référence UI/UX en vigueur pour les quatre bulks

Le **prompt maître de refonte immersive NAXA+ Android** validé les 13 et 14 décembre reste la référence prioritaire, y compris pour les nouveaux écrans fiscaux. Le propriétaire a fourni le texte intégral des 22 sections le 17 décembre. Les [règles, résultats et écarts de la revue](android-design/CLOTURE_UI_UX.md) s’appliquent au présent plan. Le texte original prévaut sur cette synthèse, les vidéos et les écrans actuels.

- Préserver les fonctions, contrats et données. Reconcevoir les parcours par rôle, écran, sous-vue et état. Inclure chargement, absence de données, accès refusé, erreur, reprise hors connexion, succès et retour.
- Kotlin et Jetpack Compose natifs, Material 3, Navigation 3, quatre destinations principales, Edge-to-Edge, Predictive Back, transitions partagées, retours haptiques, thèmes clair et sombre.
- Manrope, photographies HD contextualisées au Cameroun, compositions immersives et Bento adaptées aux contenus. Éviter les empilements de cartes, tableaux génériques et longs formulaires. Pour les contrôles comptables, conserver les montants et leur provenance lisibles.
- En thème clair, proportions de référence de 70 % de blanc `#FFFFFF`, 18 % de vert `#159447`, 7 % de jaune canari `#FFDF00` et 5 % de couleurs secondaires. Menthe `#E2F5E9`, bleu `#2878C8`, turquoise `#159C9A`, ambre `#E99A24`, corail `#D94C55` et ardoise `#64748B`.
- Qualifier les parcours existants et les nouveaux parcours fiscaux avec des captures et vidéos, en clair et sombre, par profil et taille d’écran. Documenter les écarts, les corrections et la contre-vérification. Les 169 routes historiques servent de base d’inventaire.

### Vidéos de référence

[Dossier VIDEOS](https://github.com/audreymendomo23-netizen/FAMILLE-NAXA/tree/main/VIDEOS) · [Version inventoriée](https://github.com/audreymendomo23-netizen/FAMILLE-NAXA/tree/0f908751c455d26c9a528f79bd0ebcb86e7d0d6b/VIDEOS)

Les neuf MP4 sont référencés à leur version GitHub. Affectations proposées à partir des titres et des décisions déjà documentées. Visionner chaque séquence avant adaptation et relever les gestes, états et transitions pertinents. Conserver les règles métier et l’identité NAXA+.

| Vidéo | Application envisagée |
|---|---|
| [Code de vérification](https://github.com/audreymendomo23-netizen/FAMILLE-NAXA/blob/0f908751c455d26c9a528f79bd0ebcb86e7d0d6b/VIDEOS/Code___Chill___4_boxes._One_ring._Zero_dependencies._%F0%9F%8C%80__Type_the_last_digit_and_the_row_curls_onto_an_orbit%2C_spins_a_turn_and_a_quarter%2C_and_screws_d%28720p%29.mp4) | Saisie et validation du dernier chiffre, erreur et nouvelle tentative |
| [Connexion animée](https://github.com/audreymendomo23-netizen/FAMILLE-NAXA/blob/0f908751c455d26c9a528f79bd0ebcb86e7d0d6b/VIDEOS/Code___Chill___Liquid_login_form_animation_%F0%9F%92%A7__%F0%9F%9B%92_codeandchill.store_components_orbis__%23loginform_%23uianimation_%23microinteractions_%23frontend_%23webdesign%28720p%29.mp4) | Connexion, focus et restitution des erreurs |
| [Suppression](https://github.com/audreymendomo23-netizen/FAMILLE-NAXA/blob/0f908751c455d26c9a528f79bd0ebcb86e7d0d6b/VIDEOS/Code___Chill___This_delete_button_eats_its_own_label._%F0%9F%97%91%EF%B8%8F__Every_letter_falls_in%2C_the_bin_fills%2C_one_ring_seals_it._Done.__%23microinteractions_%23cssanim%28720p%29.mp4) | Retrait autorisé avec confirmation, sans suppression de l’historique fiscal |
| [Transition clair/sombre](https://github.com/audreymendomo23-netizen/FAMILLE-NAXA/blob/0f908751c455d26c9a528f79bd0ebcb86e7d0d6b/VIDEOS/DailyFlutterUI___The_Dark_Mode_Transformation_Is_INSANE_%F0%9F%A4%AF_%23flutterdeveloper_%23flutter_%23programming_%23coding___Instagram%28720p%29.mp4) | Transition de thème et lisibilité des montants |
| [Suivi en direct](https://github.com/audreymendomo23-netizen/FAMILLE-NAXA/blob/0f908751c455d26c9a528f79bd0ebcb86e7d0d6b/VIDEOS/DailyFlutterUI___This_Live_Tracking_UI_is_TOO_SMOOTH_%F0%9F%A4%AF_%23flutterdeveloper_%23flutter_%23programming_%23coding___Instagram%28720p%29.mp4) | Livraison et progression d’une commande |
| [Ticket Express](https://github.com/audreymendomo23-netizen/FAMILLE-NAXA/blob/0f908751c455d26c9a528f79bd0ebcb86e7d0d6b/VIDEOS/Flutter____App____UI_Design___Flutter_Billing_App__Barcode_Scan___Print_Receipt___I_built_an_Offline-First_POS___Billing_App_using_Flutter_for_small__%28720p%29.mp4) | Scan continu, panier, paiement et reçu. Conserver la référence vidéo déjà retenue pour la caisse. |
| [Fiche produit immersive](https://github.com/audreymendomo23-netizen/FAMILLE-NAXA/blob/0f908751c455d26c9a528f79bd0ebcb86e7d0d6b/VIDEOS/Kree8_Studios___%F0%9F%8C%9FDesigning_an_Immersive_Beauty_Cream_Mobile_Landing_Page_%F0%9F%8C%9F__WE_ARE_NOW_AVAILABLE_FOR_WORK__%F0%9F%93%A7_Hit_the_DM_or_mail_us_at_contact%40sprrr%28720p%29.mp4) | Catalogue et détail produit |
| [Parcours médical](https://github.com/audreymendomo23-netizen/FAMILLE-NAXA/blob/0f908751c455d26c9a528f79bd0ebcb86e7d0d6b/VIDEOS/Sabir_Developer___Doctor_App_In_Flutter_%F0%9F%91%A8%E2%80%8D%E2%9A%95%EF%B8%8F___Instagram%28720p%29.mp4) | Profils et services de santé |
| [Réservation](https://github.com/audreymendomo23-netizen/FAMILLE-NAXA/blob/0f908751c455d26c9a528f79bd0ebcb86e7d0d6b/VIDEOS/Zee_Palm_Labs___Comment_%E2%80%9CCODE%E2%80%9D_for_Code_%F0%9F%91%87__This_Booking_App_UI_is_TOO_SMOOTH_%F0%9F%8F%9D%EF%B8%8F%E2%9C%A8__%23flutterdeveloper_%23flutter_%23programming_%23coding___Instagram%28720p%29.mp4) | Rendez-vous, créneaux et confirmation |

Pour chaque comparaison, consigner la vidéo et le minutage, la route Android, le profil, le rendu obtenu, les écarts et le commit contrôlé. L’inventaire des vidéos ne vaut pas validation visuelle.

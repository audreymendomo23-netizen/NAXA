# NAXA+ — Audit de retrait / découplage du socle DRIVE
Date : 15 décembre 2026. Mandat propriétaire : si les dix réserves rouges ne peuvent être ramenées au jaune lors de la passe, auditer la suppression afin de poursuivre NAXA+ sans DRIVE. Audit en lecture seule des fonctionnalités et écritures documentaires uniquement ; aucune suppression ni activation.

## Décision
Retrait fonctionnel réversible du périmètre de livraison recommandé, plutôt que destruction du code, des clés ou des sauvegardes. Ne pas fusionner la PR 118 en bloc : elle mêle fiscalité et DRIVE. Maintenir le stockage métier, les sauvegardes centrales de l'infrastructure et les obligations de conservation des documents. DRIVE est optionnel, il n'est pas le stockage primaire.

## Preuves et limites
- Code 0cd755e831f2a4b69cd5ba07aa8038d21eb2ec27 : 49429362125 qualité 9/9 SUCCESS, laboratoire DRIVE 152150294444 SUCCESS, TS/lint 152150294292 SUCCESS. 49429362196 Android 2/3 : build/companion SUCCESS ; instrumentation 152150183401 FAILURE (16 tests, 2 skipped, 5 failed). Quatre échecs NativePatientBulk02TransportTest : configuration loopback 10.0.2.2:8765 attendue mais environnement Replay Supabase utilisé ; NativePatientReplayAuthTest : fichier bulk02-replay-session.json absent. Le job exécute connectedDebugAndroidTest sans sélection de classe. Aucun échec OAuth démontré. Retirer DRIVE ne corrige pas ce mélange de fixtures ; il faut isoler les suites et vérifier leurs preuves distinctes.
- Coffre privé Replay existant et preuve 49423984448 ; aucune migration de restauration réelle appliquée. Ne pas détruire la destination ni invalider l'accès des propriétaires aux anciennes archives.
- Ce relevé ciblé n'est pas un inventaire exhaustif de tout le dépôt : le connecteur ne fournit pas ici une arborescence complète ; vérifier les références restantes par git grep sur checkout avant exécution.

## Cartographie vérifiée et plan de retrait
| Composant | Constat / action candidate |
|---|---|
| MainActivity.kt | BackupRoute, onOpenBackup, WorkspaceAction et boutons (lignes 142,442,507,518–520,596,753,920 au relevé). Retirer les entrées de création/planification, garder une issue de récupération contrôlée si anciennes archives existent. |
| NativeStaffSupport.kt | backupOwner et NaxaPersonalBackupScreen (118,211–218,322–323). Découpler Support sans toucher à son IAM. |
| NaxaBackupPanel.kt | Sauvegarde personnelle, OAuth, historique, export reçu/ordonnance, restauration nom/adresse, planification. Geler nouveaux transferts ; préserver consultation/récupération autorisée et fonctionnement des reçus/ordonnances source. |
| NaxaInstitutionBackupScreen.kt | Établissements, catalogue, historique et restauration. Geler backup/restore_apply, maintenir historique/preview en lecture seule sous droits réels si nécessaire. |
| NaxaDrivePeriodicWorker.kt | WorkManager unique par propriétaire, configuration chiffrée, file d'attente. Arrêter uniquement les tâches DRIVE et empêcher le redémarrage après mise à jour ; conserver les archives locales en attente jusqu'à décision de récupération. Aucun cancelAllWork global. |
| SecureTokenStore.kt | Nettoyage des clés pref.naxa.drive.schedule. Ne pas supprimer le coffre partagé, les tokens IAM ni les clés de déchiffrement d'archives. |
| NativeOperations.kt | Helpers backupOriginalPrescription, backupPaidReceipt, backupPersonalIndex, backupAddressForRestore/restoreBackupAddress. Conserver sources et mutations métier autorisées ; supprimer les appelants DRIVE uniquement après inventaire et contrôle des autres usages. |
| /api/v1/backup/institutional | Feature gate NAXA_INSTITUTIONAL_DRIVE_ENABLED existant. Désactiver les mutations de manière contrôlée, ne pas prétendre connaître la valeur en production ; envisager mode lecture seule avant extinction. Aucun nouveau secret. |
| institutional-drive.ts / institutional-private.ts | Crypto, stockage et vérification ; préserver le décodeur et la récupération des anciens formats. Ne pas supprimer le bucket naxa-institutional-archives ni les objets. |
| supabase/qualification/naxa_drive_exam_metadata_restore.sql | Candidat non installé ; isolable du chemin de livraison, garder en historique. Ne pas supprimer des fonctions métier ni appliquer de migration de destruction. |
| Gradle | work-runtime et play-services-auth présents. Ne pas retirer ces dépendances partagées sans audit de tous usages (Google login et autres workers). |
| Workflows | naxa-android-native-alpha.yml, naxa-institution-private-replay.yml, naxa-quality.yml : préserver preuves historiques, séparer tests DRIVE optionnels des gates de livraison active ; ne pas masquer les échecs des suites métier. |
| AndroidManifest.xml | allowBackup=false : ne pas activer une sauvegarde Android générale comme substitution. |

## Conséquences et critères de sortie
Sans DRIVE, pas de nouvelles sauvegardes personnelles Google, pas d'export institutionnel optionnel ni de restauration DRIVE depuis l'application active. Les données métier synchronisées, la caisse, le stock, la comptabilité, l'identité Google, FCM, factures et documents source doivent rester fonctionnels. Le coffre dans le même projet Supabase n'est pas une reprise indépendante. La politique de sauvegarde centrale reste un chantier de résilience séparé et ne doit pas être abandonnée avec le module optionnel.
1. Inventorier les références et vérifier les entrées actives, jobs, API, tests, documentation et droits de récupération ; déterminer si des archives utilisateurs existent uniquement via métadonnées autorisées.
2. Isoler une branche de retrait à partir du code de livraison approprié, sans importer les travaux fiscaux non qualifiés ni perdre leurs commits.
3. Désactiver les nouvelles écritures et la planification DRIVE de manière réversible, maintenir une récupération sécurisée des archives et un message honnête de fonctionnalité suspendue.
4. Tester démarrage, profils, Support, univers publics, login Google, FCM, caisse, stock, documents, et absence de nouveaux transferts DRIVE ; séparer recettes loopback/Replay et vérifier chaque classe attendue. Vérifier absence de perte des archives et de données métier.
5. Actualiser le cahier de charges et le registre de livraison : statut DRIVE « hors périmètre / suspendu », jamais « vert » si non qualifié. Décision de retrait permanent, révocation Google, purge locale ou distante seulement après validation du propriétaire et politique de conservation. Aucun déploiement dans cette passe.

## Statut
Audit de retrait ciblé terminé. Les dix réserves globales ne peuvent pas être ramenées au jaune avec preuves suffisantes dans cette passe ; leurs sous-preuves réussies sont conservées. Recommandation : suspendre le module optionnel pour libérer les autres chantiers, maintenir résilience infrastructure et récupération des archives existantes.

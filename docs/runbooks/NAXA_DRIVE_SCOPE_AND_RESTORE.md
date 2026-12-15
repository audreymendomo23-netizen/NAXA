# NAXA+ — Matrice des périmètres Drive, restauration et planification

Référence DRIVE-01–12. **Décision propriétaire du 15/12/2026 :** le raccordement et la sauvegarde des factures fiscales définitives issues d'un dispositif agréé DGI que NAXA+ ne produit pas sont hors périmètre de livraison et de qualification DRIVE-05. Les autres critères DRIVE-05, reçus PDF, documents personnels autorisés et mécanismes existants sont inchangés. Cette exclusion ne supprime ni les obligations légales de conservation, ni les documents, ni les fonctions de facturation existantes. Voir [périmètre fiscal](../FISCALITE_CONFORMITE_360.md). Les mentions contraires ci-dessous sont historiques. Le transport et le chiffrement LOYABLE portés dans NAXA+ restent la seule filière Android. Un export chiffré ne remplace jamais la base transactionnelle Supabase. Aucun envoi automatique de données médicales, financières ou institutionnelles vers le compte Google individuel d'un employé.

| Espace | Données personnelles autorisées dans le code | Données institutionnelles | Restauration autorisée |
|---|---|---|---|
| Client | Profil v1, adresse optionnelle v2, index optionnel v3 de 30 prescriptions/résultats/crédits par rubrique | Non applicable | Nom/prénom existant, adresse existante non géocodée avec comparaison CAS et confirmation, sous JWT/RLS |
| Pharmacie (promoteur, responsable, caisse, stock, comptable, pharmacien) | Profil propre uniquement | Stocks, ventes, comptabilité, patients : non exportés vers Drive personnel | Aucun registre métier |
| Partenaires Parapharmacie/Bébé-Maman | Profil propre uniquement | Produits, commandes, paiements, clients : non exportés vers Drive personnel | Aucun registre métier |
| Examens | Profil propre uniquement | Résultats, agenda, patients, comptabilité : non exportés vers Drive personnel | Aucun registre métier |
| Soins/prestations et suivi | Profil propre lorsque parcours authentifié raccordé | Dossiers tiers et rapports : non exportés | Aucun registre métier |
| Livraison | Profil propre lorsque parcours authentifié raccordé | Missions et adresses de tiers : non exportées | Aucun registre métier |
| Administration | Profil propre uniquement | Audit, comptes, données transversales : non exportés vers Drive personnel | Aucun registre métier |
| Support | Profil propre minimal | Conversations et pièces jointes de tiers : non exportées | Aucun registre métier |

L'index client v3 ne contient que l'identifiant et le statut; deux opt-ins distincts (médical et financier) désactivés par défaut. Les identifiants restent sensibles et sont chiffrés. Le drapeau more_available distingue un index borné d'une couverture intégrale. Les PDF, fichiers médicaux, factures, justificatifs et transactions ne sont pas encore exportés ni restaurables. Les autorisations client/établissement sont réévaluées lors de l'opération. Ne pas étendre un registre à un autre rôle en raison de sa seule visibilité UI.

## Conditions d'une archive institutionnelle

1. Définir un propriétaire organisationnel vérifié (UUID d'établissement, type, titulaire du droit, délégation révocable). Dossier Google institutionnel explicitement autorisé; pas de Drive personnel.
2. Contrat serveur distinct par domaine, avec vérification des droits actuels, filtre d'établissement, liste de champs, journal d'audit sans contenu sensible, quotas, rétention, règles d'export des données médicales.
3. Export chiffré de manière authentifiée; clé séparée des identifiants OAuth, rotation et récupération sécurisées. Pas de clé ou phrase en clair ni de réutilisation d'identité LOYABLE.
4. Import en zone de prévisualisation et validation métier; identifiants, versions, conflits, idempotence, transaction atomique. Aucun écrasement de vente, solde, facture, ordonnance ou résultat finalisé par une archive personnelle.
5. Recette Replay avec identités et données synthétiques, y compris accès croisé refusé, révoqué, rôle modifié, collision et annulation. Pas de données réelles pendant la qualification.

## Planification (non activée)

Utiliser le WorkManager existant Android avec contrainte réseau, tâche unique par propriétaire, annulation à la révocation/changement de session, consentement distinct et stockage local de clé protégé par Android Keystore. Le stockage en clair d'une phrase secrète ou d'un jeton Google à longue durée est interdit. Un travail automatique n'est pas possible tant que la stratégie de renouvellement OAuth sans interaction, l'association compte Google et le modèle de clé ont été qualifiés. Ne pas remplacer une sauvegarde automatique par un simple rappel en déclarant le chantier clos. Prévoir une notification d'erreur locale sans information médicale.

## Reprise et quotas

Relecture HTTPS du fichier après upload, comparaison exacte et taille. Lectures GET avec réessais bornés (2 réessais), 401 demande réautorisation, quota 403 identifié, erreurs transitoires signalées. Aucun POST automatiquement rejoué : une erreur de transport pourrait suivre un envoi déjà accepté. Le transfert reprenable avec identifiant d'opération idempotent reste à implémenter et qualifier. Pas de promesse de reprise au dernier octet.

## Qualification

Tests JVM v1/v2/v3, règles de projection, restauration d'adresse et classification de retry ; compilation Android et campagne CI à vérifier. Restauration concurrente réelle, faux transport Drive et API Google réelle à qualifier. La signature officielle et OAuth Android sont des dépendances externes finales. Aucun export, restauration ou déploiement réel n'est autorisé avant GO.


## Mise à jour — passe renforcée 14/12/2026

Le code remplace plusieurs étapes du cadrage initial. Les anciennes lignes « non implémentée » ci-dessus décrivent le relevé historique, pas le nouveau statut.

- V4 : un reçu de caisse PDF (2 Mio). V5 : un original d'ordonnance client PDF/JPEG/PNG (3 Mio), sous consentements distincts, JWT/RLS, propriétaire et chemin privé, extraction explicite sans recréer de transaction/dossier. Les autres documents et factures fiscales restent réservés.
- Transfert personnel : file durable d'archives déjà chiffrées, ID Google préalloué avant POST, permissionId Google et dossier vérifiés lors de reprise, contrôle 409/relecture octets et taille, pas de reprise au dernier octet. La suppression locale n'efface pas le fichier Drive éventuellement reçu.
- WorkManager : planification profil client 1/7/30 jours, config et phrase chiffrées Android Keystore, contrôle de session et compte Drive, aucune interaction Google forcée. Pas de données sensibles supplémentaires dans les sauvegardes automatiques. Statuts visibles, erreurs push et recette provider à qualifier.
- Institution : endpoint /api/v1/backup/institutional, gardé par NAXA_INSTITUTIONAL_DRIVE_ENABLED=true (non activé), NAXA_INSTITUTIONAL_DRIVE_GRANTS_JSON (kind, organization, actor, driveId, folderId, keyB64 32 octets), NAXA_INSTITUTIONAL_DRIVE_SERVICE_ACCOUNT_JSON (compte dédié). Secrets runtime uniquement. Aucun service account LOYABLE/Firebase réutilisé. Destination Google Shared Drive organisationnelle approuvée, pas My Drive. Si indisponible sur l'offre actuelle, décider avec propriétaire d'une alternative institutionnelle privée avant activation, sans coût imposé.
- Interface responsable : préparer/reprendre/vérifier, archive chiffrée non nominative, stocks/catalogues/services max 1000 lignes. Prévisualisation du diff avec l'état courant, aucun rétablissement automatique de données transactionnelles. Restauration institutionnelle et audit durable à concevoir avec contrats métier existants, pas d'import additif naïf.
- Derniers commits et résultats CI : consulter docs/CONTINUITE_IA_NAXA.md. Tests Node 778/778 sur la révision 6e6fb8b4; TypeScript a échoué et son correctif 2fd2dfdc est en qualification. Ne pas distribuer.


## 15/12/2026 — Reprise après changement de téléphone
22e6a763 : liste paginée du coffre institutionnel privé, 50 références par page, préfixe organisation strict, droits revérifiés. Prévisualisation ancienne archive avec phrase de récupération, indépendante de la référence de transfert local. Recette 49423984448 ; anciennes preuves vertes 49420691887 (coffre) et 49420544254 (adresse CAS, authentification, transport). La restauration transactionnelle métier n'est pas un aperçu. Raccordement des factures fiscales au nouveau chantier FISCAL (voir docs/FISCALITE_CONFORMITE_360.md), sans inventer un document officiel. Statuts précis dans la continuité. 

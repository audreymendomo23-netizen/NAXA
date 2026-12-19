# Rejeu canonique — plan d'anticipation avant une nouvelle exécution
Périmètre : le produit NAXA au SHA `0bda3a6f`, avec son harness existant. Aucun changement base, aucune qualification finale relancée. Récit technique pour un futur rejeu jetable seulement.

## Résultats vérifiés
- [Dernier rejeu SQL réel 50520304991](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50520304991/job/155883956419) : 396 scripts appliqués ; le garde `20261026203000:5` s'arrête sur `private.is_promoteur()` manquante (42883). Le défaut de signature 241930 est franchi.
- [Inventaire statique v2](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50520660027) : 878 fichiers de base/ordre/guard ; 504 à partir du point 241930 ; 27 signaux statiques, non 27 défauts prouvés. [Détail JSON + synthèse](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50520660027/artifacts/17322473192).
- Catalogues distants lus en lecture seule exclusivement (versions/noms, présence, signatures et ACL d’objets nommés). Ni lignes métier, ni secrets, ni contenu brut de migration externe au dépôt exporté dans cette passe.

## Ordre source et décalage des ledgers
Le plan a l'ordre du harness : schema de base, historiques triés, timestampées triées, garde isolée ; toutes les actions correctives temporaires existantes restent dans le harness. Le timestamp source n’est pas la preuve de l’ordre réel d’application. Après 241930 : 345 entrées production, 570 Replay ; ce n'est ni un total de scripts candidats ni une preuve de dérive de contenu.

| Lot source | Version enregistrée en production | Version enregistrée en Replay |
|---|---|---|
| 241930, dépendances réservation | pas de correspondance directe par nom | 20261029151500 |
| Harden private 20261026203000 | 20261026152440 | pas de correspondance directe par nom |
| Harden search 20261026220000 | 20261026152814 | pas de correspondance directe par nom |
| Pilotage Admin 20261102014000 | 20261102101654 | 20261102015709 |
| 296 | 20261105033328 | 20261104170101 |
| 298 | 20261105033341 | 20261104171248 |
| 299 | 20261105033345 | 20261104171628 |
| 310 projection CIMA | 20261113001753 | pas de correspondance directe par nom |
| Gazetteer / 20261107230000 | 20261114002659 | 20261107114428 |
| Disponibilité / 20261113160540 | 20261114001433 | 20261113160540 |
| SPD / 20261116191135 | pas de correspondance directe par nom | 20261116191135 |
| Base rôle Admin/Client / 20261116195526 | pas de correspondance directe par nom | 20261116195526 |

## Manifest de décision avant reprise
1. **Lot A bloquant — noyau privé octobre.** L’inventaire identifie cinq ALTER sans fournisseur suivi dans l’ordre : `is_promoteur()`, `my_pharmacie()`, `stats_admin(integer)`, `stats_pharmacie(uuid,integer)`, `validites_pharmacies_admin()`. Vérifier aussi `set_reservation_status(uuid,resa_statut)` et les six REVOKE de la *même migration*, pas seulement le premier. Les cinq aides sont privées/definer en production mais absentes dans le schéma privé du Replay actuel. Celui-ci maintient des équivalents publics aux modes/ACL différents. **Ne pas faire un SET SCHEMA en masse, ni combler avec des noms publics ou des stubs.** Précurseurs ledger d'octobre candidats : 20261004235401/20261004235557 (pharmacie-promoteur), 20261006233238/20261006233249 (durcissement RLS/profiles), pas des DDL autorisés à copier. Rechercher des définitions versionnées exactes ; si DDL non suivi, requérir source légitime bornée et contrôle des fonctions dépendantes avant de préparer l'ajustement de CI.
2. **Lot B — signatures/colonnes/extensions.** L’alerte p_profile→p_actor de 20261104140000 concerne la lecture du texte originel 241930 ; le harness 241930 conserve déjà le nom installé p_actor lorsque prouvé du catalogue. Conserver contrôle et ne pas retoucher tant que l’échec n’est pas établi. L'alerte is_open du planning n’est pas un changement à faire : la migration CREATE fournit elle-même is_open ; la coupure observée est un commentaire SQL inline au début de la colonne, à confirmer par inventaire des éventuelles créations antérieures et inspection du catalogue jetable. La migration Gazetteer crée http dans extensions et définit le seul RPC service ; son corps fait un appel HTTP. Isoler réseau et vérifier par analyse que ni le RPC ni son invocation indirecte n'est planifiée/exécutée. Vérifier pg_trgm/unaccent officiels, types et schémas, ne jamais substituer de fonction ni importer le catalogue.
3. **Lot C — réservations/paiement/cron.** 20261113181944 dépend de `naxa_promoteur_payment_reference_claims`, créée par 20261111013000 alors que le filtre actuel exclut tout ce fichier à cause d'une activation externe. Scinder seulement les blocs d'effets après audit intégral ; conserver schéma, FK, RLS, guard et ACL. Ne pas faire exécuter ses DML métier (le fichier supprime des moyens de paiement hors scope : source à catégoriser, pas un DDL neutre). Identifier et valider les 17 signaux d’effets : scheduler/unscheduler/vault et simple définition de routine réseau sont des catégories distinctes. Aucun résultat ne doit être publié si un filtre entier emporte un moteur requis.
4. **Lot D — rôles Client/SPD.** Le patch 20261116191135 vise `private.naxa_business_function_base(uuid)`, présente sur Replay et non trouvée en production sous ce nom, et la seule CREATE suivie par le scanner est 20261116195526. Cette dernière contient déjà une condition Client différente du texte exigé par 191135 (dont retrait du profil de base non-admin), donc déplacer 195526 avant 191135 ne suffit pas. Trouver le précurseur légitime par renommage/DDL de ledger et vérifier le garde d’activation Client complet ; ne pas sauter l’assertion ni modifier la règle Client.
5. **Porte de relance** : avant un unique rejeu complet, chaque ajustement doit citer le fichier/source légitime, objets/ACL/corps exacts et leur ordre, bornes d'effets explicitement retirées, et conditions vérifiées sur le catalogue du runner. Définir contrôles finaux fail-closed sur le rôle actif, le défaut public de scope, SEO/stock seulement dans le périmètre des autorisations, RLS et ACL des invitations, garde OFF et absence de clés/cron/envoi. Ne pas traiter le retour de CI actuel comme preuve de finalité.

Statique : le scanner lexical ne comble pas les scripts dynamiques, synonymes, surcharges, extensions de l’image, transitions OID et migrations ledger non suivies. Les tests réels jetables restent indispensables. **Manifeste d'exécution non approuvé, aucune relance SQL.**

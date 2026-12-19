# Qualification ciblée du noyau privé avant 20261026203000

**Verdict : NO-GO pour ce lot complet.** Comparaison bornée aux cinq fonctions manquantes. Aucun déploiement, DDL dans un projet hébergé, SQL de qualification, opération sur de vraies données, ni rejeu intégral.

[Recette d’inventaire/empreintes](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50520901539) : compare SHA-256 des **corps** Git et du catalogue production (normalisation des seuls espacements ; aucun corps hébergé exporté). La correspondance du corps n'est pas un transfert automatique d'autorité entre schémas.

| Signature cible dans private | Source au SHA candidat | Empreinte du corps (préfixe) | État de comparaison |
|---|---|---|---|
| `is_promoteur()` | `supabase/migration_008_pharmacie_promoteur_caisses.sql` | `0356ee6c10f5` | exact |
| `my_pharmacie()` | même historique 008 | `98c933cf9b3a` | exact |
| `stats_admin(p_jours integer DEFAULT 7)` | `supabase/migration_009_pilotage_360.sql` | `055d15c5384b` | exact |
| `stats_pharmacie(p_ph uuid,p_jours integer DEFAULT 7)` | historique 009 | `e9dc72914897` | exact |
| `validites_pharmacies_admin()` | seule piste suivie : `supabase/migration_010_validite_pharmacies.sql` | production `180cceb0be86`, Git `d5b7c4866745` | **différent** |

État effectif observé en lecture seule sur production : ces cinq fonctions privées sont `SECURITY DEFINER`; search_path limité à `auth` pour les quatre premières, vide pour la cinquième. `anon` ne peut exécuter aucune des cinq ; `authenticated` et `service_role` y ont les droits effectifs observés. Les fonctions publiques sont d'autres objets avec d'autres droits, notamment `public.is_promoteur()`, invoker accessible à anon. Il ne faut ni remplacer une cible private par la version publique actuelle, ni exposer le schéma private à PostgREST, ni copier une autre ACL.

## Pièce manquante et ordre de qualification

Obtenir, depuis Git historique ou un artefact de migration signé/identifié par son propriétaire, le **corps exact** de `private.validites_pharmacies_admin()` et sa provenance (étape/migration), plus trace de construction des fonctions privées et de leurs enveloppes publiques. Avec ces pièces, la qualification ciblée devra : comparer langue, type retour, defaults, SECURITY, search_path, privilèges effectifs et absence de droit direct anon ; utiliser uniquement des identités et données jetables pour les refus/permissions ; vérifier l'étape de durcissement 203000 et les autres signatures `ALTER FUNCTION`/REVOKE du même fichier sans en ignorer. Le catalogue de production est une vérification d’état final ; il ne suffit pas à prouver l’ordre ni la dépendance de création. Pas de recopie de la fonction 010, pas de stub, pas de relance d’installation avant résolution.

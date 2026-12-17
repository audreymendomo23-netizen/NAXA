# NAXA+ · Réconciliation Supabase Replay / production — 17 décembre 2026

Contrôle sur les deux environnements avec les catalogues PostgreSQL, les registres de migrations et les branches GitHub. Aucun identifiant utilisateur ni donnée métier consultés. Le volet paiement est hors de ce lot.

## Mise à jour : lot DSF appliqué en production

- Migration `20261217213214`, `naxa_dsf_manual_production_guarded_20261217`, enregistrée et revérifiée après application. [SQL et garde transactionnelle](../../supabase/qualification/naxa_dsf_production_20261217.sql).
- Huit tables avec RLS, aucun droit direct aux rôles clients, stockage Excel privé, fonction de snapshot présente. Appel sans identité : refus confirmé. Aucun dossier, aucune donnée fiscale ni déploiement applicatif ; recette authentifiée du parcours de production encore à faire.
- Drive non promu : les politiques d’écriture des services d’examen n’appliquent pas en production les mêmes conditions que Replay (profil actif et paiement partenaire confirmé). Corriger et qualifier la parité plutôt que copier les règles du pilote.
- J’IA non promu : la chaîne persistante de rapports et l’interface sécurité restent distinctes. Le résolveur métier privé et le schéma de ses dépendances diffèrent entre les environnements. Les preuves Gemini en CI ne valident pas cette migration.
- IAM non promu : le signal authentique du fournisseur n’est pas encore attesté sur Replay. Aucune modification des politiques de session de production.

## État initial avant application DSF

- Le registre présente 785 lignes Replay et 563 lignes production. **L’écart de 222 lignes n’est pas une liste de migrations à appliquer.** Les dates et chaînes de baselines ne concordent pas ; les vérifications se font par objet et par contrat.
- DSF : huit tables et le stockage privé existent sur Replay, contre zéro table DSF et aucun stockage DSF dédié en production. Les colonnes des six tables comptables de référence correspondent et leur RLS est active dans les deux environnements. Le snapshot DSF dépend néanmoins du résolveur d’officine, dont la définition diffère.
- Drive : la fonction de restauration des métadonnées d’examen existe sur Replay, pas en production. Les trois tables dépendantes disposent des douze colonnes attendues et ont la RLS active. Le résolveur métier appelé n’est pas implémenté de la même façon sur les deux environnements.
- J’IA : les fonctions de prise de rapport, d’enregistrement du résultat et de lecture du contexte sécurité existent sur Replay, pas en production. La recette Gemini du code applicatif n’atteste pas un déploiement de la chaîne persistante de rapports.
- IAM : registre, liaison et signal existent sur Replay, pas en production. La recette intégrée de rejet simulé est verte ; le rejet réel du fournisseur n’est pas attesté sur Replay. Ne pas activer en production dans ce lot.
- Résolveurs `naxa_active_role_pharmacy` et `naxa_business_function` : appels à l’implémentation privée courante en Replay ; délégation à des fonctions internes historiques en production. Les quatre contrôles de refus sans identité valable passent sur chaque environnement. Ce résultat ne prouve pas l’équivalence des droits d’un profil autorisé.

## Ordre et critères de reprise

1. **Qualifier les résolveurs sur un profil pilote, sans modifier les fonctions de production.** Comparer le résultat attendu pour une officine autorisée, une autre officine et une délégation retirée. Les contrôles négatifs sans identité sont déjà acquis.
2. **DSF :** promouvoir un seul lot atomique avec registre, règles de préremplissage, snapshot, registre et stockage Excel privés, garde arithmétique et suivi d’accusé. Contrôler les ACL avant/après, la présence des huit tables, le stockage privé et le refus des rôles directs. Aucun dépôt DGI. Ne pas importer de données Replay.
3. **Drive :** qualifier la restauration de métadonnées avec rôle directeur autorisé et refus hors établissement, sans modifier les droits actuels. Promouvoir la fonction seule une fois ses dépendances validées, puis terminer l’essai Google sur le candidat signé.
4. **J’IA :** rapprocher les migrations de rapports et du contexte sécurité du candidat de déploiement. Qualifier traitements, isolation et repli local contre les versions exactes ; pas de remise en service de Groq dans cette passe.
5. **IAM :** conserver la migration en attente du test hébergé pris en charge, avant toute modification du chemin de renouvellement ou des politiques de production.

La branche fiscale/Drive contient des scripts dans `supabase/qualification`, pas un lot à pousser automatiquement sur la production. Hors lot DSF documenté en tête, aucun `db push`, enregistrement artificiel, déploiement ni modification de production. Les migrations existantes de Replay n’ont pas été rejouées.

# Invitation pilote — alternative de snapshot canonique borné

Statut : design et cartographie de catalogue uniquement, aucune migration ou donnée hébergée. Cible d'installation éventuelle strictement dédiée `bonszyroouophbyfhyqe`. Source de cartographie exclusivement Replay-2, requêtes `BEGIN READ ONLY`, catalogue et noms, aucune ligne d'application ni valeur de secret.

## Graphe constaté

Les six helpers d'invitation ne sont pas autonomes. L'analyse récursive des références SQL qualifiées a identifié douze fonctions réelles : `private.is_admin`, `private.naxa_active_role_pharmacy`, `private.naxa_business_function`, `private.naxa_business_function_base`, `private.naxa_ensure_professional_account_domain`, `private.naxa_owner_has_active_disciplinary_suspension`, `private.naxa_partner_business_function`, `private.naxa_partner_has_confirmed_payment`, `private.naxa_partner_scope_allows`, `private.naxa_promoteur_valide`, `private.naxa_scope_allows`, `public.is_admin`.

Dix-neuf relations sont référencées directement par ces helpers. Avec les objets directement nécessaires aux deux migrations invitations et la fermeture des clés étrangères, le catalogue réel présente **41 relations public/private, toutes avec RLS activée**. Cela couvre, en plus de la pharmacie et du personnel, les conventions, abonnements/règlements, suspensions, domaines professionnels, accréditations et liens à des objets d'autres domaines par intégrité référentielle. Une projection du seul module n'est pas obtenue en retirant ces contrôles/relations.

Ce relevé est une borne inférieure : references textuelles et FKs ne voient pas toutes les références non qualifiées, le SQL dynamique, les triggers, les politiques, les types enum, les expressions d'index, les contraintes générées, les extensions et les helpers appelés par ces objets.

## Méthode de fermeture reproductible

1. Geler le SHA des migrations invitations et les signatures des douze helpers. Pour les descendants inspecter les dépendances cataloguées, signatures, définitions et propriétaires ; n'extraire qu'une définition explicitement approuvée, sans paramètres d'environnement ni secret. Comparer la définition canonique à la source versionnée avant inclusion ; signaler les écarts diagnostics propres au vieux Replay au lieu de dupliquer son drift.
2. Fermer en parallèle :
   - Type/extension/fonction/colonne/is-a sur toutes les références, y compris dynamiques après lecture du SQL.
   - Tables/FK/PK/defaults/unique/index/expression ; préserver le parent de chaque FK ou justifier toute réduction avec preuve. Auth et PostgREST sont gérés par la nouvelle instance, aucune copie d'Auth.
   - Triggers, fonctions d'audit et policies qui s'exécutent aux écritures et dans les expressions RLS. Cette fermeture se poursuit jusqu'au point fixe.
   - ACL historiques validées, schéma private non exposé, révocations d'EXECUTE direct. Dans un projet pilote uniquement, réduire plus les droits de surface lorsque cela ne modifie pas les conditions métier.
3. Construire l'ordre : types et extensions, tables et séquences, fonctions sûres, contraintes/FKs, triggers, politiques/grants, puis les deux migrations invitations et la garde OFF. Séparer les constantes de référence nécessaires (catégories, rôles/privilèges) des données métier ; les seules constantes proviennent des migrations canoniques versionnées.
4. N'utiliser ni sauvegarde de données, ni enregistrements Replay/production, ni clés, ni définition contenant un secret. Interdire services, mail, Cron et réseau de la base pendant qualification ; ne pas ajouter de neutralisation de la validité promoteur, d'auth, de consentement ou de RLS. Les deux identités, l'officine et tout dossier de validation sont créés par les parcours normaux dans l'environnement jetable. Aucun test de paiement réel.
5. Sur Supabase jetable, qualification à partir de zéro : rejouer tout le snapshot, recomparer signatures et ACL minimales, vérifier chaque refus invité, tiers/authentifié, autre site, expiration, refus promoteur non valide, absence de consentement, génération incorrecte, et le chemin positif complet sous App Script simulé. Rejouer rollback, suppression nominative et contrôle de ce qui n'est pas ouvert. Une CI fondée sur les stubs ne valide pas ce snapshot.

**Limite :** aucun paquet de DDL clôturé ni testé encore. En particulier ne pas copier le catalogue de production comme raccourci ; une référence SQL canonique est un point de départ, pas une dispense d'audit.

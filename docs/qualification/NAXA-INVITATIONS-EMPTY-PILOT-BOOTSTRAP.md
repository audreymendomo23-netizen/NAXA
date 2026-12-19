# Projet Supabase vide – préflight du pilote d’invitation

Cible dédiée déclarée : `bonszyroouophbyfhyqe`. Ne jamais exécuter sur Production, Replay partagé, ou autre projet de l’organisation. L’existence de la cible n’atteste pas son schéma.

## Sources de vérité

- Le lot invité : `supabase/migrations/20261220062000_naxa_access_invitations.sql`, `supabase/migrations/20261220062500_naxa_invitation_existing_staff_domains.sql`, puis `scripts/e2e/naxa-access-invitation-pilot-guard.sql` au SHA `3c700b96`. Ces fichiers seuls ne sont pas une installation complète.
- La construction historique de la base est décrite par `.circleci/config.yml` : `supabase/schema.sql`, SQL historiques `supabase/migration_*.sql` ordonnés, puis migrations timestampées. L’inventaire statique est une carte d’objets, pas une preuve d’exécution ni une liste minimale validée.
- Écarter `scripts/e2e/naxa-invitation-pilot-integrated-setup.sql` du pilote réel : le fichier fabrique des tables simplifiées, injecte des droits et profils fictifs et remplace six règles métier (fonctions de rôle, vérification du promoteur, scopes, garde de domaine). Utiliser uniquement pour test jetable.

## Séquence de qualification

1. Checkout SHA exact, inventorier les dépendances transitives et préparer un manifeste ordonné. Écarter explicitement les effets externes et jobs de prod (cron, réseau, vault, mail), ne reprendre ni secret ni donnée réelle. Ne pas appliquer aveuglément la chaîne historique complète.
2. Jouer le manifeste sur une instance Auth/PostgREST/Postgres jetable, sortie réseau interdite à la base, avec arrêt au premier échec et journal des migrations. Vérifier objets SQL requis, signatures, RLS/ACL, politiques de profils, rôle et privilège réellement estimés par les helpers canoniques, puis les deux migrations et la garde. Aucune identité réelle, aucun prestataire.
3. Vérifier que le Worker est recompilé avec l’origine Supabase épinglée au **nouveau** projet. À ce SHA le module accepte seulement l’ancien Replay ; changer l’URL runtime seule échoue. Garder `workers_dev=false`, pas d’URL de prévisualisation ni mail provider au démarrage.
4. Préflight lecture seule indépendant sur le nouveau ref. Montrer base vide, schéma privé non exposé, aucune identité ni droit préexistant, aucun service mail Cron/OTP du pilote, preuve de nettoyage et plan de retour arrière nominatif. Installer uniquement le manifeste validé, garder singleton absent ou OFF. Créer les deux identités confirmées par voie privée sans envoi Auth supplémentaire, contrôler consentement et condition de majorité sans falsifier pour un véritable profil.
5. Rejouer sans fournisseur réel les refus (anonyme, autre compte, site, rôle, consentement, promoteur non habilité), et positif. Après preuve uniquement : contrôles de signature, correspondance exacte de l’unique destinataire/tenant, armement limité et disarmement. La disponibilité de l’instance seule n’autorise pas l’envoi.

**Verdict au moment de rédaction : aucun manifeste minimal réel passé ; aucun déploiement ni donnée créée.**

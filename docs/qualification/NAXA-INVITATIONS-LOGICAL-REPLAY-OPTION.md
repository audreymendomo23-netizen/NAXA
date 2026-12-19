# Contre-hypothèse : isolation logique du pilote invitations

**Conception seulement. Aucun changement sur Replay ni production.** L’objectif est une recette dédiée, sans troisième projet payant, et non un déploiement du circuit général. Permettre uniquement un émetteur identifié, un destinataire confirmé, la pharmacie pilote et le rôle Agent d’accueil. Les autres comptes (y compris comptes Client, administrateurs et utilisateurs d’autres sites) conservent leurs autorisations historiques ; aucune nouvelle autorisation invitations.

## Pourquoi les migrations exactes ne suffisent pas

Les migrations `20261220062000` et `20261220062500` accordent EXECUTE du RPC produit à l’ensemble d’authenticated. La seconde crée ou remplace quatre helpers privés : vérifier toutes leurs signatures/dépendances, définitions, propriétaires, droits, paramètres et référents, et pas seulement l’absence du RPC d’entrée. Le Worker de référence du projet autonome utilise une clé service_role pour lire et attester ; une clé service_role générale n’est pas acceptable comme raccourci sur un Replay partagé.

## Garde DB minimale proposée

- Annoncer dans une seule transaction atomique les changements de fonctions, grants et l’installation du delta pilote par défaut désarmé. Préserver à l’identique hors périmètre ; renoncer si un helper préexistant est incompatible ou si l’audit de dépendances ne peut pas être complet.
- Maintenir le corps métier canonique dans un schéma non exposé, avec aucun EXECUTE direct pour les rôles réseau. Un point d’entrée distinct contrôle d’abord le flag daté, auth.uid(), l’adresse confirmée, les identités de deux comptes de test et leurs actions. L’émetteur fixe ne peut proposer ni destinataire, ni rôle, ni site arbitraire. Toute invocation hors liste est refusée avant lecture ou mutation. Aucun resend, WhatsApp, ou action supplémentaire.
- À l’acceptation : vérifier le destinataire, la preuve liée à la vraie génération attestée et le condensat du jeton de l’invitation pilote (site, rôle, expéditeur et destinataire), verrouiller la ligne avant l’opération atomique, revalider délégation et règles métier, puis relire le rôle actif. La lecture n’expose que le statut et le rôle. Les invitations concurrentes ou hors périmètre ne sont jamais consommées par la voie pilote.
- L’attestation fournisseur doit utiliser un chemin de moindre privilège, limité à une seule génération pilote, avec un credential serveur dédié, révocable et expirant. Pas de clé Replay service_role dans le Worker. Un point d’entrée appelable par authenticated avec refus immédiat n’équivaut pas à EXECUTE octroyé à tous sur le moteur. Si la contrainte est même aucun EXECUTE sur une façade partagé, une identité PostgREST dédiée doit déjà être compatible avec la configuration de Replay ; ne pas modifier globalement le hook Auth pour l’obtenir.
- Nouvelle clé prestataire et échéance propres au pilote, aucun secret existant lu/copier, aucun secret client. Cible et URL exactes, pas de route de secours ni logs contenant sujet, contenu, token, e-mail ou secret.

## Recette avant toute décision hébergée

1. DB/Auth jetable : deux comptes fictifs et site isolé, plus utilisateur hors liste et compte Client de contrôle. Test Auth réel sans fournisseur externe ; produit SQL et gardes testés avec les migrations exactes plus delta pilote. Vérifier refus anonyme, mauvais JWT, tiers authentifié, autre site, rôle différent, autre action, jeton d’un autre site, révocation et expiration entre création et acceptation, double tentative et association incorrecte au destinataire.
2. Preuve positive uniquement après confirmation fournisseur simulée et relecture active du rôle sur le bon site. Vérifier maintien intégral du profil Client et non accès aux autres sites, sans envoi externe ni données réelles.
3. Sur Replay partagé, exiger l’accord de configuration et un état avant/après pour les objets touchés, quotas, RLS, secrets, routes, utilisateurs et lignes test, noms et versions épinglés. Les deux comptes réels ne sont pas présents sur l’ancien relevé ; ne pas importer de prod. Vérifier la qualification du rôle et le respect des données/consentements pour toute identité réelle.
4. Répéter le rollback sur copie jetable puis vérifier la suppression limitée à la configuration, l’activation, l’invitation et les affectations de test identifiées ; revenir aux définitions et ACL exactes et prouver absence de changement hors pilote. Bannir les suppressions par filtre large et les effacements irréversibles de compte partagé. Aucun envoi avant preuve complète.

## Alternative sans toucher Replay

Instance Supabase auto-hébergée déjà disponible et autorisée, vide et dédiée, pas une CLI de développement exposée. HTTPS, interfaces Auth et REST étroites, accès admin/Studio et base jamais exposés, secrets neufs, deux comptes préprovisionnés sans second email automatique, code Worker épinglé au seul nouvel hôte. Aucun hôte de ce type n’est actuellement confirmé. Supabase Free a deux places actives au total pour les projets que l’utilisateur administre ; une nouvelle organisation ne crée pas une troisième place. Ne pas pauser un projet existant ni engager des frais.

- https://supabase.com/docs/guides/platform/billing-on-supabase
- https://supabase.com/docs/guides/self-hosting

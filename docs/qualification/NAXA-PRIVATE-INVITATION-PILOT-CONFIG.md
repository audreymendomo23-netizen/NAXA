# Préparation du pilote privé d’invitation NAXA+

Cette préparation est **hors ligne et inactive**. Elle n’active rien et ne prouve pas la livraison.

## Séparation requise

- Nouveau Worker `naxa-plus-invitations-replay-pilot`. Ne jamais modifier `naxa-plus`, ses secrets, son script e-mail ou ses tâches. Le fichier Wrangler dédié désactive `workers.dev`, les URL de préversion et les crons ; aucune route n’est déclarée. Le build du pilote doit injecter le projet Replay public localement **avant** OpenNext. Le script existant `cloudflare-qualify.sh` est réservé à la production et ne convient pas.
- Créer et vérifier l’application **Cloudflare Access** de l’hôte privé choisi avant d’associer le Worker. La présence de l’en-tête Access, contrôlée dans le Worker, ne remplace pas l’authentification de bord. Maintenir désactivés les autres hôtes de ce Worker. Configurer l’origine HTTPS exacte dans `NEXT_PUBLIC_SITE_URL`, le périmètre pilote dans ses propres liaisons et le projet Replay seulement. Sans ces conditions, rester en mode inactif.
- Worker : importer le build OpenNext équivalent au candidat vérifié ; l’entrée dédiée omet les handlers des crons, coupe les autres routes applicatives et refuse en particulier le renvoi. Les appels de création contrôlent l’adresse, le poste Agent d’accueil et l’établissement exacts. Les droits du compte restent évalués dans le RPC d’invitation, jamais déduits de ces variables.
- Lier la clé publique Replay du build, et uniquement la clé de service de Replay côté exécution. Étape de configuration séparée, par le coffre de l’environnement. Ne pas copier la chaîne de production.
- Dans un **nouveau projet Apps Script** du compte expéditeur approuvé, ajouter le script pilote (ne pas remplacer le script utilisé en production). Exposer une Web App à la date de l’essai avec un secret dédié, destinataire unique, origine HTTPS et expiration courte. Lier son URL de déploiement et son secret uniquement au nouveau Worker. Ne jamais imprimer au journal ou mettre dans Git les propriétés du pilote. En cas d’envoi ambigu, l’état réclamé avant l’appel n’est jamais réinitialisé : le script interdit un autre envoi. La confirmation fournisseur ne démontre pas la réception.
- Une fois l’hôte, la fermeture publique, les liaisons et l’expéditeur vérifiés, activer temporairement. Le seul opérateur autorisé émet l’invitation. Un doute se vérifie par l’état applicatif et la boîte de destination, pas par un nouveau POST. Couper ensuite le mode pilote.

Les tests `node --test scripts/test-naxa-invitation-replay-pilot.cjs` ont simulé l’expéditeur, les refus du Worker et la déduplication ; aucun accès à Google ou Cloudflare n’est effectué par ces tests.

# Pilote privé Invitations NAXA+

Configuration dédiée au projet Supabase `https://bonszyroouophbyfhyqe.supabase.co`, jamais à Replay partagé ou production.
Le Worker neuf `naxa-invitations-bonszy-pilot` est désactivé par défaut.
Aucun domaine public, URL d’aperçu, Cron ou observabilité n’est déclaré.

Les tests substituent un Supabase local jetable et un expéditeur fictif au
transport réseau. Aucun test de ce dépôt n’envoie de courriel réel.

Pour l’opérateur autorisé : vérifier que le nom du Worker n’existe pas
dans le compte cible, valider la configuration en simulation, puis créer
le Worker isolé avec `wrangler deploy --config wrangler.invitations-micro-pilot.jsonc`
sans domaine. Définir hors dépôt les paramètres d’origine, IDs et adresses
des deux comptes, l’échéance, la clé publique du projet dédié ainsi que les
deux secrets distincts de la passerelle Google et de l’attestation Worker.
Aucune clé service_role n’est requise au Worker. Garder le drapeau sur
`false` jusqu’à décision explicite d’armer le pilote. Attacher uniquement
le nouveau domaine privé autorisé, jamais une route du Worker principal.
Le domaine doit correspondre exactement à `NEXT_PUBLIC_SITE_URL`.

Le reçu fournisseur n’est pas une preuve de réception. « Vérifier l’envoi
sans renvoyer » lit uniquement le reçu durable de la génération exacte;
un statut inconnu reste en attente. Aucune action réelle n’est déclenchée
par une simple lecture de statut.

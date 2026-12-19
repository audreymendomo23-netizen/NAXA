# Pilote livraison — qualification du dispatch

Ce lot est hors migrations et ne doit pas être installé en production. Aucune tâche cron n’est activée. Le worker interne sélectionne au maximum un signal durable par transaction, sans verrou préalable de ligne, et respecte la barrière du commit d’arrivée. Les erreurs de verrouillage/sérialisation transitoires sont espacées et plafonnées à quatre tentatives ; la file garde le dernier SQLSTATE non sensible. Les erreurs inattendues ne sont pas masquées. Le reçu reste celui du rapprochement canonique, jamais du dispatch ni de la déclaration.

Replay (métadonnées seulement) : tables et matcher historiques présents, pilote ni dispatcher installés. Aucune installation, modification ou tâche planifiée n’a été effectuée. Après-COMMIT nécessite une fixture et un worker réellement engagés en base ; une transaction annulée ne peut pas le prouver.

Le texte volontaire du client via l’ancien endpoint de partage est analysé mais fourni par le navigateur, pas attesté par un opérateur ; l’ingestion Android existante identifie le téléphone du receveur. Aucun de ces flux n’est une source indépendante autoritative du débit du payeur pour ce pilote. Garder le témoin de débit fictif hors production tant qu’une source autorisée, distincte et vérifiable n’est pas raccordée.

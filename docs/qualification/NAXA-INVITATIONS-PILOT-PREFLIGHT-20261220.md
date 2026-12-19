# NAXA+ — préflight du pilote privé d’invitation

**20 décembre 2026.** Ce document ne certifie ni un envoi réel ni un déploiement. Candidat relu : `7d009eb0f9ed68abc7f6bc89e63fd5788d721c1d`.

## Preuve dans Replay

- Projet Replay NAXA actif et distinct du projet de production. En lecture seule avant l’essai, absence de la table d’invitations et de sa commande.
- Les fichiers candidats `20261220062000_naxa_access_invitations.sql` et `20261220062500_naxa_invitation_existing_staff_domains.sql` ont été exécutés dans **une seule transaction** sur Replay. Leurs délimiteurs externes ont été remplacés par le wrapper `BEGIN…ROLLBACK`; le corps n’a pas été modifié.
- Assertions réussies avant rollback : RLS active sur la table ; commande exécutable par `authenticated` et non par `anon` ; attestation d’envoi exécutable par `service_role` mais non par `authenticated` ; liaison à l’identifiant de génération ; présence du calcul de délégation staff.
- Résultat après rollback : `rollback_no_invitation_table=true` et `rollback_no_invitation_rpc=true`. Aucune donnée ni délégation créée ; aucune migration installée durablement.
- Les parcours de refus et d’acceptation avec fixtures sont qualifiés séparément par [la CI Invitations](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50474238599) ; ils ne démontrent pas la présence d’un canal de livraison réel sur Replay.

## Feu rouge avant le seul envoi autorisé

Aucune préversion HTTPS privée pointant exclusivement vers Replay **et** disposant d’une passerelle d’e-mail isolée et vérifiée n’a été établie. La lecture d’une boîte ne prouve pas la disponibilité de la passerelle d’envoi de l’application. Ne pas changer la production, ne pas réutiliser la clé de production dans une préversion et ne pas envoyer par un autre canal au nom de ce test.

Pour lever la réserve :
1. Préparer une préversion privée avec une identité de service propre à Replay et une passerelle e-mail provisionnée via ses propres secrets, restreinte au destinataire et à l’essai autorisés. Ne jamais consigner les valeurs de liaison.
2. Installer les migrations candidates seulement dans l’environnement privé autorisé ; garder les droits existants inchangés. Vérifier en lecture seule la portée du rôle et de l’établissement pilote, les autres cas devant être refusés.
3. La personne chargée du seul envoi autorisé utilise une fois le parcours applicatif. Relever uniquement le verdict fournisseur, puis la présence du message côté destinataire séparément. Un verdict incertain impose la vérification de l’historique et de la boîte, **pas** un nouveau clic sur Renvoyer : celui-ci génère une autre tentative et pourrait envoyer un second message. Un succès du fournisseur n’est pas une preuve de réception.

Aucune adresse, identité, valeur de secret ni lien d’invitation n’est conservé dans cette preuve.

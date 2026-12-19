# NAXA+ – micro-pilote privé sans Cloudflare Access

Ne pas lancer le Worker OpenNext de l’ancien préflight. Le nouveau fichier
`wrangler.invitations-micro-pilot.jsonc` pointe vers un Worker autonome,
désarmé, sans routes, crons, URL workers.dev, prévisualisations ni accès
général au produit. L’hôte est visible au réseau seulement après mise
en place DNS/TLS ; ses réponses anonymes sont l’écran de connexion neutre,
le script de présentation statique, ou un refus. Aucun secret, compte,
adresse, statut, ni donnée médicale n'est exposé aux anonymes.

## Identité et portée

- Adresse exacte + mot de passe de deux comptes de test confirmés. Aucun
  ajout de compte, envoi d’OTP, OAuth ou réinitialisation dans ce Worker.
- La session authentifiée est vérifiée par Supabase Replay à chaque action
  privée, liée par UUID + adresse confirmée et placée dans un cookie hôte
  HTTP-only, strict, valide au plus quinze minutes ; aucun jeton de
  rafraîchissement ni mot de passe conservé. Kenzi reste en dehors du pilote.
- Seul l’émetteur peut créer l’invitation, avec établissement, rôle Agent
  d’accueil et destinataire déterminés par la configuration serveur et jamais
  fournis par le formulaire. Le RPC métier vérifie encore le droit.
- Seul le destinataire peut accepter, explicitement, avec le fragment
  reçu ; la possession d’un lien ne remplace pas la connexion. Avant le RPC,
  le condensat est vérifié dans l’unique invitation correspondant au
  périmètre et à l’émetteur. L'autorisation Supabase correspondante reste
  obligatoire. Le statut et le rôle apparaissent uniquement après
  relecture de l’enregistrement et de l’affectation active acquise.
- L’attestation du prestataire n’est pas un accusé de réception. Toute
  absence d’attestation bloque la voie au lieu de relancer l’envoi.

## Prérequis avant toute activation

1. Prouver qu'un projet de qualification est réellement isolé et autorisé.
   Actuellement ce Worker est épinglé au Replay attendu ; ne pas remplacer
   par production ni appliquer les migrations à un Replay partagé. Deux
   migrations exactes, droits du RPC, plus accès serveur filtré à
   `naxa_access_invitations` et `naxa_professional_assignments` à vérifier.
2. Préprovisionner deux identités de test confirmées dans cette cible,
   avec accès transmis en privé et sans envoyer une invitation Auth
   secondaire. Pas de copie d’utilisateurs ni de mots de passe de prod.
   Le destinataire doit avoir un profil Client actif et complet respectant
   les conditions du SQL (consentement, âge, identité et contact) ; ne pas
   inventer ces éléments pour une identité réelle. L’émetteur possède déjà
   le droit de déléguer ce rôle dans la seule pharmacie pilote. Vérifier
   qu’aucun rôle équivalent ni invitation antérieure ne se trouve sur le site.
3. Configurer uniquement l’environnement du Worker dédié :
   `NEXT_PUBLIC_SITE_URL` origine HTTPS exacte, `PILOT_ISSUER_ID`,
   `PILOT_ISSUER_EMAIL`, `PILOT_RECIPIENT_ID`,
   `NAXA_INVITATION_PILOT_RECIPIENT`, `NAXA_INVITATION_PILOT_ESTABLISHMENT`,
   `PILOT_END_EPOCH_MS`, clé publique `NEXT_PUBLIC_SUPABASE_ANON_KEY`,
   secret Worker `NAXA_INVITATION_PILOT_ATTEST_SECRET` (distinct du secret Google, empreinte seule côté SQL), `GOOGLE_APPS_SCRIPT_URL` et nouveau secret éphémère
   `GOOGLE_APPS_SCRIPT_SECRET` du script séparé, non du projet de production.
   Les secrets ne vont jamais dans le dépôt, le navigateur ou l’APK.
4. Qualifier l'origine, les refus anonymes et mauvais comptes, les deux
   connexions et le droit réel sur le domaine dédié, sans fournisseur
   réel. Seulement ensuite, préparer l’unique POST approuvé. Désarmer
   à l’échéance ou après l’envoi ; ne pas réinitialiser l’état du script.

### Accusé fournisseur perdu

L’émetteur peut sélectionner « Vérifier l’envoi sans renvoyer ». Seules les
identités Replay et la génération active configurées sont autorisées. Le
Worker interroge Apps Script en mode `status`, sans adresse ni corps de
message. Le script lit l’état durable exact sous verrou et n’appelle jamais
MailApp sur ce chemin. Seul `accepted:<clé de la génération>` correspond à
un accusé fournisseur exploitable. Un état inconnu ou tenté reste en attente.
Le Worker utilise les RPC Replay `naxa_invitation_pilot_status()` et
`naxa_invitation_pilot_attest(uuid,uuid,text)`, sans clé service_role.

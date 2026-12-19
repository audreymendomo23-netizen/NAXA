# NAXA+ · Registre de clôture des recettes du 19 décembre 2026

Fenêtre de travail : 12 h 17–13 h 17, heure de Douala. Bilan de clôture : compilation et signature confirmées dans la CI ; vert global et candidat prêt au test physique non obtenus. Le contrôle de provenance des médicaments est hors périmètre. Ne pas appliquer en production ni publier un APK depuis cette branche documentaire.

## Candidat Web et Android

Candidat applicatif : `7d009eb0f9ed68abc7f6bc89e63fd5788d721c1d`. La référence de `main` au début de la fenêtre est `36a78953`.

- [Web/PWA Chromium](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50474742512) : cinq formats d’écran, accès hors ligne, cache et retour local d’invitation avec authentification simulée.
- [Invitations Web, Android et PostgreSQL](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50474238599) : 3/3. Aucun envoi réel dans cette campagne.
- [Dépôt Android vers pharmacie Web](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50474238593) : sélecteur Android, PDF fictif, un dépôt, lecture privée.
- [Packaging release Android](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50479164007) : clé de test, paquet HTTPS, sans lecture ni réception générale de SMS. [Contrôle de signature officielle sur le même SHA](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50480865708) : réussi avec la clé officielle et contrôle du certificat attendu, sans remise d’APK et sans publication. Aucune validation de Play Protect.

**Cible de l’APK et remise.** Le job officiel ne fournit aucun artefact installable (liste GitHub vide). Les URL Web et Supabase sont fixées à la compilation et l’hôte Web figure dans le manifeste. Le contrôle officiel a réutilisé les réglages publics de production, alors que les recettes SQL récentes ont été faites sur Replay, sous rollback. Un futur APK connecté doit être compilé et signé pour le serveur réellement retenu et aligné. Le dépôt étant public, un lien d’artefact GitHub non chiffré ne constitue pas une remise privée.

## Supabase : migrations du candidat

Les cinq objets correspondants étaient absents de Replay et de production au dernier inventaire lecture seule. Les cinq migrations exactes du candidat ont été exécutées sur Replay dans des recettes transactionnelles avec annulation : les trois premiers lots, puis les deux lots d’invitation ensemble. Aucune de ces recettes n’installe durablement la migration. Les trois scénarios métier fictifs authentifiés passent également dans des transactions annulées. Remise caisse : refus hors pharmacie, rejeu idempotent, une seule vente et un seul mouvement comptable fictif, stock décrémenté une fois.

| Lot | Version | État |
| --- | --- | --- |
| Rappels d’examen J-1 | `20261219035557` | Préflight et témoin authentifié fictif sur Replay |
| Résumé assurance | `20261219044500` | Préflight et témoin authentifié fictif sur Replay |
| Remise physique en caisse | `20261219080000` | Préflight et témoin authentifié fictif sur Replay |
| Invitations privées | `20261220062000` | Replay avec annulation : accès anonyme refusé, attestation de remise réservée au serveur et liée à la génération |
| Personnel et habilitations d’invitation | `20261220062500` | Replay avec annulation : règles d’accès contrôlées, aucune habilitation persistée |

## Paiement Livraison et invitation pilote

- Paiement : [reçu canonique PostgreSQL](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50475990108), [affichage Chromium mobile](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50477093122) et [ingestion HTTP/SQL](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50477379213) verts avec données fictives. Le reçu est unique après rapprochement de deux preuves. Distinguer la source autorisée du témoin de débit, le traitement automatique après validation en base et l’essai hébergé. Pas de débit, pas d’activation générale.
- Invitations : un envoi réel du nouveau circuit est autorisé pour un seul destinataire de test, seulement depuis un pilote isolé, avec le vrai prestataire, une fois les contrôles d’accès/anti-doublon validés. La boîte de réception du pilote est connectée pour le contrôle. Le pilote n’a pas de passerelle d’envoi isolée et vérifiée ; aucune invitation n’a été envoyée. Une recette de l’ancien circuit n’est pas un substitut.

## Décision de remise

- Ne pas présenter la campagne comme un audit de parité de bout en bout pour tous les rôles. Les recettes de ce candidat prouvent les parcours listés ci-dessus, pas la totalité de l’application.
- Préparer une cible privée alignée (Web et Supabase) avec les cinq migrations vérifiées, puis y rattacher la passerelle réelle du pilote d’invitation et la compilation de l’APK signé. Vérifier la remise privée avant de programmer le test physique groupé.
- Garder le pilote Livraison non activé : le traitement hébergé après validation en base et la preuve de débit provenant d’une source autorisée restent à qualifier en conditions réelles.
- Aucune fusion dans main, aucun déploiement général ni modification de production dans cette fenêtre. Aucun envoi d’invitation et aucun transfert d’argent.

## Reprise de 13 h 20 · Préparation du pilote privé

- **Invitations :** le [script à tentative unique](https://github.com/audreymendomo23-netizen/NAXA/blob/b70b110d1e7d0ea27f502fe3a666441f31d680ff/scripts/google-invitation-private-pilot.gs) a été installé et sauvegardé dans un projet Apps Script distinct, côté expéditeur. Il est non déployé et désarmé ; aucun message. Les trois cas d’essai (destinataire/lien hors périmètre, rejeu, résultat incertain) passent sur données fictives. Cloudflare Access est inactif ; l’offre à zéro coût de base demande néanmoins une carte et un mandat de facturation des dépassements. Aucune activation. L’[alternative légère à deux comptes](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50487315806) passe en CI : les deux comptes fictifs sont vérifiés par un vrai Auth Supabase jetable, et la passerelle ainsi que les appels métier sont simulés dans cette recette. Le vrai contrôle d’accès SQL reste une preuve distincte. Aucun hôte ni compte du pilote ne sont activés.
- **Supabase :** sur le Replay hébergé actif, le nouveau RPC et les comptes attendus du pilote ne sont pas présents au contrôle lecture seule. Aucune identité de production n’est importée ; aucun compte ni droit n’est écrit dans le Replay partagé à cette étape.
- **Paiement Livraison :** le [dispatcher et sa reprise bornée](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50486732457) passent en base jetable, avec deux preuves fictives. Le [worker périodique distinct](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50487227832/job/155781797600) passe ensuite sur PostgreSQL 17 jetable hébergé : vrais commits séparés, échec transitoire forcé, délai réel, pas de reçu au seul débit fictif et un reçu après les deux preuves fictives. Pas d’ordonnanceur déployé sur Replay/production ni de source de débit réelle.
- **APK :** la [recette de remise chiffrée](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50486776497) passe avec fichier témoin, sans dépôt en clair ni APK remis. La [garde du nouveau workflow](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50487246267/job/155781855214) refuse les anciennes cibles, les redirections, les configurations et App Links non alignés. Le job de signature réelle est ignoré. Le [contre-audit d’activation](https://github.com/audreymendomo23-netizen/NAXA/blob/1b025f425ce76fd345fe77657648684469b6a0e2/docs/qualification/NAXA_PRIVATE_PILOT_SIGNING_TRANSPORT.md) confirme que le déclenchement manuel est indisponible tant que ce workflow existe seulement en branche de test. Un déclenchement isolé et protégé reste à préparer une fois la cible confirmée ; aucun APK connecté n’a été produit.

**Contrôle 13 h 50 (Douala).** Aucun envoi réel et aucun APK connecté remis. Le [cloisonnement logique du pilote dans Replay](https://github.com/audreymendomo23-netizen/NAXA/blob/d4907457e352da613a50e8786b3ee16ab6ab6b80/docs/qualification/NAXA-INVITATIONS-LOGICAL-REPLAY-OPTION.md) est une piste, pas une autorisation ni une activation. Il faut une garde en base par compte et établissement, sans clé d’administration du Replay dans le Worker de ce pilote, des recettes de refus et un retrait vérifié. L’infrastructure de production et le Replay partagé n’ont pas été modifiés.

### Contre-audit du pilote d’invitation : accusé perdu

Sur le [Worker de qualification](https://github.com/audreymendomo23-netizen/NAXA/blob/05a7b9bf86434b0b59e6e46344d9f2c43879edb8/cloudflare/invitations-micro-pilot.mjs#L87-L103), le courriel peut partir alors que l’accusé du prestataire, ou son enregistrement dans Supabase, échoue. Le [parcours destinataire](https://github.com/audreymendomo23-netizen/NAXA/blob/05a7b9bf86434b0b59e6e46344d9f2c43879edb8/cloudflare/invitations-micro-pilot.mjs#L159-L173) refuse alors le lien tant que `sent_at` est absent, même si le destinataire a reçu le message. Aucun cas réel observé : aucun envoi n’a été fait.

Avant activation : prévoir une consultation de l’accusé qui n’appelle jamais la fonction d’envoi, uniquement pour la génération existante, puis enregistrer l’attestation via l’opération SQL limitée au pilote. Si l’accusé n’a jamais été écrit chez le prestataire, conserver « à vérifier », ne pas réémettre, et ne pas simuler de réception. Recettes à ajouter : accusé réseau perdu ; écriture Supabase échouée puis récupérée ; absence d’accusé durable ; consultations concurrentes ; bonne génération et refus de toute autre. Prouver zéro nouvel appel d’envoi, un seul accusé et acceptation par le bon compte uniquement. Ce contrôle ne remplace ni le cloisonnement en base ni la vérification de la boîte destinataire.

**Contrôle métier préalable à l’envoi unique.** Un compte Auth confirmé ne garantit pas l’acceptation. La [migration des invitations](https://github.com/audreymendomo23-netizen/NAXA/blob/7d009eb0f9ed68abc7f6bc89e63fd5788d721c1d/supabase/migrations/20261220062500_naxa_invitation_existing_staff_domains.sql#L471-L493) exige un promoteur habilité sur la pharmacie et le rôle Agent d’accueil. Le [même contrôle à l’acceptation](https://github.com/audreymendomo23-netizen/NAXA/blob/7d009eb0f9ed68abc7f6bc89e63fd5788d721c1d/supabase/migrations/20261220062500_naxa_invitation_existing_staff_domains.sql#L561-L572) exige un profil Client actif, majeur et vérifié, avec consentement et coordonnées renseignées. Avant d’armer le pilote, vérifier ces conditions avec les mêmes gardes métier, en ne remontant que le verdict ; ne pas recopier les données personnelles ni assouplir le contrôle à l’acceptation. La CI de la micro-app ne prouve pas ces prérequis sur les comptes réels.

## Reprise de 15 h 15 (Douala) · Preuves ciblées

- **APK privé :** [workflow isolé au commit 5b7c00f0](https://github.com/audreymendomo23-netizen/NAXA/commit/5b7c00f0bf02d9790a8fd78ad230d5348139f4ec), préparé pour un futur tag dédié plutôt que pour un lancement depuis `main`. [Recette des gardes](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50497804050/job/155814218527) réussie ; `sign-encrypt` ignoré. Aucun tag, aucun armement ni APK. La cible pilote complète et les protections réellement configurées du tag et de l’environnement doivent encore être vérifiées.
- **Paiement Livraison :** [contrat de preuve de débit et précontrôle Replay](https://github.com/audreymendomo23-netizen/NAXA/commit/fb950a0c169e5a7609cbe09d648f8ec082125a2e) exécuté en lecture seule. Registre des reçus présent ; témoin indépendant, raccordement du ticket et ordonnanceur du pilote non installés. Le résultat interdit l’activation. Le worker de reprise automatique reste prouvé en CI jetable, pas en conditions réelles.
